package com.example.domain

import com.example.data.model.BlockType
import com.example.data.model.Chapter
import com.example.data.model.ExamMode
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEntry
import com.example.data.model.PracticeTest
import com.example.data.model.StudyBlock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DateUtils {
    private val isoFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = isoFormat.format(Calendar.getInstance().time)

    fun dateKeyOffset(daysOffset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return isoFormat.format(cal.time)
    }

    fun shortDayLabel(dateKey: String): String {
        return try {
            val d = isoFormat.parse(dateKey) ?: return dateKey.takeLast(2)
            SimpleDateFormat("EEE", Locale.US).format(d)
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }

    fun daysUntil(dateKey: String): Long? {
        if (dateKey.isBlank()) return null
        return try {
            val target = isoFormat.parse(dateKey) ?: return null
            val today = isoFormat.parse(todayKey()) ?: return null
            TimeUnit.MILLISECONDS.toDays(target.time - today.time)
        } catch (_: Exception) {
            null
        }
    }

    fun formatMinuteOfDay(minute: Int): String {
        val clamped = minute.coerceIn(0, 1439)
        val hour24 = clamped / 60
        val min = clamped % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, min, amPm)
    }

    fun isDueOrOverdue(dateKey: String, today: String = todayKey()): Boolean {
        if (dateKey.isBlank()) return false
        return dateKey <= today
    }
}

data class SchedulePlanResult(
    val blocks: List<StudyBlock>,
    val capacityWarning: String? = null,
    val totalPlannedMinutes: Int
)

