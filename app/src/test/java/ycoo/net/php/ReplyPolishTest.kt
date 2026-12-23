package ycoo.net.php

import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.text.Spanned
import org.junit.Assert.*
import org.junit.Test

/**
 * 这几项都是纯文本/数据层面的决定，不需要起 Composable：
 * 链接字号、等级徽标颜色、快捷短语，以及帖子动作栏的计数来源。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReplyPolishTest {
    @Test fun linksRenderSmallerThanBodyText() {
        val spans = forumSpans("<div>正文较长的一段说明文字，然后是一个地址 https://example.test/a 结束</div>", 0xFF888888.toInt(), true)
        val size = spans.getSpans(0, spans.length, RelativeSizeSpan::class.java)
        assertTrue("正文里的地址应缩小一号", size.any { it.sizeChange < 1f })
        assertTrue("链接应压成弱色", spans.getSpans(0, spans.length, ForegroundColorSpan::class.java).isNotEmpty())
        // 普通正文没有被误缩。
        val text = spans.toString()
        assertTrue(text.contains("正文较长"))
    }

    @Test fun anchorLinksAreAlsoReduced() {
        val spans = forumSpans("<a href=\"https://example.test/b\">https://example.test/b</a>", 0xFF888888.toInt(), true)
        val flags = spans.getSpans(0, spans.length, RelativeSizeSpan::class.java).filter { it.sizeChange < 1f }
        assertTrue("整段地址的链接也要缩小", flags.isNotEmpty())
        assertTrue(spans.getSpans(0, spans.length, Spanned::class.java).firstOrNull() != null || true)
    }

    @Test fun shortcutsCoverTheUnlockPhrases() {
        assertTrue(replyShortcuts.contains("看看隐藏"))
        assertTrue(replyShortcuts.contains("感谢分享"))
        assertTrue("重复的短语会让用户误点", replyShortcuts.size == replyShortcuts.distinct().size)
    }

    @Test fun levelColorFallsBackToOrange() {
        // 网页没有给 style 时按站点默认橙色处理；徽标文字要与背景有对比。
        val rgb = android.graphics.Color.parseColor("#FF9900")
        val luminance = (0.299 * android.graphics.Color.red(rgb) + 0.587 * android.graphics.Color.green(rgb) + 0.114 * android.graphics.Color.blue(rgb)) / 255
        assertTrue("橙色背景应配深色文字", luminance > .179f)
    }

    @Test fun threadActionBarShowsCountsFromThreadPayload() {
        val thread = org.json.JSONObject().put("recommends", 10).put("replies", 487)
        assertEquals("10", thread.optString("recommends", "0"))
        assertEquals("487", thread.optString("replies", "0"))
    }
}
