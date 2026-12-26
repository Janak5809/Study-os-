package com.example.ui.arena

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Chapter
import com.example.data.model.Difficulty
import com.example.data.model.ExamMode
import com.example.data.model.MistakeCategory
import com.example.data.model.PracticeQuestion
import com.example.data.model.PracticeTest
import com.example.data.model.QuestionType
import com.example.data.model.SourceType
import com.example.domain.DateUtils
import com.example.ui.QuizGenState
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudyOsColors
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeArenaScreen(
    chapters: List<Chapter>,
    recentTests: List<PracticeTest>,
    quizGenState: QuizGenState,
    onGenerateQuiz: (ExamMode, String, String, Difficulty, QuestionType, Int) -> Unit,
    onStartCustomQuiz: (ExamMode, String, String, List<PracticeQuestion>) -> Unit,
    onResetQuiz: () -> Unit,
    onSaveTestResult: (PracticeTest) -> Unit,
    onSaveToMistakeNotebook: (String, String, MistakeCategory, String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current

    var examMode by remember { mutableStateOf(ExamMode.JEE_MAIN) }
    var subjectName by remember { mutableStateOf("Physics") }
    var chapterName by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf(Difficulty.STANDARD) }
    var questionType by remember { mutableStateOf(QuestionType.MCQ) }
    var questionCount by remember { mutableIntStateOf(5) }
    var showAddCustom by remember { mutableStateOf(false) }

    when (quizGenState) {
        is QuizGenState.Ready -> {
            BackHandler { onResetQuiz() }
            TestRunnerAndReport(
                quiz = quizGenState,
                onExit = onResetQuiz,
                onSaveTestResult = onSaveTestResult,
                onSaveToMistakeNotebook = onSaveToMistakeNotebook
            )
            return
        }
        else -> Unit
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Practice Arena",
                subtitle = "Timed drills & mock exams with honest source labels"
            )
        }

        // Source Integrity Banner
        item {
            GlassCard(
                borderColor = cs.primary.copy(alpha = 0.35f),
                contentPadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "StudyOS never fabricates historical PYQs. AI-generated drills are clearly tagged 'AI-Generated Practice' and custom questions are tagged 'User Added'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }

        // Configuration Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("EXAM MODE", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExamMode.entries.forEach { mode ->
                        FilterChip(
                            selected = examMode == mode,
                            onClick = { examMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text(
                    "Scoring: +${examMode.positiveMark} correct / ${examMode.negativeMark} incorrect",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("SUBJECT", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Physics", "Chemistry", "Mathematics").forEach { s ->
                        FilterChip(selected = subjectName == s, onClick = { subjectName = s }, label = { Text(s) })
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = chapterName,
                    onValueChange = { chapterName = it.take(100) },
                    label = { Text("Chapter / Topic (optional)") },
                    placeholder = { Text("e.g. Electrostatics or leave blank for mixed") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val chapterSuggestions = chapters.filter { it.subjectName == subjectName }.take(4)
                if (chapterSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chapterSuggestions.forEach { ch ->
                            FilterChip(
                                selected = chapterName == ch.title,
                                onClick = { chapterName = ch.title },
                                label = { Text(ch.title, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("DIFFICULTY & FORMAT", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Difficulty.entries.forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestionType.entries.forEach { qt ->
                        FilterChip(selected = questionType == qt, onClick = { questionType = qt }, label = { Text(qt.label) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 5, 8, 10).forEach { c ->
                        FilterChip(selected = questionCount == c, onClick = { questionCount = c }, label = { Text("$c Qs") })
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                when (quizGenState) {
                    is QuizGenState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Generating verified original questions…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is QuizGenState.Error -> {
                        Text(
                            quizGenState.message,
                            color = extras.danger,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    else -> Unit
                }

                Button(
                    onClick = { onGenerateQuiz(examMode, subjectName, chapterName, difficulty, questionType, questionCount) },
                    enabled = quizGenState !is QuizGenState.Loading,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("arena_generate_quiz_btn")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start AI-Generated Practice")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showAddCustom = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Practice a Custom / Verified Question")
                }
            }
        }

        // Past Results History
        item { SectionHeader(title = "Recent Attempts (${recentTests.size})") }

        if (recentTests.isEmpty()) {
            item {
                Text(
                    "No attempts recorded yet. Your test scores, accuracy %, and time spent will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        } else {
            itemsIndexed(recentTests.sortedByDescending { it.dateKey }) { _, t ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubjectBadge(t.subjectName)
                                StatusPill(t.sourceEnum().badge, cs.secondary)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(t.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${t.examEnum().label} · ${t.correctCount}✓ ${t.incorrectCount}✗ ${t.unattemptedCount}– · ${t.timeSpentSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Text(
                            String.format(Locale.US, "%.0f%%", t.accuracyPercent),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (t.accuracyPercent >= 75) extras.success else extras.warning
                        )
                    }
                }
            }
        }
    }

    if (showAddCustom) {
        var qText by remember { mutableStateOf("") }
        var ans by remember { mutableStateOf("") }
        var exp by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCustom = false },
            title = { Text("Custom Numerical Practice") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qText, onValueChange = { qText = it }, label = { Text("Question Statement") })
                    OutlinedTextField(value = ans, onValueChange = { ans = it }, label = { Text("Exact Numeric Answer") }, singleLine = true)
                    OutlinedTextField(value = exp, onValueChange = { exp = it }, label = { Text("Solution Explanation") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (qText.isNotBlank() && ans.isNotBlank()) {
                        onStartCustomQuiz(
                            examMode,
                            subjectName,
                            chapterName.ifBlank { "Custom Practice" },
                            listOf(
                                PracticeQuestion(
                                    id = UUID.randomUUID().toString(),
                                    topic = chapterName.ifBlank { subjectName },
                                    questionText = qText,
                                    isNumerical = true,
                                    numericalAnswer = ans.trim(),
                                    explanation = exp.ifBlank { "Check your derivation steps against the expected answer." },
                                    sourceType = SourceType.USER_ADDED
                                )
                            )
                        )
                    }
                    showAddCustom = false
                }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Start")
                }
            },
            dismissButton = { TextButton(onClick = { showAddCustom = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestRunnerAndReport(
    quiz: QuizGenState.Ready,
    onExit: () -> Unit,
    onSaveTestResult: (PracticeTest) -> Unit,
    onSaveToMistakeNotebook: (String, String, MistakeCategory, String, String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    var currentIndex by remember { mutableIntStateOf(0) }
    val selectedMcq = remember { mutableStateMapOf<Int, Int>() }
    val numericInputs = remember { mutableStateMapOf<Int, String>() }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(submitted) {
        while (!submitted) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    fun isQuestionCorrect(idx: Int, q: PracticeQuestion): Boolean? {
        return if (q.isNumerical) {
            val raw = numericInputs[idx]?.trim().orEmpty()
            if (raw.isEmpty()) null
            else {
                val expected = q.numericalAnswer.toDoubleOrNull()
                val actual = raw.toDoubleOrNull()
                if (expected != null && actual != null) abs(expected - actual) <= 0.05
                else raw.equals(q.numericalAnswer.trim(), ignoreCase = true)
            }
        } else {
            val sel = selectedMcq[idx] ?: return null
            sel == q.correctOptionIndex
        }
    }

    if (!submitted) {
        val q = quiz.questions[currentIndex]
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("${quiz.examMode.label} · Q${currentIndex + 1}/${quiz.questions.size}", style = MaterialTheme.typography.titleMedium)
                    StatusPill(q.sourceType.badge, cs.secondary)
                }
                Surface(shape = RoundedCornerShape(999.dp), color = cs.surfaceVariant) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.primary
                        )
                    }
                }
            }

            // Palette Row
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                quiz.questions.indices.forEach { idx ->
                    val answered = if (quiz.questions[idx].isNumerical) !numericInputs[idx].isNullOrBlank() else selectedMcq.containsKey(idx)
                    FilterChip(
                        selected = idx == currentIndex,
                        onClick = { currentIndex = idx },
                        label = { Text(if (answered) "${idx + 1}•" else "${idx + 1}") }
                    )
                }
            }

            GlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusPill(q.topic, cs.primary)
                    Text(q.questionText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    if (q.isNumerical) {
                        OutlinedTextField(
                            value = numericInputs[currentIndex] ?: "",
                            onValueChange = { numericInputs[currentIndex] = it },
                            label = { Text("Enter Numerical Answer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        q.options.forEachIndexed { oIdx, opt ->
                            val picked = selectedMcq[currentIndex] == oIdx
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { selectedMcq[currentIndex] = oIdx },
                                shape = RoundedCornerShape(12.dp),
                                color = if (picked) cs.primaryContainer else cs.surfaceVariant,
                                border = BorderStroke(1.dp, if (picked) cs.primary else extras.cardBorder)
                            ) {
                                Text(
                                    text = "${('A' + oIdx)}.  $opt",
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { if (currentIndex > 0) currentIndex-- }, enabled = currentIndex > 0) {
                    Text("Prev")
                }
                if (currentIndex < quiz.questions.lastIndex) {
                    Button(onClick = { currentIndex++ }) { Text("Next") }
                } else {
                    Button(
                        onClick = {
                            submitted = true
                            val eval = quiz.questions.mapIndexed { i, item -> isQuestionCorrect(i, item) }
                            val c = eval.count { it == true }
                            val inc = eval.count { it == false }
                            val un = eval.count { it == null }
                            val acc = if (c + inc == 0) 0.0 else (c.toDouble() / (c + inc)) * 100.0
                            val score = c * quiz.examMode.positiveMark + inc * quiz.examMode.negativeMark
                            val maxScore = quiz.questions.size * quiz.examMode.positiveMark
                            onSaveTestResult(
                                PracticeTest(
                                    examMode = quiz.examMode.name,
                                    title = "${quiz.subjectName}: ${quiz.chapterName.ifBlank { "Mixed Drill" }}",
                                    subjectName = quiz.subjectName,
                                    chapterName = quiz.chapterName,
                                    difficulty = quiz.difficulty.name,
                                    questionType = quiz.questionType.name,
                                    sourceType = quiz.questions.first().sourceType.name,
                                    totalQuestions = quiz.questions.size.toLong(),
                                    correctCount = c.toLong(),
                                    incorrectCount = inc.toLong(),
                                    unattemptedCount = un.toLong(),
                                    score = score,
                                    maxScore = maxScore.coerceAtLeast(1.0),
                                    accuracyPercent = acc,
                                    timeSpentSeconds = elapsedSeconds.toLong(),
                                    dateKey = DateUtils.todayKey(),
                                    topicSummary = quiz.questions.map { it.topic }.distinct().joinToString(", ")
                                )
                            )
                        },
                        modifier = Modifier.testTag("arena_submit_test_btn")
                    ) { Text("Submit Test") }
                }
            }
        }
    } else {
        val eval = quiz.questions.mapIndexed { i, item -> isQuestionCorrect(i, item) }
        val correct = eval.count { it == true }
        val incorrect = eval.count { it == false }
        val unattempted = eval.count { it == null }
        val accuracy = if (correct + incorrect == 0) 0.0 else (correct.toDouble() / (correct + incorrect)) * 100.0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = cs.primary.copy(alpha = 0.5f)) {
                    Text("TEST DIAGNOSTIC REPORT", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(String.format(Locale.US, "%.0f%% Accuracy", accuracy), style = MaterialTheme.typography.displaySmall, color = if (accuracy >= 70) extras.success else extras.warning)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("✓ $correct Correct", color = extras.success, style = MaterialTheme.typography.labelLarge)
                        Text("✗ $incorrect Wrong", color = extras.danger, style = MaterialTheme.typography.labelLarge)
                        Text("– $unattempted Skipped", color = cs.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Time spent: ${elapsedSeconds}s · Saved to Analytics", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(onClick = onExit) { Text("Back to Arena") }
                }
            }

            itemsIndexed(quiz.questions) { idx, q ->
                val state = eval[idx]
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = when (state) {
                        true -> extras.success.copy(alpha = 0.5f)
                        false -> extras.danger.copy(alpha = 0.5f)
                        null -> extras.cardBorder
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                when (state) {
                                    true -> Icons.Rounded.CheckCircle
                                    false -> Icons.Rounded.ErrorOutline
                                    null -> Icons.Rounded.Quiz
                                },
                                contentDescription = null,
                                tint = when (state) {
                                    true -> extras.success
                                    false -> extras.danger
                                    null -> cs.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Q${idx + 1} · ${q.topic}", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(q.sourceType.badge, cs.secondary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(q.questionText, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    val answerLabel = if (q.isNumerical) q.numericalAnswer else q.options.getOrNull(q.correctOptionIndex) ?: "Option ${q.correctOptionIndex + 1}"
                    Text("Answer: $answerLabel", style = MaterialTheme.typography.labelLarge, color = extras.success)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(q.explanation, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    if (state != true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            onSaveToMistakeNotebook(
                                quiz.subjectName,
                                q.topic,
                                if (state == null) MistakeCategory.UNSOLVED else MistakeCategory.INCORRECT,
                                q.questionText,
                                q.explanation
                            )
                        }) { Text("Save to Mistake Notebook") }
                    }
                }
            }
        }
    }
}
