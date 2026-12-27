package com.northfield.leasehawk.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.northfield.leasehawk.R
import com.northfield.leasehawk.domain.LeaseFinancialSummary
import com.northfield.leasehawk.domain.LeaseImportSanitizer
import com.northfield.leasehawk.domain.MandatoryFeeItem
import com.northfield.leasehawk.ui.theme.TabularNumericStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class CostSegment(
    val label: String,
    val amountCents: Long,
    val feeId: String?,
)

@Composable
fun LeaseTrueCostCanvas(
    summary: LeaseFinancialSummary,
    fees: List<MandatoryFeeItem>,
    onToggleFee: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseRentLabel = stringResource(R.string.canvas_base_rent_label)
    val segments = remember(summary, fees, baseRentLabel) {
        buildList {
            add(CostSegment(baseRentLabel, summary.baseRentCents, null))
            fees.filter { it.isIncludedInEffectiveRent }.forEach { fee ->
                val monthlyImpact = if (fee.isOneTimeMoveIn) fee.monthlyAmountCents / 12 else fee.monthlyAmountCents
                add(CostSegment(fee.name, monthlyImpact.coerceAtLeast(100L), fee.id))
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("canvas_risk_true_cost"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            EffectiveRentAndGaugeHeader(summary = summary)
            Spacer(modifier = Modifier.height(14.dp))
            InteractiveCostStackBar(segments = segments)
            if (fees.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                MandatoryFeeChipsRow(fees = fees, onToggleFee = onToggleFee)
            }
        }
    }
}

@Composable
private fun EffectiveRentAndGaugeHeader(summary: LeaseFinancialSummary) {
    val riskFraction by animateFloatAsState(
        targetValue = (summary.leaseRiskIndex.coerceIn(0, 100)) / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "riskNeedle",
    )
    val riskColor = when {
        summary.leaseRiskIndex >= 60 -> MaterialTheme.colorScheme.error
        summary.leaseRiskIndex >= 30 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val riskLabel = when {
        summary.leaseRiskIndex >= 60 -> stringResource(R.string.risk_label_high)
        summary.leaseRiskIndex >= 30 -> stringResource(R.string.risk_label_caution)
        else -> stringResource(R.string.risk_label_balanced)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.canvas_effective_rent_overline),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedContent(
                targetState = LeaseImportSanitizer.formatDollars(summary.effectiveMonthlyCostCents),
                label = "effectiveRentRoll",
            ) { priceText ->
                Text(
                    text = stringResource(R.string.canvas_rent_per_month, priceText),
                    style = MaterialTheme.typography.headlineMedium.merge(TabularNumericStyle),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("metric_effective_rent"),
                )
            }
            Text(
                text = stringResource(
                    R.string.canvas_base_plus_fees_pct,
                    LeaseImportSanitizer.formatDollars(summary.baseRentCents),
                    LeaseImportSanitizer.formatDollars(summary.hiddenFeeMonthlyDeltaCents),
                    summary.hiddenFeePremiumPct.toString(),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        RiskMarginArcGauge(
            riskIndex = summary.leaseRiskIndex,
            riskFraction = riskFraction,
            riskColor = riskColor,
            riskLabel = riskLabel,
        )
    }
}

@Composable
private fun RiskMarginArcGauge(
    riskIndex: Int,
    riskFraction: Float,
    riskColor: Color,
    riskLabel: String,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val inkColor = MaterialTheme.colorScheme.onSurface
    val gaugeContentDescription = stringResource(R.string.risk_gauge_cd, riskIndex, riskLabel)
    Column(
        modifier = Modifier.widthIn(min = 112.dp, max = 148.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 112.dp, height = 64.dp)
                .semantics {
                    contentDescription = gaugeContentDescription
                },
        ) {
            val strokeW = 10.dp.toPx()
            val arcSize = Size(size.width - strokeW, size.width - strokeW)
            val topLeft = Offset(strokeW / 2f, strokeW / 2f)

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            drawArc(
                color = riskColor,
                startAngle = 180f,
                sweepAngle = 180f * riskFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )

            val center = Offset(size.width / 2f, size.width / 2f)
            val needleAngleRad = (180.0 + 180.0 * riskFraction) * (PI / 180.0)
            val needleLen = (arcSize.width / 2f) - 6.dp.toPx()
            val tip = Offset(
                x = center.x + (cos(needleAngleRad) * needleLen).toFloat(),
                y = center.y + (sin(needleAngleRad) * needleLen).toFloat(),
            )
            drawLine(color = inkColor, start = center, end = tip, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(color = inkColor, radius = 4.dp.toPx(), center = center)
        }
        Text(
            text = stringResource(R.string.risk_score_out_of_100, riskIndex),
            style = MaterialTheme.typography.titleSmall.merge(TabularNumericStyle),
            fontWeight = FontWeight.Bold,
            color = riskColor,
            modifier = Modifier.testTag("metric_risk_index"),
        )
        Text(
            text = riskLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InteractiveCostStackBar(segments: List<CostSegment>) {
    val haptic = LocalHapticFeedback.current
    var scrubbedIndex by rememberSaveable(segments.size) { mutableIntStateOf(0) }
    val activeSegment = segments.getOrNull(scrubbedIndex.coerceIn(0, (segments.size - 1).coerceAtLeast(0)))
    val totalSegmentCents = segments.sumOf { it.amountCents }.coerceAtLeast(1L)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val palette = listOf(
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.tertiary,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pointerInput(segments) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val idx = findSegmentAtRatio(segments, totalSegmentCents, ratio)
                    if (idx != scrubbedIndex) {
                        scrubbedIndex = idx
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            .pointerInput(segments) {
                detectHorizontalDragGestures { change, _ ->
                    val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val idx = findSegmentAtRatio(segments, totalSegmentCents, ratio)
                    if (idx != scrubbedIndex) {
                        scrubbedIndex = idx
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            val barHeight = size.height
            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                size = size,
            )
            var currentX = 0f
            segments.forEachIndexed { index, seg ->
                val segWidth = (seg.amountCents.toFloat() / totalSegmentCents.toFloat()) * size.width
                val color = if (index == 0) palette[0] else palette[((index - 1) % 3) + 1]
                val inset = if (index == scrubbedIndex) 0f else 2.dp.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(currentX, inset),
                    size = Size((segWidth - 2.dp.toPx()).coerceAtLeast(6f), barHeight - inset * 2),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                currentX += segWidth
            }
        }
    }

    if (activeSegment != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.canvas_inspecting_segment, activeSegment.label),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.canvas_rent_per_month,
                    LeaseImportSanitizer.formatDollars(activeSegment.amountCents),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MandatoryFeeChipsRow(
    fees: List<MandatoryFeeItem>,
    onToggleFee: (String, Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Text(
        text = stringResource(R.string.canvas_toggle_fees_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        fees.forEach { fee ->
            FilterChip(
                selected = fee.isIncludedInEffectiveRent,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleFee(fee.id, !fee.isIncludedInEffectiveRent)
                },
                label = {
                    val amountText = LeaseImportSanitizer.formatDollars(fee.monthlyAmountCents)
                    val chipRes = if (fee.isOneTimeMoveIn) R.string.fee_chip_one_time else R.string.fee_chip_monthly
                    Text(
                        text = stringResource(chipRes, fee.name, amountText),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                modifier = Modifier.testTag("fee_chip_${fee.id}"),
            )
        }
    }
}

private fun findSegmentAtRatio(
    segments: List<CostSegment>,
    totalCents: Long,
    ratio: Float,
): Int {
    var acc = 0f
    segments.forEachIndexed { index, segment ->
        acc += segment.amountCents.toFloat() / totalCents.toFloat()
        if (ratio <= acc) return index
    }
    return (segments.size - 1).coerceAtLeast(0)
}
