package dev.breezy.browser.media

import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class PlayerActivityTest {
    @Test fun opensAndClosesWithoutCrashing() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val file = java.io.File(app.cacheDir, "clip.mp4").apply { writeBytes(ByteArray(16)) }
        val intent = PlayerActivity.intent(app, Uri.fromFile(file), title = "Clip", headers = mapOf("Referer" to "https://example.com/"))
        val controller = Robolectric.buildActivity(PlayerActivity::class.java, intent).setup()
        assertFalse(controller.get().isFinishing)
        // Screenshot for review (build/screenshots/current/player.png).
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
        val root = controller.get().window.decorView
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(1600, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(900, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1600, 900)
        val bmp = android.graphics.Bitmap.createBitmap(1600, 900, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bmp))
        java.io.File("build/screenshots/current").mkdirs()
        java.io.File("build/screenshots/current/player.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        controller.pause().stop().destroy()
    }

    @Test fun finishesWithoutAUri() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = Robolectric.buildActivity(PlayerActivity::class.java, android.content.Intent(app, PlayerActivity::class.java)).create()
        assertTrue(controller.get().isFinishing)
    }

    @Test fun playsVideoAndAudioOnly() {
        assertTrue(PlayerActivity.canPlay("video/mp4"))
        assertTrue(PlayerActivity.canPlay("audio/mpeg"))
        assertFalse(PlayerActivity.canPlay("application/pdf"))
        assertFalse(PlayerActivity.canPlay(null))
    }
}
