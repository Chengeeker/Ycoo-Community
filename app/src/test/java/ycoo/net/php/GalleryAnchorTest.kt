package ycoo.net.php

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class GalleryAnchorTest {
    private val source = Rect(10f, -20f, 170f, 140f)
    private val visible = Rect(10f, 0f, 170f, 140f)
    private val bar = Rect(0f, 0f, 400f, 60f)
    private val full = Rect(0f, 0f, 400f, 800f)

    @Test fun partialHeaderKeepsImagePlaneAndFullInWindowBoundsForHostedFlight() {
        val anchor = galleryAnchor(source, visible, bar)!!
        assertEquals(source, anchor.bounds)
        assertEquals(80f, anchor.retainedHeight, 0f)
        assertEquals(visible, anchor.inWindow)
        assertEquals(visible, anchor.hostedClipTo(full, 0f))
        assertEquals(full, anchor.hostedClipTo(full, 1f))
        assertEquals(Rect(5f, 0f, 285f, 470f), anchor.hostedClipTo(full, .5f))
        assertEquals(Rect(10f, 60f, 170f, 140f), anchor.clipTo(full, 0f))
        assertEquals(60f, anchor.clipTo(full, .5f).top, .001f)
        assertEquals(full, anchor.clipTo(full, 1f))
        assertEquals(30f, anchor.clipTo(full, .75f).top, .001f)
    }

    @Test fun immersiveHeaderUsesItsActualPositionAndAncestorClipping() {
        val moving = galleryAnchor(source, visible, Rect(0f, -40f, 400f, 20f))!!
        assertEquals(20f, moving.visible.top, 0f)
        val hidden = galleryAnchor(source, visible, Rect(0f, -60f, 400f, 0f))!!
        assertEquals(visible, hidden.visible)
        assertEquals(0f, hidden.retainedHeight, 0f)
        assertEquals(hidden, galleryAnchor(source, visible, null))
        assertEquals(hidden, galleryAnchor(source, visible, Rect(200f, 0f, 400f, 60f)))
    }

    @Test fun coveredOrDetachedImagesDoNotHaveAFlightTarget() {
        assertNull(galleryAnchor(source, visible, Rect(0f, 0f, 400f, 140f)))
        assertNull(galleryAnchor(source, Rect.Zero, null))
    }

    @Test fun chromeAlphaFadesSymmetricallyFromZeroToSixtyPercent() {
        assertEquals(1f, galleryChromeAlpha(0f), 0f)
        assertEquals(0.5f, galleryChromeAlpha(0.3f), 0.001f)
        assertEquals(0f, galleryChromeAlpha(0.6f), 0f)
        assertEquals(0f, galleryChromeAlpha(1f), 0f)
        assertTrue(galleryChromeAlpha(0.15f) > galleryChromeAlpha(0.3f))
        assertTrue(galleryChromeAlpha(0.3f) > galleryChromeAlpha(0.45f))
    }
}
