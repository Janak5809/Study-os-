package com.example.ui.tutor

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.model.ExplanationLevel
import com.example.data.model.ReasoningMode
import com.example.data.remote.DiagramAspect
import com.example.data.remote.DiagramResolution
import com.example.ui.DiagramUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalStudyOsColors
import java.io.ByteArrayOutputStream

@Composable
fun AiTutorScreen(
    threads: List<AiThread>,
    activeThreadId: String?,
    messages: List<AiMessage>,
    explanationLevel: ExplanationLevel,
    reasoningMode: ReasoningMode,
    searchEnabled: Boolean,
    isStreaming: Boolean,
    streamingDraft: String,
    chatError: String?,
    diagramState: DiagramUiState,
    onSelectThread: (AiThread) -> Unit,
    onNewThread: () -> Unit,
    onSetLevel: (ExplanationLevel) -> Unit,
    onSetMode: (ReasoningMode) -> Unit,
    onSetSearch: (Boolean) -> Unit,
    onDismissError: () -> Unit,
    onSendMessage: (String, Bitmap?, ByteArray?, String?) -> Unit,
    onGenerateDiagram: (String, DiagramResolution, DiagramAspect) -> Unit
) {
    var workspaceTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = workspaceTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = workspaceTab == 0,
                onClick = { workspaceTab = 0 },
                text = { Text("AI Tutor Chat", fontWeight = FontWeight.SemiBold) },
                icon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tutor_chat_tab")
            )
            Tab(
                selected = workspaceTab == 1,
                onClick = { workspaceTab = 1 },
                text = { Text("Diagram Studio", fontWeight = FontWeight.SemiBold) },
                icon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tutor_diagram_tab")
            )
        }

        if (workspaceTab == 0) {
            TutorChatPane(
                threads = threads,
                activeThreadId = activeThreadId,
                messages = messages,
                explanationLevel = explanationLevel,
                reasoningMode = reasoningMode,
                searchEnabled = searchEnabled,
                isStreaming = isStreaming,
                streamingDraft = streamingDraft,
                chatError = chatError,
                onSelectThread = onSelectThread,
                onNewThread = onNewThread,
                onSetLevel = onSetLevel,
                onSetMode = onSetMode,
                onSetSearch = onSetSearch,
                onDismissError = onDismissError,
                onSendMessage = onSendMessage
            )
        } else {
            DiagramStudioPane(
                diagramState = diagramState,
                onGenerateDiagram = onGenerateDiagram
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TutorChatPane(
    threads: List<AiThread>,
    activeThreadId: String?,
    messages: List<AiMessage>,
    explanationLevel: ExplanationLevel,
    reasoningMode: ReasoningMode,
    searchEnabled: Boolean,
    isStreaming: Boolean,
    streamingDraft: String,
    chatError: String?,
    onSelectThread: (AiThread) -> Unit,
    onNewThread: () -> Unit,
    onSetLevel: (ExplanationLevel) -> Unit,
    onSetMode: (ReasoningMode) -> Unit,
    onSetSearch: (Boolean) -> Unit,
    onDismissError: () -> Unit,
    onSendMessage: (String, Bitmap?, ByteArray?, String?) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    var input by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachedPdfName by remember { mutableStateOf<String?>(null) }
    var attachmentWarning by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingDraft.length) {
        val target = messages.size + (if (isStreaming) 1 else 0)
        if (target > 0) listState.animateScrollToItem((target - 1).coerceAtLeast(0))
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val maxSide = 1280
                        val scale = minOf(1f, maxSide.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1))
                        val scaled = if (scale < 1f) {
                            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                        } else raw
                        attachedBitmap = scaled
                        attachedPdfBytes = null
                        attachedPdfName = null
                        attachmentWarning = null
                    }
                }
            } catch (e: Exception) {
                attachmentWarning = "Could not load selected image."
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val maxBytes = 15 * 1024 * 1024 // keep safely under 20MB inline limit
                val bytes = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val buf = ByteArrayOutputStream()
                    val data = ByteArray(8192)
                    var read: Int
                    while (inputStream.read(data).also { read = it } != -1) {
                        buf.write(data, 0, read)
                        if (buf.size() > maxBytes) return@use null
                    }
                    buf.toByteArray()
                }
                if (bytes == null) {
                    attachmentWarning = "PDF exceeds 15MB inline limit. Pick a smaller chapter excerpt."
                } else {
                    val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && idx >= 0) c.getString(idx) else "notes.pdf"
                    } ?: "notes.pdf"
                    attachedPdfBytes = bytes
                    attachedPdfName = fileName
                    attachedBitmap = null
                    attachmentWarning = null
                }
            } catch (e: Exception) {
                attachmentWarning = "Unable to read PDF file."
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_tutor_header_1798296192420) else null

    Column(modifier = Modifier.fillMaxSize()) {
        // Thread switcher strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                OutlinedButton(
                    onClick = onNewThread,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("tutor_new_thread_btn")
                ) {
                    Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New")
                }
            }
            items(threads.take(8), key = { it.id }) { t ->
                FilterChip(
                    selected = activeThreadId == t.id,
                    onClick = { onSelectThread(t) },
                    label = { Text(t.title.take(20), maxLines = 1) }
                )
            }
        }

        // Level + Reasoning + Search Controls
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(ExplanationLevel.entries) { lvl ->
                FilterChip(
                    selected = explanationLevel == lvl,
                    onClick = { onSetLevel(lvl) },
                    label = { Text(lvl.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
            items(ReasoningMode.entries) { m ->
                FilterChip(
                    selected = reasoningMode == m,
                    onClick = { onSetMode(m) },
                    label = { Text(m.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
            item {
                FilterChip(
                    selected = searchEnabled,
                    onClick = { onSetSearch(!searchEnabled) },
                    leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Web Search", style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && !isStreaming) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(RoundedCornerShape(12.dp))) {
                            AsyncImage(
                                model = R.drawable.img_tutor_header_1798296192420,
                                contentDescription = "AI Personal Tutor header art",
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(listOf(Color.Transparent, cs.background.copy(alpha = 0.7f)))
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("StudyOS AI Personal Tutor", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Level: ${explanationLevel.label} · Mode: ${reasoningMode.subtitle}. Upload question photos or PDF chapters, toggle Web Search for fresh exam updates, or try Deep Think for JEE Advanced derivations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "Explain Gauss's law with a spherical shell numerical",
                                "Derive Nernst equation step by step",
                                "Generate 3 quick quiz questions on Integration by Parts"
                            ).forEach { prompt ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = cs.surfaceVariant,
                                    modifier = Modifier.clickable { onSendMessage(prompt, null, null, null) }
                                ) {
                                    Text(prompt, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "USER"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) cs.primaryContainer else cs.surface,
                        modifier = Modifier.widthIn(max = 330.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!isUser && msg.modelBadge.isNotBlank()) {
                                StatusPill(msg.modelBadge, cs.primary)
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (msg.attachmentLabel.isNotBlank()) {
                                StatusPill(msg.attachmentLabel, cs.secondary)
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                            if (msg.groundingUrls.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    msg.groundingUrls.forEachIndexed { idx, url ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = cs.surfaceVariant,
                                            modifier = Modifier.clickable {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                context.startActivity(intent)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(12.dp), tint = cs.primary)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Source ${idx + 1}", style = MaterialTheme.typography.labelSmall, color = cs.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isStreaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surface,
                        modifier = Modifier.widthIn(max = 330.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (reasoningMode == ReasoningMode.DEEP_THINK) "Deep thinking…" else "Generating…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary
                                )
                            }
                            if (streamingDraft.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(streamingDraft, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Error & Attachment Chips
        if (!chatError.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(extras.danger.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(chatError, style = MaterialTheme.typography.bodySmall, color = extras.danger, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismissError) { Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = extras.danger) }
            }
        }
        if (!attachmentWarning.isNullOrBlank()) {
            Text(
                attachmentWarning ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = extras.warning,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }
        if (attachedBitmap != null || attachedPdfName != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = attachedPdfName?.let { "PDF: $it" } ?: "Image ready",
                    color = cs.secondary
                )
                IconButton(onClick = { attachedBitmap = null; attachedPdfBytes = null; attachedPdfName = null }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp))
                }
            }
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                Icon(Icons.Rounded.AttachFile, contentDescription = "Attach question photo", tint = cs.primary)
            }
            IconButton(onClick = {
                pdfPicker.launch(arrayOf("application/pdf"))
            }) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Attach PDF notes", tint = cs.secondary)
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask a question…") },
                maxLines = 3,
                modifier = Modifier.weight(1f).testTag("tutor_message_input")
            )
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = {
                    onSendMessage(input, attachedBitmap, attachedPdfBytes, attachedPdfName)
                    input = ""
                    attachedBitmap = null
                    attachedPdfBytes = null
                    attachedPdfName = null
                },
                enabled = !isStreaming && (input.isNotBlank() || attachedBitmap != null || attachedPdfBytes != null),
                modifier = Modifier.testTag("tutor_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message", tint = cs.primary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagramStudioPane(
    diagramState: DiagramUiState,
    onGenerateDiagram: (String, DiagramResolution, DiagramAspect) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    var prompt by remember { mutableStateOf("") }
    var resolution by remember { mutableStateOf(DiagramResolution.RES_1K) }
    var aspect by remember { mutableStateOf(DiagramAspect.LANDSCAPE) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("VISUAL DIAGRAM STUDIO", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Generate labeled Physics schematics, chemistry reaction diagrams, or geometry visuals powered by Gemini image generation.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe diagram to generate") },
                placeholder = { Text("e.g. Series LCR circuit diagram with phasor triangle") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("diagram_prompt_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            Text("IMAGE RESOLUTION", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DiagramResolution.entries.forEach { res ->
                    FilterChip(
                        selected = resolution == res,
                        onClick = { resolution = res },
                        label = { Text(res.label) },
                        modifier = Modifier.testTag("diagram_res_${res.label.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("ASPECT RATIO", style = MaterialTheme.typography.labelSmall, color = cs.primary)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DiagramAspect.entries.forEach { ar ->
                    FilterChip(
                        selected = aspect == ar,
                        onClick = { aspect = ar },
                        label = { Text(ar.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onGenerateDiagram(prompt, resolution, aspect) },
                enabled = prompt.isNotBlank() && diagramState !is DiagramUiState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("diagram_generate_btn")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate ${resolution.label} Diagram")
            }
        }

        // Result Preview
        when (diagramState) {
            is DiagramUiState.Idle -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Try one of these prompts:", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf(
                        "Free-body diagram of a block on an inclined plane showing mg sin θ, mg cos θ, normal force, and friction",
                        "Young's double-slit experiment setup showing slits S1, S2, screen distance D, and path difference",
                        "Galvanic Daniell cell schematic with Zn anode, Cu cathode, salt bridge, and electron flow"
                    ).forEach { idea ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { prompt = idea }
                        ) {
                            Text(idea, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
            is DiagramUiState.Loading -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Synthesizing ${resolution.label} scientific diagram…", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "High-resolution generation typically takes 30–60 seconds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
            is DiagramUiState.Success -> {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = cs.primary.copy(alpha = 0.4f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Generated Diagram", style = MaterialTheme.typography.titleMedium)
                        StatusPill(diagramState.resolution.label, cs.primary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Image(
                        bitmap = diagramState.bitmap.asImageBitmap(),
                        contentDescription = diagramState.prompt,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(diagramState.prompt, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
            is DiagramUiState.Error -> {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = extras.danger.copy(alpha = 0.5f)) {
                    Text("Diagram Generation Error", style = MaterialTheme.typography.titleMedium, color = extras.danger)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(diagramState.message, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                }
            }
        }
    }
}
