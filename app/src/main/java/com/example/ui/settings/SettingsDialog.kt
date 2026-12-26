package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamMode
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalStudyOsColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    profile: UserProfile,
    userEmail: String,
    onDismiss: () -> Unit,
    onSave: (String, List<ExamMode>, Map<String, String>, Double, Int, Boolean) -> Unit,
    onSeedStarter: () -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember { mutableStateOf(profile.displayName) }
    val selectedExams = remember {
        mutableStateListOf<ExamMode>().apply {
            addAll(profile.targetExams.map { ExamMode.fromRaw(it) }.ifEmpty { listOf(ExamMode.JEE_MAIN) })
        }
    }
    val examDates = remember {
        mutableStateMapOf<String, String>().apply { putAll(profile.examDates) }
    }
    var dailyHours by remember { mutableDoubleStateOf(profile.dailyTargetHours) }
    var breakMins by remember { mutableIntStateOf(profile.breakMinutes.toInt()) }
    var darkTheme by remember { mutableStateOf(profile.darkThemeEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("StudyOS Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(userEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Display Name") }, singleLine = true)

                Text("Target Exams", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExamMode.entries.forEach { exam ->
                        val active = exam in selectedExams
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active && selectedExams.size > 1) selectedExams.remove(exam)
                                else if (!active) selectedExams.add(exam)
                            },
                            label = { Text(exam.shortLabel) }
                        )
                    }
                }
                selectedExams.forEach { exam ->
                    OutlinedTextField(
                        value = examDates[exam.name] ?: "",
                        onValueChange = { examDates[exam.name] = it.take(10) },
                        label = { Text("${exam.label} Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Study Target", style = MaterialTheme.typography.labelLarge)
                    Text("${dailyHours}h", color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = dailyHours.toFloat(),
                    onValueChange = { dailyHours = (it * 2f).roundToInt() / 2.0 },
                    valueRange = 1f..12f
                )

                Text("Default Break (minutes)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 15, 20, 30).forEach { m ->
                        FilterChip(selected = breakMins == m, onClick = { breakMins = m }, label = { Text("${m}m") })
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Obsidian Dark Mode", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = darkTheme, onCheckedChange = { darkTheme = it })
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = { onSeedStarter(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Load / Refresh Starter PCM Data")
                }
                Button(
                    onClick = { onSignOut(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = LocalStudyOsColors.current.danger),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign Out")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(name, selectedExams.toList(), examDates.toMap(), dailyHours, breakMins, darkTheme)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
