package com.justtrack.app.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class TextSize(val label: String, val scale: Float) { SMALL("Compact", 0.9f), NORMAL("Default", 1f), LARGE("Large", 1.12f), XL("Extra large", 1.25f) }
enum class Corners(val label: String, val small: Int, val medium: Int, val large: Int) {
    SHARP("Crisp", 4, 6, 10), SOFT("Soft", 8, 12, 16), ROUND("Round", 12, 18, 28), PILL("Bubbly", 18, 26, 36)
}
enum class TypeFace(val label: String, val family: FontFamily) {
    DEFAULT("Clean", FontFamily.Default), SERIF("Editorial", FontFamily.Serif), MONO("Receipt", FontFamily.Monospace), CURSIVE("Handwritten", FontFamily.Cursive)
}

data class LookState(val text: TextSize = TextSize.NORMAL, val corners: Corners = Corners.ROUND, val face: TypeFace = TypeFace.DEFAULT)

/** Small looks settings kept app-wide: text size, corners and font. */
object Look {
    private val _state = MutableStateFlow(LookState())
    val state: StateFlow<LookState> = _state
    private var ctx: Context? = null

    fun init(context: Context) {
        if (ctx != null) return
        ctx = context.applicationContext
        val p = context.getSharedPreferences("look", Context.MODE_PRIVATE)
        _state.value = LookState(
            runCatching { TextSize.valueOf(p.getString("text", "")!!) }.getOrDefault(TextSize.NORMAL),
            runCatching { Corners.valueOf(p.getString("corners", "")!!) }.getOrDefault(Corners.ROUND),
            runCatching { TypeFace.valueOf(p.getString("face", "")!!) }.getOrDefault(TypeFace.DEFAULT),
        )
    }

    fun set(new: LookState) {
        _state.value = new
        ctx?.getSharedPreferences("look", Context.MODE_PRIVATE)?.edit()
            ?.putString("text", new.text.name)?.putString("corners", new.corners.name)?.putString("face", new.face.name)?.apply()
    }

    fun shapes(c: Corners) = Shapes(
        extraSmall = RoundedCornerShape(c.small.dp / 2), small = RoundedCornerShape(c.small.dp),
        medium = RoundedCornerShape(c.medium.dp), large = RoundedCornerShape(c.large.dp), extraLarge = RoundedCornerShape((c.large + 6).dp),
    )

    fun typography(base: Typography, f: TypeFace): Typography {
        if (f == TypeFace.DEFAULT) return base
        fun TextStyle.w() = copy(fontFamily = f.family)
        return base.copy(
            displayLarge = base.displayLarge.w(), displayMedium = base.displayMedium.w(), displaySmall = base.displaySmall.w(),
            headlineLarge = base.headlineLarge.w(), headlineMedium = base.headlineMedium.w(), headlineSmall = base.headlineSmall.w(),
            titleLarge = base.titleLarge.w(), titleMedium = base.titleMedium.w(), titleSmall = base.titleSmall.w(),
            bodyLarge = base.bodyLarge.w(), bodyMedium = base.bodyMedium.w(), bodySmall = base.bodySmall.w(),
            labelLarge = base.labelLarge.w(), labelMedium = base.labelMedium.w(), labelSmall = base.labelSmall.w(),
        )
    }
}
