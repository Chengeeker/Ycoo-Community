package ycoo.net.php

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class GalleryAnchorTest {
    private val source = Rect(10f, -20f, 170f, 140f)
    private val visible = Rect(10f, 0f, 170f, 140f)
    private val bar = Rect(0f, 0f, 400f, 60f)
    private val full = Rect(0f, 0f, 400f, 800f)

    @Test fun partialHeaderKeepsImagePlaneAndTheGlassStrip() {
        val anchor = galleryAnchor(source, visible, bar)!!
        assertEquals(source, anchor.bounds)
        assertEquals(80f, anchor.retainedHeight, 0f)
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

    @Test fun bottomBarMirrorsTheHeaderOnBothEndsOfTheFlight() {
        val image = Rect(10f, 0f, 170f, 140f)
        val nav = Rect(0f, 100f, 400f, 800f)
        val anchor = galleryAnchor(image, image, null, nav)!!
        assertEquals(40f, anchor.retainedBottom, 0f)
        assertEquals(0f, anchor.retainedHeight, 0f)
        // The strip behind the bar stays hidden until the flight is on its fullscreen half.
        assertEquals(Rect(10f, 0f, 170f, 100f), anchor.clipTo(full, 0f))
        assertEquals(100f, anchor.clipTo(full, .5f).bottom, .001f)
        assertEquals(450f, anchor.clipTo(full, .75f).bottom, .001f)
        assertEquals(full, anchor.clipTo(full, 1f))
        // An image fully under the bar has no landing frame at all.
        assertNull(galleryAnchor(Rect(10f, 200f, 170f, 320f), Rect(10f, 200f, 170f, 320f), null, nav))
        // A bar that starts below the image or sits beside it never masks the edge.
        assertEquals(image, galleryAnchor(image, image, null, Rect(0f, 140f, 400f, 800f))!!.visible)
        assertEquals(image, galleryAnchor(image, image, null, Rect(200f, 100f, 400f, 800f))!!.visible)
    }

    @Test fun bothBarsMaskTheirOwnEdgeAndStayReversible() {
        val image = Rect(10f, 0f, 170f, 600f)
        val anchor = galleryAnchor(image, image, Rect(0f, 0f, 400f, 60f), Rect(0f, 540f, 400f, 800f))!!
        assertEquals(Rect(10f, 60f, 170f, 540f), anchor.clipTo(full, 0f))
        assertEquals(Rect(0f, 0f, 400f, 800f), anchor.clipTo(full, 1f))
        val middle = anchor.clipTo(full, .5f)
        assertEquals(60f, middle.top, .001f)
        assertEquals(540f, middle.bottom, .001f)
        // Any interruption point must reproduce the same clip when the flight resumes.
        for (fraction in listOf(0f, .2f, .5f, .8f, 1f)) {
            val once = anchor.clipTo(full, fraction)
            assertEquals(once, anchor.clipTo(full, fraction))
            assertTrue(once.top <= once.bottom)
        }
    }

    @Test fun theFlyingSourceKeepsOnlyTheStripsItsBarsCover() {
        val image = Rect(10f, 0f, 170f, 600f)
        val header = galleryAnchor(image, image, Rect(0f, 0f, 400f, 60f), null)!!
        assertEquals(60f, header.retainedHeight, 0f)
        assertEquals(0f, header.retainedBottom, 0f)
        val footer = galleryAnchor(image, image, null, Rect(0f, 540f, 400f, 800f))!!
        assertEquals(0f, footer.retainedHeight, 0f)
        assertEquals(60f, footer.retainedBottom, 0f)
        val both = galleryAnchor(image, image, Rect(0f, 0f, 400f, 60f), Rect(0f, 540f, 400f, 800f))!!
        assertEquals(60f, both.retainedHeight, 0f)
        assertEquals(60f, both.retainedBottom, 0f)
        val open = galleryAnchor(image, image, null, null)!!
        assertEquals(0f, open.retainedHeight, 0f)
        assertEquals(0f, open.retainedBottom, 0f)
    }
}
