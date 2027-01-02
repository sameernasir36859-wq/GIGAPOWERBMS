package com.solarwatch.bmspro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solarwatch.bmspro.sync.RemoteDashboardSnapshot
import com.solarwatch.bmspro.sync.RemoteFreshnessEvaluator
import com.solarwatch.bmspro.ui.TelemetryFreshnessState
import com.solarwatch.bmspro.ui.theme.GigaPowerPalette
import com.solarwatch.bmspro.ui.theme.GigaPowerThemes
import com.solarwatch.bmspro.ui.theme.LocalGigaPowerPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Dedicated Battery Analytics section added alongside the existing GIGAPOWERBMS Dashboard.
 *
 * Strictly reuses [LocalGigaPowerPalette], existing [RemoteDashboardSnapshot] state, and genuine
 * JK BMS telemetry. Does NOT replace, alter, or duplicate any existing dashboard screen or
 * Firebase storage path.
 */
@Composable
fun BatteryAnalyticsScreen(
    snap: RemoteDashboardSnapshot,
    serverNowMs: Long,
    onRefreshHistory: () -> Unit,
    modifier: Modifier = Modifier,
    lowSocThresholdPercent: Int? = null
) {
    val p = LocalGigaPowerPalette.current
    val gw = snap.gatewayHealth(serverNowMs)
    val fresh = snap.freshness(serverNowMs)

    val analytics = remember(
        snap.latestTelemetry,
        snap.historySamples,
        snap.activeConfig,
        snap.gatewayStatus,
        snap.streamHz,
        fresh.state,
        fresh.label,
        gw.isOnline,
        serverNowMs / 5000L
    ) {
        BatteryAnalyticsEngine.analyze(
            telemetry = snap.latestTelemetry,
            rawHistory = snap.historySamples,
            activeConfig = snap.activeConfig,
            gatewayHealth = gw,
            freshnessState = fresh.state,
            freshnessLabel = fresh.label,
            reportedSamplingHz = snap.gatewayStatus?.samplingHz ?: snap.streamHz.takeIf { it > 0.0 },
            nowMs = serverNowMs
        )
    }

    val intelligence = remember(
        snap.latestTelemetry,
        snap.historySamples,
        snap.activeConfig,
        snap.gatewayStatus,
        fresh.state,
        fresh.label,
        gw.isOnline,
        lowSocThresholdPercent,
        analytics.socCapacity,
        serverNowMs / 5000L
    ) {
        BatteryIntelligenceEngine.analyze(
            telemetry = snap.latestTelemetry,
            rawHistory = snap.historySamples,
            activeConfig = snap.activeConfig,
            gatewayHealth = gw,
            freshnessState = fresh.state,
            freshnessLabel = fresh.label,
            lowSocThresholdPercent = lowSocThresholdPercent,
            existingSocCapacityReport = analytics.socCapacity,
            nowMs = serverNowMs
        )
    }

    var selectedSection by remember { mutableStateOf(BatteryAnalyticsSectionFilter.ALL) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen Header Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = p.surface),
            border = BorderStroke(1.dp, p.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(p.accent.copy(alpha = 0.14f))
                                .border(1.dp, p.accent.copy(alpha = 0.4f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Analytics,
                                contentDescription = "Battery Analytics",
                                tint = p.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Battery Analytics",
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${analytics.quality.deduplicatedSampleCount} unique pts · ${analytics.sessions.size} session(s) · ${fresh.label}",
                                color = p.textMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (snap.isLoadingHistory) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = p.accent
                        )
                    } else {
                        IconButton(onClick = onRefreshHistory) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh history",
                                tint = p.accent
                            )
                        }
                    }
                }

                if (!snap.historyError.isNullOrBlank()) {
                    Text(
                        text = snap.historyError,
                        color = p.warning,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }

                // Quick-filter section chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BatteryAnalyticsSectionFilter.entries.forEach { section ->
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            label = {
                                val badge = if (section == BatteryAnalyticsSectionFilter.ALERTS && analytics.alerts.isNotEmpty()) {
                                    "${section.label} (${analytics.alerts.size})"
                                } else section.label
                                Text(badge, fontSize = 10.sp, maxLines = 1)
                            }
                        )
                    }
                }
            }
        }

        // A. Battery Overview
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.OVERVIEW) {
            UpgradedBatteryOverviewSection(overview = intelligence.overview, p = p)
        }

        // Alerts summary surfaced near top when viewing ALL or ALERTS
        if (selectedSection == BatteryAnalyticsSectionFilter.ALERTS ||
            (selectedSection == BatteryAnalyticsSectionFilter.ALL && analytics.alerts.isNotEmpty())
        ) {
            val criticalCount = analytics.alerts.count { it.severity == AnalyticsAlertSeverity.CRITICAL }
            val topAlert = analytics.alerts.firstOrNull()
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_ALERTS,
                title = "Analytics Alerts",
                summary = if (analytics.alerts.isEmpty()) "No active alerts" else "${analytics.alerts.size} active (${criticalCount} critical)",
                badgeText = if (analytics.alerts.isEmpty()) "OK" else "${analytics.alerts.size}",
                badgeColor = if (criticalCount > 0) p.danger else if (analytics.alerts.isNotEmpty()) p.warning else p.positive,
                icon = if (analytics.alerts.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                iconTint = if (criticalCount > 0) p.danger else if (analytics.alerts.isNotEmpty()) p.warning else p.positive,
                borderColor = if (criticalCount > 0) p.danger.copy(alpha = 0.6f) else if (analytics.alerts.isNotEmpty()) p.warning.copy(alpha = 0.5f) else p.border,
                persistentAlertContent = if (topAlert != null) {
                    {
                        PersistentSectionAlert(
                            text = "${topAlert.title}: ${topAlert.detail}",
                            accentColor = if (criticalCount > 0) p.danger else p.warning
                        )
                    }
                } else null
            ) {
                AnalyticsAlertsCard(alerts = analytics.alerts, p = p)
            }
        }

        // B. Energy Analytics
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.ENERGY) {
            UpgradedEnergyAnalyticsSection(
                overview = intelligence.overview,
                energyByRange = intelligence.energyByRange,
                p = p
            )
        }

        // C. Voltage Sag Analysis
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.SAG) {
            val sagSummary = if (analytics.voltageSag.hasMeasurement && analytics.voltageSag.voltageDropV != null) {
                "Drop ${String.format(Locale.US, "%.2f V", analytics.voltageSag.voltageDropV)} (${String.format(Locale.US, "%.1f%%", analytics.voltageSag.voltageDropPercent ?: 0.0)})"
            } else {
                analytics.voltageSag.statusNote
            }
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_VOLTAGE_SAG,
                title = "C. Voltage Sag Analysis",
                summary = sagSummary,
                badgeText = if (analytics.voltageSag.hasMeasurement) "MEAS" else "WAIT",
                badgeColor = if (analytics.voltageSag.hasMeasurement) p.accent else p.textMuted,
                icon = Icons.Rounded.TrendingDown,
                iconTint = if (analytics.voltageSag.hasMeasurement) p.accent else p.textMuted
            ) {
                VoltageSagCard(sag = analytics.voltageSag, p = p)
            }
        }

        // D. Individual Cell Analysis
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.CELLS) {
            val cellSummary = analytics.cells.cellDiffMv?.let {
                "Spread ${String.format(Locale.US, "%.0f mV", it)} · ${analytics.cells.validCellCount} cells"
            } ?: "Waiting for cell telemetry"
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_CELL_ANALYSIS,
                title = "D. Individual Cell Analysis",
                summary = cellSummary,
                badgeText = analytics.cells.cellDiffMv?.let { "${it.roundToInt()} mV" },
                badgeColor = if ((analytics.cells.cellDiffMv ?: 0.0) >= 80.0) p.warning else p.positive,
                icon = Icons.Rounded.GridView,
                iconTint = p.accent
            ) {
                IndividualCellAnalyticsCard(cells = analytics.cells, p = p)
            }
        }

        // E. SOC & Capacity Intelligence
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.SOC_CAPACITY) {
            UpgradedSocCapacitySection(intel = intelligence.socCapacity, p = p)
        }

        // F. Runtime Estimation
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.RUNTIME) {
            val rtSummary = analytics.runtime.runtimeAtRecentAvgLoadHours?.let {
                "Est. ${BatteryAnalyticsEngine.formatRuntimeHours(it)} (avg load)"
            } ?: analytics.runtime.runtimeAtCurrentLoadHours?.let {
                "Est. ${BatteryAnalyticsEngine.formatRuntimeHours(it)} (live load)"
            } ?: "No active discharge estimate"
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_RUNTIME_TREND,
                title = "F. Runtime Estimation Trend",
                summary = rtSummary,
                badgeText = if (analytics.runtime.hasValidEstimate) "EST" else "WAIT",
                badgeColor = if (analytics.runtime.hasValidEstimate) p.accent2 else p.textMuted,
                icon = Icons.Rounded.Schedule,
                iconTint = p.accent2
            ) {
                RuntimeEstimationCard(runtime = analytics.runtime, p = p)
            }
        }

        // G. Telemetry Quality
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.QUALITY) {
            val qSummary = "${analytics.quality.deduplicatedSampleCount} unique · ${analytics.quality.communicationGapCount} gap(s)"
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_QUALITY,
                title = "G. Telemetry Quality",
                summary = qSummary,
                badgeText = analytics.quality.freshnessLabel,
                badgeColor = p.accent,
                icon = Icons.Rounded.Shield,
                iconTint = p.accent
            ) {
                TelemetryQualityCard(quality = analytics.quality, p = p)
            }
        }

        // H. Historical Session Analysis
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL || selectedSection == BatteryAnalyticsSectionFilter.SESSIONS) {
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_SESSIONS,
                title = "H. Historical Session Analysis",
                summary = "${analytics.sessions.size} session(s) detected",
                badgeText = "${analytics.sessions.size}",
                badgeColor = p.accent2,
                icon = Icons.Rounded.History,
                iconTint = p.accent2
            ) {
                HistoricalSessionsCard(sessions = analytics.sessions, p = p)
            }
        }

        // If ALL selected and no alerts, show clean bottom healthy alerts summary card
        if (selectedSection == BatteryAnalyticsSectionFilter.ALL && analytics.alerts.isEmpty()) {
            CollapsibleSectionCard(
                sectionKey = AppSectionKeys.ANALYTICS_ALERTS,
                title = "Analytics Alerts",
                summary = "No active alerts",
                badgeText = "OK",
                badgeColor = p.positive,
                icon = Icons.Rounded.CheckCircle,
                iconTint = p.positive
            ) {
                AnalyticsAlertsCard(alerts = analytics.alerts, p = p)
            }
        }
    }
}

