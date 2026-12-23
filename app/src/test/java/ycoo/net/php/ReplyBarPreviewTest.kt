package ycoo.net.php

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 渲染帖子底部双胶囊与回复编辑条，便于合并前肉眼确认布局。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
class ReplyBarPreviewTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var controller: org.robolectric.android.controller.ActivityController<ComponentActivity>
    private lateinit var activity: ComponentActivity
    @Before fun launch() { controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible(); activity = controller.get() }
    @After fun dispose() { controller.pause().stop().destroy() }

    private fun setup(): Site {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("compose.v1", 0).edit().clear().putBoolean("imported", true).putInt("themeMode", 2).commit()
        return Site(app, startSession = false)
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val file = File("build/previews/$name.png"); file.parentFile.mkdirs()
        file.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun renderActionBarAndReplySheet() {
        val site = setup()
        // 液态玻璃开启，覆盖 kyant drawBackdrop 分支。
        site.prefs.edit().putBoolean("liquidGlass", true).commit()
        val nav = Nav()
        val thread = org.json.JSONObject().put("recommends", 10).put("replies", 487)
        activity.setContent {
            OriginalTheme(site) {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xff1b1b1f))) {
                    Column {
                        ThreadActionBar(site, nav, "169692", thread, {}, {})
                        ReplyEditorSheet(site, nav, "2", "169692", "", "", onDismiss = {})
                    }
                }
            }
        }
        shot("reply-bar")
    }
}
