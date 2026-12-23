package ycoo.net.php

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
class SourceImportPreviewTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var controller: org.robolectric.android.controller.ActivityController<ComponentActivity>
    private lateinit var activity: ComponentActivity
    @Before fun launch() { controller = Robolectric.buildActivity(ComponentActivity::class.java).setup().visible(); activity = controller.get() }
    @After fun dispose() { controller.pause().stop().destroy() }

    private val json = "$ORIGIN/source/plugin/bphp_clouds/upload/264/20261117/11959e9a616c70718dc5497efd7dbabb.json"

    @Test fun renderSheet() {
        val name = "import-sheet"
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("compose.v1", 0).edit().clear().putBoolean("imported", true).putInt("themeMode", 2).commit()
        val site = Site(app, startSession = false)
        activity.setContent { OriginalTheme(site) { SourceImportSheet(site, Nav(), json, {}) } }
        rule.waitForIdle()
        val file = File("build/previews/$name.png"); file.parentFile.mkdirs()
        file.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
