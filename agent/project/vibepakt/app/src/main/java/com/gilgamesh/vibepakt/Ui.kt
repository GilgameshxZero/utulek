package com.gilgamesh.vibepakt

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

internal val ScreenPadding = 12.dp

private val PlaceholderStyle = TextStyle(
    fontSize = 16.sp,
    lineHeight = 22.sp,
    fontStyle = FontStyle.Italic,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

private val InputStyle = TextStyle(
    color = InkBlack,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
internal fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(InkBlack)
            .padding(horizontal = ScreenPadding, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 52.dp)
                    .clickable { onBack() }
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text("\u2190", fontSize = 22.sp, color = InkWhite)
            }
        }
        Text(
            title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (actions != null) {
            Row(
                modifier = Modifier.height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

@Composable
internal fun SectionHeader(
    title: String,
    indent: Dp = ScreenPadding,
    trailing: String? = null,
    addLabel: String? = null,
    onAdd: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indent, end = ScreenPadding, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrEmpty()) {
            Text(
                trailing,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!addLabel.isNullOrEmpty() && onAdd != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clickable { onAdd() }
                    .semantics { contentDescription = addLabel },
                contentAlignment = Alignment.Center,
            ) {
                Text(addLabel, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun CheckRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) {
            if (checked) {
                Text("\u2713", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clickable(enabled = enabled) { onRemove() }
                    .semantics { contentDescription = "Remove $title" },
                contentAlignment = Alignment.Center,
            ) {
                Text("\u00d7", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun ValueRow(
    title: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 16.sp,
            maxLines = 2,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            value,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun HeavyAppRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(start = ScreenPadding, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clickable { onRemove() }
                .semantics { contentDescription = "Remove $title" },
            contentAlignment = Alignment.Center,
        ) {
            Text("\u00d7", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun ErrorLine(label: String, detail: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(
            detail,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
    }
}

@Composable
internal fun StatusNote(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp)
            .border(1.dp, InkBlack)
            .padding(12.dp),
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            message,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = 11.sp, fontStyle = FontStyle.Italic)
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    style = PlaceholderStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = InputStyle,
                cursorBrush = SolidColor(InkBlack),
                keyboardOptions = keyboardOptions,
                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 36.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) { inner() }
                },
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(InkBlack.copy(alpha = 0.25f)))
    }
}

@Composable
internal fun ActionRow(
    label: String,
    result: String?,
    enabled: Boolean = true,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .border(1.dp, InkBlack)
                .clickable(enabled = enabled) { onAction() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(label, fontSize = 16.sp)
        }
        Text(
            text = result.orEmpty(),
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 10.dp),
        )
    }
}

@Composable
internal fun Modifier.pagedScroll(state: androidx.compose.foundation.ScrollState): Modifier {
    val scope = rememberCoroutineScope()
    return this.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var total = 0f
            var dragging = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (dragging) change.consume()
                    break
                }
                if (!dragging &&
                    abs(change.position.y - down.position.y) > viewConfiguration.touchSlop
                ) {
                    dragging = true
                }
                if (dragging) {
                    total += change.position.y - change.previousPosition.y
                    change.consume()
                }
            }
            if (dragging && abs(total) > 40f) {
                val page = (state.viewportSize * 0.9f).toInt().coerceAtLeast(1)
                val direction = if (total < 0) 1 else -1
                val target = (state.value + direction * page).coerceIn(0, state.maxValue)
                scope.launch { state.scrollTo(target) }
            }
        }
    }
}
