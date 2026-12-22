package com.justtrack.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.ThemeAppearanceMode

data class TrackerSemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val transfer: Color,
    val isDark: Boolean,
)

val LocalAnimationsEnabled = staticCompositionLocalOf { true }

val LocalHapticsEnabled = staticCompositionLocalOf { true }

val LocalPrivacyBlur = staticCompositionLocalOf { false }

val LocalTrackerColors = staticCompositionLocalOf {
    TrackerSemanticColors(
        income = Color(0xFF259B5C),
        incomeContainer = Color(0xFFD7F5E3),
        onIncomeContainer = Color(0xFF00381C),
        expense = Color(0xFFE05252),
        expenseContainer = Color(0xFFFFDAD8),
        onExpenseContainer = Color(0xFF4A0709),
        transfer = Color(0xFF3F7EE8),
        isDark = false,
    )
}

private val ANDROIDS_OWN_INVERSE = listOf(androidx.compose.material3.lightColorScheme(), androidx.compose.material3.darkColorScheme()).map { it.inversePrimary }
private val ANDROIDS_OWN = listOf(androidx.compose.material3.lightColorScheme(), androidx.compose.material3.darkColorScheme()).map { it.surfaceContainerHighest }

@Composable
fun JustTrackTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.JUST_TRACK_CORE,
    appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.SYSTEM,
    animationsEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    privacyBlurEnabled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when {
        themeStyle == AppThemeStyle.AMOLED_BLACK && appearanceMode == ThemeAppearanceMode.SYSTEM -> true
        appearanceMode == ThemeAppearanceMode.DARK -> true
        appearanceMode == ThemeAppearanceMode.LIGHT -> false
        else -> systemDark
    }

    val context = LocalContext.current
    fun schemeFor(useDark: Boolean): ColorScheme = when (themeStyle) {
        AppThemeStyle.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (useDark) MidnightDarkScheme else MidnightLightScheme
            }
        }
        AppThemeStyle.JUST_TRACK_CORE -> if (useDark) ClassicDarkScheme else ClassicLightScheme
        AppThemeStyle.AMOLED_BLACK -> if (useDark) AmoledDarkScheme else AmoledLightFallbackScheme
        AppThemeStyle.MIDNIGHT_INDIGO -> if (useDark) MidnightDarkScheme else MidnightLightScheme
        AppThemeStyle.FOREST_MINT -> if (useDark) ForestDarkScheme else ForestLightScheme
        AppThemeStyle.SUNSET_AMBER -> if (useDark) SunsetDarkScheme else SunsetLightScheme
        AppThemeStyle.OCEAN_TEAL -> if (useDark) OceanDarkScheme else OceanLightScheme
        AppThemeStyle.ROSE_QUARTZ -> if (useDark) RoseDarkScheme else RoseLightScheme
        AppThemeStyle.CYBER_LAVENDER -> if (useDark) LavenderDarkScheme else LavenderLightScheme
        AppThemeStyle.WARM_ESPRESSO -> if (useDark) EspressoDarkScheme else EspressoLightScheme
        AppThemeStyle.NORDIC_FROST -> if (useDark) NordicDarkScheme else NordicLightScheme
        AppThemeStyle.GOLD_OBSIDIAN -> if (useDark) GoldDarkScheme else GoldLightScheme
        AppThemeStyle.CHERRY_BLOSSOM -> if (useDark) CherryDarkScheme else CherryLightScheme
        AppThemeStyle.GRAPHITE_MONO -> if (useDark) GraphiteDarkScheme else GraphiteLightScheme
        AppThemeStyle.TROPICAL_LIME -> if (useDark) LimeDarkScheme else LimeLightScheme
        AppThemeStyle.ROYAL_PLUM -> if (useDark) PlumDarkScheme else PlumLightScheme
    }
    val base = schemeFor(useDark)
    // The palettes don't name colours for messages at the bottom, and Android's purple filled the gap in "Undo".
    val colorScheme = if (base.inversePrimary !in ANDROIDS_OWN_INVERSE) base else base.copy(
        inverseSurface = base.onSurface, inverseOnSurface = base.surface, inversePrimary = schemeFor(!useDark).primary,
    )

    val semanticColors = if (useDark) {
        TrackerSemanticColors(
            income = Color(0xFF56DF99),
            incomeContainer = Color(0xFF103B25),
            onIncomeContainer = Color(0xFFB4F7D2),
            expense = Color(0xFFFF7A7A),
            expenseContainer = Color(0xFF4A161A),
            onExpenseContainer = Color(0xFFFFD6D6),
            transfer = Color(0xFF79B4FF),
            isDark = true,
        )
    } else {
        TrackerSemanticColors(
            income = Color(0xFF1F9D5A),
            incomeContainer = Color(0xFFD5F6E3),
            onIncomeContainer = Color(0xFF04381B),
            expense = Color(0xFFDB4747),
            expenseContainer = Color(0xFFFFDFDF),
            onExpenseContainer = Color(0xFF4F0909),
            transfer = Color(0xFF286BE0),
            isDark = false,
        )
    }

    CompositionLocalProvider(
        LocalTrackerColors provides semanticColors,
        LocalAnimationsEnabled provides animationsEnabled,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalPrivacyBlur provides privacyBlurEnabled,
    ) {
        MaterialTheme(
            // The app's own palettes stop one shade short, and Android's purple-grey filled the gap.
            colorScheme = if (colorScheme.surfaceContainerHighest in ANDROIDS_OWN) colorScheme.copy(surfaceContainerHighest = androidx.compose.ui.graphics.lerp(colorScheme.surfaceContainerHigh, colorScheme.onSurface, 0.05f)) else colorScheme,
            typography = Typography,
            content = content,
        )
    }
}