object PlannerEngine {
    /**
     * Generates a realistic daily schedule respecting daily capacity, mandatory breaks,
     * and nearest exam countdown. Never outputs impossible workloads exceeding the user's limit.
     */
    fun generateRealisticSchedule(
        dateKey: String,
        chapters: List<Chapter>,
        dueMistakes: List<MistakeEntry>,
        dailyTargetHours: Double,
        breakMinutes: Int,
        examDates: Map<String, String>,
        startMinute: Int = 8 * 60
    ): SchedulePlanResult {
        val maxStudyMinutes = (dailyTargetHours.coerceIn(0.5, 14.0) * 60).roundToInt()
        val safeBreak = breakMinutes.coerceIn(5, 45)
        val remainingHours = chapters.sumOf { (it.estimatedHours - it.completedHours).coerceAtLeast(0.0) }
        val nearestDays = examDates.values.mapNotNull { DateUtils.daysUntil(it) }.filter { it > 0 }.minOrNull()

        val capacityWarning = if (nearestDays != null && remainingHours > 0.0) {
            val requiredDailyHours = remainingHours / nearestDays.toDouble()
            if (requiredDailyHours > dailyTargetHours * 1.05) {
                String.format(
                    Locale.US,
                    "Remaining syllabus (%.1fh) needs ~%.1fh/day before your nearest exam (%dd). Keeping today realistic at %.1fh — consider prioritizing high-weight chapters.",
                    remainingHours,
                    requiredDailyHours,
                    nearestDays,
                    dailyTargetHours
                )
            } else null
        } else null

        val prioritized = chapters
            .filter { it.statusEnum() != MasteryStatus.MASTERED }
            .sortedWith(
                compareBy<Chapter>(
                    { if (it.statusEnum() == MasteryStatus.NEEDS_REVISION) 0 else if (it.statusEnum() == MasteryStatus.LEARNING) 1 else 2 },
                    { (it.completedHours - it.estimatedHours) }
                )
            )

        val blocks = mutableListOf<StudyBlock>()
        var cursor = startMinute.coerceIn(360, 1200)
        var studyAccumulated = 0

        // Reserve a short revision slot if mistakes are due
        if (dueMistakes.isNotEmpty() && maxStudyMinutes >= 45) {
            val revDuration = min(45, maxStudyMinutes / 3)
            blocks.add(
                StudyBlock(
                    dateKey = dateKey,
                    startMinute = cursor.toLong(),
                    durationMinutes = revDuration.toLong(),
                    blockType = BlockType.REVISION.name,
                    subjectName = dueMistakes.first().subjectName,
                    title = "Mistake & Concept Revision (${dueMistakes.size} due)",
                    targetGoal = "Clear top pending mistakes before new topics"
                )
            )
            cursor += revDuration
            studyAccumulated += revDuration
            if (studyAccumulated < maxStudyMinutes && prioritized.isNotEmpty()) {
                blocks.add(
                    StudyBlock(
                        dateKey = dateKey,
                        startMinute = cursor.toLong(),
                        durationMinutes = safeBreak.toLong(),
                        blockType = BlockType.BREAK.name,
                        title = "Reset Break",
                        targetGoal = "Hydrate, stretch, step away from screen"
                    )
                )
                cursor += safeBreak
            }
        }

        val sessionUnit = if (maxStudyMinutes <= 120) 45 else 60
        var chapterIdx = 0
        while (studyAccumulated < maxStudyMinutes && cursor + 30 <= 22 * 60 + 30 && chapterIdx < prioritized.size) {
            val ch = prioritized[chapterIdx]
            val slot = min(sessionUnit, maxStudyMinutes - studyAccumulated).coerceAtLeast(30)
            val blockType = if (ch.statusEnum() == MasteryStatus.NEEDS_REVISION || ch.statusEnum() == MasteryStatus.UNDERSTOOD) {
                BlockType.REVISION
            } else {
                BlockType.STUDY
            }
            blocks.add(
                StudyBlock(
                    dateKey = dateKey,
                    startMinute = cursor.toLong(),
                    durationMinutes = slot.toLong(),
                    blockType = blockType.name,
                    subjectId = ch.subjectId,
                    subjectName = ch.subjectName,
                    chapterId = ch.id,
                    title = "${ch.title}",
                    targetGoal = if (blockType == BlockType.REVISION) {
                        "Recall key formulas & solve 8 timed problems"
                    } else {
                        "Build concepts, derive formulas & attempt 5 examples"
                    }
                )
            )
            cursor += slot
            studyAccumulated += slot
            chapterIdx++

            if (studyAccumulated < maxStudyMinutes && chapterIdx < prioritized.size && cursor + safeBreak + 30 <= 22 * 60 + 30) {
                blocks.add(
                    StudyBlock(
                        dateKey = dateKey,
                        startMinute = cursor.toLong(),
                        durationMinutes = safeBreak.toLong(),
                        blockType = BlockType.BREAK.name,
                        title = "Recovery Break",
                        targetGoal = "Short walk & eye rest"
                    )
                )
                cursor += safeBreak
            }
        }

        // If no chapters yet, suggest a starter planning block
        if (blocks.isEmpty()) {
            blocks.add(
                StudyBlock(
                    dateKey = dateKey,
                    startMinute = startMinute.toLong(),
                    durationMinutes = min(45, maxStudyMinutes).toLong(),
                    blockType = BlockType.STUDY.name,
                    title = "Syllabus Setup & Focus Session",
                    targetGoal = "Add chapters in Vault or pick a Practice Arena drill"
                )
            )
            studyAccumulated = min(45, maxStudyMinutes)
        }

        return SchedulePlanResult(
            blocks = blocks,
            capacityWarning = capacityWarning,
            totalPlannedMinutes = studyAccumulated
        )
    }
}

enum class ReviewQuality(val label: String, val score: Int) {
    AGAIN("Again", 1),
    HARD("Hard", 3),
    GOOD("Good", 4),
    EASY("Easy", 5)
}

data class SrsUpdate(
    val easeFactor: Double,
    val intervalDays: Int,
    val repetitions: Int,
    val nextReviewDate: String
)

