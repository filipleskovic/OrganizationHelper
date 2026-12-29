package com.filip.kalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Category
import com.filip.kalendar.data.Reminder
import com.filip.kalendar.data.ReminderKind
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.launch

private val GUTTER = 34.dp
private val MIN_HOUR_HEIGHT = 36.dp

@Composable
fun WeekScreen(
    vm: AppViewModel,
    now: LocalDateTime,
    selected: LocalDate,
    onSelected: (LocalDate) -> Unit,
    onOpenMonth: () -> Unit,
) {
    val today = now.toLocalDate()
    val pager = rememberPagerState(initialPage = weekIndex(selected)) { WEEK_COUNT }
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    var editedActivity by remember { mutableStateOf<Activity?>(null) }
    var editedReminder by remember { mutableStateOf<Pair<LocalDate, Reminder>?>(null) }

    // Listanjem u drugi tjedan i odabrani dan prelazi u njega, pa mjesečni prikaz ostaje usklađen
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelected by rememberUpdatedState(onSelected)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            if (page != weekIndex(currentSelected)) {
                currentOnSelected(if (page == weekIndex(LocalDate.now())) LocalDate.now() else weekStart(page))
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val monday = weekStart(pager.currentPage)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onOpenMonth) { Icon(Icons.Default.CalendarMonth, "Mjesečni prikaz") }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    "${shortDate(monday)} – ${shortDate(monday.plusDays(6))}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    "${monday.plusDays(6).year}.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (pager.currentPage != weekIndex(today)) {
                TextButton({
                    onSelected(today)
                    scope.launch { pager.scrollToPage(weekIndex(today)) }
                }) { Text("Danas") }
            }
            SyncButton(vm) { accountOpen = true }
            FilledIconButton({ creating = true }) { Icon(Icons.Default.Add, "Nova aktivnost") }
        }
        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { it }) { page ->
            WeekPage(vm, weekStart(page), now, selected, { editedActivity = it }, { day, reminder -> editedReminder = day to reminder })
        }
    }

    if (creating) {
        ActivityDialog(
            existing = null,
            initialDate = selected,
            initialStart = ((now.hour + 1) * 60).coerceIn(DEFAULT_START_HOUR * 60, 23 * 60),
            onDismiss = { creating = false },
            onSave = {
                vm.save(it)
                creating = false
                onSelected(LocalDate.parse(it.date))
                scope.launch { pager.animateScrollToPage(weekIndex(LocalDate.parse(it.date))) }
            },
        )
    }
    editedActivity?.let { activity ->
        ActivityDialog(
            existing = activity,
            initialDate = LocalDate.parse(activity.date),
            initialStart = activity.startMin,
            onDismiss = { editedActivity = null },
            onSave = {
                vm.save(it)
                editedActivity = null
            },
            onDelete = {
                vm.delete(activity)
                editedActivity = null
            },
        )
    }
    editedReminder?.let { (day, reminder) ->
        ReminderDialog(
            existing = reminder,
            date = day,
            onDismiss = { editedReminder = null },
            onSave = {
                vm.save(it)
                editedReminder = null
            },
            onDelete = {
                vm.delete(reminder)
                editedReminder = null
            },
        )
    }
    if (accountOpen) AccountDialog(vm) { accountOpen = false }
}

@Composable
private fun WeekPage(
    vm: AppViewModel,
    monday: LocalDate,
    now: LocalDateTime,
    selected: LocalDate,
    onActivity: (Activity) -> Unit,
    onReminder: (LocalDate, Reminder) -> Unit,
) {
    val days = remember(monday) { List(7) { monday.plusDays(it.toLong()) } }
    val activities by remember(monday) { vm.activities(days.first(), days.last()) }
        .collectAsStateWithLifecycle(emptyList())
    val reminders by remember(monday) { vm.reminders(days.first(), days.last()) }
        .collectAsStateWithLifecycle(emptyMap())

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Spacer(Modifier.width(GUTTER))
            days.forEach { day -> DayHeader(day, day == now.toLocalDate(), day == selected, Modifier.weight(1f)) }
        }
        if (reminders.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().heightIn(max = 112.dp).verticalScroll(rememberScrollState()).padding(bottom = 4.dp),
            ) {
                Spacer(Modifier.width(GUTTER))
                days.forEach { day ->
                    Column(Modifier.weight(1f).padding(horizontal = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        reminders["$day"].orEmpty().forEach { ReminderChip(it) { onReminder(day, it) } }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Timeline(days, activities, now, onActivity)
    }
}

@Composable
private fun DayHeader(day: LocalDate, isToday: Boolean, isSelected: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(DAYS_SHORT[day.dayOfWeek.value - 1], fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant)
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(
                when {
                    isToday -> colors.primary
                    isSelected -> colors.secondaryContainer
                    else -> Color.Transparent
                }
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${day.dayOfMonth}",
                fontSize = 15.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                color = if (isToday) colors.onPrimary else colors.onSurface,
            )
        }
    }
}

