package com.tertiaryinfotech.tapcard.util

/**
 * A crop frame in unit coordinates of a photo (0..1, top-left origin).
 * Plain Kotlin, so the geometry is unit-tested on the JVM.
 */
data class UnitRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top

    /** Covers (almost) all of the photo: nothing worth cropping. */
    val isWhole get() = left < 0.005f && top < 0.005f && right > 0.995f && bottom > 0.995f

    companion object {
        val WHOLE = UnitRect(0f, 0f, 1f, 1f)
    }
}

/** The crop frame's drag handles: four corners and four edge midpoints. */
enum class CropHandle(val movesLeft: Boolean, val movesTop: Boolean, val movesRight: Boolean, val movesBottom: Boolean) {
    TOP_LEFT(true, true, false, false),
    TOP(false, true, false, false),
    TOP_RIGHT(false, true, true, false),
    RIGHT(false, false, true, false),
    BOTTOM_RIGHT(false, false, true, true),
    BOTTOM(false, false, false, true),
    BOTTOM_LEFT(true, false, false, true),
    LEFT(true, false, false, false);

    /** The handle's position on [r] (unit space). */
    fun x(r: UnitRect) = if (movesLeft) r.left else if (movesRight) r.right else (r.left + r.right) / 2
    fun y(r: UnitRect) = if (movesTop) r.top else if (movesBottom) r.bottom else (r.top + r.bottom) / 2
}

object CropMath {
    /**
     * [rect] after dragging [handle] by ([dx], [dy]) in unit space; a null handle
     * moves the whole frame. Stays inside the photo and no smaller than the minimum.
     */
    fun adjusted(rect: UnitRect, handle: CropHandle?, dx: Float, dy: Float, minWidth: Float, minHeight: Float): UnitRect {
        if (handle == null) {
            val left = (rect.left + dx).coerceIn(0f, 1f - rect.width)
            val top = (rect.top + dy).coerceIn(0f, 1f - rect.height)
            return UnitRect(left, top, left + rect.width, top + rect.height)
        }
        var left = rect.left
        var top = rect.top
        var right = rect.right
        var bottom = rect.bottom
        if (handle.movesLeft) left = (left + dx).coerceAtLeast(0f).coerceAtMost(right - minWidth)
        if (handle.movesRight) right = (right + dx).coerceAtMost(1f).coerceAtLeast(left + minWidth)
        if (handle.movesTop) top = (top + dy).coerceAtLeast(0f).coerceAtMost(bottom - minHeight)
        if (handle.movesBottom) bottom = (bottom + dy).coerceAtMost(1f).coerceAtLeast(top + minHeight)
        return UnitRect(left, top, right, bottom)
    }

    /**
     * The handle under a touch at ([x], [y]) (unit space) within [reachX]/[reachY]
     * (the finger's reach, in unit space), nearest first; null when none is in reach.
     */
    fun handleAt(rect: UnitRect, x: Float, y: Float, reachX: Float, reachY: Float): CropHandle? =
        CropHandle.entries
            .filter { kotlin.math.abs(it.x(rect) - x) <= reachX && kotlin.math.abs(it.y(rect) - y) <= reachY }
            .minByOrNull {
                val ex = (it.x(rect) - x) / reachX
                val ey = (it.y(rect) - y) / reachY
                ex * ex + ey * ey
            }

    /** Whether ([x], [y]) is inside [rect] (a drag there moves the frame). */
    fun contains(rect: UnitRect, x: Float, y: Float) = x in rect.left..rect.right && y in rect.top..rect.bottom

    /** Pixel bounds of [rect] in a [width] x [height] photo, clamped and at least 1 px. */
    fun pixels(rect: UnitRect, width: Int, height: Int): IntArray {
        val l = (rect.left * width).toInt().coerceIn(0, width - 1)
        val t = (rect.top * height).toInt().coerceIn(0, height - 1)
        val r = Math.round(rect.right * width).coerceIn(l + 1, width)
        val b = Math.round(rect.bottom * height).coerceIn(t + 1, height)
        return intArrayOf(l, t, r - l, b - t)   // x, y, width, height
    }
}
