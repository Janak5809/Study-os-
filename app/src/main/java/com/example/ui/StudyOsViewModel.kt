package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Chapter
import com.example.data.model.DataUiState
import com.example.data.model.Difficulty
import com.example.data.model.ExamMode
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEntry
import com.example.data.model.PracticeQuestion
import com.example.data.model.PracticeTest
import com.example.data.model.QuestionType
import com.example.data.model.StudyBlock
import com.example.data.model.Subject
import com.example.data.model.UserProfile
import com.example.data.remote.GeminiTutorService
import com.example.data.remote.StudyRepository
import com.example.domain.AnalyticsEngine
import com.example.domain.DateUtils
import com.example.domain.PlannerEngine
import com.example.domain.ReviewQuality
import com.example.domain.RevisionEngine
import com.example.domain.SchedulePlanResult
import com.example.domain.StudyAnalyticsSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface QuizGenState {
    data object Idle : QuizGenState
    data object Loading : QuizGenState
    data class Ready(
        val examMode: ExamMode,
        val subjectName: String,
        val chapterName: String,
        val difficulty: Difficulty,
        val questionType: QuestionType,
        val questions: List<PracticeQuestion>
    ) : QuizGenState
    data class Error(val message: String) : QuizGenState
}

class StudyOsViewModel(
    private val uid: String,
    private val repository: StudyRepository,
    private val geminiService: GeminiTutorService
) : ViewModel() {

    private fun <T> Flow<T>.asSafeState(initial: DataUiState<T> = DataUiState.Loading): StateFlow<DataUiState<T>> =
        this.map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(DataUiState.Error((fsErr ?: error).message ?: "Unable to sync data"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val profileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeProfile(uid).asSafeState()

    val subjectsState: StateFlow<List<Subject>> =
        repository.observeSubjects(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chaptersState: StateFlow<List<Chapter>> =
        repository.observeChapters(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val formulasState: StateFlow<List<Formula>> =
        repository.observeFormulas(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyBlocksState: StateFlow<List<StudyBlock>> =
        repository.observeStudyBlocks(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val practiceTestsState: StateFlow<List<PracticeTest>> =
        repository.observePracticeTests(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcardsState: StateFlow<List<Flashcard>> =
        repository.observeFlashcards(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mistakesState: StateFlow<List<MistakeEntry>> =
        repository.observeMistakes(uid).catch { e ->
            val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && e is CancellationException) throw e
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val analyticsState: StateFlow<StudyAnalyticsSnapshot> = combine(
        chaptersState,
        studyBlocksState,
        practiceTestsState,
        flashcardsState,
        combine(mistakesState, formulasState, profileState) { m, f, p -> Triple(m, f, p) }
    ) { chapters, blocks, tests, cards, (mistakes, formulas, profState) ->
        val dailyHrs = (profState as? DataUiState.Success)?.data?.dailyTargetHours ?: 6.0
        AnalyticsEngine.compute(chapters, blocks, tests, cards, mistakes, formulas, dailyHrs)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        AnalyticsEngine.compute(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), 6.0)
    )

    private val _selectedExamFilter = MutableStateFlow<ExamMode?>(null)
    val selectedExamFilter: StateFlow<ExamMode?> = _selectedExamFilter.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _quizGenState = MutableStateFlow<QuizGenState>(QuizGenState.Idle)
    val quizGenState: StateFlow<QuizGenState> = _quizGenState.asStateFlow()

    private val _lastPlanWarning = MutableStateFlow<String?>(null)
    val lastPlanWarning: StateFlow<String?> = _lastPlanWarning.asStateFlow()

    fun setExamFilter(mode: ExamMode?) {
        _selectedExamFilter.value = mode
    }

    fun dismissPlanWarning() {
        _lastPlanWarning.value = null
    }

    // ---- Profile & Onboarding ----

    fun completeOnboarding(
        displayName: String,
        targetExams: List<ExamMode>,
        examDates: Map<String, String>,
        dailyTargetHours: Double,
        breakMinutes: Int,
        includeStarterCurriculum: Boolean
    ) {
        viewModelScope.launch {
            val isNew = (profileState.value as? DataUiState.Success)?.data == null
            val profile = UserProfile(
                displayName = displayName.ifBlank { "Student" },
                targetExams = targetExams.map { it.name }.ifEmpty { listOf(ExamMode.JEE_MAIN.name) },
                examDates = examDates,
                dailyTargetHours = dailyTargetHours,
                breakMinutes = breakMinutes.toLong(),
                onboardingDone = true,
                darkThemeEnabled = true,
                streakDays = 0L,
                lastActiveDate = "",
                starterSeeded = includeStarterCurriculum
            )
            val res = repository.saveProfile(profile, isCreate = isNew)
            if (res.isFailure) {
                _messages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile.")
                return@launch
            }
            if (includeStarterCurriculum) {
                val seed = repository.seedStarterCurriculum()
                if (seed.isSuccess) {
                    _messages.tryEmit("Starter Class 12 PCM curriculum & formulas loaded.")
                } else {
                    _messages.tryEmit("Profile saved, but starter curriculum failed to load.")
                }
            }
        }
    }

    fun updateProfileSettings(
        displayName: String,
        targetExams: List<ExamMode>,
        examDates: Map<String, String>,
        dailyTargetHours: Double,
        breakMinutes: Int,
        darkThemeEnabled: Boolean
    ) {
        val current = (profileState.value as? DataUiState.Success)?.data ?: return
        viewModelScope.launch {
            val updated = current.copy(
                displayName = displayName.ifBlank { current.displayName },
                targetExams = targetExams.map { it.name }.ifEmpty { current.targetExams },
                examDates = examDates,
                dailyTargetHours = dailyTargetHours,
                breakMinutes = breakMinutes.toLong(),
                darkThemeEnabled = darkThemeEnabled
            )
            val res = repository.saveProfile(updated, isCreate = false)
            _messages.tryEmit(if (res.isSuccess) "Settings updated." else "Could not save settings.")
        }
    }

    fun seedStarterCurriculumNow() {
        viewModelScope.launch {
            val res = repository.seedStarterCurriculum()
            if (res.isSuccess) {
                val current = (profileState.value as? DataUiState.Success)?.data
                if (current != null && !current.starterSeeded) {
                    repository.saveProfile(current.copy(starterSeeded = true), isCreate = false)
                }
                _messages.tryEmit("Starter Physics, Chemistry & Math data loaded.")
            } else {
                _messages.tryEmit("Failed to load starter curriculum.")
            }
        }
    }

    // ---- Subjects & Chapters ----

    fun addSubject(name: String, code: String, colorHex: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val res = repository.addSubject(name, code, colorHex, subjectsState.value.size.toLong())
            _messages.tryEmit(if (res.isSuccess) "Subject '$name' added." else "Failed to add subject.")
        }
    }

    fun addChapter(subject: Subject, title: String, estimatedHours: Double, tags: List<ExamMode>) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val ch = Chapter(
                subjectId = subject.id.ifBlank { subject.name.lowercase() },
                subjectName = subject.name,
                title = title.trim(),
                examTags = tags.map { it.name }.ifEmpty { listOf(ExamMode.JEE_MAIN.name) },
                estimatedHours = estimatedHours.coerceIn(0.5, 100.0),
                masteryStatus = MasteryStatus.NOT_STARTED.name,
                sortOrder = chaptersState.value.size.toLong()
            )
            val res = repository.addChapter(ch)
            _messages.tryEmit(if (res.isSuccess) "Chapter added." else "Failed to add chapter.")
        }
    }

    fun updateChapterMastery(chapter: Chapter, status: MasteryStatus) {
        viewModelScope.launch {
            val res = repository.updateChapterMastery(chapter, status)
            if (res.isSuccess) {
                _messages.tryEmit("${chapter.title}: ${status.label}")
            } else {
                _messages.tryEmit("Could not update mastery.")
            }
        }
    }

    fun deleteChapter(chapter: Chapter) {
        viewModelScope.launch {
            repository.deleteChapter(chapter.id)
        }
    }

    // ---- Formulas ----

    fun addFormula(formula: Formula) {
        if (formula.title.isBlank() || formula.expression.isBlank()) return
        viewModelScope.launch {
            val res = repository.addFormula(formula)
            _messages.tryEmit(if (res.isSuccess) "Formula saved to Vault." else "Failed to save formula.")
        }
    }

    fun toggleFormulaBookmark(formula: Formula) {
        viewModelScope.launch {
            repository.toggleFormulaBookmark(formula.id, !formula.bookmarked)
        }
    }

    fun addFormulaToRevision(formula: Formula) {
        viewModelScope.launch {
            val res = repository.scheduleFormulaRevision(formula.id, DateUtils.todayKey())
            _messages.tryEmit(if (res.isSuccess) "Added to today's revision queue." else "Could not schedule revision.")
        }
    }

    fun markFormulaReviewed(formula: Formula) {
        viewModelScope.launch {
            repository.scheduleFormulaRevision(formula.id, DateUtils.dateKeyOffset(4))
            _messages.tryEmit("Formula reviewed — next due in 4 days.")
        }
    }

    fun deleteFormula(formula: Formula) {
        viewModelScope.launch {
            repository.deleteFormula(formula.id)
        }
    }

    // ---- Planner ----

    fun addStudyBlock(block: StudyBlock) {
        if (block.title.isBlank()) return
        viewModelScope.launch {
            val res = repository.addStudyBlock(block)
            _messages.tryEmit(if (res.isSuccess) "Block added to planner." else "Failed to add block.")
        }
    }

    fun toggleStudyBlock(block: StudyBlock) {
        val nextDone = !block.completed
        viewModelScope.launch {
            val res = repository.toggleStudyBlockComplete(block.id, nextDone)
            if (res.isSuccess && nextDone) {
                bumpStreakIfNeeded()
            }
        }
    }

    fun deleteStudyBlock(block: StudyBlock) {
        viewModelScope.launch {
            repository.deleteStudyBlock(block.id)
        }
    }

    fun autoPlanDay(dateKey: String) {
        val profile = (profileState.value as? DataUiState.Success)?.data
        val dailyHrs = profile?.dailyTargetHours ?: 6.0
        val breakMins = (profile?.breakMinutes ?: 15L).toInt()
        val examDates = profile?.examDates ?: emptyMap()
        val dueMistakes = mistakesState.value.filter { !it.resolved && DateUtils.isDueOrOverdue(it.nextRevisionDate) }

        val plan: SchedulePlanResult = PlannerEngine.generateRealisticSchedule(
            dateKey = dateKey,
            chapters = chaptersState.value,
            dueMistakes = dueMistakes,
            dailyTargetHours = dailyHrs,
            breakMinutes = breakMins,
            examDates = examDates
        )
        _lastPlanWarning.value = plan.capacityWarning
        viewModelScope.launch {
            val res = repository.addStudyBlocksBatch(plan.blocks)
            if (res.isSuccess) {
                _messages.tryEmit("Planned ${plan.blocks.size} balanced blocks (${plan.totalPlannedMinutes / 60f}h study).")
            } else {
                _messages.tryEmit("Failed to save generated schedule.")
            }
        }
    }

    private suspend fun bumpStreakIfNeeded() {
        val profile = (profileState.value as? DataUiState.Success)?.data ?: return
        val today = DateUtils.todayKey()
        if (profile.lastActiveDate == today) return
        val yesterday = DateUtils.dateKeyOffset(-1)
        val nextStreak = if (profile.lastActiveDate == yesterday) profile.streakDays + 1L else 1L
        repository.saveProfile(profile.copy(streakDays = nextStreak, lastActiveDate = today), isCreate = false)
    }

    // ---- Practice Arena ----

    fun generateAiPracticeTest(
        examMode: ExamMode,
        subjectName: String,
        chapterName: String,
        difficulty: Difficulty,
        questionType: QuestionType,
        count: Int
    ) {
        viewModelScope.launch {
            _quizGenState.value = QuizGenState.Loading
            try {
                val questions = geminiService.generatePracticeQuiz(
                    examMode = examMode,
                    subjectName = subjectName,
                    chapterName = chapterName,
                    difficulty = difficulty,
                    questionType = questionType,
                    count = count
                )
                _quizGenState.value = QuizGenState.Ready(
                    examMode = examMode,
                    subjectName = subjectName,
                    chapterName = chapterName,
                    difficulty = difficulty,
                    questionType = questionType,
                    questions = questions
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _quizGenState.value = QuizGenState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    fun startCustomQuiz(
        examMode: ExamMode,
        subjectName: String,
        chapterName: String,
        questions: List<PracticeQuestion>
    ) {
        if (questions.isEmpty()) return
        _quizGenState.value = QuizGenState.Ready(
            examMode = examMode,
            subjectName = subjectName,
            chapterName = chapterName,
            difficulty = Difficulty.STANDARD,
            questionType = QuestionType.MIXED,
            questions = questions
        )
    }

    fun resetQuizState() {
        _quizGenState.value = QuizGenState.Idle
    }

    fun savePracticeTestResult(test: PracticeTest) {
        viewModelScope.launch {
            val res = repository.savePracticeTest(test)
            if (res.isSuccess) {
                bumpStreakIfNeeded()
                _messages.tryEmit("Test result saved to Analytics.")
            } else {
                _messages.tryEmit("Failed to save test result.")
            }
        }
    }

    // ---- Flashcards & Revision ----

    fun addFlashcard(card: Flashcard) {
        if (card.front.isBlank() || card.back.isBlank()) return
        viewModelScope.launch {
            val res = repository.addFlashcard(card)
            _messages.tryEmit(if (res.isSuccess) "Flashcard created." else "Failed to create flashcard.")
        }
    }

    fun reviewFlashcard(card: Flashcard, quality: ReviewQuality) {
        val next = RevisionEngine.scheduleNext(
            currentEase = card.easeFactor,
            currentInterval = card.intervalDays.toInt(),
            currentReps = card.repetitions.toInt(),
            quality = quality
        )
        viewModelScope.launch {
            val res = repository.updateFlashcardReview(
                cardId = card.id,
                easeFactor = next.easeFactor,
                intervalDays = next.intervalDays,
                repetitions = next.repetitions,
                nextReviewDate = next.nextReviewDate
            )
            if (res.isSuccess) {
                _messages.tryEmit("Next review in ${next.intervalDays}d (${quality.label}).")
            }
        }
    }

    fun deleteFlashcard(card: Flashcard) {
        viewModelScope.launch { repository.deleteFlashcard(card.id) }
    }

    // ---- Mistake Notebook ----

    fun addMistake(
        subjectId: String,
        subjectName: String,
        chapterName: String,
        category: MistakeCategory,
        promptSummary: String,
        correctApproach: String,
        reflectionNote: String
    ) {
        if (promptSummary.isBlank()) return
        viewModelScope.launch {
            val res = repository.addMistake(
                MistakeEntry(
                    subjectId = subjectId,
                    subjectName = subjectName.ifBlank { "General" },
                    chapterName = chapterName,
                    category = category.name,
                    promptSummary = promptSummary,
                    correctApproach = correctApproach,
                    reflectionNote = reflectionNote,
                    nextRevisionDate = DateUtils.dateKeyOffset(1),
                    resolved = false
                )
            )
            _messages.tryEmit(if (res.isSuccess) "Logged in Mistake Notebook · revision set for tomorrow." else "Failed to save mistake.")
        }
    }

    fun toggleMistakeResolved(entry: MistakeEntry) {
        viewModelScope.launch {
            val nextResolved = !entry.resolved
            val nextDate = if (nextResolved) DateUtils.dateKeyOffset(7) else DateUtils.todayKey()
            repository.updateMistakeStatus(entry.id, nextResolved, nextDate)
        }
    }

    fun deleteMistake(entry: MistakeEntry) {
        viewModelScope.launch { repository.deleteMistake(entry.id) }
    }

    companion object {
        fun factory(
            uid: String,
            repository: StudyRepository,
            geminiService: GeminiTutorService
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { StudyOsViewModel(uid, repository, geminiService) }
        }
    }
}
