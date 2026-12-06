package com.bekroid.android

import kotlin.math.max

/**
 * Pure geometry rules for Bekroid desktop windows.
 *
 * Kept separate from Android Views so the sizing and drag boundaries can be
 * unit-tested without a device or an Activity.
 */
internal object WindowGeometry {
    data class Size(val width: Int, val height: Int)
    data class Position(val x: Float, val y: Float)

    fun initialSize(
        screenWidth: Int,
        screenHeight: Int,
        requestedWidth: Int,
        requestedHeight: Int
    ): Size {
        val safeScreenWidth = screenWidth.coerceAtLeast(1)
        val safeScreenHeight = screenHeight.coerceAtLeast(1)
        val maxWidth = (safeScreenWidth * 0.90f).toInt().coerceAtLeast(1)
        val maxHeight = (safeScreenHeight * 0.82f).toInt().coerceAtLeast(1)
        val width = max(requestedWidth, (safeScreenWidth * 0.62f).toInt()).coerceIn(1, maxWidth)
        val height = max(requestedHeight, (safeScreenHeight * 0.62f).toInt()).coerceIn(1, maxHeight)
        return Size(width, height)
    }

    fun clampPosition(
        x: Float,
        y: Float,
        windowWidth: Int,
        windowHeight: Int,
        desktopWidth: Int,
        desktopHeight: Int,
        topInset: Int,
        bottomInset: Int
    ): Position {
        val maxX = (desktopWidth - windowWidth).coerceAtLeast(0)
        val minY = topInset.coerceAtLeast(0)
        val maxY = (desktopHeight - windowHeight - bottomInset).coerceAtLeast(minY)
        return Position(
            x.coerceIn(0f, maxX.toFloat()),
            y.coerceIn(minY.toFloat(), maxY.toFloat())
        )
    }
}
