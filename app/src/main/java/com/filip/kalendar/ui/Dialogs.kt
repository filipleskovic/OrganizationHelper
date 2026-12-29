package com.filip.kalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Category
import com.filip.kalendar.data.Reminder
import com.filip.kalendar.data.ReminderKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

private enum class Picker { DATE, START, END }

@Composable
fun ActivityDialog(
    existing: Activity?,
    initialDate: LocalDate,
    initialStart: Int,
    onDismiss: () -> Unit,
    onSave: (Activity) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(initialDate) }
    var start by rememberSaveable { mutableIntStateOf(initialStart) }
    var end by rememberSaveable { mutableIntStateOf(existing?.endMin ?: (initialStart + 60).coerceAtMost(DAY_END)) }
    var category by rememberSaveable { mutableStateOf(Category.of(existing?.category.orEmpty())) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val validTime = end > start

    FormDialog(
        title = if (existing == null) "Nova aktivnost" else "Uredi aktivnost",
        canSave = name.isNotBlank() && validTime,
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                (existing ?: Activity(UUID.randomUUID().toString(), "", "", 0, 0, "")).copy(
                    name = name.trim(), date = "$date", startMin = start, endMin = end, category = category.name,
                )
            )
        },
    ) {
        NameField(name) { name = it }
        OutlinedButton({ picker = Picker.DATE }, Modifier.fillMaxWidth()) { Text(longDate(date)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ picker = Picker.START }, Modifier.weight(1f)) { Text("Od ${hhmm(start)}") }
            OutlinedButton({ picker = Picker.END }, Modifier.weight(1f)) { Text("Do ${hhmm(end)}") }
        }
        if (!validTime) {
            Text(
                "Kraj mora biti nakon početka.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ColorChoice(Category.entries, category, { it.label }, { it.color }, { it.onColor }) { category = it }
    }

    when (picker) {
        Picker.DATE -> DateDialog(date, { picker = null }) {
            date = it
            picker = null
        }
        Picker.START -> TimeDialog("Početak", start, { picker = null }) {
            // Pomicanjem početka trajanje ostaje isto
            val duration = (end - start).takeIf { d -> d > 0 } ?: 60
            start = it
            end = (it + duration).coerceAtMost(DAY_END)
            picker = null
        }
        Picker.END -> TimeDialog("Kraj", end % DAY_END, { picker = null }) {
            end = if (it == 0) DAY_END else it // kraj u 00:00 znači ponoć na kraju dana
            picker = null
        }
        null -> Unit
    }
}

@Composable
fun ReminderDialog(
    existing: Reminder?,
    date: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(existing?.let { ReminderKind.of(it.kind) } ?: ReminderKind.RODJENDAN) }

    FormDialog(
        title = if (existing == null) "Novi reminder" else "Uredi reminder",
        canSave = name.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                (existing ?: Reminder(UUID.randomUUID().toString(), "", "", "$date", "")).copy(
                    name = name.trim(), description = description.trim(), kind = kind.name,
                )
            )
        },
    ) {
        Text(longDate(date), color = MaterialTheme.colorScheme.onSurfaceVariant)
        NameField(name) { name = it }
        OutlinedTextField(
            description, { description = it }, Modifier.fillMaxWidth(),
            label = { Text("Opis") }, minLines = 2, maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        ColorChoice(ReminderKind.entries, kind, { it.label }, { it.color }, { it.onColor }) { kind = it }
        // Redak uvijek zauzima mjesto, da se forma ne pomiče pri promjeni vrste
        Text(
            if (kind == ReminderKind.RODJENDAN) "Ponavlja se svake godine." else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FormDialog(
    title: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        },
        confirmButton = { TextButton(onSave, enabled = canSave) { Text("Spremi") } },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onDelete) { Text("Izbriši", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onDismiss) { Text("Odustani") }
            }
        },
    )
}

@Composable
private fun NameField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text("Ime") }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
}

/** Dva stupca jednake širine; odabir mijenja samo boju, nikad veličinu ni raspored. */
@Composable
private fun <T> ColorChoice(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    color: (T) -> Long,
    onColor: (T) -> Long,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    val isSelected = option == selected
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.weight(1f).height(48.dp).clip(shape)
                            .background(if (isSelected) Color(color(option)) else Color.Transparent)
                            .border(1.dp, Color(color(option)), shape)
                            .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, null, tint = Color(onColor(option)))
                            } else {
                                Dot(color(option), 12)
                            }
                        }
                        Text(
                            label(option),
                            color = if (isSelected) Color(onColor(option)) else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(date: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // DatePicker radi s ponoći u UTC-u, bez obzira na vremensku zonu mobitela
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = MIN_YEAR..MAX_YEAR,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                { state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } },
                enabled = state.selectedDateMillis != null,
            ) { Text("U redu") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Odustani") } },
    ) { DatePicker(state) }
}

@Composable
private fun TimeDialog(title: String, minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(minutes / 60) }
    var minute by rememberSaveable { mutableIntStateOf(minutes % 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { WheelTimePicker(hour, minute, { hour = it }, { minute = it }) },
        confirmButton = { TextButton({ onPick(hour * 60 + minute) }) { Text("U redu") } },
        dismissButton = { TextButton(onDismiss) { Text("Odustani") } },
    )
}
