package com.example.data

import androidx.annotation.StringRes
import com.example.R

enum class SnowPreset(@StringRes val labelRes: Int) {
    SUAVE(R.string.preset_suave),
    INVIERNO(R.string.preset_invierno),
    VENTISCA(R.string.preset_ventisca),
    CRISTAL(R.string.preset_cristal);

    fun applyTo(current: SnowConfig): SnowConfig = when (this) {
        SUAVE -> current.copy(
            preset = this,
            intensity = 0.35f,
            fallSpeed = 0.55f,
            flakeSize = 0.85f,
            windStrength = 0.08f,
            showCrystalFlakes = false,
            opacity = 0.82f
        )
        INVIERNO -> current.copy(
            preset = this,
            intensity = 0.65f,
            fallSpeed = 0.85f,
            flakeSize = 1.05f,
            windStrength = 0.16f,
            showCrystalFlakes = true,
            opacity = 0.90f
        )
        VENTISCA -> current.copy(
            preset = this,
            intensity = 1.0f,
            fallSpeed = 1.40f,
            flakeSize = 1.15f,
            windStrength = 0.68f,
            showCrystalFlakes = false,
            opacity = 0.92f
        )
        CRISTAL -> current.copy(
            preset = this,
            intensity = 0.52f,
            fallSpeed = 0.65f,
            flakeSize = 1.38f,
            windStrength = -0.10f,
            showCrystalFlakes = true,
            opacity = 0.95f
        )
    }
}

enum class SnowTint(
    @StringRes val labelRes: Int,
    val baseColorArgb: Int,
    val shadowColorArgb: Int,
    val highlightColorArgb: Int
) {
    BLANCO_PURO(
        labelRes = R.string.tint_blanco,
        baseColorArgb = 0xFFFFFFFF.toInt(),
        shadowColorArgb = 0xFFD6E7F7.toInt(),
        highlightColorArgb = 0xFFFFFFFF.toInt()
    ),
    HIELO_AZUL(
        labelRes = R.string.tint_hielo,
        baseColorArgb = 0xFFE3F5FF.toInt(),
        shadowColorArgb = 0xFF9AD0F5.toInt(),
        highlightColorArgb = 0xFFF4FBFF.toInt()
    ),
    AURORA_SUAVE(
        labelRes = R.string.tint_aurora,
        baseColorArgb = 0xFFE8FFF8.toInt(),
        shadowColorArgb = 0xFF9BE7DB.toInt(),
        highlightColorArgb = 0xFFF4FFFC.toInt()
    ),
    CALIDO_LUZ(
        labelRes = R.string.tint_calido,
        baseColorArgb = 0xFFFFF8EE.toInt(),
        shadowColorArgb = 0xFFF2D4B3.toInt(),
        highlightColorArgb = 0xFFFFFDF9.toInt()
    )
}

data class SnowConfig(
    val preset: SnowPreset = SnowPreset.INVIERNO,
    val intensity: Float = 0.65f,
    val fallSpeed: Float = 0.85f,
    val flakeSize: Float = 1.05f,
    val windStrength: Float = 0.16f,
    val maxPileHeightDp: Float = 72f,
    val bottomMarginDp: Float = 0f,
    val opacity: Float = 0.90f,
    val autoMelt: Boolean = true,
    val tiltWindEnabled: Boolean = true,
    val shakeToClearEnabled: Boolean = true,
    val showCrystalFlakes: Boolean = true,
    val snowTint: SnowTint = SnowTint.BLANCO_PURO
)
