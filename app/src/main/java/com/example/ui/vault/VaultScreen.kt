package com.example.ui.vault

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Chapter
import com.example.data.model.ExamMode
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEntry
import com.example.data.model.PracticeTest
import com.example.data.model.Subject
import com.example.domain.ReviewQuality
import com.example.domain.StudyAnalyticsSnapshot
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.MathExpressionBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.LocalStudyOsColors

@Composable
fun VaultHubScreen(
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    subjects: List<Subject>,
    chapters: List<Chapter>,
    formulas: List<Formula>,
    flashcards: List<Flashcard>,
    mistakes: List<MistakeEntry>,
    tests: List<PracticeTest>,
    analytics: StudyAnalyticsSnapshot,
    onAddSubject: (String, String, String) -> Unit,
    onAddChapter: (Subject, String, Double, List<ExamMode>) -> Unit,
    onUpdateChapterMastery: (Chapter, MasteryStatus) -> Unit,
    onDeleteChapter: (Chapter) -> Unit,
    onAddFormula: (Formula) -> Unit,
    onToggleFormulaBookmark: (Formula) -> Unit,
    onScheduleFormulaRevision: (Formula) -> Unit,
    onMarkFormulaReviewed: (Formula) -> Unit,
    onDeleteFormula: (Formula) -> Unit,
    onAddFlashcard: (Flashcard) -> Unit,
    onReviewFlashcard: (Flashcard, ReviewQuality) -> Unit,
    onDeleteFlashcard: (Flashcard) -> Unit,
    onAddMistake: (String, String, String, MistakeCategory, String, String, String) -> Unit,
    onToggleMistakeResolved: (MistakeEntry) -> Unit,
    onDeleteMistake: (MistakeEntry) -> Unit,
    onSeedStarter: () -> Unit
) {
    val tabs = listOf("Syllabus", "Formulas", "Revision", "Mistakes", "Analytics")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = activeTab.coerceIn(0, tabs.lastIndex),
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { onSelectTab(idx) },
                    text = { Text(label, fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Medium) },
                    modifier = Modifier.testTag("vault_tab_$idx")
                )
            }
        }

        when (activeTab) {
            0 -> SyllabusTab(subjects, chapters, onAddSubject, onAddChapter, onUpdateChapterMastery, onDeleteChapter, onSeedStarter)
            1 -> FormulaVaultTab(subjects, chapters, formulas, onAddFormula, onToggleFormulaBookmark, onScheduleFormulaRevision, onDeleteFormula)
            2 -> SmartRevisionTab(subjects, chapters, formulas, flashcards, mistakes, onAddFlashcard, onReviewFlashcard, onDeleteFlashcard, onUpdateChapterMastery, onMarkFormulaReviewed)
            3 -> MistakeNotebookTab(subjects, mistakes, onAddMistake, onToggleMistakeResolved, onDeleteMistake)
            else -> AnalyticsTab(analytics, tests)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyllabusTab(
    subjects: List<Subject>,
    chapters: List<Chapter>,
    onAddSubject: (String, String, String) -> Unit,
    onAddChapter: (Subject, String, Double, List<ExamMode>) -> Unit,
    onUpdateChapterMastery: (Chapter, MasteryStatus) -> Unit,
    onDeleteChapter: (Chapter) -> Unit,
    onSeedStarter: () -> Unit
) {
    var selectedSubject by remember { mutableStateOf("All") }
    var showAddChapter by remember { mutableStateOf(false) }
    var showAddSubject by remember { mutableStateOf(false) }

    val filtered = remember(chapters, selectedSubject) {
        if (selectedSubject == "All") chapters else chapters.filter { it.subjectName == selectedSubject }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Syllabus Tracker",
                subtitle = "${chapters.count { it.statusEnum() == MasteryStatus.MASTERED }} of ${chapters.size} chapters mastered",
                trailing = {
                    Row {
                        OutlinedButton(onClick = { showAddSubject = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Text("+ Subject")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(onClick = { showAddChapter = true }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Chapter")
                        }
                    }
                }
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedSubject == "All", onClick = { selectedSubject = "All" }, label = { Text("All") })
                subjects.forEach { s ->
                    FilterChip(selected = selectedSubject == s.name, onClick = { selectedSubject = s.name }, label = { Text(s.name) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.MenuBook,
                    title = "No chapters added yet",
                    subtitle = "Load the starter Class 12 PCM syllabus or add your own custom subjects and chapters.",
                    action = {
                        Button(onClick = onSeedStarter) { Text("Load Starter PCM Syllabus") }
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { ch ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SubjectBadge(ch.subjectName)
                                if (ch.starterData) {
                                    StatusPill("Starter", LocalStudyOsColors.current.mutedText)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(ch.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ch.estimatedHours}h est · Next rev: ${ch.nextRevisionDate.ifBlank { "unscheduled" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteChapter(ch) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete chapter", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MasteryStatus.entries.forEach { status ->
                            FilterChip(
                                selected = ch.statusEnum() == status,
                                onClick = { onUpdateChapterMastery(ch, status) },
                                label = { Text(status.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSubject) {
        var subName by remember { mutableStateOf("") }
        var subCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSubject = false },
            title = { Text("Add Custom Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subName, onValueChange = { subName = it.take(40) }, label = { Text("Subject Name (e.g. Biology)") }, singleLine = true)
                    OutlinedTextField(value = subCode, onValueChange = { subCode = it.take(8) }, label = { Text("Short Code (e.g. BIO)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (subName.isNotBlank()) onAddSubject(subName, subCode.ifBlank { subName.take(3) }, "#22D3EE")
                    showAddSubject = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddSubject = false }) { Text("Cancel") } }
        )
    }

    if (showAddChapter) {
        val defaultSub = subjects.firstOrNull() ?: Subject(id = "phy", name = "Physics", code = "PHY")
        var chosenSub by remember { mutableStateOf(defaultSub) }
        var chTitle by remember { mutableStateOf("") }
        var hrs by remember { mutableStateOf("8") }
        AlertDialog(
            onDismissRequest = { showAddChapter = false },
            title = { Text("Add Chapter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val list = if (subjects.isNotEmpty()) subjects else listOf(defaultSub)
                        list.forEach { s ->
                            FilterChip(selected = chosenSub.name == s.name, onClick = { chosenSub = s }, label = { Text(s.name) })
                        }
                    }
                    OutlinedTextField(value = chTitle, onValueChange = { chTitle = it.take(100) }, label = { Text("Chapter Title") }, singleLine = true)
                    OutlinedTextField(value = hrs, onValueChange = { hrs = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Estimated Hours") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddChapter(chosenSub, chTitle, hrs.toDoubleOrNull() ?: 6.0, ExamMode.entries)
                    showAddChapter = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddChapter = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormulaVaultTab(
    subjects: List<Subject>,
    chapters: List<Chapter>,
    formulas: List<Formula>,
    onAddFormula: (Formula) -> Unit,
    onToggleBookmark: (Formula) -> Unit,
    onScheduleRevision: (Formula) -> Unit,
    onDeleteFormula: (Formula) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("All") }
    var onlyBookmarks by remember { mutableStateOf(false) }
    var selectedFormula by remember { mutableStateOf<Formula?>(null) }
    var showAddFormula by remember { mutableStateOf(false) }

    val filtered = remember(formulas, query, selectedSubject, onlyBookmarks) {
        formulas.filter { f ->
            (selectedSubject == "All" || f.subjectName == selectedSubject) &&
                (!onlyBookmarks || f.bookmarked) &&
                (query.isBlank() ||
                    f.title.contains(query, true) ||
                    f.expression.contains(query, true) ||
                    f.chapterName.contains(query, true) ||
                    f.topic.contains(query, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Formula Vault",
                subtitle = "Searchable Physics, Chemistry & Mathematics library",
                trailing = {
                    Button(onClick = { showAddFormula = true }, modifier = Modifier.testTag("add_formula_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search formula, chapter, or symbol…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("formula_search_input")
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedSubject == "All", onClick = { selectedSubject = "All" }, label = { Text("All") })
                listOf("Physics", "Chemistry", "Mathematics").forEach { s ->
                    FilterChip(selected = selectedSubject == s, onClick = { selectedSubject = s }, label = { Text(s) })
                }
                FilterChip(selected = onlyBookmarks, onClick = { onlyBookmarks = !onlyBookmarks }, label = { Text("Saved") })
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Functions,
                    title = "No matching formulas",
                    subtitle = "Try another keyword or add your own custom formula card."
                )
            }
        } else {
            items(filtered, key = { it.id }) { f ->
                GlassCard(modifier = Modifier.fillMaxWidth().clickable { selectedFormula = f }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                SubjectBadge(f.subjectName)
                                Text(f.chapterName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(f.title, style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = { onToggleBookmark(f) }) {
                            Icon(
                                if (f.bookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark formula",
                                tint = if (f.bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MathExpressionBox(f.expression)
                    if (f.units.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("SI Units: ${f.units}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    selectedFormula?.let { f ->
        AlertDialog(
            onDismissRequest = { selectedFormula = null },
            title = { Text(f.title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubjectBadge(f.subjectName)
                        StatusPill(f.sourceLabel, MaterialTheme.colorScheme.primary)
                    }
                    MathExpressionBox(f.expression)
                    if (f.variables.isNotBlank()) DetailBlock("Variables", f.variables)
                    if (f.units.isNotBlank()) DetailBlock("Units", f.units)
                    if (f.relatedConcepts.isNotBlank()) DetailBlock("Related Concepts", f.relatedConcepts)
                    if (f.exampleApplication.isNotBlank()) DetailBlock("Example Application", f.exampleApplication)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onScheduleRevision(f); selectedFormula = null }) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Queue Revision")
                        }
                        TextButton(onClick = { onDeleteFormula(f); selectedFormula = null }) {
                            Text("Delete", color = LocalStudyOsColors.current.danger)
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { selectedFormula = null }) { Text("Close") } }
        )
    }

    if (showAddFormula) {
        var title by remember { mutableStateOf("") }
        var expr by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Physics") }
        var chapter by remember { mutableStateOf(chapters.firstOrNull()?.title ?: "") }
        var vars by remember { mutableStateOf("") }
        var units by remember { mutableStateOf("") }
        var example by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddFormula = false },
            title = { Text("Add Formula to Vault") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Physics", "Chemistry", "Mathematics").forEach { s ->
                            FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it.take(100) }, label = { Text("Formula Name") }, singleLine = true)
                    OutlinedTextField(value = expr, onValueChange = { expr = it.take(400) }, label = { Text("Expression (e.g. v² = u² + 2as)") })
                    OutlinedTextField(value = chapter, onValueChange = { chapter = it.take(100) }, label = { Text("Chapter") }, singleLine = true)
                    OutlinedTextField(value = vars, onValueChange = { vars = it.take(600) }, label = { Text("Variables") })
                    OutlinedTextField(value = units, onValueChange = { units = it.take(120) }, label = { Text("Units") }, singleLine = true)
                    OutlinedTextField(value = example, onValueChange = { example = it.take(800) }, label = { Text("Worked Example") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val subId = subjects.firstOrNull { it.name == subject }?.id ?: subject.lowercase()
                    onAddFormula(
                        Formula(
                            subjectId = subId,
                            subjectName = subject,
                            chapterName = chapter,
                            topic = chapter,
                            title = title,
                            expression = expr,
                            variables = vars,
                            units = units,
                            exampleApplication = example,
                            sourceLabel = "User Added"
                        )
                    )
                    showAddFormula = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddFormula = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DetailBlock(label: String, body: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
