package com.gilgamesh.smsgatec

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

val ScreenPadding: Dp = 12.dp
val LocalActionInk = androidx.compose.runtime.compositionLocalOf<Color?> { null }
const val TopBarHeight = 52

data class TopAction(
    val icon: Int,
    val description: String,
    val onClick: () -> Unit,
)

/** Inverted bar surface shared by the title bar and the inline search bar. */
@Composable
private fun InverseTopBar(content: @Composable RowScope.() -> Unit) {
    val palette = LocalEink.current
    CompositionLocalProvider(LocalActionInk provides palette.inverseFg) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TopBarHeight.dp)
                .background(palette.inverseBg)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun EinkTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: List<TopAction> = emptyList(),
    onTitleClick: (() -> Unit)? = null,
    titleMenu: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalEink.current
    InverseTopBar {
        if (onBack != null) {
            IconAction(
                iconRes = R.drawable.ic_back,
                description = "Back",
                height = TopBarHeight.dp,
                onClick = onBack,
            )
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = onTitleClick != null) { onTitleClick?.invoke() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = palette.inverseFg,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onTitleClick != null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_down),
                        contentDescription = "Switch account",
                        tint = palette.inverseFg,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            titleMenu?.invoke()
        }
        for (action in actions) {
            IconAction(
                iconRes = action.icon,
                description = action.description,
                onClick = action.onClick,
                height = TopBarHeight.dp,
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun IconAction(
    iconRes: Int,
    description: String,
    enabled: Boolean = true,
    width: Dp = 44.dp,
    height: Dp = 44.dp,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val ink = tint ?: LocalActionInk.current ?: LocalEink.current.fg
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            tint = if (enabled) ink else ink.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalEink.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    InverseTopBar {
        IconAction(
            iconRes = R.drawable.ic_back,
            description = "Close search",
            height = TopBarHeight.dp,
            onClick = onClose,
        )
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    "Search",
                    color = palette.inverseFg,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontStyle = FontStyle.Italic,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.inverseFg,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                ),
                cursorBrush = SolidColor(palette.inverseFg),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        Spacer(Modifier.width(2.dp))
    }
}

@Composable
fun EinkStatusBar(state: UiState) {
    val palette = LocalEink.current
    val text = when {
        state.status.isNotEmpty() -> state.status
        !state.hasAccounts -> "No account · open Settings"
        else -> {
            val connection = if (state.connected) "Connected" else "Disconnected"
            val synced = state.lastSync?.let { ago(it) } ?: "not synced"
            "$connection · $synced · ${state.messageCount} messages · ${state.contactCount} contacts"
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .background(palette.bg)
            .padding(horizontal = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = palette.fg,
            fontSize = 10.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

fun ago(stamp: java.time.Instant): String {
    val seconds = java.time.Duration.between(stamp, java.time.Instant.now()).seconds
    return when {
        seconds < 60 -> "just now"
        seconds < 3600 -> "${seconds / 60}m ago"
        seconds < 86400 -> "${seconds / 3600}h ago"
        else -> "${seconds / 86400}d ago"
    }
}

/** Shared one-page-per-swipe gesture for lists and form columns. */
@Composable
private fun pagedSwipe(paged: Boolean, pagePx: Float, onPage: suspend (Float) -> Unit): Modifier {
    if (!paged) return Modifier
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 36.dp.toPx() }
    var drag by remember { mutableFloatStateOf(0f) }
    return Modifier.pointerInput(pagePx, threshold) {
        detectVerticalDragGestures(
            onDragStart = { drag = 0f },
            onDragCancel = { drag = 0f },
            onDragEnd = {
                if (abs(drag) > threshold) {
                    val delta = if (drag < 0) pagePx * 0.9f else -pagePx * 0.9f
                    scope.launch { onPage(delta) }
                }
                drag = 0f
            },
        ) { change, amount ->
            change.consume()
            drag += amount
        }
    }
}

/**
 * List surface. In paged mode a vertical swipe turns one page and the list
 * never flings; smooth mode scrolls normally. No page buttons are shown.
 */
@Composable
fun <T> EinkList(
    entries: List<T>,
    empty: String,
    paged: Boolean = true,
    state: LazyListState = rememberLazyListState(),
    scrollToEndRequest: Long? = null,
    itemKey: ((T) -> Any)? = null,
    row: @Composable (T) -> Unit,
) {
    val palette = LocalEink.current
    val listState = state
    val density = LocalDensity.current
    // Scroll only when navigation asks for it, and remember that request so
    // returning from a subview restores the saved position instead of jumping.
    var lastScrollRequest by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(scrollToEndRequest) {
        val request = scrollToEndRequest ?: return@LaunchedEffect
        if (request != lastScrollRequest) {
            lastScrollRequest = request
            if (entries.isNotEmpty()) listState.scrollToItem(entries.lastIndex)
        }
    }
    if (entries.isEmpty()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(palette.bg)
                .padding(horizontal = ScreenPadding, vertical = 12.dp),
        ) {
            Text(empty, color = palette.fg, fontSize = 13.sp, fontStyle = FontStyle.Italic)
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.bg)) {
            val pagePx = with(density) { maxHeight.toPx() }
            val swipe = pagedSwipe(paged, pagePx) { delta -> listState.scrollBy(delta) }
            LazyColumn(
                state = listState,
                userScrollEnabled = !paged,
                modifier = Modifier.fillMaxSize().then(swipe),
            ) {
                if (itemKey != null) {
                    items(entries, key = itemKey) { item -> row(item) }
                } else {
                    items(entries) { item -> row(item) }
                }
            }
        }
    }
}

/**
 * Form surface with the same scrolling behavior as lists: paged swipes when
 * enabled, otherwise ordinary smooth scrolling.
 */
@Composable
fun EinkScrollColumn(
    paged: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalEink.current
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pagePx = with(density) { maxHeight.toPx() }
        val swipe = pagedSwipe(paged, pagePx) { delta -> scroll.scrollBy(delta) }
        Column(
            Modifier
                .fillMaxSize()
                .background(palette.bg)
                .then(swipe)
                .verticalScroll(scroll, enabled = !paged),
            content = content,
        )
    }
}

/** Section header: uppercase 10 sp bold, 8 dp above, 2 dp below. */
@Composable
fun EinkSection(title: String, addLabel: String = "Add", onAdd: (() -> Unit)? = null) {
    val palette = LocalEink.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            color = palette.fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (onAdd != null) {
            IconAction(R.drawable.ic_add, addLabel, width = 36.dp, height = 36.dp, onClick = onAdd)
        }
    }
}

