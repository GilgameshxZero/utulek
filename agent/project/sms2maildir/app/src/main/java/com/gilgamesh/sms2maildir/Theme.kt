package com.gilgamesh.sms2maildir

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val InkBlack = Color(0xFF000000)
internal val InkWhite = Color(0xFFFFFFFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Sms2maildirTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = InkBlack,
                onPrimary = InkWhite,
                primaryContainer = InkBlack,
                onPrimaryContainer = InkWhite,
                inversePrimary = InkBlack,
                secondary = InkBlack,
                onSecondary = InkWhite,
                secondaryContainer = InkWhite,
                onSecondaryContainer = InkBlack,
                tertiary = InkBlack,
                onTertiary = InkWhite,
                tertiaryContainer = InkWhite,
                onTertiaryContainer = InkBlack,
                background = InkWhite,
                onBackground = InkBlack,
                surface = InkWhite,
                onSurface = InkBlack,
                surfaceVariant = InkWhite,
                onSurfaceVariant = InkBlack,
                surfaceTint = InkWhite,
                inverseSurface = InkBlack,
                inverseOnSurface = InkWhite,
                error = InkBlack,
                onError = InkWhite,
                errorContainer = InkWhite,
                onErrorContainer = InkBlack,
                outline = InkBlack,
                outlineVariant = InkBlack,
                scrim = InkBlack,
                surfaceBright = InkWhite,
                surfaceDim = InkWhite,
                surfaceContainerLowest = InkWhite,
                surfaceContainerLow = InkWhite,
                surfaceContainer = InkWhite,
                surfaceContainerHigh = InkWhite,
                surfaceContainerHighest = InkWhite,
            ),
            typography = Typography(
                bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
                bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
                titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            ),
            content = content,
        )
    }
}
