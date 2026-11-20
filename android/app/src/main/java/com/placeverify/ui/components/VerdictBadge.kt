package com.placeverify.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.placeverify.domain.models.Verdict
import com.placeverify.ui.theme.VerdictLikelyGenuineColor
import com.placeverify.ui.theme.VerdictLikelyGenuineContainer
import com.placeverify.ui.theme.VerdictLikelyScamColor
import com.placeverify.ui.theme.VerdictLikelyScamContainer
import com.placeverify.ui.theme.VerdictOfficiallyVerifiedColor
import com.placeverify.ui.theme.VerdictOfficiallyVerifiedContainer
import com.placeverify.ui.theme.VerdictSuspiciousColor
import com.placeverify.ui.theme.VerdictSuspiciousContainer
import com.placeverify.ui.theme.VerdictUnverifiedColor
import com.placeverify.ui.theme.VerdictUnverifiedContainer

data class VerdictStyle(
    val containerColor: Color,
    val contentColor: Color,
    val icon: ImageVector,
    val label: String
)

@Composable
fun verdictStyle(verdict: Verdict): VerdictStyle = when (verdict) {
    Verdict.OFFICIALLY_VERIFIED -> VerdictStyle(
        containerColor = VerdictOfficiallyVerifiedContainer,
        contentColor = VerdictOfficiallyVerifiedColor,
        icon = Icons.Filled.Shield,
        label = verdict.label
    )
    Verdict.LIKELY_GENUINE -> VerdictStyle(
        containerColor = VerdictLikelyGenuineContainer,
        contentColor = VerdictLikelyGenuineColor,
        icon = Icons.Filled.CheckCircle,
        label = verdict.label
    )
    Verdict.UNVERIFIED -> VerdictStyle(
        containerColor = VerdictUnverifiedContainer,
        contentColor = VerdictUnverifiedColor,
        icon = Icons.Filled.Help,
        label = verdict.label
    )
    Verdict.SUSPICIOUS -> VerdictStyle(
        containerColor = VerdictSuspiciousContainer,
        contentColor = VerdictSuspiciousColor,
        icon = Icons.Filled.Info,
        label = verdict.label
    )
    Verdict.LIKELY_SCAM -> VerdictStyle(
        containerColor = VerdictLikelyScamContainer,
        contentColor = VerdictLikelyScamColor,
        icon = Icons.Filled.Warning,
        label = verdict.label
    )
}

@Composable
fun VerdictBadge(
    verdict: Verdict,
    score: Int,
    modifier: Modifier = Modifier,
    showScore: Boolean = true,
    gaugeSize: Dp = 48.dp
) {
    val style = verdictStyle(verdict)
    val progressFraction = (score.coerceIn(0, 100) / 100f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        label = "verdict_score_gauge"
    )

    val semanticDesc = "${style.label}, trust score $score out of 100"

    Row(
        modifier = modifier
            .background(style.containerColor, RoundedCornerShape(12.dp))
            .border(1.dp, style.contentColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = semanticDesc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = style.label,
            color = style.contentColor,
            style = MaterialTheme.typography.labelLarge
        )
        if (showScore) {
            Spacer(modifier = Modifier.width(4.dp))
            ScoreGauge(
                progress = animatedProgress,
                score = score,
                color = style.contentColor,
                size = gaugeSize
            )
        }
    }
}

@Composable
fun ScoreGauge(
    progress: Float,
    score: Int,
    color: Color,
    size: Dp
) {
    val trackColor = color.copy(alpha = 0.2f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .drawBehind {
                val strokeWidth = 5.dp.toPx()
                val radius = (this.size.minDimension - strokeWidth) / 2f
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(radius * 2f, radius * 2f)

                // Track arc
                drawArc(
                    color = trackColor,
                    startAngle = -225f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                )
                // Progress arc
                drawArc(
                    color = color,
                    startAngle = -225f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round)
                )
            }
    ) {
        Text(
            text = score.toString(),
            color = color,
            fontSize = 11.sp,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
fun CompactVerdictChip(
    verdict: Verdict,
    modifier: Modifier = Modifier
) {
    val style = verdictStyle(verdict)
    SuggestionChip(
        onClick = {},
        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
        icon = {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        modifier = modifier.semantics {
            contentDescription = "Verdict: ${style.label}"
        },
        colors = SuggestionChipDefaults.suggestionChipColors(
            containerColor = style.containerColor,
            labelColor = style.contentColor,
            iconContentColor = style.contentColor
        ),
        border = SuggestionChipDefaults.suggestionChipBorder(
            enabled = true,
            borderColor = style.contentColor.copy(alpha = 0.3f)
        )
    )
}
