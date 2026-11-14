package com.gilgamesh.maildirt

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Shared visual language: one section header, form field, row and status block everywhere. */
internal val ScreenPadding = 12.dp

@Composable
internal fun SectionHeader(
    title: String,
    addLabel: String = "Add",
    indent: Dp = ScreenPadding,
    onAdd: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indent, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (onAdd != null) {
            BarIcon(R.drawable.ic_add, addLabel, size = 32.dp) { onAdd() }
        }
    }
}

@Composable
internal fun ValueRow(
    title: String,
    value: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            Text(
                value,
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
internal fun CheckRow(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterEnd) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = "Selected",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}


@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        if (label != null) {
            Text(label, fontSize = 11.sp, fontStyle = FontStyle.Italic)
        }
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
                        color = Color.Black,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(Color.Black),
                    keyboardOptions = keyboardOptions,
                    visualTransformation = visualTransformation,
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth()) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(
                                    placeholder,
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
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(alpha = 0.25f)))
    }
}

/** Compose variant: placeholder-only, no persistent label, so text starts at the screen margin. */
@Composable
internal fun FormValueField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onFocus: (() -> Unit)? = null,
) {
    val oneLine = minLines == 1
    Column(Modifier.fillMaxWidth().padding(vertical = if (oneLine) 0.dp else 3.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = false,
            minLines = minLines,
            textStyle = TextStyle(
                        color = Color.Black,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
            cursorBrush = SolidColor(Color.Black),
            keyboardOptions = keyboardOptions,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (oneLine) Modifier.heightIn(min = 36.dp) else Modifier)
                .then(
                    if (onFocus != null) {
                        Modifier.onFocusChanged { if (it.isFocused) onFocus() }
                    } else {
                        Modifier
                    },
                ),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().then(if (oneLine) Modifier.heightIn(min = 36.dp) else Modifier),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.text.isEmpty()) {
                        Text(
                            placeholder,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                    inner()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.Black.copy(alpha = 0.25f)))
    }
}

@Composable
internal fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String?,
    visible: Boolean,
    onToggleVisible: () -> Unit,
) {
    FormField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            androidx.compose.ui.text.input.PasswordVisualTransformation()
        },
        trailing = {
            IconButton(onClick = onToggleVisible, modifier = Modifier.size(24.dp)) {
                Icon(
                    painter = painterResource(
                        if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                    ),
                    contentDescription = if (visible) "Hide" else "Show",
                    modifier = Modifier.size(16.dp),
                )
            }
        },
    )
}

/**
 * The one compound-item row used for identities, maildirs and messages.
 * Title is bold, subtitle is italic, trailing carries chevron/kebab/check.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ItemRow(
    title: @Composable RowScope.() -> Unit,
    subtitle: (@Composable () -> Unit)? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    horizontalPadding: Dp = ScreenPadding,
    verticalPadding: Dp = 4.dp,
    minHeight: Dp = 0.dp,
) {
    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier)
            .heightIn(min = minHeight)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.Top,
    ) {
        if (leading != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = leading)
        }
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                content = title,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                subtitle()
            }
        }
        trailing?.invoke()
    }
}

@Composable
internal fun ListRow(title: String, subtitle: String?, onClick: () -> Unit) {
    ItemRow(
        onClick = onClick,
        title = {
            Text(
                title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        },
        subtitle = subtitle?.takeIf { it.isNotBlank() }?.let {
            { Text(it, fontSize = 12.sp, fontStyle = FontStyle.Italic) }
        },
        trailing = { Text("\u203A", fontSize = 22.sp) },
    )
}

/** One compact menu row, shared by every kebab and picker dropdown. */
@Composable
internal fun CompactMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier.height(38.dp),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        trailingIcon = trailingIcon,
    )
}


internal fun roleLabel(role: FolderRole): String = when (role) {
    FolderRole.INBOX -> "Inbox"
    FolderRole.ARCHIVE -> "Archive"
    FolderRole.SENT -> "Sent"
    FolderRole.POSTPONED -> "Postponed"
    FolderRole.OTHER -> "Other"
}
