package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DataSource
import com.example.domain.model.RiskLevel
import com.example.ui.theme.LocalVitalColors

@Composable
fun RiskLevelBadge(
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier,
    labelOverride: String? = null
) {
    val vitalColors = LocalVitalColors.current
    val (fg, bg, icon) = when (riskLevel) {
        RiskLevel.LOW -> Triple(
            vitalColors.riskLow,
            vitalColors.riskLowContainer,
            Icons.Rounded.CheckCircle
        )
        RiskLevel.MODERATE -> Triple(
            vitalColors.riskModerate,
            vitalColors.riskModerateContainer,
            Icons.Rounded.Warning
        )
        RiskLevel.HIGH -> Triple(
            vitalColors.riskHigh,
            vitalColors.riskHighContainer,
            Icons.Rounded.Error
        )
    }
    StatusPill(
        label = labelOverride ?: riskLevel.label,
        contentColor = fg,
        containerColor = bg,
        icon = icon,
        modifier = modifier
    )
}

@Composable
fun StatusPill(
    label: String,
    contentColor: Color,
    containerColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(0.5.dp, contentColor.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
fun DemoDataBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val vitalColors = LocalVitalColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = vitalColors.riskModerateContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, vitalColors.riskModerate.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Science,
                contentDescription = null,
                tint = vitalColors.riskModerate,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = vitalColors.riskModerate
            )
        }
    }
}

@Composable
fun SourceChip(
    source: DataSource,
    modifier: Modifier = Modifier
) {
    val vitalColors = LocalVitalColors.current
    val (bg, fg) = when (source) {
        DataSource.DEMO -> vitalColors.riskModerateContainer to vitalColors.riskModerate
        DataSource.MANUAL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        DataSource.HEALTH_CONNECT -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
    ) {
        Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
            Text(
                text = source.displayLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
