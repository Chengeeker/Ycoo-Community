package ycoo.net.php

import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class ReadingPanesTest {
    @Test fun listAndDetailRequireLandscapeAndRoomForBothPanes() {
        assertNull(readingPanes(839.dp, 600.dp))
        assertNull(readingPanes(900.dp, 479.dp))
        assertNull(readingPanes(900.dp, 900.dp))
        assertNull(readingPanes(1024.dp, 1366.dp))
        assertNull(readingPanes(840.dp, 480.dp, start = 140.dp))
        val layout = checkNotNull(readingPanes(840.dp, 480.dp))
        assertTrue(layout.list >= 300.dp)
        assertTrue(layout.detail >= 400.dp)
        assertEquals(840f, (layout.list + layout.detail + 16.dp).value, .01f)
    }

    @Test fun respectsSeparatingHingeAndBothSystemInsets() {
        assertNull(readingPanes(1024.dp, 768.dp, hingeLeft = 300.dp, hingeRight = 312.dp))
        assertNull(readingPanes(1024.dp, 768.dp, hingeLeft = 620.dp, hingeRight = 632.dp))
        val panes = readingPanes(1024.dp, 768.dp, 16.dp, 24.dp, 500.dp, 524.dp)
        assertEquals(ReadingPanes(476.dp, 468.dp), panes)
    }

    @Test fun portalLinksReplaceSiblingsButLinksInsideTheThreadKeepTheirHistory() {
        val nav = Nav()
        nav.route("/thread-10-1-1.html")
        nav.route("/forum.php?mod=viewthread&tid=20", selectedTopic = "10")
        nav.route("/thread-30-1-1.html", selectedTopic = "10")
        assertEquals(listOf("thread:20"), nav.pages.map { it.route })
        nav.route("/thread-30-1-1.html")
        assertEquals(listOf("thread:20", "thread:30"), nav.pages.map { it.route })
        nav.back()
        assertEquals("thread:20", nav.current)
        nav.back()
        assertTrue(nav.pages.isEmpty())
    }

    @Test fun selectingAnotherTopicReplacesOnlyItsSiblingAndKeepsTheSource() {
        val nav = Nav()
        nav.open("forum:4")
        nav.selectTopic("10", null)
        nav.open("editor:4:10:7")
        nav.blockBack = true
        nav.selectTopic("20", "10")
        assertEquals("editor:4:10:7", nav.current)
        nav.blockBack = false
        nav.selectTopic("20", "10")
        assertEquals(listOf("forum:4", "thread:20"), nav.pages.map { it.route })
        nav.back()
        assertEquals("forum:4", nav.current)
        nav.open("thread:50")
        nav.open("thread:51")
        nav.back()
        assertEquals("thread:50", nav.current)
    }
}
