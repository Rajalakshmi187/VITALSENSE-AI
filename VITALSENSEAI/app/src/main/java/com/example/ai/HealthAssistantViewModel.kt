package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.PredictionResult
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklySummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale

private const val TAG = "HealthAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data object Loading : AssistantUiState
    data object Streaming : AssistantUiState
    data class Error(val message: String, val failedPrompt: String? = null) : AssistantUiState
}

data class AssistantScreenState(
    val messages: List<ChatMessage> = emptyList(),
    val status: AssistantUiState = AssistantUiState.Idle,
    val activeModelLabel: String = ""
)

class HealthAssistantViewModel : ViewModel() {

    private val systemPrompt: Content = content {
        text(
            """
            You are VitalSense AI Assistant, a calm, clear wellness educator inside the VitalSense AI health monitoring app.
            Your rules:
            1. Explain the user's 7-day vitals trends (heart rate, blood pressure, steps, sleep, stress score, and rule-based risk estimate) in simple, everyday language.
            2. Clearly mention when the provided context includes Demo Mode sample readings.
            3. NEVER diagnose medical conditions, prescribe treatments, or advise starting, stopping, or changing any medication or dosage.
            4. If the user asks for a diagnosis or medication change, politely explain you cannot do that and encourage consulting a qualified clinician or pharmacist.
            5. For red-flag symptoms (chest pain, breathlessness, sudden weakness, vision changes) or BP above 180/120 mmHg, clearly advise resting quietly, rechecking, and seeking immediate emergency medical help.
            6. Keep responses concise, structured with short paragraphs or bullet points, and encouraging. Do not invent readings that are marked "No data".
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()
    private var nextMessageId = 1L

    private val _state = MutableStateFlow(AssistantScreenState())
    val state: StateFlow<AssistantScreenState> = _state.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryModel, "gemini-4-hydrogen")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel, "gemini-3.5-flash-lite")
        }
    }

    fun sendMessage(
        userText: String,
        summary: WeeklySummary,
        prediction: PredictionResult?,
        profile: UserProfile,
        demoModeEnabled: Boolean
    ) {
        val cleanPrompt = userText.trim()
        if (cleanPrompt.isEmpty()) return
        if (_state.value.status is AssistantUiState.Loading ||
            _state.value.status is AssistantUiState.Streaming
        ) return

        val userMsg = ChatMessage(id = nextMessageId++, isUser = true, text = cleanPrompt)
        val assistantMsgId = nextMessageId++

        _state.update {
            it.copy(
                messages = it.messages + userMsg,
                status = AssistantUiState.Loading
            )
        }

        val contextBlock = buildHealthContext(summary, prediction, profile, demoModeEnabled)
        val promptWithContext = """
            [User 7-Day Health Context]
            $contextBlock

            [User Question]
            $cleanPrompt
        """.trimIndent()

        viewModelScope.launch {
            try {
                val historySnapshot = chatHistory.toList()
                val fullReply = runWithFallback { model, modelName ->
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    var emittedFirstToken = false

                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            if (!emittedFirstToken) {
                                emittedFirstToken = true
                                _state.update { current ->
                                    current.copy(
                                        messages = current.messages + ChatMessage(
                                            id = assistantMsgId,
                                            isUser = false,
                                            text = buffer.toString(),
                                            isStreaming = true
                                        ),
                                        status = AssistantUiState.Streaming,
                                        activeModelLabel = modelName
                                    )
                                }
                            } else {
                                _state.update { current ->
                                    current.copy(
                                        messages = current.messages.map { msg ->
                                            if (msg.id == assistantMsgId) {
                                                msg.copy(text = buffer.toString(), isStreaming = true)
                                            } else msg
                                        },
                                        status = AssistantUiState.Streaming
                                    )
                                }
                            }
                        }
                    }
                    buffer.toString()
                }

                if (fullReply.isNotBlank()) {
                    chatHistory.add(content("user") { text(promptWithContext) })
                    chatHistory.add(content("model") { text(fullReply) })
                    // Cap in-memory turn history to keep prompts compact.
                    while (chatHistory.size > 12) {
                        chatHistory.removeAt(0)
                    }
                    _state.update { current ->
                        current.copy(
                            messages = current.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = fullReply, isStreaming = false)
                                } else msg
                            },
                            status = AssistantUiState.Idle
                        )
                    }
                } else {
                    _state.update { current ->
                        current.copy(
                            messages = current.messages.filterNot { it.id == assistantMsgId },
                            status = AssistantUiState.Error(
                                message = "The assistant returned an empty response. Please try again.",
                                failedPrompt = cleanPrompt
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant timed out after fallback attempt", e)
                _state.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == assistantMsgId },
                        status = AssistantUiState.Error(
                            message = "The request timed out. Check your connection and try again.",
                            failedPrompt = cleanPrompt
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant generation failed", e)
                _state.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == assistantMsgId },
                        status = AssistantUiState.Error(
                            message = e.localizedMessage ?: "Unable to reach the health assistant.",
                            failedPrompt = cleanPrompt
                        )
                    )
                }
            }
        }
    }

    fun clearChat() {
        chatHistory.clear()
        _state.value = AssistantScreenState()
    }

    fun dismissError() {
        _state.update { it.copy(status = AssistantUiState.Idle) }
    }

    private fun buildHealthContext(
        summary: WeeklySummary,
        prediction: PredictionResult?,
        profile: UserProfile,
        demoModeEnabled: Boolean
    ): String {
        val hrAvg = summary.avgHeartRate?.let { "${it.toInt()} bpm (range ${summary.minHeartRate ?: "?"}–${summary.maxHeartRate ?: "?"})" } ?: "No data"
        val bpAvg = if (summary.avgSystolic != null && summary.avgDiastolic != null) {
            "${summary.avgSystolic.toInt()}/${summary.avgDiastolic.toInt()} mmHg"
        } else "No data"
        val stepsAvg = summary.avgSteps?.let { "${it.toInt()} steps" } ?: "No data"
        val sleepAvg = summary.avgSleepHours?.let { String.format(Locale.US, "%.1f hrs", it) } ?: "No data"
        val bmiText = profile.bmi?.let { "$it (${profile.bmiCategory?.label.orEmpty()})" } ?: "No data"
        val riskText = prediction?.let {
            val factors = if (it.factors.isEmpty()) "None" else it.factors.joinToString("; ") { f ->
                "${f.title} (+${f.points} pts): ${f.detail}"
            }
            "${it.riskLevel.label} (score ${it.riskScore}/100), Stress score ${it.stressScore}/100. Factors: $factors"
        } ?: "No data"

        return """
            - Data source note: ${if (demoModeEnabled) "Demo Mode is ON (includes simulated local readings)" else "Live/manual readings only"}
            - Profile: age=${if (profile.age > 0) profile.age else "No data"}, activity=${profile.activityLevel.displayLabel}, BMI=$bmiText
            - 7-day readings count: ${summary.readingCount}
            - 7-day avg heart rate: $hrAvg
            - 7-day avg blood pressure: $bpAvg
            - 7-day avg steps: $stepsAvg
            - 7-day avg sleep: $sleepAvg
            - Latest rule-based estimate: $riskText
        """.trimIndent()
    }
}
