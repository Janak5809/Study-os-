package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.Difficulty
import com.example.data.model.ExamMode
import com.example.data.model.ExplanationLevel
import com.example.data.model.PracticeQuestion
import com.example.data.model.QuestionType
import com.example.data.model.ReasoningMode
import com.example.data.model.SourceType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiTutorService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINK_TIMEOUT_MS = 55_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class TutorReplyResult(
    val text: String,
    val modelBadge: String,
    val groundingUrls: List<String>
)

enum class DiagramResolution(val label: String, val size: ImageSize) {
    RES_1K("1K", ImageSize.SIZE_1K),
    RES_2K("2K", ImageSize.SIZE_2K),
    RES_4K("4K", ImageSize.SIZE_4K)
}

enum class DiagramAspect(val label: String, val ratio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT("3:4", AspectRatio.PORTRAIT_3x4)
}

class GeminiTutorService {

    private fun buildSystemPrompt(level: ExplanationLevel): Content = content {
        text(
            """
            You are StudyOS Tutor, an expert academic mentor for Indian Class 12 students preparing for JEE Main, JEE Advanced, MHT-CET, and Maharashtra HSC Board examinations in Physics, Chemistry, and Mathematics.
            Explanation level: ${level.label} — ${level.instruction}
            Strict accuracy rules:
            - Prioritize mathematical and scientific correctness above all.
            - NEVER fabricate formulas, textbook page references, or claim a question is a historical previous-year question (PYQ).
            - If uncertain, state clearly what assumptions are needed.
            - Use clean Unicode mathematical notation (ε₀, π, √, ∫, ∑, ², ³, θ, Δ, →) and clear step-by-step numbered derivations.
            - When solving numericals, list Given → Formula → Substitution → Final Answer with SI units.
            """.trimIndent()
        )
    }

    private fun createChatModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        level: ExplanationLevel,
        enableSearch: Boolean
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = buildSystemPrompt(level),
            tools = if (enableSearch) listOf(Tool.googleSearch()) else null
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun streamTutorReply(
        history: List<Content>,
        userText: String,
        attachedBitmap: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        attachedPdfName: String? = null,
        level: ExplanationLevel,
        mode: ReasoningMode,
        enableSearch: Boolean,
        onChunk: (String) -> Unit
    ): TutorReplyResult {
        val primaryName = if (mode == ReasoningMode.FAST) "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
        val primaryThinking = when (mode) {
            ReasoningMode.FAST -> ThinkingLevel.MINIMAL
            ReasoningMode.STANDARD -> ThinkingLevel.LOW
            ReasoningMode.DEEP_THINK -> ThinkingLevel.HIGH
        }
        val primaryTimeout = if (mode == ReasoningMode.DEEP_THINK) DEEP_THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        val primaryModel = createChatModel(primaryName, primaryThinking, level, enableSearch)
        val fallbackModel = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, level, enableSearch = false)

