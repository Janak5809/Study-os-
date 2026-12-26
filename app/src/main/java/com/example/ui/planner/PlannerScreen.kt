package com.example.ui.planner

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.model.BlockType
import com.example.data.model.Chapter
import com.example.data.model.StudyBlock
import com.example.data.model.Subject
import com.example.data.model.UserProfile
import com.example.domain.DateUtils
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectBadge
import com.example.ui.theme.LocalStudyOsColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    profile: UserProfile,
    subjects: List<Subject>,
    chapters: List<Chapter>,
    allBlocks: List<StudyBlock>,
    capacityWarning: String?,
    onDismissWarning: () -> Unit,
    onAddBlock: (StudyBlock) -> Unit,
    onToggleBlock: (StudyBlock) -> Unit,
    onDeleteBlock: (StudyBlock) -> Unit,
    onAutoPlanDay: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extras = LocalStudyOsColors.current
    val dayOffsets = remember { (-1..4).toList() }
    var selectedDate by remember { mutableStateOf(DateUtils.todayKey()) }
    var showAddDialog by remember { mutableStateOf(false) }

    val dayBlocks = remember(allBlocks, selectedDate) {
        allBlocks.filter { it.dateKey == selectedDate }.sortedBy { it.startMinute }
    }
    val plannedStudyMinutes = dayBlocks.filter { it.typeEnum() != BlockType.BREAK }.sumOf { it.durationMinutes }
    val doneMinutes = dayBlocks.filter { it.completed && it.typeEnum() != BlockType.BREAK }.sumOf { it.durationMinutes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Study Planner",
                subtitle = String.format(Locale.US, "Capacity: %.1fh/day · %dm breaks", profile.dailyTargetHours, profile.breakMinutes),
                trailing = {
                    Button(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("planner_add_block_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Block")
                    }
                }
            )
        }

        // Date Strip
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dayOffsets.forEach { offset ->
                    val key = DateUtils.dateKeyOffset(offset)
                    val label = when (offset) {
                        -1 -> "Yest"
                        0 -> "Today"
                        1 -> "Tmrw"
                        else -> "${DateUtils.shortDayLabel(key)} ${key.takeLast(2)}"
                    }
                    FilterChip(
                        selected = selectedDate == key,
                        onClick = { selectedDate = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Summary + Auto-Plan Action
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = String.format(Locale.US, "%.1fh done / %.1fh planned", doneMinutes / 60.0, plannedStudyMinutes / 60.0),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${dayBlocks.count { it.completed }}/${dayBlocks.size} blocks completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onAutoPlanDay(selectedDate) },
                        modifier = Modifier.testTag("planner_auto_plan_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Plan")
                    }
                }
            }
        }

        // Realistic Capacity Warning
        if (!capacityWarning.isNullOrBlank()) {
            item {
                GlassCard(
                    borderColor = extras.warning.copy(alpha = 0.6f),
                    containerColor = extras.warning.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = extras.warning, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Realistic Schedule Guardrail", style = MaterialTheme.typography.titleMedium, color = extras.warning)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(capacityWarning, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        }
                        TextButton(onClick = onDismissWarning) { Text("OK") }
                    }
                }
            }
        }

        if (dayBlocks.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CalendarToday,
                    title = "No blocks scheduled for $selectedDate",
                    subtitle = "Tap Auto-Plan to generate a realistic day with breaks, or add a custom study block.",
                    action = {
                        Button(onClick = { onAutoPlanDay(selectedDate) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Realistic Schedule")
                        }
                    }
                )
            }
        } else {
            items(dayBlocks, key = { it.id }) { block ->
                val isBreak = block.typeEnum() == BlockType.BREAK
                val accent = when (block.typeEnum()) {
                    BlockType.BREAK -> extras.success
                    BlockType.REVISION -> extras.warning
                    BlockType.MOCK_TEST -> extras.danger
                    BlockType.STUDY -> cs.primary
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (block.completed) extras.success.copy(alpha = 0.45f) else LocalStudyOsColors.current.cardBorder,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleBlock(block) }) {
                            Icon(
                                if (block.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (block.completed) "Mark incomplete" else "Mark completed",
                                tint = if (block.completed) extras.success else cs.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${DateUtils.formatMinuteOfDay(block.startMinute.toInt())} · ${block.durationMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                                StatusPill(block.typeEnum().label, accent)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isBreak) {
                                    Icon(Icons.Rounded.Coffee, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = block.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None
                                )
                            }
                            if (block.targetGoal.isNotBlank()) {
                                Text(
                                    text = block.targetGoal,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            if (block.subjectName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                SubjectBadge(block.subjectName)
                            }
                        }
                        IconButton(onClick = { onDeleteBlock(block) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete block", tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddDialog) {
        AddStudyBlockDialog(
            dateKey = selectedDate,
            subjects = subjects,
            chapters = chapters,
            onDismiss = { showAddDialog = false },
            onSave = { block ->
                onAddBlock(block)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddStudyBlockDialog(
    dateKey: String,
    subjects: List<Subject>,
    chapters: List<Chapter>,
    onDismiss: () -> Unit,
    onSave: (StudyBlock) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetGoal by remember { mutableStateOf("") }
    var blockType by remember { mutableStateOf(BlockType.STUDY) }
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "Physics") }
    var startHour by remember { mutableIntStateOf(9) }
    var duration by remember { mutableIntStateOf(60) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Study Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Session Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetGoal,
                    onValueChange = { targetGoal = it.take(240) },
                    label = { Text("Target Goal (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockType.entries.forEach { t ->
                        FilterChip(selected = blockType == t, onClick = { blockType = t }, label = { Text(t.label) })
                    }
                }
                if (blockType != BlockType.BREAK) {
                    val subjectNames = if (subjects.isNotEmpty()) subjects.map { it.name } else listOf("Physics", "Chemistry", "Mathematics")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjectNames.forEach { s ->
                            FilterChip(selected = selectedSubject == s, onClick = { selectedSubject = s }, label = { Text(s) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHour.toString(),
                        onValueChange = { startHour = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(5, 22) ?: startHour },
                        label = { Text("Start Hr (5–22)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = duration.toString(),
                        onValueChange = { duration = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(5, 240) ?: duration },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                val matchingChapter = chapters.firstOrNull { it.subjectName == selectedSubject }
                if (matchingChapter != null && title.isBlank() && blockType != BlockType.BREAK) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable { title = matchingChapter.title }
                    ) {
                        Text(
                            "Quick pick: ${matchingChapter.title}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val subId = subjects.firstOrNull { it.name == selectedSubject }?.id ?: ""
                    onSave(
                        StudyBlock(
                            dateKey = dateKey,
                            startMinute = (startHour * 60).toLong(),
                            durationMinutes = duration.toLong(),
                            blockType = blockType.name,
                            subjectId = if (blockType == BlockType.BREAK) "" else subId,
                            subjectName = if (blockType == BlockType.BREAK) "" else selectedSubject,
                            title = title.ifBlank { if (blockType == BlockType.BREAK) "Break" else "$selectedSubject Study" },
                            targetGoal = targetGoal
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
