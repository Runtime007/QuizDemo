package dev.pokeatlas.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.pokeatlas.domain.SpeciesColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class PaletteTest {
    @Test fun eachColorHasItsOwnOpaqueSurface() {
        val surfaces = SpeciesColor.entries.map { it.background }
        assertTrue(surfaces.all { it.alpha == 1f })
        assertEquals(surfaces.size, surfaces.distinct().size)
        assertEquals(Color.White, SpeciesColor.WHITE.background)
        assertEquals(Mint, SpeciesColor.UNKNOWN.background)
    }

    @Test fun speciesTextRemainsReadableOnAllSurfaces() {
        for (color in SpeciesColor.entries) {
            val fg = color.foreground.luminance()
            val bg = color.background.luminance()
            val contrast = (max(fg, bg) + 0.05f) / (min(fg, bg) + 0.05f)
            assertTrue("Insufficient contrast on $color: $contrast", contrast >= 4.5f)
        }
    }
}
