package ycoo.net.php

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.SheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
@OptIn(ExperimentalMaterial3Api::class)
class SourceImportSheetTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var controller: org.robolectric.android.controller.ActivityController<ComponentActivity>
    private lateinit var activity: ComponentActivity
    @Before fun launch() { controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible(); activity = controller.get() }
    @After fun dispose() { controller.pause().stop().destroy() }

    private val json = "$ORIGIN/source/plugin/bphp_clouds/upload/264/20261117/11959e9a616c70718dc5497efd7dbabb.json"

    private fun open(raw: String = json) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("compose.v1", 0).edit().clear().putBoolean("imported", true).commit()
        val site = Site(app, startSession = false)
        val nav = Nav().apply { importSource = raw }
        activity.setContent {
            OriginalTheme(site) {
                SourceImportSheet(site, nav, raw, { nav.importSource = null })
            }
        }
        rule.waitForIdle()
    }

    /**
     * 面板内容超过半屏时必须一次展开到底：停在半展开会截断正文，逼用户再手动上拉。
     * 停靠点由 OriginalBottomSheet 的默认策略决定，这里锁定该策略并确认面板确实弹出来了。
     */
    @Test fun importSheetSkipsTheHalfwayStop() {
        open()
        assertTrue("OriginalBottomSheet 必须跳过半展开停靠点", bottomSheetSkipsHalfway)
        rule.onNodeWithText("导入书源").assertIsDisplayed()
        rule.onNodeWithText("一键导入到阅读").assertIsDisplayed()
    }

    /** 操作按钮常驻：地址再长，三个操作也必须仍然存在且可点。 */
    @Test fun importActionsSurviveLongAddress() {
        val long = "$ORIGIN/source/plugin/bphp_clouds/upload/264/20261117/" + "a".repeat(180) + ".json"
        open(long)
        listOf("一键导入到阅读", "复制链接", "浏览器打开").forEach { rule.onNodeWithText(it).assertExists() }
    }

    /** 两个选项互斥：一个亮另一个必须暗，不能同时亮或同时暗。 */
    @Test fun sourceKindChipsAreMutuallyExclusive() {
        open()
        val book = rule.onNodeWithText("书源")
        val rss = rule.onNodeWithText("订阅源")
        book.assertIsSelected(); rss.assertIsNotSelected()

        rss.performClick(); rule.waitForIdle()
        rss.assertIsSelected(); book.assertIsNotSelected()
        rule.onNodeWithText("导入订阅源").assertIsDisplayed()

        book.performClick(); rule.waitForIdle()
        book.assertIsSelected(); rss.assertIsNotSelected()
        rule.onNodeWithText("导入书源").assertIsDisplayed()
    }

    /** 深链里写死的类型要带进面板，而不是一律当书源。 */
    @Test fun rssDeepLinkPreselectsSubscription() {
        assertEquals(false, sourceSchemeRss("legado://import/bookSource?src=https%3A%2F%2Fx.test%2Fa.json"))
        assertEquals(true, sourceSchemeRss("legado://import/rssSource?src=https%3A%2F%2Fx.test%2Fa.json"))
        assertNull(sourceSchemeRss(json))
        open("legado://import/rssSource?src=https%3A%2F%2Fx.test%2Fa.json")
        rule.onNodeWithText("订阅源").assertIsSelected()
        rule.onNodeWithText("导入订阅源").assertIsDisplayed()
    }
}