object RevisionEngine {
    fun scheduleNext(currentEase: Double, currentInterval: Int, currentReps: Int, quality: ReviewQuality): SrsUpdate {
        val q = quality.score
        val newEase = (currentEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))).coerceIn(1.3, 3.5)
        val newReps: Int
        val newInterval: Int

        if (q < 3) {
            newReps = 0
            newInterval = 1
        } else {
            newReps = currentReps + 1
            newInterval = when (newReps) {
                1 -> if (quality == ReviewQuality.EASY) 3 else 1
                2 -> if (quality == ReviewQuality.HARD) 2 else 3
                else -> max(currentInterval + 1, (currentInterval * newEase).roundToInt()).coerceAtMost(90)
            }
        }

        return SrsUpdate(
            easeFactor = (newEase * 100.0).roundToInt() / 100.0,
            intervalDays = newInterval,
            repetitions = newReps,
            nextReviewDate = DateUtils.dateKeyOffset(newInterval)
        )
    }

    fun nextDateForMastery(status: MasteryStatus): Pair<Int, String> {
        val days = when (status) {
            MasteryStatus.NOT_STARTED -> 0
            MasteryStatus.LEARNING -> 1
            MasteryStatus.NEEDS_REVISION -> 1
            MasteryStatus.UNDERSTOOD -> 5
            MasteryStatus.MASTERED -> 14
        }
        return days to DateUtils.dateKeyOffset(days)
    }
}

data class DailyMinutesPoint(
    val dateKey: String,
    val label: String,
    val minutes: Int
)

data class SubjectProgress(
    val subjectName: String,
    val completedFraction: Float,
    val masteredCount: Int,
    val totalCount: Int,
    val hoursDone: Double,
    val hoursTotal: Double
)

data class StudyAnalyticsSnapshot(
    val todayMinutes: Int,
    val totalHoursLogged: Double,
    val weeklyMinutes: List<DailyMinutesPoint>,
    val weeklyConsistencyPercent: Int,
    val subjectProgress: List<SubjectProgress>,
    val overallSyllabusPercent: Int,
    val avgAccuracyPercent: Double,
    val avgSecondsPerQuestion: Int,
    val accuracyTrend: List<Double>,
    val mistakeCategoryCounts: Map<MistakeCategory, Int>,
    val weakTopics: List<Chapter>,
    val strongTopics: List<Chapter>,
    val dueRevisionCount: Int,
    val pendingMistakeCount: Int,
    val recommendations: List<String>
)

