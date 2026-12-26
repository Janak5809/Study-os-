package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamMode
import com.example.data.model.PracticeTest
import com.example.data.model.StudyBlock
import com.example.data.model.UserProfile
import com.example.domain.DateUtils
import com.example.domain.StudyAnalyticsSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.RadialProgressRing
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectBadge
import com.example.ui.components.WeeklyBarChart
import com.example.ui.components.subjectColor
import com.example.ui.theme.LocalStudyOsColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile,
    analytics: StudyAnalyticsSnapshot,
    todayBlocks: List<StudyBlock>,
    recentTests: List<PracticeTest>,
    selectedExamFilter: ExamMode?,
    onSelectExamFilter: (ExamMode?) -> Unit,
    onOpenTutor: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenArena: () -> Unit,
    onOpenVault: (Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    val dailyGoalMinutes = (profile.dailyTargetHours * 60).toInt().coerceAtLeast(60)
    val dailyRatio = (analytics.todayMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
    val completedTodayCount = todayBlocks.count { it.completed }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COMMAND CENTER",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary
                    )
                    Text(
                        text = "Hi, ${profile.displayName.split(" ").firstOrNull() ?: "Student"}",
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = extras.warning.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Study streak",
                                tint = extras.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "${profile.streakDays}d",
                                style = MaterialTheme.typography.labelLarge,
                                color = extras.warning
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Open Settings")
                    }
                }
            }
        }

        // Exam Switcher Chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedExamFilter == null,
                    onClick = { onSelectExamFilter(null) },
                    label = { Text("All Exams") }
                )
                profile.targetExams.map { ExamMode.fromRaw(it) }.forEach { exam ->
                    FilterChip(
                        selected = selectedExamFilter == exam,
                        onClick = { onSelectExamFilter(if (selectedExamFilter == exam) null else exam) },
                        label = { Text(exam.shortLabel) }
                    )
                }
            }
        }

        // Hero Daily Progress Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                cs.primaryContainer.copy(alpha = 0.65f),
                                cs.surface,
                                cs.surfaceVariant
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill("TODAY'S FOCUS", cs.primary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = String.format(Locale.US, "%.1fh / %.1fh", analytics.todayMinutes / 60.0, profile.dailyTargetHours),
                            style = MaterialTheme.typography.headlineMedium,
                            color = cs.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (todayBlocks.isEmpty()) "No blocks planned yet for today"
                            else "$completedTodayCount of ${todayBlocks.size} planner blocks done",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onOpenPlanner,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("dashboard_open_planner_btn")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Planner", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    RadialProgressRing(
                        progress = dailyRatio,
                        centerTitle = "${(dailyRatio * 100).toInt()}%",
                        centerSubtitle = "DAILY",
                        size = 104.dp,
                        strokeWidth = 9.dp
                    )
                }
            }
        }

        // KPI Bento Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = "Total Logged",
                    value = String.format(Locale.US, "%.1fh", analytics.totalHoursLogged),
                    sub = "${analytics.weeklyConsistencyPercent}% weekly consistency",
                    accent = cs.primary,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "Syllabus",
                    value = "${analytics.overallSyllabusPercent}%",
                    sub = "weighted mastery",
                    accent = extras.success,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Module Hub Pills (Revision, Mistakes, Analytics, AI Tutor)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile(
                    icon = Icons.Rounded.Replay,
                    title = "Revision",
                    badge = "${analytics.dueRevisionCount} due",
                    accent = extras.warning,
                    onClick = { onOpenVault(2) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "Mistakes",
                    badge = "${analytics.pendingMistakeCount} open",
                    accent = extras.danger,
                    onClick = { onOpenVault(3) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Insights,
                    title = "Analytics",
                    badge = String.format(Locale.US, "%.0f%% acc", analytics.avgAccuracyPercent),
                    accent = cs.secondary,
                    onClick = { onOpenVault(4) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // AI Tutor Quick Launcher Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenTutor)
                    .testTag("dashboard_ai_tutor_card"),
                borderColor = cs.primary.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = cs.primary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Ask AI Personal Tutor", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Photo/PDF help, Deep Think, Search & Diagrams",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open Tutor", tint = cs.primary)
                }
            }
        }

        // Weekly Productivity Chart
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Weekly Productivity",
                    subtitle = "Completed study & revision minutes (last 7 days)"
                )
                Spacer(modifier = Modifier.height(14.dp))
                WeeklyBarChart(points = analytics.weeklyMinutes, barColor = cs.primary)
            }
        }

        // Upcoming Exams
        if (profile.examDates.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(title = "Upcoming Examinations")
                    Spacer(modifier = Modifier.height(10.dp))
                    profile.examDates.entries.take(4).forEach { (key, dateStr) ->
                        val exam = ExamMode.fromRaw(key)
                        val daysLeft = DateUtils.daysUntil(dateStr)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(exam.label, style = MaterialTheme.typography.titleMedium)
                                Text(dateStr, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            StatusPill(
                                label = when {
                                    daysLeft == null -> "Set date"
                                    daysLeft > 0 -> "${daysLeft}d left"
                                    daysLeft == 0L -> "Today"
                                    else -> "Completed"
                                },
                                color = if (daysLeft != null && daysLeft in 0..30) extras.warning else cs.primary
                            )
                        }
                    }
                }
            }
        }

        // Subject-Wise Syllabus Progress
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Subject Syllabus",
                    trailing = {
                        TextButton(onClick = { onOpenVault(0) }) { Text("Manage") }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (analytics.subjectProgress.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Book, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add chapters in Vault to track syllabus completion.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                } else {
                    analytics.subjectProgress.forEach { sp ->
                        val color = subjectColor(sp.subjectName)
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(sp.subjectName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${(sp.completedFraction * 100).toInt()}% · ${sp.masteredCount}/${sp.totalCount} mastered",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { sp.completedFraction },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = color,
                                trackColor = cs.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Weakest Topics & Recent Test Performance
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "Weakest Topics")
                Spacer(modifier = Modifier.height(8.dp))
                if (analytics.weakTopics.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = extras.success, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("No topics flagged as weak yet.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                } else {
                    analytics.weakTopics.forEach { ch ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = extras.warning, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(ch.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ch.statusEnum().label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                            SubjectBadge(ch.subjectName)
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Recent Test Performance",
                    trailing = {
                        TextButton(onClick = onOpenArena) { Text("Practice") }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (recentTests.isEmpty()) {
                    Text(
                        "No completed tests yet. Run a timed drill in Practice Arena to measure accuracy and speed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    recentTests.sortedByDescending { it.dateKey }.take(3).forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${t.examEnum().label} · ${t.sourceEnum().badge}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                label = String.format(Locale.US, "%.0f%%", t.accuracyPercent),
                                color = if (t.accuracyPercent >= 75) extras.success else extras.warning
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineLarge, color = accent, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    badge: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onClick),
        contentPadding = 12.dp
    ) {
        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(badge, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
    }
}
