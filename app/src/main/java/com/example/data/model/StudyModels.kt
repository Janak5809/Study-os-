package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ExamMode(val label: String, val shortLabel: String, val positiveMark: Double, val negativeMark: Double) {
    JEE_MAIN("JEE Main", "JEE M", 4.0, -1.0),
    JEE_ADVANCED("JEE Advanced", "JEE A", 4.0, -2.0),
    MHT_CET("MHT-CET", "CET", 2.0, 0.0),
    HSC_BOARD("Maharashtra HSC", "HSC", 2.0, 0.0);

    companion object {
        fun fromRaw(raw: String): ExamMode = entries.firstOrNull { it.name == raw } ?: JEE_MAIN
    }
}

enum class MasteryStatus(val label: String, val weight: Float) {
    NOT_STARTED("Not started", 0f),
    LEARNING("Learning", 0.35f),
    NEEDS_REVISION("Needs revision", 0.55f),
    UNDERSTOOD("Understood", 0.8f),
    MASTERED("Mastered", 1f);

    companion object {
        fun fromRaw(raw: String): MasteryStatus = entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class BlockType(val label: String) {
    STUDY("Study"),
    BREAK("Break"),
    MOCK_TEST("Mock Test"),
    REVISION("Revision");

    companion object {
        fun fromRaw(raw: String): BlockType = entries.firstOrNull { it.name == raw } ?: STUDY
    }
}

enum class Difficulty(val label: String) {
    FOUNDATION("Foundation"),
    STANDARD("Standard"),
    CHALLENGING("Challenging");

    companion object {
        fun fromRaw(raw: String): Difficulty = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class QuestionType(val label: String) {
    MCQ("MCQ"),
    NUMERICAL("Numerical"),
    MIXED("Mixed");

    companion object {
        fun fromRaw(raw: String): QuestionType = entries.firstOrNull { it.name == raw } ?: MCQ
    }
}

enum class SourceType(val badge: String) {
    AI_GENERATED("AI-Generated Practice"),
    USER_ADDED("User Added"),
    VERIFIED("Verified Entry");

    companion object {
        fun fromRaw(raw: String): SourceType = entries.firstOrNull { it.name == raw } ?: USER_ADDED
    }
}

enum class CardType(val label: String) {
    FORMULA("Formula"),
    DEFINITION("Definition"),
    CONCEPT("Concept"),
    MISTAKE("Mistake");

    companion object {
        fun fromRaw(raw: String): CardType = entries.firstOrNull { it.name == raw } ?: CONCEPT
    }
}

enum class MistakeCategory(val label: String) {
    INCORRECT("Incorrect"),
    GUESSED("Guessed"),
    UNSOLVED("Unsolved"),
    CONCEPTUAL("Conceptual"),
    FORMULA("Formula Mistake");

    companion object {
        fun fromRaw(raw: String): MistakeCategory = entries.firstOrNull { it.name == raw } ?: INCORRECT
    }
}

enum class ExplanationLevel(val label: String, val instruction: String) {
    BEGINNER("Beginner", "Explain gently from fundamentals with simple everyday analogies and clear definitions."),
    HSC_BOARD("HSC Board", "Match Maharashtra State Board Class 12 HSC textbook presentation with clean derivations, proper units, and step marks."),
    JEE_MAIN("JEE Main", "Focus on conceptual precision, formula selection, calculation speed, and common JEE Main traps."),
    JEE_ADVANCED("JEE Advanced", "Provide rigorous first-principles derivations, boundary cases, multi-concept synthesis, and JEE Advanced level depth.");

    companion object {
        fun fromRaw(raw: String): ExplanationLevel = entries.firstOrNull { it.name == raw } ?: JEE_MAIN
    }
}

enum class ReasoningMode(val label: String, val subtitle: String) {
    FAST("Fast", "Flash-Lite quick replies"),
    STANDARD("Standard", "Hydrogen balanced tutor"),
    DEEP_THINK("Deep Think", "High-thinking derivations");

    companion object {
        fun fromRaw(raw: String): ReasoningMode = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val displayName: String = "Student",
    val targetExams: List<String> = listOf(ExamMode.JEE_MAIN.name, ExamMode.HSC_BOARD.name),
    val examDates: Map<String, String> = emptyMap(),
    val dailyTargetHours: Double = 6.0,
    val breakMinutes: Long = 15L,
    val onboardingDone: Boolean = false,
    val darkThemeEnabled: Boolean = true,
    val streakDays: Long = 0L,
    val lastActiveDate: String = "",
    val starterSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val colorHex: String = "#38BDF8",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Chapter(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val title: String = "",
    val examTags: List<String> = emptyList(),
    val estimatedHours: Double = 4.0,
    val completedHours: Double = 0.0,
    val masteryStatus: String = MasteryStatus.NOT_STARTED.name,
    val intervalDays: Long = 0L,
    val nextRevisionDate: String = "",
    val sortOrder: Long = 0L,
    val starterData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): MasteryStatus = MasteryStatus.fromRaw(masteryStatus)
}

@Keep
@IgnoreExtraProperties
data class Formula(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterId: String = "",
    val chapterName: String = "",
    val topic: String = "",
    val title: String = "",
    val expression: String = "",
    val variables: String = "",
    val units: String = "",
    val relatedConcepts: String = "",
    val exampleApplication: String = "",
    val bookmarked: Boolean = false,
    val sourceLabel: String = "Core Curriculum",
    val nextRevisionDate: String = "",
    val starterData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyBlock(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val startMinute: Long = 480L,
    val durationMinutes: Long = 60L,
    val blockType: String = BlockType.STUDY.name,
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterId: String = "",
    val title: String = "",
    val targetGoal: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): BlockType = BlockType.fromRaw(blockType)
}

@Keep
@IgnoreExtraProperties
data class PracticeTest(
    @DocumentId val id: String = "",
    val examMode: String = ExamMode.JEE_MAIN.name,
    val title: String = "",
    val subjectName: String = "",
    val chapterName: String = "",
    val difficulty: String = Difficulty.STANDARD.name,
    val questionType: String = QuestionType.MCQ.name,
    val sourceType: String = SourceType.AI_GENERATED.name,
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val incorrectCount: Long = 0L,
    val unattemptedCount: Long = 0L,
    val score: Double = 0.0,
    val maxScore: Double = 1.0,
    val accuracyPercent: Double = 0.0,
    val timeSpentSeconds: Long = 0L,
    val dateKey: String = "",
    val topicSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun examEnum(): ExamMode = ExamMode.fromRaw(examMode)
    fun sourceEnum(): SourceType = SourceType.fromRaw(sourceType)
}

@Keep
@IgnoreExtraProperties
data class Flashcard(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterName: String = "",
    val cardType: String = CardType.CONCEPT.name,
    val front: String = "",
    val back: String = "",
    val easeFactor: Double = 2.5,
    val intervalDays: Long = 1L,
    val repetitions: Long = 0L,
    val nextReviewDate: String = "",
    val starterData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): CardType = CardType.fromRaw(cardType)
}

@Keep
@IgnoreExtraProperties
data class MistakeEntry(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val chapterName: String = "",
    val category: String = MistakeCategory.INCORRECT.name,
    val promptSummary: String = "",
    val correctApproach: String = "",
    val reflectionNote: String = "",
    val nextRevisionDate: String = "",
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MistakeCategory = MistakeCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class AiThread(
    @DocumentId val id: String = "",
    val title: String = "New Tutor Session",
    val explanationLevel: String = ExplanationLevel.JEE_MAIN.name,
    val reasoningMode: String = ReasoningMode.STANDARD.name,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val role: String = "USER",
    val text: String = "",
    val attachmentLabel: String = "",
    val groundingUrls: List<String> = emptyList(),
    val modelBadge: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Transient in-memory Practice Arena question model
data class PracticeQuestion(
    val id: String,
    val topic: String,
    val questionText: String,
    val isNumerical: Boolean,
    val options: List<String> = emptyList(),
    val correctOptionIndex: Int = -1,
    val numericalAnswer: String = "",
    val explanation: String,
    val sourceType: SourceType = SourceType.AI_GENERATED
)