object AnalyticsEngine {
    fun compute(
        chapters: List<Chapter>,
        studyBlocks: List<StudyBlock>,
        tests: List<PracticeTest>,
        flashcards: List<Flashcard>,
        mistakes: List<MistakeEntry>,
        formulas: List<Formula>,
        dailyTargetHours: Double
    ): StudyAnalyticsSnapshot {
        val today = DateUtils.todayKey()
        val completedStudyBlocks = studyBlocks.filter { it.completed && it.typeEnum() != BlockType.BREAK }

        val todayMinutes = completedStudyBlocks.filter { it.dateKey == today }.sumOf { it.durationMinutes.toInt() }
        val totalHoursLogged = completedStudyBlocks.sumOf { it.durationMinutes } / 60.0

        val last7Keys = (-6..0).map { DateUtils.dateKeyOffset(it) }
        val weeklyMinutes = last7Keys.map { key ->
            val mins = completedStudyBlocks.filter { it.dateKey == key }.sumOf { it.durationMinutes.toInt() }
            DailyMinutesPoint(key, DateUtils.shortDayLabel(key), mins)
        }
        val activeDays = weeklyMinutes.count { it.minutes >= 20 }
        val weeklyConsistencyPercent = ((activeDays / 7.0) * 100).roundToInt()

        val subjectProgress = chapters.groupBy { it.subjectName.ifBlank { "General" } }.map { (sub, list) ->
            val avgMastery = if (list.isEmpty()) 0f else list.map { it.statusEnum().weight }.average().toFloat()
            SubjectProgress(
                subjectName = sub,
                completedFraction = avgMastery,
                masteredCount = list.count { it.statusEnum() == MasteryStatus.MASTERED },
                totalCount = list.size,
                hoursDone = list.sumOf { it.completedHours },
                hoursTotal = list.sumOf { it.estimatedHours }
            )
        }.sortedBy { it.subjectName }

        val overallSyllabusPercent = if (chapters.isEmpty()) 0 else {
            (chapters.map { it.statusEnum().weight }.average() * 100).roundToInt()
        }

        val sortedTests = tests.sortedBy { it.dateKey }
        val avgAccuracy = if (sortedTests.isEmpty()) 0.0 else sortedTests.map { it.accuracyPercent }.average()
        val totalQs = sortedTests.sumOf { it.correctCount + it.incorrectCount }
        val totalSecs = sortedTests.sumOf { it.timeSpentSeconds }
        val avgSeconds = if (totalQs == 0L) 0 else (totalSecs / totalQs).toInt()
        val accuracyTrend = sortedTests.takeLast(8).map { it.accuracyPercent }

        val unresolvedMistakes = mistakes.filter { !it.resolved }
        val mistakeCategoryCounts = unresolvedMistakes.groupingBy { it.categoryEnum() }.eachCount()

        val weakTopics = chapters
            .filter { it.statusEnum() == MasteryStatus.NEEDS_REVISION || it.statusEnum() == MasteryStatus.LEARNING }
            .sortedBy { it.statusEnum().weight }
            .take(4)

        val strongTopics = chapters
            .filter { it.statusEnum() == MasteryStatus.MASTERED || it.statusEnum() == MasteryStatus.UNDERSTOOD }
            .sortedByDescending { it.statusEnum().weight }
            .take(4)

        val dueCards = flashcards.count { DateUtils.isDueOrOverdue(it.nextReviewDate, today) }
        val dueChapters = chapters.count {
            it.statusEnum() != MasteryStatus.NOT_STARTED && DateUtils.isDueOrOverdue(it.nextRevisionDate, today)
        }
        val dueFormulas = formulas.count { it.nextRevisionDate.isNotBlank() && DateUtils.isDueOrOverdue(it.nextRevisionDate, today) }
        val dueMistakes = unresolvedMistakes.count { DateUtils.isDueOrOverdue(it.nextRevisionDate, today) }
        val dueRevisionCount = dueCards + dueChapters + dueFormulas + dueMistakes

        val recs = buildList {
            if (dueMistakes > 0) {
                add("Clear $dueMistakes overdue mistake${if (dueMistakes == 1) "" else "s"} in your Mistake Notebook before starting new theory.")
            }
            val topMistake = mistakeCategoryCounts.maxByOrNull { it.value }
            if (topMistake != null && topMistake.value >= 2) {
                add("${topMistake.key.label} errors account for ${topMistake.value} open entries — review formulas & slow down on problem setup.")
            }
            if (weakTopics.isNotEmpty()) {
                add("Prioritize ${weakTopics.first().title} (${weakTopics.first().subjectName}) — schedule a 45-min revision block today.")
            }
            if (avgAccuracy in 1.0..65.0) {
                add(String.format(Locale.US, "Recent accuracy is %.0f%% — switch to Foundation/Standard drills before timed mocks.", avgAccuracy))
            } else if (avgAccuracy > 80.0 && sortedTests.isNotEmpty()) {
                add("Strong accuracy above 80% — try Challenging JEE Advanced drills or shorter timers.")
            }
            val todayHours = todayMinutes / 60.0
            if (todayHours < dailyTargetHours * 0.5 && studyBlocks.any { it.dateKey == today && !it.completed }) {
                add(String.format(Locale.US, "You've logged %.1fh of your %.1fh daily goal. Complete your next study block to keep momentum.", todayHours, dailyTargetHours))
            }
            if (isEmpty()) {
                add("Complete a study block or Practice Arena drill to unlock personalized, data-backed recommendations.")
            }
        }

        return StudyAnalyticsSnapshot(
            todayMinutes = todayMinutes,
            totalHoursLogged = totalHoursLogged,
            weeklyMinutes = weeklyMinutes,
            weeklyConsistencyPercent = weeklyConsistencyPercent,
            subjectProgress = subjectProgress,
            overallSyllabusPercent = overallSyllabusPercent,
            avgAccuracyPercent = avgAccuracy,
            avgSecondsPerQuestion = avgSeconds,
            accuracyTrend = accuracyTrend,
            mistakeCategoryCounts = mistakeCategoryCounts,
            weakTopics = weakTopics,
            strongTopics = strongTopics,
            dueRevisionCount = dueRevisionCount,
            pendingMistakeCount = unresolvedMistakes.size,
            recommendations = recs
        )
    }

    fun examLabel(raw: String): String = ExamMode.fromRaw(raw).label
}
