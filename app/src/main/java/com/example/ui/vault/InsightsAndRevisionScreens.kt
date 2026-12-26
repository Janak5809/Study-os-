package com.example.ui.vault

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.CardType
import com.example.data.model.Chapter
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEntry
import com.example.data.model.PracticeTest
import com.example.data.model.Subject
import com.example.domain.DateUtils
import com.example.domain.ReviewQuality
import com.example.domain.StudyAnalyticsSnapshot
import com.example.ui.components.AccuracyLineChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.MathExpressionBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectBadge
import com.example.ui.components.WeeklyBarChart
import com.example.ui.components.subjectColor
import com.example.ui.theme.LocalStudyOsColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartRevisionTab(
    subjects: List<Subject>,
    chapters: List<Chapter>,
    formulas: List<Formula>,
    flashcards: List<Flashcard>,
    mistakes: List<MistakeEntry>,
    onAddFlashcard: (Flashcard) -> Unit,
    onReviewFlashcard: (Flashcard, ReviewQuality) -> Unit,
    onDeleteFlashcard: (Flashcard) -> Unit,
    onUpdateChapterMastery: (Chapter, MasteryStatus) -> Unit,
    onMarkFormulaReviewed: (Formula) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    val today = DateUtils.todayKey()
    var showAddCard by remember { mutableStateOf(false) }

    val dueCards = remember(flashcards, today) { flashcards.filter { DateUtils.isDueOrOverdue(it.nextReviewDate, today) } }
    val dueFormulas = remember(formulas, today) { formulas.filter { it.nextRevisionDate.isNotBlank() && DateUtils.isDueOrOverdue(it.nextRevisionDate, today) } }
    val dueChapters = remember(chapters, today) {
        chapters.filter { it.statusEnum() != MasteryStatus.NOT_STARTED && DateUtils.isDueOrOverdue(it.nextRevisionDate, today) }
    }
    val dueMistakes = remember(mistakes, today) { mistakes.filter { !it.resolved && DateUtils.isDueOrOverdue(it.nextRevisionDate, today) } }

    var flippedCardId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Smart Revision Queue",
                subtitle = "${dueCards.size + dueFormulas.size + dueChapters.size + dueMistakes.size} items due today (spaced repetition)",
                trailing = {
                    Button(onClick = { showAddCard = true }, modifier = Modifier.testTag("add_flashcard_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Card")
                    }
                }
            )
        }

        // Flashcard Deck (Due first, then all)
        item { Text("FLASHCARDS (${dueCards.size} due / ${flashcards.size} total)", style = MaterialTheme.typography.labelSmall, color = cs.primary) }

        if (flashcards.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Style,
                    title = "No flashcards yet",
                    subtitle = "Create formula, definition, or mistake cards for spaced-repetition recall."
                )
            }
        } else {
            val orderedCards = dueCards + flashcards.filter { it !in dueCards }
            items(orderedCards, key = { it.id }) { card ->
                val isFlipped = flippedCardId == card.id
                val isDue = DateUtils.isDueOrOverdue(card.nextReviewDate, today)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { flippedCardId = if (isFlipped) null else card.id },
                    borderColor = if (isDue) extras.warning.copy(alpha = 0.55f) else LocalStudyOsColors.current.cardBorder
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SubjectBadge(card.subjectName)
                            StatusPill(card.typeEnum().label, if (isDue) extras.warning else cs.primary)
                        }
                        IconButton(onClick = { onDeleteFlashcard(card) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete flashcard", tint = cs.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedContent(targetState = isFlipped, label = "card_flip") { showBack ->
                        Column {
                            Text(
                                if (showBack) "ANSWER (tap to flip back)" else "QUESTION (tap to reveal)",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                if (showBack) card.back else card.front,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (showBack) FontWeight.Normal else FontWeight.SemiBold
                            )
                        }
                    }
                    if (isFlipped) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReviewQuality.entries.forEach { q ->
                                val tint = when (q) {
                                    ReviewQuality.AGAIN -> extras.danger
                                    ReviewQuality.HARD -> extras.warning
                                    ReviewQuality.GOOD -> cs.primary
                                    ReviewQuality.EASY -> extras.success
                                }
                                OutlinedButton(
                                    onClick = {
                                        onReviewFlashcard(card, q)
                                        flippedCardId = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(q.label, color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Interval: ${card.intervalDays}d · Next: ${card.nextReviewDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Due Formulas
        if (dueFormulas.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("DUE FORMULA REVISION (${dueFormulas.size})", style = MaterialTheme.typography.labelSmall, color = extras.warning)
            }
            items(dueFormulas, key = { "rf_${it.id}" }) { f ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(f.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onMarkFormulaReviewed(f) }) { Text("Reviewed") }
                    }
                    MathExpressionBox(f.expression)
                }
            }
        }

        // Due Chapters
        if (dueChapters.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("CHAPTERS NEEDING REVISION (${dueChapters.size})", style = MaterialTheme.typography.labelSmall, color = cs.secondary)
            }
            items(dueChapters, key = { "rc_${it.id}" }) { ch ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.title, style = MaterialTheme.typography.titleMedium)
                            Text("${ch.subjectName} · ${ch.statusEnum().label}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onUpdateChapterMastery(ch, MasteryStatus.UNDERSTOOD) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Got it")
                            }
                            Button(onClick = { onUpdateChapterMastery(ch, MasteryStatus.MASTERED) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Mastered")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCard) {
        var subject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Physics") }
        var chapter by remember { mutableStateOf("") }
        var cardType by remember { mutableStateOf(CardType.FORMULA) }
        var front by remember { mutableStateOf("") }
        var back by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCard = false },
            title = { Text("Create Flashcard") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Physics", "Chemistry", "Mathematics").forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CardType.entries.forEach { t ->
                            FilterChip(selected = cardType == t, onClick = { cardType = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(value = chapter, onValueChange = { chapter = it.take(100) }, label = { Text("Chapter (optional)") }, singleLine = true)
                    OutlinedTextField(value = front, onValueChange = { front = it.take(500) }, label = { Text("Prompt / Front") })
                    OutlinedTextField(value = back, onValueChange = { back = it.take(1200) }, label = { Text("Answer / Back") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val subId = subjects.firstOrNull { it.name == subject }?.id ?: subject.lowercase()
                    onAddFlashcard(
                        Flashcard(
                            subjectId = subId,
                            subjectName = subject,
                            chapterName = chapter,
                            cardType = cardType.name,
                            front = front,
                            back = back,
                            nextReviewDate = DateUtils.todayKey()
                        )
                    )
                    showAddCard = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCard = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MistakeNotebookTab(
    subjects: List<Subject>,
    mistakes: List<MistakeEntry>,
    onAddMistake: (String, String, String, MistakeCategory, String, String, String) -> Unit,
    onToggleResolved: (MistakeEntry) -> Unit,
    onDeleteMistake: (MistakeEntry) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    var categoryFilter by remember { mutableStateOf<MistakeCategory?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    val filtered = remember(mistakes, categoryFilter) {
        mistakes.filter { categoryFilter == null || it.categoryEnum() == categoryFilter }
            .sortedWith(compareBy<MistakeEntry>({ it.resolved }, { it.nextRevisionDate }))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Mistake Notebook",
                subtitle = "${mistakes.count { !it.resolved }} open · auto-scheduled for spaced review",
                trailing = {
                    Button(onClick = { showAdd = true }, modifier = Modifier.testTag("add_mistake_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log")
                    }
                }
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All") })
                MistakeCategory.entries.forEach { c ->
                    FilterChip(selected = categoryFilter == c, onClick = { categoryFilter = if (categoryFilter == c) null else c }, label = { Text(c.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "No mistakes logged yet",
                    subtitle = "Save incorrect, guessed, unsolved, conceptual, or formula mistakes here (or directly from Practice Arena results)."
                )
            }
        } else {
            items(filtered, key = { it.id }) { m ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (m.resolved) extras.success.copy(alpha = 0.4f) else extras.danger.copy(alpha = 0.35f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        IconButton(onClick = { onToggleResolved(m) }) {
                            Icon(
                                if (m.resolved) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle resolved",
                                tint = if (m.resolved) extras.success else extras.danger
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SubjectBadge(m.subjectName)
                                StatusPill(m.categoryEnum().label, extras.danger)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                m.promptSummary,
                                style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (m.resolved) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (m.correctApproach.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Correct approach: ${m.correctApproach}", style = MaterialTheme.typography.bodySmall, color = extras.success)
                            }
                            if (m.reflectionNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("Note: ${m.reflectionNote}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "${m.chapterName.ifBlank { "General" }} · Next rev: ${m.nextRevisionDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteMistake(m) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete mistake", tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var subject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Physics") }
        var chapter by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(MistakeCategory.CONCEPTUAL) }
        var prompt by remember { mutableStateOf("") }
        var approach by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Log Mistake") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Physics", "Chemistry", "Mathematics").forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MistakeCategory.entries.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                        }
                    }
                    OutlinedTextField(value = chapter, onValueChange = { chapter = it.take(100) }, label = { Text("Chapter") }, singleLine = true)
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it.take(600) }, label = { Text("Question / Mistake Summary") })
                    OutlinedTextField(value = approach, onValueChange = { approach = it.take(1000) }, label = { Text("Correct Approach / Formula") })
                    OutlinedTextField(value = note, onValueChange = { note = it.take(600) }, label = { Text("Why did it happen? (Reflection)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val subId = subjects.firstOrNull { it.name == subject }?.id ?: subject.lowercase()
                    onAddMistake(subId, subject, chapter, category, prompt, approach, note)
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AnalyticsTab(
    analytics: StudyAnalyticsSnapshot,
    tests: List<PracticeTest>
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Performance Analytics",
                subtitle = "Real metrics computed from your sessions, syllabus & tests"
            )
        }

        // Actionable Recommendations
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = cs.primary.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Actionable Recommendations", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                analytics.recommendations.forEach { rec ->
                    Text("• $rec", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
                }
            }
        }

        // Key Metrics Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("AVG ACCURACY", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text(String.format(Locale.US, "%.0f%%", analytics.avgAccuracyPercent), style = MaterialTheme.typography.headlineLarge, color = extras.success)
                    Text("${tests.size} tests taken", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                GlassCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("AVG SOLVE TIME", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("${analytics.avgSecondsPerQuestion}s", style = MaterialTheme.typography.headlineLarge, color = cs.secondary)
                    Text("per question", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "Study Hours (Last 7 Days)", subtitle = "${analytics.weeklyConsistencyPercent}% consistency (days ≥ 20m)")
                Spacer(modifier = Modifier.height(12.dp))
                WeeklyBarChart(points = analytics.weeklyMinutes, barColor = cs.primary)
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "Test Accuracy Trend", subtitle = "Improvement across recent practice tests")
                Spacer(modifier = Modifier.height(10.dp))
                AccuracyLineChart(values = analytics.accuracyTrend, lineColor = extras.success)
            }
        }

        // Mistake Breakdown
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "Mistake Pattern Breakdown")
                Spacer(modifier = Modifier.height(8.dp))
                if (analytics.mistakeCategoryCounts.isEmpty()) {
                    Text("No unresolved mistakes recorded.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                } else {
                    val maxC = (analytics.mistakeCategoryCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    analytics.mistakeCategoryCounts.forEach { (cat, count) ->
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label, style = MaterialTheme.typography.bodyMedium)
                                Text("$count", style = MaterialTheme.typography.labelLarge, color = extras.danger)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxC.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = extras.danger,
                                trackColor = cs.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Strong vs Weak Topics
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(title = "Subject Completion")
                Spacer(modifier = Modifier.height(8.dp))
                analytics.subjectProgress.forEach { sp ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SubjectBadge(sp.subjectName, modifier = Modifier.width(100.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        LinearProgressIndicator(
                            progress = { sp.completedFraction },
                            modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = subjectColor(sp.subjectName),
                            trackColor = cs.surfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${(sp.completedFraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (analytics.strongTopics.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(title = "Strong Topics")
                    Spacer(modifier = Modifier.height(6.dp))
                    analytics.strongTopics.forEach { ch ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ch.title, style = MaterialTheme.typography.bodyMedium)
                            StatusPill(ch.statusEnum().label, extras.success)
                        }
                    }
                }
            }
        }

        item {
            if (tests.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.Insights,
                    title = "Unlock deeper exam diagnostics",
                    subtitle = "Take timed drills in Practice Arena to populate topic speed & accuracy curves."
                )
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
