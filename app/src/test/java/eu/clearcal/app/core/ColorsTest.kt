package eu.clearcal.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorsTest {
    @Test fun `every color of the palette has its own name`() =
        assertEquals(PALETTE.size, PALETTE.map(::colorName).distinct().size)

    @Test fun `other colors get the name of the closest one`() {
        assertEquals(ColorName.RED, colorName(0xFFD50000.toInt()))
        assertEquals(ColorName.GRAY, colorName(0xFF616161.toInt()))
        assertEquals(ColorName.GREEN, colorName(0xFF0B8043.toInt()))
        assertEquals(ColorName.YELLOW, colorName(0xFFF6BF26.toInt()))
        assertEquals(ColorName.BLUE, colorName(0xFF039BE5.toInt()))
    }
}