fun themePreviewSwatches(style: AppThemeStyle): List<Color> = when (style) {
    AppThemeStyle.MATERIAL_YOU -> listOf(Color(0xFF6750A4), Color(0xFFD0BCFF), Color(0xFF625B71))
    AppThemeStyle.JUST_TRACK_CORE -> listOf(Color(0xFF1F8A5B), Color(0xFFE05252), Color(0xFFF6F8F7))
    AppThemeStyle.AMOLED_BLACK -> listOf(Color(0xFF000000), Color(0xFF4CE5A5), Color(0xFFFF6E7F))
    AppThemeStyle.MIDNIGHT_INDIGO -> listOf(Color(0xFF4355B9), Color(0xFFBAC3FF), Color(0xFF0E101C))
    AppThemeStyle.FOREST_MINT -> listOf(Color(0xFF146C4D), Color(0xFF89D5B2), Color(0xFFF5FBF6))
    AppThemeStyle.SUNSET_AMBER -> listOf(Color(0xFFB24B1D), Color(0xFFFFB599), Color(0xFFFFF8F6))
    AppThemeStyle.OCEAN_TEAL -> listOf(Color(0xFF006A67), Color(0xFF80D5D1), Color(0xFF0E1515))
    AppThemeStyle.ROSE_QUARTZ -> listOf(Color(0xFF9C4166), Color(0xFFFFB0CB), Color(0xFFFFF8F8))
    AppThemeStyle.CYBER_LAVENDER -> listOf(Color(0xFF6847C0), Color(0xFFD0BCFF), Color(0xFF12101A))
    AppThemeStyle.WARM_ESPRESSO -> listOf(Color(0xFF7A563C), Color(0xFFEDBC9B), Color(0xFF16110E))
    AppThemeStyle.NORDIC_FROST -> listOf(Color(0xFF196584), Color(0xFF90CDF4), Color(0xFF0E1418))
    AppThemeStyle.GOLD_OBSIDIAN -> listOf(Color(0xFFF2C94C), Color(0xFF0B0B0D), Color(0xFFFFE086))
    AppThemeStyle.CHERRY_BLOSSOM -> listOf(Color(0xFFA8325A), Color(0xFFFFB1C6), Color(0xFFFFF8F8))
    AppThemeStyle.GRAPHITE_MONO -> listOf(Color(0xFF45474D), Color(0xFF2B5BD7), Color(0xFFF8F8F9))
    AppThemeStyle.TROPICAL_LIME -> listOf(Color(0xFF4C6700), Color(0xFFC6F06A), Color(0xFF00696B))
    AppThemeStyle.ROYAL_PLUM -> listOf(Color(0xFF6E3A7E), Color(0xFFE9C349), Color(0xFF171218))
}