@Composable
private fun ReminderChip(reminder: Reminder, onClick: () -> Unit) {
    val kind = ReminderKind.of(reminder.kind)
    Text(
        reminder.name,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(kind.color)).clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        color = Color(kind.onColor),
        fontSize = 10.sp,
        lineHeight = 12.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Timeline(days: List<LocalDate>, activities: List<Activity>, now: LocalDateTime, onActivity: (Activity) -> Unit) {
    // Lenta je 6–24 h; proširi se ranije samo ako u tjednu postoji ranija aktivnost
    val startHour = minOf(DEFAULT_START_HOUR, (activities.minOfOrNull { it.startMin } ?: DAY_END) / 60)
    val placed = remember(activities) { activities.groupBy { it.date }.mapValues { layoutDay(it.value) } }
    val line = MaterialTheme.colorScheme.outlineVariant
    val nowColor = MaterialTheme.colorScheme.primary

    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
        val verticalPadding = 8.dp
        // Na dovoljno visokom zaslonu cijeli dan stane bez pomicanja
        val hourHeight = maxOf(MIN_HOUR_HEIGHT, (maxHeight - verticalPadding * 2) / (24 - DEFAULT_START_HOUR))
        val dayWidth = (maxWidth - GUTTER) / 7
        fun y(minutes: Int): Dp = hourHeight * ((minutes - startHour * 60) / 60f)

        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.padding(vertical = verticalPadding).fillMaxWidth().height(y(DAY_END)).drawBehind {
                    for (hour in startHour..24) {
                        val lineY = y(hour * 60).toPx()
                        drawLine(line, Offset(GUTTER.toPx(), lineY), Offset(size.width, lineY), 1f)
                    }
                    for (day in 0..6) {
                        val x = GUTTER.toPx() + dayWidth.toPx() * day
                        drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f)
                    }
                }
            ) {
                for (hour in startHour..24) {
                    Text(
                        "%02d".format(hour),
                        Modifier.offset(y = y(hour * 60) - 7.dp).width(GUTTER - 6.dp),
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        textAlign = TextAlign.End,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                days.forEachIndexed { index, day ->
                    placed["$day"].orEmpty().forEach { item ->
                        val laneWidth = (dayWidth - 2.dp) / item.lanes
                        ActivityBlock(
                            item.activity,
                            Modifier
                                .offset(GUTTER + dayWidth * index + 1.dp + laneWidth * item.lane, y(item.activity.startMin))
                                .size(laneWidth, (y(item.activity.endMin) - y(item.activity.startMin)).coerceAtLeast(14.dp))
                                .padding(0.5.dp),
                        ) { onActivity(item.activity) }
                    }
                }
                val nowMin = now.hour * 60 + now.minute
                val todayIndex = days.indexOf(now.toLocalDate())
                if (todayIndex >= 0 && nowMin >= startHour * 60) {
                    Box(
                        Modifier.offset(GUTTER + dayWidth * todayIndex, y(nowMin) - 1.dp)
                            .size(dayWidth, 2.dp).background(nowColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityBlock(activity: Activity, modifier: Modifier, onClick: () -> Unit) {
    val category = Category.of(activity.category)
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(4.dp)).background(Color(category.color)).clickable(onClick = onClick)
    ) {
        val showTime = maxHeight >= 44.dp
        val nameLines = ((maxHeight - (if (showTime) 14.dp else 0.dp)) / 13.dp).toInt().coerceAtLeast(1)
        Column(Modifier.padding(horizontal = 3.dp, vertical = 1.dp)) {
            Text(
                activity.name,
                color = Color(category.onColor),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = nameLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (showTime) {
                Text(
                    hhmm(activity.startMin),
                    color = Color(category.onColor),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
