package com.bekroid.android

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowGeometryTest {
    @Test
    fun initialSizeKeepsWindowInsideSafeScreenMargins() {
        val size = WindowGeometry.initialSize(1200, 800, 340, 440)
        assertEquals(744, size.width)
        assertEquals(496, size.height)
    }

    @Test
    fun initialSizeNeverExceedsSmallScreen() {
        val size = WindowGeometry.initialSize(240, 320, 500, 700)
        assertEquals(216, size.width)
        assertEquals(262, size.height)
    }

    @Test
    fun dragPositionIsClampedToVisibleDesktopArea() {
        val position = WindowGeometry.clampPosition(
            x = 900f, y = -50f,
            windowWidth = 400, windowHeight = 300,
            desktopWidth = 1000, desktopHeight = 800,
            topInset = 24, bottomInset = 70
        )
        assertEquals(600f, position.x)
        assertEquals(24f, position.y)
    }

    @Test
    fun dragPositionCannotMovePastBottomOrLeftEdges() {
        val position = WindowGeometry.clampPosition(
            x = -40f, y = 900f,
            windowWidth = 400, windowHeight = 300,
            desktopWidth = 1000, desktopHeight = 800,
            topInset = 24, bottomInset = 70
        )
        assertEquals(0f, position.x)
        assertEquals(430f, position.y)
    }
}
