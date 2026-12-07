package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppSettings
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequest
import com.example.data.model.Conversation
import com.example.data.model.DailyReportEngine
import com.example.data.model.DailyTrendPoint
import com.example.data.model.ReportPeriodPreset
import com.example.data.model.TaskSubmission
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.BadgeTone
import com.example.ui.components.SectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VipViolet
import com.example.ui.viewmodel.BossControlViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminReportsAndAnalyticsScreen(
    settings: AppSettings,
    users: List<UserProfile>,
    submissions: List<TaskSubmission>,
    transactions: List<WalletTransaction>,
    withdrawals: List<WithdrawalRequest>,
    bossRequests: List<BossRequest>,
    conversations: List<Conversation>,
    bossControlViewModel: BossControlViewModel,
    initialAnalyticsFocus: Boolean = false
) {
    val context = LocalContext.current
    val savedReports by bossControlViewModel.dailyReports.collectAsStateWithLifecycle()
    val executiveSummary by bossControlViewModel.executiveSummary.collectAsStateWithLifecycle()
    val isGeneratingSummary by bossControlViewModel.isGeneratingSummary.collectAsStateWithLifecycle()

    var preset by remember {
        mutableStateOf(if (initialAnalyticsFocus) ReportPeriodPreset.LAST_7_DAYS else ReportPeriodPreset.TODAY)
    }
    var compareEnabled by remember { mutableStateOf(false) }
    var customStartStr by remember { mutableStateOf(BossMeetingScheduler.istDateString(-6)) }
    var customEndStr by remember { mutableStateOf(BossMeetingScheduler.istDateString(0)) }
    var scheduleTimeText by remember(settings.dailyReportTimeIst) { mutableStateOf(settings.dailyReportTimeIst) }

    val customRangeMillis = remember(customStartStr, customEndStr) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = BossMeetingScheduler.IST_TIMEZONE }
        val s = runCatching { fmt.parse(customStartStr)?.time }.getOrNull()
        val e = runCatching { fmt.parse(customEndStr)?.time?.plus(24L * 3_600_000L - 1L) }.getOrNull()
        s to e
    }

    val (rangeStart, rangeEnd) = remember(preset, customRangeMillis) {
        DailyReportEngine.rangeForPreset(
            preset = preset,
            customStartMillis = customRangeMillis.first,
            customEndMillis = customRangeMillis.second
        )
    }

    val report = remember(
        preset, rangeStart, rangeEnd, users, submissions, transactions, withdrawals, bossRequests, conversations
    ) {
        DailyReportEngine.computeReport(
            periodLabel = if (preset == ReportPeriodPreset.CUSTOM) "$customStartStr to $customEndStr" else preset.label,
            startMillis = rangeStart,
            endMillis = rangeEnd,
            users = users,
            submissions = submissions,
            transactions = transactions,
            withdrawals = withdrawals,
            bossRequests = bossRequests,
            conversations = conversations
        )
    }

    val comparison = remember(compareEnabled, report) {
        if (!compareEnabled) null
        else {
            val (prevStart, prevEnd) = DailyReportEngine.previousRangeFor(rangeStart, rangeEnd)
            val prev = DailyReportEngine.computeReport(
                periodLabel = "Previous Period",
                startMillis = prevStart,
                endMillis = prevEnd,
                users = users,
                submissions = submissions,
                transactions = transactions,
                withdrawals = withdrawals,
                bossRequests = bossRequests,
                conversations = conversations
            )
            DailyReportEngine.comparePeriods(report, prev)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Period Controls + Export Actions
        item {
            SectionCard {
                Text("Boss Daily Report & Business Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("100% real-time figures computed directly from live Yteem records.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriodPreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { preset = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("report_preset_${p.name.lowercase()}")
                        )
                    }
                }

                if (preset == ReportPeriodPreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customStartStr,
                            onValueChange = { customStartStr = it },
                            label = { Text("From (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customEndStr,
                            onValueChange = { customEndStr = it },
                            label = { Text("To (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Compare with previous period", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    Switch(checked = compareEnabled, onCheckedChange = { compareEnabled = it })
                }

                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { bossControlViewModel.generateAiDailySummary(report, comparison, saveSnapshot = true) },
                        enabled = !isGeneratingSummary,
                        modifier = Modifier.weight(1f).testTag("report_ai_summary_btn")
                    ) {
                        if (isGeneratingSummary) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("AI Summary")
                    }
                    OutlinedButton(
                        onClick = { bossControlViewModel.exportReportCsv(context, report, comparison) },
                        modifier = Modifier.testTag("report_export_csv_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                    OutlinedButton(
                        onClick = { bossControlViewModel.printReport(context, report, executiveSummary) },
                        modifier = Modifier.testTag("report_print_btn")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print")
                    }
                }
            }
        }

        // Period Comparison Banner
        if (comparison != null) {
            item {
                SectionCard {
                    Text("Period Comparison (${comparison.currentLabel} vs ${comparison.previousLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeltaChip("New Users", comparison.newUsersDelta.toLong(), "", Modifier.weight(1f))
                        DeltaChip("Submissions", comparison.submissionsDelta.toLong(), "", Modifier.weight(1f))
                        DeltaChip("Rewards", comparison.approvedRewardsDelta, "₹", Modifier.weight(1f))
                    }
                }
            }
        }

        // AI Executive Summary Card
        if (executiveSummary.isNotBlank()) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VipViolet, modifier = Modifier.size(18.dp))
                        Text("Boss Executive Briefing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(executiveSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // User Analytics
        item {
            SectionCard {
                Text("User Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Total Users", "${report.totalRegisteredUsers}", BluePrimary, Modifier.weight(1f))
                    ReportKpiBox("New (${preset.label})", "${report.newUsersInPeriod}", StatusSuccess, Modifier.weight(1f))
                    ReportKpiBox("Active (7d)", "${report.activeUsers}", VipViolet, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Today", "${report.newUsersToday}", BluePrimary, Modifier.weight(1f))
                    ReportKpiBox("Week / Mo", "${report.newUsersThisWeek}/${report.newUsersThisMonth}", BluePrimary, Modifier.weight(1f))
                    ReportKpiBox("Inactive", "${report.inactiveUsers}", StatusWarning, Modifier.weight(1f))
                    ReportKpiBox("Returning", "${report.returningUsers}", StatusSuccess, Modifier.weight(1f))
                }
            }
        }

        // Task Analytics + Platform Performance
        item {
            SectionCard {
                Text("Task Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Most Popular Category: ${report.mostPopularCategory}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Submitted", "${report.totalSubmissionsInPeriod}", BluePrimary, Modifier.weight(1f))
                    ReportKpiBox("Approved", "${report.approvedSubmissions}", StatusSuccess, Modifier.weight(1f))
                    ReportKpiBox("Rejected", "${report.rejectedSubmissions}", StatusError, Modifier.weight(1f))
                    ReportKpiBox("Queue", "${report.waitingForAdminApproval}", StatusWarning, Modifier.weight(1f))
                }
                if (report.platformBreakdown.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Platform Performance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    val maxTotal = report.platformBreakdown.maxOf { it.totalSubmissions }.coerceAtLeast(1)
                    report.platformBreakdown.forEach { stat ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stat.platform, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${stat.totalSubmissions} total · ${stat.approvedCount} ok · ₹${stat.approvedRewards}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { stat.totalSubmissions.toFloat() / maxTotal.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                color = BluePrimary
                            )
                        }
                    }
                }
            }
        }

        // 7-Day Submission & Rewards Native Canvas Chart
        item {
            SectionCard {
                Text("7-Day Submissions Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                SubmissionsTrendBarChart(points = report.dailyTrends)
            }
        }

        // Financial Analytics
        item {
            SectionCard {
                Text("Financial Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Approved Rewards", "₹${report.totalApprovedRewards}", StatusSuccess, Modifier.weight(1f))
                    ReportKpiBox("Wallet Credits", "₹${report.totalWalletCredits}", BluePrimary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Pending WD", "${report.pendingWithdrawals} (₹${report.pendingWithdrawalsAmount})", StatusWarning, Modifier.weight(1f))
                    ReportKpiBox("Paid WD", "${report.completedWithdrawals} (₹${report.completedWithdrawalsAmount})", StatusSuccess, Modifier.weight(1f))
                    ReportKpiBox("Rejected", "${report.rejectedWithdrawals}", StatusError, Modifier.weight(1f))
                }
            }
        }

        // Communication Analytics
        item {
            SectionCard {
                Text("Communication Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Active Chats", "${report.newUserMessages}", BluePrimary, Modifier.weight(1f))
                    ReportKpiBox("Boss Req", "${report.usersRequestingBossComm}", VipViolet, Modifier.weight(1f))
                    ReportKpiBox("Meetings", "${report.confirmedMeetings}/${report.meetingRequests}", StatusSuccess, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportKpiBox("Pending Compl.", "${report.pendingComplaints}", StatusError, Modifier.weight(1f))
                    ReportKpiBox("Resolved Compl.", "${report.resolvedComplaints}", StatusSuccess, Modifier.weight(1f))
                    ReportKpiBox("Suggestions", "${report.pendingSuggestions}", StatusWarning, Modifier.weight(1f))
                }
            }
        }

        // Configurable Daily Report Auto-Schedule (Default 21:00 IST)
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Daily Report Auto-Preparation Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scheduleTimeText,
                        onValueChange = { scheduleTimeText = it },
                        label = { Text("IST Time (HH:mm, default 21:00)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            bossControlViewModel.saveControlSettings(
                                globalAiEnabled = settings.globalAiEnabled,
                                defaultNewUserAiEnabled = settings.defaultNewUserAiEnabled,
                                smartReplyEnabled = settings.smartReplyEnabled,
                                dailyReportTimeIst = scheduleTimeText,
                                alertEnabledCategories = settings.alertEnabledCategories,
                                followupDelayHours = settings.followupDelayHours,
                                referralCommissionAmount = settings.referralCommissionAmount
                            )
                        }
                    ) { Text("Save") }
                }
            }
        }

        // Saved Daily Report Snapshots
        if (savedReports.isNotEmpty()) {
            item { Text("Saved Daily Reports (${savedReports.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(savedReports.take(10), key = { it.id }) { snap ->
                SectionCard(contentPadding = PaddingValues(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${snap.reportDate} · ${snap.periodLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(formatTimestamp(snap.createdAt, "dd MMM hh:mm a"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (snap.executiveSummary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(snap.executiveSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun DeltaChip(label: String, delta: Long, prefix: String, modifier: Modifier = Modifier) {
    val sign = if (delta >= 0L) "+" else "-"
    val tone = if (delta >= 0L) BadgeTone.SUCCESS else BadgeTone.ERROR
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        StatusPill(label = "$sign$prefix${kotlin.math.abs(delta)}", tone = tone)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SubmissionsTrendBarChart(points: List<DailyTrendPoint>) {
    val maxVal = points.maxOfOrNull { it.submissionsCount }?.coerceAtLeast(1) ?: 1
    val barColor = BluePrimary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(horizontal = 4.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotW = size.width / points.size
            val barW = (slotW * 0.56f).coerceAtLeast(8f)
            points.forEachIndexed { idx, pt ->
                val left = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val ratio = pt.submissionsCount.toFloat() / maxVal.toFloat()
                val h = (size.height * ratio).coerceAtLeast(if (pt.submissionsCount > 0) 8f else 0f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${pt.submissionsCount}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                    Text(pt.dayLabel.take(6), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
