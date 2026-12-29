package com.filip.kalendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val ITEM_HEIGHT = 56.dp
private val WHEEL_WIDTH = 88.dp
private const val LOOPS = 2_000

private enum class Field { HOUR, MINUTE }

/** Kotači za sate i minute jedan uz drugi; dodir na odabrani broj otvara tipkovnicu za ručni unos. */
@Composable
fun WheelTimePicker(hour: Int, minute: Int, onHour: (Int) -> Unit, onMinute: (Int) -> Unit) {
    var editing by remember { mutableStateOf<Field?>(null) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberWheel(
                    hour, 24, "Sati", editing == Field.HOUR, ImeAction.Next, onHour,
                    onEdit = { editing = Field.HOUR },
                    onEditDone = { editing = Field.MINUTE },
                )
                Text(
                    ":", Modifier.padding(top = 20.dp).width(24.dp),
                    fontSize = 36.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                )
                NumberWheel(
                    minute, 60, "Minute", editing == Field.MINUTE, ImeAction.Done, onMinute,
                    onEdit = { editing = Field.MINUTE },
                    onEditDone = { editing = null },
                )
            }
        }
        Text(
            "Povuci ili dodirni broj za unos",
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NumberWheel(
    value: Int,
    count: Int,
    label: String,
    editing: Boolean,
    imeAction: ImeAction,
    onChange: (Int) -> Unit,
    onEdit: () -> Unit,
    onEditDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
        Box(Modifier.width(WHEEL_WIDTH).height(ITEM_HEIGHT * 3), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().height(ITEM_HEIGHT)
                    .background(if (editing) colors.primaryContainer else colors.secondaryContainer, RoundedCornerShape(12.dp))
            )
            if (editing) {
                NumberInput(value, count, imeAction, onChange, onEditDone)
            } else {
                Wheel(value, count, onChange, onEdit)
            }
        }
    }
}

@Composable
private fun Wheel(value: Int, count: Int, onChange: (Int) -> Unit, onEdit: () -> Unit) {
    // Vidljiva su tri broja, pa je odabrani onaj iza prvog vidljivog
    val list = rememberLazyListState(initialFirstVisibleItemIndex = LOOPS / 2 * count + value - 1)
    val scope = rememberCoroutineScope()
    val halfItem = with(LocalDensity.current) { ITEM_HEIGHT.toPx() / 2 }
    val centered by remember(list, halfItem) {
        derivedStateOf { list.firstVisibleItemIndex + 1 + if (list.firstVisibleItemScrollOffset > halfItem) 1 else 0 }
    }
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(list, count) {
        snapshotFlow { centered % count }.collect { currentOnChange(it) }
    }

    LazyColumn(
        Modifier.fillMaxWidth().height(ITEM_HEIGHT * 3),
        state = list,
        flingBehavior = rememberSnapFlingBehavior(list),
    ) {
        items(LOOPS * count) { index ->
            val selected = index == centered
            Box(
                Modifier.fillMaxWidth().height(ITEM_HEIGHT).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = if (selected) "Unesi tipkovnicom" else "Odaberi",
                ) {
                    if (selected) onEdit() else scope.launch { list.animateScrollToItem(index - 1) }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d".format(index % count),
                    fontSize = if (selected) 36.sp else 24.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.run {
                        if (selected) onSecondaryContainer else onSurfaceVariant.copy(alpha = 0.6f)
                    },
                )
            }
        }
    }
}

@Composable
private fun NumberInput(value: Int, count: Int, imeAction: ImeAction, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    // Sve je označeno, pa prva znamenka zamijeni staru vrijednost
    var text by remember { mutableStateOf("%02d".format(value).let { TextFieldValue(it, TextRange(0, it.length)) }) }
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    LaunchedEffect(Unit) { focus.requestFocus() }

    BasicTextField(
        value = text,
        onValueChange = { new ->
            val number = new.text.toIntOrNull()
            val allowed = new.text.isEmpty() ||
                (new.text.length <= 2 && new.text.all { it in '0'..'9' } && number != null && number < count)
            if (allowed) {
                val typed = new.text != text.text
                text = new
                if (typed && number != null) {
                    onChange(number)
                    if (new.text.length == 2) onDone()
                }
            }
        },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        textStyle = TextStyle(color = color, fontSize = 36.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
        singleLine = true,
        cursorBrush = SolidColor(color),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onDone() }),
    )
}
