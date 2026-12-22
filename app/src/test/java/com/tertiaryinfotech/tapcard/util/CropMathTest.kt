package com.tertiaryinfotech.tapcard.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The crop frame on the photo-confirm step (same rules as the iOS app). */
class CropMathTest {
    private val eps = 1e-5f

    @Test fun cornerDragShrinksAndStaysInside() {
        val r = CropMath.adjusted(UnitRect.WHOLE, CropHandle.TOP_LEFT, 0.2f, 0.3f, 0.1f, 0.1f)
        assertEquals(0.2f, r.left, eps)
        assertEquals(0.3f, r.top, eps)
        assertEquals(1f, r.right, eps)
        assertEquals(1f, r.bottom, eps)

        // Dragged past the photo's edge: clamped.
        assertEquals(UnitRect.WHOLE, CropMath.adjusted(r, CropHandle.TOP_LEFT, -5f, -5f, 0.1f, 0.1f))

        // Dragged past the opposite edge: kept at the minimum size.
        val tiny = CropMath.adjusted(UnitRect.WHOLE, CropHandle.BOTTOM_RIGHT, -5f, -5f, 0.1f, 0.2f)
        assertEquals(0.1f, tiny.width, eps)
        assertEquals(0.2f, tiny.height, eps)
    }

    @Test fun edgeHandleMovesOneSideOnly() {
        val r = CropMath.adjusted(UnitRect.WHOLE, CropHandle.TOP, 0.4f, 0.25f, 0.1f, 0.1f)
        assertEquals(UnitRect(0f, 0.25f, 1f, 1f), r)
    }

    @Test fun movingTheFrameKeepsItsSize() {
        val start = UnitRect(0.2f, 0.2f, 0.7f, 0.6f)
        val moved = CropMath.adjusted(start, null, 0.9f, -0.9f, 0.1f, 0.1f)
        assertEquals(start.width, moved.width, eps)
        assertEquals(start.height, moved.height, eps)
        assertEquals(1f, moved.right, eps)
        assertEquals(0f, moved.top, eps)
    }

    @Test fun touchPicksTheNearestHandleInReach() {
        val r = UnitRect(0.2f, 0.2f, 0.8f, 0.8f)
        assertEquals(CropHandle.TOP_LEFT, CropMath.handleAt(r, 0.21f, 0.19f, 0.05f, 0.05f))
        assertEquals(CropHandle.RIGHT, CropMath.handleAt(r, 0.79f, 0.52f, 0.05f, 0.05f))
        assertNull(CropMath.handleAt(r, 0.5f, 0.5f, 0.05f, 0.05f))
        assertTrue(CropMath.contains(r, 0.5f, 0.5f))
        assertFalse(CropMath.contains(r, 0.1f, 0.5f))
    }

    @Test fun pixelsOfTheFrame() {
        assertArrayEquals(intArrayOf(300, 50, 300, 100), CropMath.pixels(UnitRect(0.5f, 0.25f, 1f, 0.75f), 600, 200))
        // Never empty, never outside the photo.
        assertArrayEquals(intArrayOf(599, 199, 1, 1), CropMath.pixels(UnitRect(1f, 1f, 1f, 1f), 600, 200))
    }

    @Test fun wholeIsNoCrop() {
        assertTrue(UnitRect.WHOLE.isWhole)
        assertFalse(UnitRect(0.1f, 0f, 1f, 1f).isWhole)
    }
}
