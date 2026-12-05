package sa.harithi.masrofati.ui.theme

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.datastore.ThemeMode

/** أنماط التطبيق: لكل نمط مخطط ألوان كامل للوضعين الفاتح والداكن (انظر Palettes.kt). */
enum class AppPalette(@StringRes val label: Int, val light: ColorScheme, val dark: ColorScheme) {
    TEAL(R.string.palette_teal, TEAL_LIGHT, TEAL_DARK),
    EMERALD(R.string.palette_emerald, EMERALD_LIGHT, EMERALD_DARK),
    NAVY_GOLD(R.string.palette_navy_gold, NAVY_GOLD_LIGHT, NAVY_GOLD_DARK),
    MAROON(R.string.palette_maroon, MAROON_LIGHT, MAROON_DARK),
    VIOLET(R.string.palette_violet, VIOLET_LIGHT, VIOLET_DARK),
    ;

    companion object {
        fun fromName(name: String?): AppPalette = entries.firstOrNull { it.name == name } ?: TEAL
    }
}

@Composable
fun AppTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    palette: AppPalette = AppPalette.TEAL,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> palette.dark
        else -> palette.light
    }
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, content = content)
    }
}

/** الوضع الداكن الفعلي (حسب اختيار المستخدم) لألوان التصنيفات والرسوم. */
val LocalDarkTheme = staticCompositionLocalOf { false }
