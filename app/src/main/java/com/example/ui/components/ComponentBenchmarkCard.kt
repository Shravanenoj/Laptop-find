package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LaptopBenchmarkReport
import com.example.data.UpgradeUrgencyTier
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors

@Composable
fun ComponentBenchmarkCard(
    report: LaptopBenchmarkReport,
    showSimpleTips: Boolean = true,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    val verdict = report.upgradeVerdict
    val verdictBg = when (verdict.urgencyTier) {
        UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL -> MaterialTheme.colorScheme.errorContainer
        UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS -> semanticColors.cautionContainer
        UpgradeUrgencyTier.HOLD_3_TO_5_YEARS,
        UpgradeUrgencyTier.FUTURE_PROOF_5_TO_7_YEARS -> semanticColors.trustedContainer
    }
    val verdictFg = when (verdict.urgencyTier) {
        UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL -> MaterialTheme.colorScheme.onErrorContainer
        UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS -> semanticColors.onCautionContainer
        UpgradeUrgencyTier.HOLD_3_TO_5_YEARS,
        UpgradeUrgencyTier.FUTURE_PROOF_5_TO_7_YEARS -> semanticColors.onTrustedContainer
    }
    val verdictAccent = when (verdict.urgencyTier) {
        UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL -> MaterialTheme.colorScheme.error
        UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS -> semanticColors.cautionAmber
        UpgradeUrgencyTier.HOLD_3_TO_5_YEARS,
        UpgradeUrgencyTier.FUTURE_PROOF_5_TO_7_YEARS -> semanticColors.trustedGreen
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("component_benchmark_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = "Component benchmark scores",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Component Benchmark Scores",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Higher score = better, faster & longer-lasting computer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${report.overallScore}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "TOTAL SCORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            val (floorContainer, floorContent) = when (report.chipFloorLevel) {
                0 -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                1 -> semanticColors.cautionContainer to semanticColors.onCautionContainer
                else -> semanticColors.trustedContainer to semanticColors.onTrustedContainer
            }
            StatusPill(
                text = "Celeron Scale: ${report.chipFloorLabel}",
                icon = if (report.chipFloorLevel == 0) Icons.Filled.WarningAmber else Icons.Filled.CheckCircle,
                containerColor = floorContainer,
                contentColor = floorContent,
                modifier = Modifier.testTag("benchmark_celeron_floor_pill")
            )

            report.componentScores.forEach { comp ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = comp.componentName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = comp.specLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = comp.tierLabel,
                                icon = null,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${comp.score}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { comp.normalizedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = when (comp.tierLabel) {
                            "Very Low" -> MaterialTheme.colorScheme.error
                            "Basic" -> semanticColors.cautionAmber
                            "Strong" -> MaterialTheme.colorScheme.primary
                            else -> semanticColors.trustedGreen
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    if (showSimpleTips) {
                        Text(
                            text = comp.beginnerSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Final "Should You Upgrade?" Verdict Box
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("benchmark_upgrade_verdict_box"),
                shape = RoundedCornerShape(14.dp),
                color = verdictBg,
                border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (verdict.urgencyTier) {
                                    UpgradeUrgencyTier.UPGRADE_NOW_CRITICAL,
                                    UpgradeUrgencyTier.UPGRADE_1_TO_3_YEARS -> Icons.Filled.WarningAmber
                                    else -> Icons.Filled.CheckCircle
                                },
                                contentDescription = null,
                                tint = verdictAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Should You Upgrade?",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = verdictFg
                            )
                        }
                        StatusPill(
                            text = verdict.badgeLabel,
                            icon = Icons.Filled.Upgrade,
                            containerColor = verdictAccent.copy(alpha = 0.16f),
                            contentColor = verdictFg
                        )
                    }
                    Text(
                        text = verdict.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = verdictFg
                    )
                    Text(
                        text = verdict.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = verdictFg.copy(alpha = 0.92f)
                    )
                }
            }
        }
    }
}