        val incomingContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            if (attachedPdfBytes != null) {
                inlineData(attachedPdfBytes, "application/pdf")
                text("Attached PDF reference: ${attachedPdfName ?: "study_notes.pdf"}")
            }
            text(userText)
        }

        suspend fun execute(model: GenerativeModel, badge: String): TutorReplyResult {
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            val urls = linkedSetOf<String>()
            chat.sendMessageStream(incomingContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    gChunk.web?.uri?.takeIf { it.isNotBlank() }?.let { urls.add(it) }
                }
            }
            val resultText = buffer.toString().trim()
            if (resultText.isEmpty()) {
                throw IllegalStateException("The tutor returned an empty response. Please try again.")
            }
            return TutorReplyResult(resultText, badge, urls.take(6))
        }

        val badgePrimary = buildString {
            append(if (mode == ReasoningMode.FAST) "Flash-Lite" else "Hydrogen")
            if (mode == ReasoningMode.DEEP_THINK) append(" · High Think")
            if (enableSearch) append(" · Search")
        }

        return try {
            withTimeout(primaryTimeout) { execute(primaryModel, badgePrimary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (mode == ReasoningMode.FAST) throw e
            Log.w(TAG, "Primary tutor timed out; falling back to Flash-Lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallbackModel, "Flash-Lite (Fallback)") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (mode == ReasoningMode.FAST || !isTransientFailure(e)) throw e
            Log.w(TAG, "Primary tutor transient error; falling back to Flash-Lite", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallbackModel, "Flash-Lite (Fallback)") }
        }
    }

    suspend fun generatePracticeQuiz(
        examMode: ExamMode,
        subjectName: String,
        chapterName: String,
        difficulty: Difficulty,
        questionType: QuestionType,
        count: Int
    ): List<PracticeQuestion> {
        val safeCount = count.coerceIn(3, 10)
        val quizSchema = Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "topic" to Schema.string(description = "Specific sub-topic"),
                            "questionText" to Schema.string(description = "Clear original practice question statement"),
                            "isNumerical" to Schema.boolean(description = "True if numerical value question, false if 4-option MCQ"),
                            "options" to Schema.array(items = Schema.string(), description = "Exactly 4 choices for MCQ, empty list for numerical"),
                            "correctOptionIndex" to Schema.integer(description = "0..3 index for MCQ, -1 for numerical"),
                            "numericalAnswer" to Schema.string(description = "Exact numeric string for numerical questions, empty for MCQ"),
                            "explanation" to Schema.string(description = "Step-by-step verified solution with formula and units")
                        )
                    ),
                    description = "Generated original practice questions"
                )
            )
        )

        fun createQuizModel(modelName: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content {
                text(
                    "You are an expert Indian Class 12 exam question author. Create ORIGINAL, mathematically verified practice questions. NEVER claim they are historical PYQs. Ensure every MCQ has exactly 4 distinct options and 1 unambiguously correct option. Verify all arithmetic before returning."
                )
            }
        )

        val prompt = """
            Generate exactly $safeCount original practice questions.
            Exam mode: ${examMode.label}
            Subject: $subjectName
            Chapter/Topic: ${chapterName.ifBlank { "Mixed Core Class 12 Topics" }}
            Difficulty: ${difficulty.label}
            Question format: ${questionType.label}
            If format is MCQ, set isNumerical=false for all. If NUMERICAL, set isNumerical=true with clean numeric answers. If MIXED, mix both.
        """.trimIndent()

        suspend fun run(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            return buffer.toString()
        }

        val jsonText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                run(createQuizModel("gemini-4-hydrogen", ThinkingLevel.LOW))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                run(createQuizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            withTimeout(FALLBACK_TIMEOUT_MS) {
                run(createQuizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL))
            }
        }

        if (jsonText.isBlank()) throw IllegalStateException("Quiz generator returned empty output.")

        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("questions")
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            val optsArr = obj.optJSONArray("options")
            val opts = if (optsArr != null) {
                (0 until optsArr.length()).map { optsArr.getString(it) }
            } else emptyList()
            PracticeQuestion(
                id = UUID.randomUUID().toString(),
                topic = obj.optString("topic", chapterName.ifBlank { subjectName }),
                questionText = obj.getString("questionText"),
                isNumerical = obj.optBoolean("isNumerical", false),
                options = opts,
                correctOptionIndex = obj.optInt("correctOptionIndex", 0),
                numericalAnswer = obj.optString("numericalAnswer", ""),
                explanation = obj.optString("explanation", "Solution unavailable."),
                sourceType = SourceType.AI_GENERATED
            )
        }
    }

    suspend fun generateDiagram(
        promptText: String,
        resolution: DiagramResolution,
        aspect: DiagramAspect
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspect.ratio)
                .setImageSize(resolution.size)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        val enrichedPrompt = """
            Clean, accurate educational scientific diagram on a crisp dark obsidian #07090F blueprint background with luminous electric cyan #00E5FF, emerald #34D399, and white vector-style lines and neat readable labels: $promptText
        """.trimIndent()

        val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = model.generateContent(enrichedPrompt)
            response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
        return bitmap ?: throw IllegalStateException("No diagram image was returned by the model.")
    }
}
