package com.filip.kalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Category
import com.filip.kalendar.data.Reminder
import com.filip.kalendar.data.ReminderKind
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MonthScreen(vm: AppViewModel, today: LocalDate, initial: LocalDate, onBack: () -> Unit, onDay: (LocalDate) -> Unit) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(initial)) }
    var menuDay by remember { mutableStateOf<LocalDate?>(null) }
    var reminderDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    val weeks = remember(month) { monthGrid(month) }
    val activities by remember(month) { vm.activities(weeks.first().first(), weeks.last().last()) }
        .collectAsStateWithLifecycle(emptyList())
    val remindersByDay by remember(month) { vm.reminders(weeks.first().first(), weeks.last().last()) }
        .collectAsStateWithLifecycle(emptyMap())
    val activitiesByDay = remember(activities) { activities.groupBy { it.date } }

    fun go(target: YearMonth) {
        if (target.year in MIN_YEAR..MAX_YEAR) month = target
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Natrag na tjedan") }
            Spacer(Modifier.weight(1f))
            Stepper("${month.year}.", "godina", { go(month.minusYears(1)) }, { go(month.plusYears(1)) }, Modifier.weight(3f))
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }
        Stepper(
            MONTHS[month.monthValue - 1], "mjesec", { go(month.minusMonths(1)) }, { go(month.plusMonths(1)) },
            Modifier.fillMaxWidth(), large = true,
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            DAYS_SHORT.forEach {
                Text(
                    it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        DayCell(
                            day = day,
                            inMonth = YearMonth.from(day) == month,
                            isToday = day == today,
                            activities = activitiesByDay["$day"].orEmpty(),
                            reminders = remindersByDay["$day"].orEmpty(),
                            onClick = { onDay(day) },
                            onLongClick = { menuDay = day },
                        )
                        DropdownMenu(menuDay == day, { menuDay = null }) {
                            DropdownMenuItem(
                                text = { Text("Dodaj reminder") },
                                leadingIcon = { Icon(Icons.Default.NotificationAdd, null) },
                                onClick = {
                                    menuDay = null
                                    reminderDay = day
                                },
                            )
                        }
                    }
                }
            }
        }
        Legend()
    }

    reminderDay?.let { day ->
        ReminderDialog(
            existing = null,
            date = day,
            onDismiss = { reminderDay = null },
            onSave = {
                vm.save(it)
                reminderDay = null
            },
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    unit: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier,
    large: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onPrevious) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prethodni $unit") }
        Text(
            label,
            style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sljedeći $unit") }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    activities: List<Activity>,
    reminders: List<Reminder>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier.fillMaxSize().padding(1.dp).clip(RoundedCornerShape(8.dp))
            .background(if (inMonth) colors.surfaceContainerHigh else Color.Transparent)
            .combinedClickable(
                onLongClickLabel = "Dodaj reminder",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
                onClick = onClick,
            )
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(if (isToday) colors.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}",
                fontSize = 14.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isToday -> colors.onPrimary
                    inMonth -> colors.onSurface
                    else -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                },
            )
        }
        // Točke: po jedna za svaku kategoriju toga dana
        if (activities.isNotEmpty()) {
            Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                activities.map { Category.of(it.category) }.distinct().sorted().forEach { Dot(it.color, 6) }
            }
        }
        reminders.take(2).forEach {
            val kind = ReminderKind.of(it.kind)
            Text(
                it.name,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(3.dp)).background(Color(kind.color)).padding(horizontal = 2.dp),
                color = Color(kind.onColor), fontSize = 9.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (reminders.size > 2) {
            Text("+${reminders.size - 2}", fontSize = 9.sp, lineHeight = 11.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
fun Dot(color: Long, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(color)))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        (Category.entries.map { it.label to it.color } + ReminderKind.entries.map { it.label to it.color }).forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Dot(color, 8)
                Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