/**
 * The one compound row: bold title, optional italic secondary line, one
 * trailing affordance on the right (chevron, kebab or check).
 */
@Composable
fun EinkItemRow(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalEink.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.fg,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = palette.fg,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionRow(
    title: String,
    value: String? = null,
    icon: Int? = null,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalEink.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = palette.fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            color = palette.fg,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            Text(
                text = value,
                color = palette.fg,
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    secret: Boolean = false,
    numeric: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    placeholder: String = "",
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEink.current
    Column(modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 3.dp)) {
        Text(label, color = palette.fg, fontSize = 11.sp, fontStyle = FontStyle.Italic)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    textStyle = TextStyle(
                        color = palette.fg,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(palette.fg),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = if (numeric) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions.Default
                    },
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth()) {
                            if (value.isEmpty() && placeholder.isNotEmpty()) {
                                Text(
                                    placeholder,
                                    color = palette.fg,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailing?.invoke()
        }
        // A solid 1 dp rule at 25% ink, matching maildirt. A 1 px drawLine at
        // the same alpha renders half as dark after anti-aliasing.
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.fg.copy(alpha = 0.25f)))
    }
}

@Composable
fun FormError(message: String) {
    if (message.isEmpty()) return
    val palette = LocalEink.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Error", color = palette.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            text = message,
            color = palette.fg,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
fun EmptyAction(text: String, action: String, onClick: () -> Unit) {
    val palette = LocalEink.current
    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        Text(text, color = palette.fg, fontSize = 13.sp, fontStyle = FontStyle.Italic)
        Spacer(Modifier.height(8.dp))
        Text(
            text = action,
            color = palette.fg,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clickable { onClick() }
                .padding(vertical = 8.dp),
        )
    }
}

/** Square, flat, bordered menu used by every kebab and picker. */
@Composable
fun EinkMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalEink.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RectangleShape,
        containerColor = palette.bg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, palette.fg),
        content = content,
    )
}

@Composable
fun EinkMenuItem(
    text: String,
    trailingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val palette = LocalEink.current
    DropdownMenuItem(
        text = { Text(text, color = palette.fg, fontSize = 16.sp) },
        onClick = onClick,
        modifier = Modifier.height(38.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        trailingIcon = trailingIcon,
    )
}
