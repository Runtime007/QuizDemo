package dev.pokeatlas.ui

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import dev.pokeatlas.domain.SpeciesColor

internal val Ink = Color(0xFF153B35)
internal val Pine = Color(0xFF116651)
internal val Muted = Color(0xFF526B63)
internal val Paper = Color(0xFFF8F8F2)
internal val Mint = Color(0xFFDFEEE5)
internal val AtlasColors = lightColorScheme(
    primary = Pine,
    onPrimary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    outline = Color(0xFFC5D4C9),
)

internal val SpeciesColor.background: Color
    get() = when (this) {
        SpeciesColor.BLACK -> Color(0xFF22282C)
        SpeciesColor.BLUE -> Color(0xFFC8E5FF)
        SpeciesColor.BROWN -> Color(0xFFE5C6AB)
        SpeciesColor.GRAY -> Color(0xFFDBE0E2)
        SpeciesColor.GREEN -> Color(0xFFC9ECCF)
        SpeciesColor.PINK -> Color(0xFFFFD6E4)
        SpeciesColor.PURPLE -> Color(0xFFE1D6FB)
        SpeciesColor.RED -> Color(0xFFFFC6BC)
        SpeciesColor.WHITE -> Color.White
        SpeciesColor.YELLOW -> Color(0xFFFFE9A3)
        SpeciesColor.UNKNOWN -> Mint
    }

internal val SpeciesColor.foreground: Color
    get() = if (this == SpeciesColor.BLACK) Color.White else Ink
