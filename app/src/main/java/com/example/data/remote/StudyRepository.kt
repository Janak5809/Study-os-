package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.model.Chapter
import com.example.data.model.ExplanationLevel
import com.example.data.model.Flashcard
import com.example.data.model.Formula
import com.example.data.model.MasteryStatus
import com.example.data.model.MistakeCategory
import com.example.data.model.MistakeEntry
import com.example.data.model.PracticeTest
import com.example.data.model.ReasoningMode
import com.example.data.model.StudyBlock
import com.example.data.model.Subject
import com.example.data.model.UserProfile
import com.example.domain.DateUtils
import com.example.domain.RevisionEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to access StudyOS data.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>,
        queryBuilder: (Query) -> Query = { it }
    ): Flow<List<T>> = flow {
        require(uid.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$uid/$collectionName"
        val query = queryBuilder(userDoc(uid).collection(collectionName))
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID cannot be blank" }
        val path = "users/$uid/profile/main"
        emitAll(
            userDoc(uid).collection("profile").document("main")
                .snapshots()
                .map { doc ->
                    if (doc.exists()) {
                        doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSubjects(uid: String): Flow<List<Subject>> =
        observeCollection(uid, "subjects", Subject::class.java)

    fun observeChapters(uid: String): Flow<List<Chapter>> =
        observeCollection(uid, "chapters", Chapter::class.java)

    fun observeFormulas(uid: String): Flow<List<Formula>> =
        observeCollection(uid, "formulas", Formula::class.java)

    fun observeStudyBlocks(uid: String): Flow<List<StudyBlock>> =
        observeCollection(uid, "studyBlocks", StudyBlock::class.java)

    fun observePracticeTests(uid: String): Flow<List<PracticeTest>> =
        observeCollection(uid, "practiceTests", PracticeTest::class.java)

    fun observeFlashcards(uid: String): Flow<List<Flashcard>> =
        observeCollection(uid, "flashcards", Flashcard::class.java)

    fun observeMistakes(uid: String): Flow<List<MistakeEntry>> =
        observeCollection(uid, "mistakes", MistakeEntry::class.java)

    fun observeAiThreads(uid: String): Flow<List<AiThread>> =
        observeCollection(uid, "aiThreads", AiThread::class.java)

    fun observeAiMessages(uid: String, threadId: String): Flow<List<AiMessage>> = flow {
        require(uid.isNotBlank() && threadId.isNotBlank()) { "User ID and Thread ID required" }
        val path = "users/$uid/aiThreads/$threadId/messages"
        emitAll(
            userDoc(uid).collection("aiThreads").document(threadId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // ---- Profile & Onboarding ----

    suspend fun saveProfile(profile: UserProfile, isCreate: Boolean): Result<Unit> {
        var path = "users/unknown/profile/main"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("profile").document("main")
            path = ref.path
            val safeName = profile.displayName.trim().take(80).ifBlank { "Student" }
            val safeExams = profile.targetExams.take(4).ifEmpty { listOf("JEE_MAIN") }
            val safeDates = profile.examDates.entries.take(4).associate { it.key to it.value }
            val safeHours = profile.dailyTargetHours.coerceIn(0.5, 16.0)
            val safeBreak = profile.breakMinutes.coerceIn(5L, 60L)

            if (isCreate) {
                ref.set(
                    mapOf(
                        "displayName" to safeName,
                        "targetExams" to safeExams,
                        "examDates" to safeDates,
                        "dailyTargetHours" to safeHours,
                        "breakMinutes" to safeBreak,
                        "onboardingDone" to profile.onboardingDone,
                        "darkThemeEnabled" to profile.darkThemeEnabled,
                        "streakDays" to profile.streakDays.coerceAtLeast(0L),
                        "lastActiveDate" to profile.lastActiveDate.take(20),
                        "starterSeeded" to profile.starterSeeded,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to safeName,
                        "targetExams" to safeExams,
                        "examDates" to safeDates,
                        "dailyTargetHours" to safeHours,
                        "breakMinutes" to safeBreak,
                        "onboardingDone" to profile.onboardingDone,
                        "darkThemeEnabled" to profile.darkThemeEnabled,
                        "streakDays" to profile.streakDays.coerceAtLeast(0L),
                        "lastActiveDate" to profile.lastActiveDate.take(20),
                        "starterSeeded" to profile.starterSeeded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTheme(darkEnabled: Boolean): Result<Unit> {
        var path = "users/unknown/profile/main"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("profile").document("main")
            path = ref.path
            ref.update(mapOf("darkThemeEnabled" to darkEnabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterCurriculum(): Result<Unit> {
        var path = "users/unknown/starterBatch"
        return try {
            val uid = requireUserId()
            path = "users/$uid/starterBatch"
            val batch = db.batch()
            val ts = FieldValue.serverTimestamp()

            StarterCurriculum.subjects.forEach { (id, s) ->
                batch.set(
                    userDoc(uid).collection("subjects").document(id),
                    mapOf(
                        "name" to s.name,
                        "code" to s.code,
                        "colorHex" to s.colorHex,
                        "sortOrder" to s.sortOrder,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            StarterCurriculum.chapters().forEach { (id, ch) ->
                batch.set(
                    userDoc(uid).collection("chapters").document(id),
                    mapOf(
                        "subjectId" to ch.subjectId,
                        "subjectName" to ch.subjectName,
                        "title" to ch.title,
                        "examTags" to ch.examTags,
                        "estimatedHours" to ch.estimatedHours,
                        "completedHours" to ch.completedHours,
                        "masteryStatus" to ch.masteryStatus,
                        "intervalDays" to ch.intervalDays,
                        "nextRevisionDate" to ch.nextRevisionDate,
                        "sortOrder" to ch.sortOrder,
                        "starterData" to true,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            StarterCurriculum.formulas().forEach { (id, f) ->
                batch.set(
                    userDoc(uid).collection("formulas").document(id),
                    mapOf(
                        "subjectId" to f.subjectId,
                        "subjectName" to f.subjectName,
                        "chapterId" to f.chapterId,
                        "chapterName" to f.chapterName,
                        "topic" to f.topic,
                        "title" to f.title,
                        "expression" to f.expression,
                        "variables" to f.variables,
                        "units" to f.units,
                        "relatedConcepts" to f.relatedConcepts,
                        "exampleApplication" to f.exampleApplication,
                        "bookmarked" to f.bookmarked,
                        "sourceLabel" to f.sourceLabel,
                        "nextRevisionDate" to f.nextRevisionDate,
                        "starterData" to true,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            StarterCurriculum.flashcards().forEach { (id, c) ->
                batch.set(
                    userDoc(uid).collection("flashcards").document(id),
                    mapOf(
                        "subjectId" to c.subjectId,
                        "subjectName" to c.subjectName,
                        "chapterName" to c.chapterName,
                        "cardType" to c.cardType,
                        "front" to c.front,
                        "back" to c.back,
                        "easeFactor" to c.easeFactor,
                        "intervalDays" to c.intervalDays,
                        "repetitions" to c.repetitions,
                        "nextReviewDate" to c.nextReviewDate,
                        "starterData" to true,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---- Subjects & Chapters ----

    suspend fun addSubject(name: String, code: String, colorHex: String, sortOrder: Long): Result<Unit> =
        safeCreate("subjects") {
            mapOf(
                "name" to name.trim().take(60),
                "code" to code.trim().uppercase().take(16).ifBlank { "SUB" },
                "colorHex" to colorHex.take(10),
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

    suspend fun addChapter(chapter: Chapter): Result<Unit> = safeCreate("chapters") {
        mapOf(
            "subjectId" to chapter.subjectId.take(128).ifBlank { "custom" },
            "subjectName" to chapter.subjectName.trim().take(60),
            "title" to chapter.title.trim().take(120),
            "examTags" to chapter.examTags.take(6),
            "estimatedHours" to chapter.estimatedHours.coerceIn(0.25, 200.0),
            "completedHours" to chapter.completedHours.coerceIn(0.0, 200.0),
            "masteryStatus" to chapter.masteryStatus,
            "intervalDays" to chapter.intervalDays.coerceIn(0L, 365L),
            "nextRevisionDate" to chapter.nextRevisionDate.take(20),
            "sortOrder" to chapter.sortOrder.coerceIn(0L, 2000L),
            "starterData" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun updateChapterMastery(chapter: Chapter, status: MasteryStatus): Result<Unit> {
        val (days, nextDate) = RevisionEngine.nextDateForMastery(status)
        val completedHrs = (chapter.estimatedHours * status.weight).coerceIn(0.0, chapter.estimatedHours)
        return safeUpdate("chapters", chapter.id) {
            mapOf(
                "masteryStatus" to status.name,
                "completedHours" to completedHrs,
                "intervalDays" to days.toLong(),
                "nextRevisionDate" to nextDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }

    suspend fun deleteChapter(id: String): Result<Unit> = safeDelete("chapters", id)

    // ---- Formulas ----

    suspend fun addFormula(f: Formula): Result<Unit> = safeCreate("formulas") {
        mapOf(
            "subjectId" to f.subjectId.take(128).ifBlank { "custom" },
            "subjectName" to f.subjectName.trim().take(60),
            "chapterId" to f.chapterId.take(128),
            "chapterName" to f.chapterName.trim().take(120),
            "topic" to f.topic.trim().take(120),
            "title" to f.title.trim().take(120),
            "expression" to f.expression.trim().take(500),
            "variables" to f.variables.trim().take(1000),
            "units" to f.units.trim().take(200),
            "relatedConcepts" to f.relatedConcepts.trim().take(600),
            "exampleApplication" to f.exampleApplication.trim().take(1200),
            "bookmarked" to f.bookmarked,
            "sourceLabel" to f.sourceLabel.trim().take(40).ifBlank { "User Added" },
            "nextRevisionDate" to f.nextRevisionDate.take(20),
            "starterData" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun toggleFormulaBookmark(formulaId: String, bookmarked: Boolean): Result<Unit> =
        safeUpdate("formulas", formulaId) {
            mapOf("bookmarked" to bookmarked, "updatedAt" to FieldValue.serverTimestamp())
        }

    suspend fun scheduleFormulaRevision(formulaId: String, dateKey: String): Result<Unit> =
        safeUpdate("formulas", formulaId) {
            mapOf("nextRevisionDate" to dateKey.take(20), "updatedAt" to FieldValue.serverTimestamp())
        }

    suspend fun deleteFormula(id: String): Result<Unit> = safeDelete("formulas", id)

    // ---- Study Planner Blocks ----

    suspend fun addStudyBlock(block: StudyBlock): Result<Unit> = safeCreate("studyBlocks") {
        mapOf(
            "dateKey" to block.dateKey.ifBlank { DateUtils.todayKey() },
            "startMinute" to block.startMinute.coerceIn(0L, 1439L),
            "durationMinutes" to block.durationMinutes.coerceIn(5L, 360L),
            "blockType" to block.blockType,
            "subjectId" to block.subjectId.take(128),
            "subjectName" to block.subjectName.trim().take(60),
            "chapterId" to block.chapterId.take(128),
            "title" to block.title.trim().take(140),
            "targetGoal" to block.targetGoal.trim().take(300),
            "completed" to block.completed,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun addStudyBlocksBatch(blocks: List<StudyBlock>): Result<Unit> {
        var path = "users/unknown/studyBlocks"
        return try {
            val uid = requireUserId()
            path = "users/$uid/studyBlocks"
            val batch = db.batch()
            val ts = FieldValue.serverTimestamp()
            blocks.forEach { block ->
                val ref = userDoc(uid).collection("studyBlocks").document()
                batch.set(
                    ref,
                    mapOf(
                        "dateKey" to block.dateKey.ifBlank { DateUtils.todayKey() },
                        "startMinute" to block.startMinute.coerceIn(0L, 1439L),
                        "durationMinutes" to block.durationMinutes.coerceIn(5L, 360L),
                        "blockType" to block.blockType,
                        "subjectId" to block.subjectId.take(128),
                        "subjectName" to block.subjectName.trim().take(60),
                        "chapterId" to block.chapterId.take(128),
                        "title" to block.title.trim().take(140),
                        "targetGoal" to block.targetGoal.trim().take(300),
                        "completed" to false,
                        "createdAt" to ts,
                        "updatedAt" to ts
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyBlockComplete(blockId: String, completed: Boolean): Result<Unit> =
        safeUpdate("studyBlocks", blockId) {
            mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())
        }

    suspend fun deleteStudyBlock(blockId: String): Result<Unit> = safeDelete("studyBlocks", blockId)

    // ---- Practice Tests ----

    suspend fun savePracticeTest(test: PracticeTest): Result<Unit> = safeCreate("practiceTests") {
        mapOf(
            "examMode" to test.examMode,
            "title" to test.title.trim().take(140),
            "subjectName" to test.subjectName.trim().take(60),
            "chapterName" to test.chapterName.trim().take(120),
            "difficulty" to test.difficulty,
            "questionType" to test.questionType,
            "sourceType" to test.sourceType,
            "totalQuestions" to test.totalQuestions.coerceIn(1L, 200L),
            "correctCount" to test.correctCount.coerceIn(0L, 200L),
            "incorrectCount" to test.incorrectCount.coerceIn(0L, 200L),
            "unattemptedCount" to test.unattemptedCount.coerceIn(0L, 200L),
            "score" to test.score.coerceIn(-1000.0, 2000.0),
            "maxScore" to test.maxScore.coerceIn(1.0, 2000.0),
            "accuracyPercent" to test.accuracyPercent.coerceIn(0.0, 100.0),
            "timeSpentSeconds" to test.timeSpentSeconds.coerceIn(0L, 86400L),
            "dateKey" to test.dateKey.ifBlank { DateUtils.todayKey() },
            "topicSummary" to test.topicSummary.trim().take(600),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    // ---- Flashcards ----

    suspend fun addFlashcard(card: Flashcard): Result<Unit> = safeCreate("flashcards") {
        mapOf(
            "subjectId" to card.subjectId.take(128),
            "subjectName" to card.subjectName.trim().take(60),
            "chapterName" to card.chapterName.trim().take(120),
            "cardType" to card.cardType,
            "front" to card.front.trim().take(600),
            "back" to card.back.trim().take(1500),
            "easeFactor" to card.easeFactor.coerceIn(1.3, 3.5),
            "intervalDays" to card.intervalDays.coerceIn(0L, 365L),
            "repetitions" to card.repetitions.coerceIn(0L, 500L),
            "nextReviewDate" to card.nextReviewDate.ifBlank { DateUtils.todayKey() },
            "starterData" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun updateFlashcardReview(
        cardId: String,
        easeFactor: Double,
        intervalDays: Int,
        repetitions: Int,
        nextReviewDate: String
    ): Result<Unit> = safeUpdate("flashcards", cardId) {
        mapOf(
            "easeFactor" to easeFactor.coerceIn(1.3, 3.5),
            "intervalDays" to intervalDays.toLong().coerceIn(0L, 365L),
            "repetitions" to repetitions.toLong().coerceIn(0L, 500L),
            "nextReviewDate" to nextReviewDate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun deleteFlashcard(cardId: String): Result<Unit> = safeDelete("flashcards", cardId)

    // ---- Mistake Notebook ----

    suspend fun addMistake(entry: MistakeEntry): Result<Unit> = safeCreate("mistakes") {
        mapOf(
            "subjectId" to entry.subjectId.take(128),
            "subjectName" to entry.subjectName.trim().take(60),
            "chapterName" to entry.chapterName.trim().take(120),
            "category" to MistakeCategory.fromRaw(entry.category).name,
            "promptSummary" to entry.promptSummary.trim().take(800),
            "correctApproach" to entry.correctApproach.trim().take(1500),
            "reflectionNote" to entry.reflectionNote.trim().take(800),
            "nextRevisionDate" to entry.nextRevisionDate.ifBlank { DateUtils.dateKeyOffset(1) },
            "resolved" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun updateMistakeStatus(id: String, resolved: Boolean, nextRevisionDate: String): Result<Unit> =
        safeUpdate("mistakes", id) {
            mapOf(
                "resolved" to resolved,
                "nextRevisionDate" to nextRevisionDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

    suspend fun deleteMistake(id: String): Result<Unit> = safeDelete("mistakes", id)

    // ---- AI Tutor Threads & Messages ----

    suspend fun createAiThread(
        title: String,
        level: ExplanationLevel,
        mode: ReasoningMode
    ): Result<String> {
        var path = "users/unknown/aiThreads"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("aiThreads").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(120).ifBlank { "New Tutor Session" },
                    "explanationLevel" to level.name,
                    "reasoningMode" to mode.name,
                    "messageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendAiMessage(
        threadId: String,
        role: String,
        text: String,
        attachmentLabel: String = "",
        groundingUrls: List<String> = emptyList(),
        modelBadge: String = "",
        newThreadTitle: String? = null
    ): Result<Unit> {
        var path = "users/unknown/aiThreads/$threadId/messages"
        return try {
            val uid = requireUserId()
            val threadRef = userDoc(uid).collection("aiThreads").document(threadId)
            val msgRef = threadRef.collection("messages").document()
            path = msgRef.path
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "role" to if (role == "MODEL") "MODEL" else "USER",
                    "text" to text.trim().take(16000).ifBlank { "(empty)" },
                    "attachmentLabel" to attachmentLabel.take(160),
                    "groundingUrls" to groundingUrls.take(10),
                    "modelBadge" to modelBadge.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val threadUpdates = mutableMapOf<String, Any>(
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!newThreadTitle.isNullOrBlank()) {
                threadUpdates["title"] = newThreadTitle.trim().take(120)
            }
            batch.update(threadRef, threadUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAiThreadSettings(
        threadId: String,
        level: ExplanationLevel,
        mode: ReasoningMode
    ): Result<Unit> = safeUpdate("aiThreads", threadId) {
        mapOf(
            "explanationLevel" to level.name,
            "reasoningMode" to mode.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    suspend fun deleteAiThread(threadId: String): Result<Unit> = safeDelete("aiThreads", threadId)

    // ---- Generic Safe Helpers ----

    private suspend fun safeCreate(collection: String, payloadBuilder: () -> Map<String, Any>): Result<Unit> {
        var path = "users/unknown/$collection"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection(collection).document()
            path = ref.path
            ref.set(payloadBuilder()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun safeUpdate(collection: String, docId: String, payloadBuilder: () -> Map<String, Any>): Result<Unit> {
        var path = "users/unknown/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = userDoc(uid).collection(collection).document(docId)
            path = ref.path
            ref.update(payloadBuilder()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun safeDelete(collection: String, docId: String): Result<Unit> {
        var path = "users/unknown/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val ref = userDoc(uid).collection(collection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
