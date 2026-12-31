package eu.clearcal.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The roles of [ClearLight] and [ClearDark] under the names all clear apps use. */
data class ClearColors(
    val page: Color,
    val bar: Color,
    val raised: Color,
    val tint: Color,
    val soft: Color,
    val action: Color,
    val onAction: Color,
    val heading: Color,
    val body: Color,
    val mark: Color,
    val outline: Color,
    val error: Color,
)

private fun ColorScheme.toClear() = ClearColors(
    page = background, bar = surfaceContainer, raised = surfaceContainerHigh, tint = tertiaryContainer, soft = surfaceContainerHighest,
    action = primary, onAction = onPrimary, heading = onSurface, body = onSurfaceVariant,
    mark = tertiary, outline = outline, error = error,
)

private val Light = ClearLight.toClear()
private val Dark = ClearDark.toClear()

val LocalClearColors = staticCompositionLocalOf { Light }

@Composable
fun ClearCalTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalClearColors provides if (darkTheme) Dark else Light) {
        MaterialTheme(colorScheme = if (darkTheme) ClearDark else ClearLight, typography = ClearTypography, content = content)
    }
}

/** The heading of a page looks the same on the info page as everywhere else. */
private val ClearTypography = Typography().run {
    copy(titleLarge = titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold))
}
