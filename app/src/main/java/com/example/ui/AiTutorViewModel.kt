package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.model.ExplanationLevel
import com.example.data.model.ReasoningMode
import com.example.data.remote.DiagramAspect
import com.example.data.remote.DiagramResolution
import com.example.data.remote.GeminiTutorService
import com.example.data.remote.StudyRepository
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AiTutorViewModel"

sealed interface DiagramUiState {
    data object Idle : DiagramUiState
    data object Loading : DiagramUiState
    data class Success(val bitmap: Bitmap, val prompt: String, val resolution: DiagramResolution) : DiagramUiState
    data class Error(val message: String) : DiagramUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiTutorViewModel(
    private val uid: String,
    private val repository: StudyRepository,
    private val geminiService: GeminiTutorService
) : ViewModel() {

    val threadsState: StateFlow<List<AiThread>> =
        repository.observeAiThreads(uid)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    val messagesState: StateFlow<List<AiMessage>> =
        _activeThreadId.flatMapLatest { threadId ->
            if (threadId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeAiMessages(uid, threadId).catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _explanationLevel = MutableStateFlow(ExplanationLevel.JEE_MAIN)
    val explanationLevel: StateFlow<ExplanationLevel> = _explanationLevel.asStateFlow()

    private val _reasoningMode = MutableStateFlow(ReasoningMode.STANDARD)
    val reasoningMode: StateFlow<ReasoningMode> = _reasoningMode.asStateFlow()

    private val _searchEnabled = MutableStateFlow(false)
    val searchEnabled: StateFlow<Boolean> = _searchEnabled.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _streamingDraft = MutableStateFlow("")
    val streamingDraft: StateFlow<String> = _streamingDraft.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _diagramState = MutableStateFlow<DiagramUiState>(DiagramUiState.Idle)
    val diagramState: StateFlow<DiagramUiState> = _diagramState.asStateFlow()

    fun selectThread(thread: AiThread) {
        _activeThreadId.value = thread.id
        _explanationLevel.value = ExplanationLevel.fromRaw(thread.explanationLevel)
        _reasoningMode.value = ReasoningMode.fromRaw(thread.reasoningMode)
        _chatError.value = null
    }

    fun startNewThread() {
        _activeThreadId.value = null
        _chatError.value = null
        _streamingDraft.value = ""
    }

    fun setExplanationLevel(level: ExplanationLevel) {
        _explanationLevel.value = level
        val tid = _activeThreadId.value ?: return
        viewModelScope.launch { repository.updateAiThreadSettings(tid, level, _reasoningMode.value) }
    }

    fun setReasoningMode(mode: ReasoningMode) {
        _reasoningMode.value = mode
        val tid = _activeThreadId.value ?: return
        viewModelScope.launch { repository.updateAiThreadSettings(tid, _explanationLevel.value, mode) }
    }

    fun setSearchEnabled(enabled: Boolean) {
        _searchEnabled.value = enabled
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            repository.deleteAiThread(threadId)
            if (_activeThreadId.value == threadId) _activeThreadId.value = null
        }
    }

    fun sendMessage(
        text: String,
        attachedBitmap: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        attachedPdfName: String? = null
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachedBitmap == null && attachedPdfBytes == null) return
        if (_isStreaming.value) return

        val promptToSend = trimmed.ifEmpty {
            when {
                attachedPdfBytes != null -> "Summarize this chapter PDF, list key formulas, and suggest 3 practice questions."
                else -> "Solve the question shown in this image step by step with formulas and units."
            }
        }
        val attachmentLabel = when {
            attachedPdfBytes != null -> "PDF: ${attachedPdfName ?: "notes.pdf"}"
            attachedBitmap != null -> "Image attached"
            else -> ""
        }

        val currentLevel = _explanationLevel.value
        val currentMode = _reasoningMode.value
        val useSearch = _searchEnabled.value
        val history = messagesState.value.takeLast(14).map { msg ->
            val role = if (msg.role == "MODEL") "model" else "user"
            content(role) { text(msg.text) }
        }

        viewModelScope.launch {
            _isStreaming.value = true
            _streamingDraft.value = ""
            _chatError.value = null

            try {
                var tid = _activeThreadId.value
                var isFirstMessage = false
                if (tid.isNullOrBlank()) {
                    val title = promptToSend.take(44).trim()
                    val createRes = repository.createAiThread(title, currentLevel, currentMode)
                    tid = createRes.getOrThrow()
                    _activeThreadId.value = tid
                    isFirstMessage = true
                }

                repository.appendAiMessage(
                    threadId = tid,
                    role = "USER",
                    text = promptToSend,
                    attachmentLabel = attachmentLabel,
                    newThreadTitle = if (isFirstMessage) promptToSend.take(48) else null
                )

                val reply = geminiService.streamTutorReply(
                    history = history,
                    userText = promptToSend,
                    attachedBitmap = attachedBitmap,
                    attachedPdfBytes = attachedPdfBytes,
                    attachedPdfName = attachedPdfName,
                    level = currentLevel,
                    mode = currentMode,
                    enableSearch = useSearch,
                    onChunk = { partial -> _streamingDraft.value = partial }
                )

                repository.appendAiMessage(
                    threadId = tid,
                    role = "MODEL",
                    text = reply.text,
                    groundingUrls = reply.groundingUrls,
                    modelBadge = reply.modelBadge
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor stream timed out", e)
                _chatError.value = "Tutor timed out. Try Standard or Fast mode, or shorten your prompt."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor call failed", e)
                _chatError.value = e.localizedMessage ?: "Failed to get response from Gemini Tutor."
            } finally {
                _isStreaming.value = false
                _streamingDraft.value = ""
            }
        }
    }

    fun generateDiagram(prompt: String, resolution: DiagramResolution, aspect: DiagramAspect) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _diagramState.value = DiagramUiState.Loading
            try {
                val bitmap = geminiService.generateDiagram(clean, resolution, aspect)
                _diagramState.value = DiagramUiState.Success(bitmap, clean, resolution)
            } catch (e: TimeoutCancellationException) {
                _diagramState.value = DiagramUiState.Error("Diagram generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Diagram generation failed", e)
                _diagramState.value = DiagramUiState.Error(e.localizedMessage ?: "Diagram generation failed.")
            }
        }
    }

    companion object {
        fun factory(
            uid: String,
            repository: StudyRepository,
            geminiService: GeminiTutorService
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AiTutorViewModel(uid, repository, geminiService) }
        }
    }
}