// -------------------- A. BATTERY OVERVIEW --------------------

@Composable
private fun BatteryOverviewSectionCard(
    overview: BatteryOverviewAnalytics,
    p: GigaPowerPalette
) {
    val stateColor = when (overview.operatingState) {
        EnergyFlowState.CHARGING -> p.positive
        EnergyFlowState.DISCHARGING -> p.accent
        EnergyFlowState.IDLE -> p.accent2
        EnergyFlowState.UNAVAILABLE -> p.textMuted
    }

    AnalyticsSectionShell(
        title = "A. Battery Overview",
        subtitle = "Genuine JK BMS live pack readings & derived C-rate",
        icon = Icons.Rounded.Speed,
        iconTint = stateColor,
        tag = if (overview.isLive) "LIVE" else "CACHED",
        tagColor = if (overview.isLive) p.positive else p.warning,
        p = p
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "SOC",
                tag = "MEAS",
                value = overview.socPercent?.let { "${it.roundToInt()}%" } ?: "--",
                accent = stateColor,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "PACK V",
                tag = "MEAS",
                value = overview.packVoltageV?.let { String.format(Locale.US, "%.2f V", it) } ?: "--",
                accent = p.accent,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "CURRENT",
                tag = "MEAS",
                value = overview.packCurrentA?.let {
                    val sign = if (it > 0) "+" else ""
                    String.format(Locale.US, "%s%.2f A", sign, it)
                } ?: "--",
                accent = stateColor,
                p = p
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "POWER",
                tag = "MEAS",
                value = overview.packPowerW?.let { String.format(Locale.US, "%.0f W", abs(it)) } ?: "--",
                accent = p.textPrimary,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "C-RATE",
                tag = "CALC",
                value = overview.cRate?.let { String.format(Locale.US, "%.2f C", it) } ?: "--",
                accent = p.accent2,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "STATUS",
                tag = "LIVE",
                value = overview.operatingState.label,
                accent = stateColor,
                p = p
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "REM. ENERGY",
                tag = "EST",
                value = overview.estimatedRemainingEnergyWh?.let { BatteryAnalyticsEngine.formatEnergy(it) } ?: "--",
                accent = p.positive,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "CONFIG CAP.",
                tag = "CFG",
                value = overview.configuredCapacityAh?.let { String.format(Locale.US, "%.0f Ah", it) } ?: "--",
                accent = p.textPrimary,
                p = p
            )
        }
        Text(
            text = "Remaining energy basis: ${overview.remainingEnergyBasis}. Configured capacity is never auto-modified.",
            color = p.textMuted,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

// -------------------- B. ENERGY ANALYTICS --------------------

@Composable
private fun EnergyAnalyticsCard(
    energy: EnergyIntegrationReport,
    p: GigaPowerPalette
) {
    AnalyticsSectionShell(
        title = "B. Energy Analytics",
        subtitle = "Timestamp-based trapezoidal integration (duplicates excluded)",
        icon = Icons.Rounded.Bolt,
        iconTint = p.accent,
        tag = "CALC",
        tagColor = p.accent,
        p = p
    ) {
        if (!energy.hasHistory) {
            UnavailableNote("Insufficient timestamped history intervals to integrate energy yet. Refresh history or wait for live packets.", p)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "TOTAL DSG",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(energy.totalDischargeWh),
                    accent = p.accent,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "TOTAL CHG",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(energy.totalChargeWh),
                    accent = p.positive,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "NET BAL.",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(energy.netBalanceWh),
                    accent = if (energy.netBalanceWh >= 0) p.positive else p.warning,
                    p = p
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "24H DSG",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(energy.dailyDischargeWh),
                    accent = p.accent,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "24H CHG",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(energy.dailyChargeWh),
                    accent = p.positive,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "DSG Ah",
                    tag = "CALC",
                    value = String.format(Locale.US, "%.2f Ah", energy.totalDischargeAh),
                    accent = p.textPrimary,
                    p = p
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "AVG DSG W",
                    tag = "CALC",
                    value = energy.avgDischargePowerW?.let { String.format(Locale.US, "%.0f W", it) } ?: "--",
                    accent = p.accent2,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "PEAK DSG W",
                    tag = "MEAS",
                    value = energy.peakDischargePowerW?.let { String.format(Locale.US, "%.0f W", it) } ?: "--",
                    accent = p.warning,
                    p = p
                )
            }

            if (energy.barPoints.isNotEmpty()) {
                EnergySessionBarChart(
                    points = energy.barPoints.takeLast(12),
                    p = p,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                )
            }

            Text(
                text = "Integrated ${energy.integratedIntervals} interval(s) using Wh = Σ[(|P1|+|P2|)/2]×(Δt/3,600,000); skipped ${energy.skippedGapIntervals} gap boundary(ies).",
                color = p.textMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun EnergySessionBarChart(
    points: List<EnergyHistoryBarPoint>,
    p: GigaPowerPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Session Energy (Chg vs Dsg)", color = p.textMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LegendDot("CHG", p.positive)
                LegendDot("DSG", p.accent)
            }
        }
        val maxVal = max(
            1.0,
            points.mapNotNull { pt ->
                val c = pt.chargeWh.takeIf { it.isFinite() } ?: 0.0
                val d = pt.dischargeWh.takeIf { it.isFinite() } ?: 0.0
                max(c, d)
            }.maxOrNull() ?: 1.0
        )
        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (size.width <= 0f || size.height <= 0f || points.isEmpty()) return@Canvas
            val slotW = size.width / max(1, points.size)
            val barW = (slotW * 0.34f).coerceIn(4.dp.toPx(), 18.dp.toPx())
            points.forEachIndexed { idx, pt ->
                val cx = slotW * idx + slotW * 0.5f
                val chg = pt.chargeWh.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val dsg = pt.dischargeWh.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val chgH = ((chg / maxVal) * size.height).toFloat().let {
                    if (it.isFinite()) it.coerceIn(if (chg > 0.0) 2.dp.toPx() else 0f, size.height) else 0f
                }
                val dsgH = ((dsg / maxVal) * size.height).toFloat().let {
                    if (it.isFinite()) it.coerceIn(if (dsg > 0.0) 2.dp.toPx() else 0f, size.height) else 0f
                }
                if (chgH > 0f) {
                    drawRoundRect(
                        color = p.positive,
                        topLeft = Offset(cx - barW - 1.dp.toPx(), size.height - chgH),
                        size = Size(barW, chgH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
                if (dsgH > 0f) {
                    drawRoundRect(
                        color = p.accent,
                        topLeft = Offset(cx + 1.dp.toPx(), size.height - dsgH),
                        size = Size(barW, dsgH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
            }
        }
    }
}

// -------------------- C. VOLTAGE SAG ANALYSIS --------------------

@Composable
private fun VoltageSagCard(
    sag: VoltageSagReport,
    p: GigaPowerPalette
) {
    AnalyticsSectionShell(
        title = "C. Voltage Sag Analysis",
        subtitle = "Resting vs loaded pack voltage & apparent resistance estimate",
        icon = Icons.Rounded.TrendingDown,
        iconTint = p.warning,
        tag = "EST",
        tagColor = p.warning,
        p = p
    ) {
        if (!sag.hasMeasurement) {
            UnavailableNote(sag.statusNote, p)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "RESTING V",
                    tag = "MEAS",
                    value = sag.restingVoltageV?.let { String.format(Locale.US, "%.3f V", it) } ?: "--",
                    accent = p.positive,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "LOADED V",
                    tag = "MEAS",
                    value = sag.loadedVoltageV?.let { String.format(Locale.US, "%.3f V", it) } ?: "--",
                    accent = p.warning,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "DROP (SAG)",
                    tag = "CALC",
                    value = sag.voltageDropV?.let {
                        String.format(Locale.US, "%.2f V (%.1f%%)", it, sag.voltageDropPercent ?: 0.0)
                    } ?: "--",
                    accent = p.danger,
                    p = p
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "LOAD CURRENT",
                    tag = "MEAS",
                    value = sag.loadCurrentA?.let { String.format(Locale.US, "%.1f A", it) } ?: "--",
                    accent = p.accent,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "APPARENT R",
                    tag = "EST",
                    value = sag.estimatedApparentResistanceOhm?.let {
                        String.format(Locale.US, "%.1f mΩ", it * 1000.0)
                    } ?: "--",
                    accent = p.warning,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "RECOVERY",
                    tag = "MEAS",
                    value = sag.recoveryGainV?.let {
                        String.format(Locale.US, "+%.2f V (%.0f%%)", it, sag.recoveryPercent ?: 0.0)
                    } ?: "Pending",
                    accent = p.positive,
                    p = p
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.warning.copy(alpha = if (p.isDark) 0.12f else 0.09f))
                    .border(1.dp, p.warning.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = p.warning, modifier = Modifier.size(15.dp))
                Text(sag.statusNote, color = p.textPrimary, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

// -------------------- D. INDIVIDUAL CELL ANALYSIS --------------------

@Composable
private fun IndividualCellAnalyticsCard(
    cells: IndividualCellAnalyticsReport,
    p: GigaPowerPalette
) {
    AnalyticsSectionShell(
        title = "D. Individual Cell Analysis (8S)",
        subtitle = "Actual cell voltages, distribution, balance history & state behavior",
        icon = Icons.Rounded.GridView,
        iconTint = p.accent,
        tag = "${cells.validCellCount}/8",
        tagColor = if (cells.validCellCount == 8) p.positive else p.warning,
        p = p
    ) {
        if (!cells.hasData) {
            UnavailableNote("No cell voltage measurements available yet from the JK BMS.", p)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "HIGH ${cells.highestCellNumber?.let { "C$it" } ?: "--"}",
                    tag = "MEAS",
                    value = cells.highestVoltageV?.let { String.format(Locale.US, "%.3f V", it) } ?: "--",
                    accent = p.positive,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "LOW ${cells.lowestCellNumber?.let { "C$it" } ?: "--"}",
                    tag = "MEAS",
                    value = cells.lowestVoltageV?.let { String.format(Locale.US, "%.3f V", it) } ?: "--",
                    accent = p.warning,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "AVG / Δ",
                    tag = "CALC",
                    value = "${cells.averageVoltageV?.let { String.format(Locale.US, "%.3f", it) } ?: "--"} / ${cells.cellDiffMv?.let { "${it.roundToInt()}mV" } ?: "--"}",
                    accent = p.accent,
                    p = p
                )
            }

            // 8-Cell Distribution Bars
            CellDistributionBarChart(cells = cells, p = p)

            // 2x4 exact readout grid (C1–C8)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (rowIdx in 0..1) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (colIdx in 0..3) {
                            val idx = rowIdx * 4 + colIdx
                            val v = cells.cellVoltagesV.getOrNull(idx)
                            val isHigh = cells.highestCellNumber == idx + 1
                            val isLow = cells.lowestCellNumber == idx + 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.inset)
                                    .border(
                                        1.dp,
                                        when {
                                            isHigh -> p.positive.copy(alpha = 0.65f)
                                            isLow -> p.warning.copy(alpha = 0.65f)
                                            else -> p.border
                                        },
                                        RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 7.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "C${idx + 1}" + when {
                                            isHigh -> " HI"
                                            isLow -> " LO"
                                            else -> ""
                                        },
                                        color = when {
                                            isHigh -> p.positive
                                            isLow -> p.warning
                                            else -> p.textMuted
                                        },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = v?.let { String.format(Locale.US, "%.3fV", it) } ?: "--",
                                        color = p.textPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cell Balance History Sparkline
            if (cells.balanceHistory.size >= 2) {
                SimpleSparklineBox(
                    title = "Balance Spread History (mV)",
                    values = cells.balanceHistory.map { it.diffMv },
                    lineColor = p.accent,
                    unit = "mV",
                    p = p
                )
            }

            // Behavior under Charging / Discharging / Idle
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cells.behaviorByState.forEach { beh ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.inset)
                            .border(1.dp, p.border, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(beh.state.label, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            text = beh.avgDiffMv?.let { "Avg ${it.roundToInt()} mV" } ?: "--",
                            color = p.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Max ${beh.maxDiffMv?.let { "${it.roundToInt()}mV" } ?: "--"} (${beh.sampleCount})",
                            color = p.textMuted,
                            fontSize = 8.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = cells.weakCellAssessment + (cells.distributionStdDevMv?.let {
                    " · σ = ${String.format(Locale.US, "%.1f mV", it)}"
                } ?: ""),
                color = if (cells.hasWeakCellEvidence) p.warning else p.textMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun CellDistributionBarChart(
    cells: IndividualCellAnalyticsReport,
    p: GigaPowerPalette
) {
    val minV = cells.lowestVoltageV?.takeIf { it.isFinite() } ?: 2.8
    val maxV = cells.highestVoltageV?.takeIf { it.isFinite() } ?: 3.5
    val scaleMin = minV - 0.015
    val scaleMax = maxV + 0.015
    val span = (scaleMax - scaleMin).takeIf { it.isFinite() }?.coerceAtLeast(0.02) ?: 0.02

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val slotW = size.width / 8f
            val barW = (slotW * 0.54f).coerceAtLeast(8.dp.toPx())
            for (i in 0 until 8) {
                val v = cells.cellVoltagesV.getOrNull(i)?.takeIf { it.isFinite() }
                val x = slotW * i + (slotW - barW) * 0.5f
                if (v == null) {
                    drawRoundRect(
                        color = p.border.copy(alpha = 0.5f),
                        topLeft = Offset(x, size.height - 4.dp.toPx()),
                        size = Size(barW, 4.dp.toPx()),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                } else {
                    val rawFrac = ((v - scaleMin) / span).toFloat()
                    val frac = if (rawFrac.isFinite()) rawFrac.coerceIn(0.12f, 1.0f) else 0.12f
                    val h = (size.height * frac).coerceIn(0f, size.height)
                    val color = GigaPowerThemes.cellSeriesColors.getOrElse(i) { p.accent }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}

// -------------------- E. SOC & CAPACITY INTELLIGENCE --------------------

@Composable
private fun SocCapacityIntelligenceCard(
    report: SocCapacityReport,
    p: GigaPowerPalette
) {
    AnalyticsSectionShell(
        title = "E. SOC & Capacity Intelligence",
        subtitle = "Rounded-SOC awareness · Configured Ah is never auto-modified",
        icon = Icons.Rounded.BatteryChargingFull,
        iconTint = p.positive,
        tag = if (report.canEstimateReliably) "EST" else "LOW SPAN",
        tagColor = if (report.canEstimateReliably) p.positive else p.warning,
        p = p
    ) {
        if (!report.hasData) {
            UnavailableNote("No history samples loaded to analyze SOC trend vs Ah/Wh consumed.", p)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "SOC SPAN",
                    tag = "MEAS",
                    value = if (report.startSocPercent != null && report.endSocPercent != null) {
                        "${report.startSocPercent.roundToInt()}%→${report.endSocPercent.roundToInt()}%"
                    } else "--",
                    accent = p.accent,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "ΔSOC",
                    tag = "CALC",
                    value = report.socDeltaPercent?.let {
                        val sign = if (it > 0) "+" else ""
                        String.format(Locale.US, "%s%.0f%%", sign, it)
                    } ?: "--",
                    accent = p.textPrimary,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "STABILITY",
                    tag = "CALC",
                    value = report.stabilityLabel,
                    accent = if (report.unexpectedSocJumpCount > 0) p.warning else p.positive,
                    p = p
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "Ah USED",
                    tag = "CALC",
                    value = String.format(Locale.US, "%.2f Ah", report.ahConsumed),
                    accent = p.accent2,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "Wh USED",
                    tag = "CALC",
                    value = BatteryAnalyticsEngine.formatEnergy(report.whConsumed),
                    accent = p.accent,
                    p = p
                )
                MetricTile(
                    modifier = Modifier.weight(1f),
                    label = "EST. CAP.",
                    tag = if (report.canEstimateReliably) "EST" else "N/A",
                    value = report.estimatedCapacityAh?.let { String.format(Locale.US, "%.0f Ah", it) } ?: "Need ≥20%",
                    accent = if (report.canEstimateReliably) p.positive else p.textMuted,
                    p = p
                )
            }
            Text(
                text = report.capacityEstimateConfidence,
                color = p.textPrimary,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
            Text(
                text = report.roundedSocWarning,
                color = p.textMuted,
                fontSize = 9.5.sp,
                lineHeight = 13.5.sp
            )
        }
    }
}

// -------------------- F. RUNTIME ESTIMATION --------------------

@Composable
private fun RuntimeEstimationCard(
    runtime: RuntimeEstimationReport,
    p: GigaPowerPalette
) {
    AnalyticsSectionShell(
        title = "F. Runtime Estimation",
        subtitle = "Battery-side estimates (suppressed when load is low/unstable)",
        icon = Icons.Rounded.Schedule,
        iconTint = p.accent2,
        tag = "EST",
        tagColor = p.accent2,
        p = p
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "REM. ENERGY",
                tag = "EST",
                value = runtime.estimatedRemainingWh?.let { BatteryAnalyticsEngine.formatEnergy(it) } ?: "--",
                accent = p.positive,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "AT LIVE LOAD",
                tag = "EST",
                value = BatteryAnalyticsEngine.formatRuntimeHours(runtime.runtimeAtCurrentLoadHours),
                accent = if (runtime.runtimeAtCurrentLoadHours != null) p.accent else p.textMuted,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "RECENT AVG",
                tag = "EST",
                value = BatteryAnalyticsEngine.formatRuntimeHours(runtime.runtimeAtRecentAvgLoadHours),
                accent = if (runtime.runtimeAtRecentAvgLoadHours != null) p.accent2 else p.textMuted,
                p = p
            )
        }

        if (runtime.trendPoints.size >= 2) {
            SimpleSparklineBox(
                title = "Runtime Trend (hours, recent discharge)",
                values = runtime.trendPoints.map { it.estimatedHours },
                lineColor = p.accent2,
                unit = "h",
                p = p
            )
        }

        Text(
            text = "• ${runtime.currentLoadNote}\n• ${runtime.avgLoadNote}\n• ${runtime.inverterEfficiencyNote}",
            color = p.textMuted,
            fontSize = 9.5.sp,
            lineHeight = 14.sp
        )
    }
}

// -------------------- G. TELEMETRY QUALITY --------------------

@Composable
private fun TelemetryQualityCard(
    quality: TelemetryQualityReport,
    p: GigaPowerPalette
) {
    val qColor = when (quality.freshnessState) {
        TelemetryFreshnessState.LIVE_DATA -> p.positive
        TelemetryFreshnessState.STALE -> p.warning
        TelemetryFreshnessState.WAITING -> p.accent
        TelemetryFreshnessState.DISCONNECTED -> p.danger
    }
    AnalyticsSectionShell(
        title = "G. Telemetry Quality",
        subtitle = "Timestamp-ordered integrity, gaps, duplicates & upload latency",
        icon = Icons.Rounded.ShowChart,
        iconTint = qColor,
        tag = quality.freshnessState.name,
        tagColor = qColor,
        p = p
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "LAST AGE",
                tag = "LIVE",
                value = quality.lastBmsAgeMs?.let { RemoteFreshnessEvaluator.formatAge(it) } ?: "--",
                accent = qColor,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "SAMPLING Hz",
                tag = "CALC",
                value = (quality.reportedSamplingHz ?: quality.measuredSamplingHz)?.let {
                    String.format(Locale.US, "%.2f Hz", it)
                } ?: "--",
                accent = p.accent,
                p = p
            )
            MetricTile(
                modifier = Modifier.weight(1f),
                label = "FB LATENCY",
                tag = "MEAS",
                value = quality.firebaseUploadLatencyMs?.let { "${it} ms" } ?: "--",
                accent = p.accent2,
                p = p
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QualityMiniStat(Modifier.weight(1f), "DUPS", "${quality.duplicateRecordCount}", quality.duplicateRecordCount > 0, p)
            QualityMiniStat(Modifier.weight(1f), "OUT-ORD", "${quality.outOfOrderRecordCount}", quality.outOfOrderRecordCount > 0, p)
            QualityMiniStat(Modifier.weight(1f), "SEQ RST", "${quality.sequenceResetCount}", quality.sequenceResetCount > 0, p)
            QualityMiniStat(Modifier.weight(1f), "GAPS", "${quality.communicationGapCount}", quality.communicationGapCount > 0, p)
            QualityMiniStat(Modifier.weight(1f), "MISS EST", "${quality.estimatedMissingSamples}", quality.estimatedMissingSamples > 0, p)
        }
        Text(
            text = "${quality.sortingNote} Raw: ${quality.rawSampleCount} → Unique: ${quality.deduplicatedSampleCount}.",
            color = p.textMuted,
            fontSize = 9.5.sp,
            lineHeight = 13.5.sp
        )
    }
}

@Composable
private fun QualityMiniStat(
    modifier: Modifier,
    label: String,
    value: String,
    flagged: Boolean,
    p: GigaPowerPalette
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(p.inset)
            .border(1.dp, if (flagged) p.warning.copy(alpha = 0.5f) else p.border, RoundedCornerShape(9.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 7.sp, maxLines = 1)
        Text(
            value,
            color = if (flagged) p.warning else p.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

// -------------------- H. HISTORICAL SESSIONS --------------------

@Composable
private fun HistoricalSessionsCard(
    sessions: List<BatteryTelemetrySession>,
    p: GigaPowerPalette
) {
    val timeFmt = remember { SimpleDateFormat("MMM d HH:mm:ss", Locale.getDefault()) }

    AnalyticsSectionShell(
        title = "H. Historical Session Analysis",
        subtitle = "Auto-detected continuous sessions (separated by >10 min gaps)",
        icon = Icons.Rounded.History,
        iconTint = p.accent,
        tag = "${sessions.size}",
        tagColor = p.accent,
        p = p
    ) {
        if (sessions.isEmpty()) {
            UnavailableNote("No telemetry sessions detected yet in loaded history.", p)
        } else {
            sessions.take(10).forEachIndexed { idx, s ->
                val qualColor = when (s.dataQuality) {
                    SessionDataQuality.GOOD -> p.positive
                    SessionDataQuality.FAIR -> p.warning
                    SessionDataQuality.LIMITED -> p.textMuted
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.inset)
                        .border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Session #${s.sessionIndex} · ${s.dominantState.label}",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        AnalyticsMiniTag(s.dataQuality.label, qualColor)
                    }
                    Text(
                        text = "${timeFmt.format(Date(s.startMs))} → ${timeFmt.format(Date(s.endMs))} (${BatteryAnalyticsEngine.formatDuration(s.durationMs)})",
                        color = p.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    HorizontalDivider(color = p.border.copy(alpha = 0.6f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "SOC ${s.startSocPercent?.roundToInt() ?: "--"}%→${s.endSocPercent?.roundToInt() ?: "--"}%",
                            color = p.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp
                        )
                        Text(
                            "V ${s.minVoltageV?.let { String.format(Locale.US, "%.2f", it) } ?: "--"}–${s.maxVoltageV?.let { String.format(Locale.US, "%.2fV", it) } ?: "--"}",
                            color = p.accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp
                        )
                        Text(
                            "Δ ${s.maxCellDiffMv?.let { "${it.roundToInt()}mV" } ?: "--"}",
                            color = p.warning,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "I avg/max ${s.avgCurrentA?.let { String.format(Locale.US, "%.1f", it) } ?: "--"}/${s.maxCurrentA?.let { String.format(Locale.US, "%.1fA", it) } ?: "--"}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Text(
                            "P max ${s.maxPowerW?.let { String.format(Locale.US, "%.0fW", it) } ?: "--"}",
                            color = p.textMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "DSG ${String.format(Locale.US, "%.2fAh", s.ahConsumed)} · ${BatteryAnalyticsEngine.formatEnergy(s.whConsumed)}",
                            color = p.accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                        Text(
                            "CHG ${String.format(Locale.US, "%.2fAh", s.ahCharged)} · ${BatteryAnalyticsEngine.formatEnergy(s.whCharged)}",
                            color = p.positive,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp
                        )
                    }
                }
                if (idx < sessions.lastIndex && idx < 9) {
                    // Spacer handled by parent Arrangement.spacedBy
                }
            }
        }
    }
}

// -------------------- INTELLIGENT ANALYTICS ALERTS --------------------

@Composable
private fun AnalyticsAlertsCard(
    alerts: List<BatteryAnalyticsAlert>,
    p: GigaPowerPalette
) {
    val hasCritical = alerts.any { it.severity == AnalyticsAlertSeverity.CRITICAL }
    val hasWarning = alerts.any { it.severity == AnalyticsAlertSeverity.WARNING }
    val accent = when {
        hasCritical -> p.danger
        hasWarning -> p.warning
        else -> p.positive
    }
    AnalyticsSectionShell(
        title = "Intelligent Battery Alerts",
        subtitle = "Separate from BMS protection controls · Anchored to genuine BMS config limits",
        icon = Icons.Rounded.Shield,
        iconTint = accent,
        tag = if (alerts.isEmpty()) "CLEAR" else "${alerts.size}",
        tagColor = accent,
        p = p
    ) {
        if (alerts.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.positive.copy(alpha = if (p.isDark) 0.12f else 0.09f))
                    .border(1.dp, p.positive.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.positive, modifier = Modifier.size(16.dp))
                Text(
                    "No active analytics alerts against current BMS configuration limits.",
                    color = p.textPrimary,
                    fontSize = 11.sp
                )
            }
        } else {
            alerts.forEach { alert ->
                val color = when (alert.severity) {
                    AnalyticsAlertSeverity.CRITICAL -> p.danger
                    AnalyticsAlertSeverity.WARNING -> p.warning
                    AnalyticsAlertSeverity.INFO -> p.accent
                }
                val icon = when (alert.severity) {
                    AnalyticsAlertSeverity.CRITICAL -> Icons.Rounded.ErrorOutline
                    AnalyticsAlertSeverity.WARNING -> Icons.Rounded.WarningAmber
                    AnalyticsAlertSeverity.INFO -> Icons.Rounded.Info
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(color.copy(alpha = if (p.isDark) 0.11f else 0.08f))
                        .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(alert.title, color = color, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Text(alert.severity.label, color = color, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(alert.detail, color = p.textPrimary, fontSize = 10.sp, lineHeight = 14.sp)
                        Text("${alert.category} · ${alert.sourceLabel}", color = p.textMuted, fontSize = 8.5.sp)
                    }
                }
            }
        }
    }
}

// -------------------- SHARED ANALYTICS UI HELPERS --------------------

@Composable
private fun AnalyticsSectionShell(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    tag: String,
    tagColor: Color,
    p: GigaPowerPalette,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = p.surface),
        border = BorderStroke(1.dp, p.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = title,
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            color = p.textMuted,
                            fontSize = 9.5.sp,
                            maxLines = 2,
                            lineHeight = 12.sp
                        )
                    }
                }
                AnalyticsMiniTag(text = tag, color = tagColor)
            }
            content()
        }
    }
}

@Composable
private fun MetricTile(
    modifier: Modifier,
    label: String,
    tag: String,
    value: String,
    accent: Color,
    p: GigaPowerPalette
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(11.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = tag,
                color = p.textMuted.copy(alpha = 0.75f),
                fontFamily = FontFamily.Monospace,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = value,
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AnalyticsMiniTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(label, color = color, fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun UnavailableNote(text: String, p: GigaPowerPalette) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Info, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(15.dp))
        Text(text, color = p.textMuted, fontSize = 10.sp, lineHeight = 14.sp, textAlign = TextAlign.Start)
    }
}

@Composable
private fun SimpleSparklineBox(
    title: String,
    values: List<Double>,
    lineColor: Color,
    unit: String,
    p: GigaPowerPalette
) {
    val finiteValues = values.filter { it.isFinite() }
    val minVal = finiteValues.minOrNull() ?: 0.0
    val maxVal = finiteValues.maxOrNull() ?: 1.0
    val span = (maxVal - minVal).takeIf { it.isFinite() }?.coerceAtLeast(0.01) ?: 1.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.inset)
            .border(1.dp, p.border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = p.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (finiteValues.isNotEmpty()) {
                    String.format(Locale.US, "%.1f–%.1f %s", minVal, maxVal, unit)
                } else "-- $unit",
                color = lineColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
            if (finiteValues.size < 2 || size.width <= 0f || size.height <= 0f) return@Canvas
            val plotH = (size.height - 6.dp.toPx()).coerceAtLeast(1f)
            val path = Path()
            finiteValues.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (finiteValues.size - 1).toFloat()) * size.width
                val rawNorm = ((v - minVal) / span).toFloat()
                val norm = if (rawNorm.isFinite()) rawNorm.coerceIn(0f, 1f) else 0f
                val y = (size.height - (norm * plotH) - 3.dp.toPx()).coerceIn(0f, size.height)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
