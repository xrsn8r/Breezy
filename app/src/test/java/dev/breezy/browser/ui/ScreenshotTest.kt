package dev.breezy.browser.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import dev.breezy.browser.AppSettings
import dev.breezy.browser.ui.theme.BreezyTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders Breezy's main screens to PNGs (build/screenshots/<set>/), so UI changes can be
 * reviewed without a device. Set -Dscreenshots.set=<name> to keep "before"/"after" sets apart.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h2400dp-night-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val out = File("build/screenshots/" + (System.getProperty("screenshots.set") ?: "current")).apply { mkdirs() }

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(app)
        dev.breezy.browser.data.Favicons.init(app)
        dev.breezy.browser.data.Bookmarks.init(app)
        dev.breezy.browser.data.History.init(app)
        dev.breezy.browser.data.Bookmarks.add("Breezy releases", "https://github.com/xrsn8r/Breezy/releases", "Dev")
        dev.breezy.browser.data.Bookmarks.add("Example", "https://example.com")
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun settingsExpanded() {
        compose.setContent { BreezyTheme(dark = true) { SettingsScreen(onDarkPagesChanged = {}, onDismiss = {}) } }
        shot("settings-collapsed")
        for (group in listOf("Appearance", "Search & browsing", "Privacy & security")) {
            compose.onNodeWithText(group).performClick()
        }
        shot("settings-expanded-1")
    }

    @Test fun settingsExpandedMore() {
        compose.setContent { BreezyTheme(dark = true) { SettingsScreen(onDarkPagesChanged = {}, onDismiss = {}) } }
        for (group in listOf("Shields", "Downloads & media", "Advanced")) {
            compose.onNodeWithText(group).performClick()
        }
        shot("settings-expanded-2")
    }

    @Test fun menu() {
        compose.setContent {
            BreezyTheme(dark = true) {
                MenuSheet(
                    tab = null, onNewTab = {}, onShare = {}, onSettings = {}, onBlockElement = {}, onUnlockScrolling = {},
                    onDiagnostics = {}, onAddToHome = {}, onAddAsFilterList = {}, onFind = {}, onReader = {}, onTranslate = {},
                    onTextSize = {}, onSpeed = {}, onNewPrivateTab = {}, onHistory = {}, onBookmarks = {}, onShields = {},
                    onDownloads = {}, onDismiss = {},
                )
            }
        }
        shot("menu")
    }

    @Test fun menuHaze() {
        compose.setContent {
            BreezyTheme(dark = true) {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFF7A2CFF), androidx.compose.ui.graphics.Color(0xFFFF3D7F), androidx.compose.ui.graphics.Color(0xFFFFCF3D))),
                    ),
                ) {
                    MenuSheet(
                        tab = null, hazeState = dev.chrisbanes.haze.rememberHazeState(),
                        onNewTab = {}, onShare = {}, onSettings = {}, onBlockElement = {}, onUnlockScrolling = {},
                        onDiagnostics = {}, onAddToHome = {}, onAddAsFilterList = {}, onFind = {}, onReader = {}, onTranslate = {},
                        onTextSize = {}, onSpeed = {}, onNewPrivateTab = {}, onHistory = {}, onBookmarks = {}, onShields = {},
                        onDownloads = {}, onDismiss = {},
                    )
                }
            }
        }
        shot("menu-haze")
    }

    @Test fun toolbar() {
        compose.setContent {
            BreezyTheme(dark = true) {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF1B3A2F)),
                ) {
                    MovableBrowserBar(
                        hazeState = dev.chrisbanes.haze.rememberHazeState(), expanded = true, tab = null, tabCount = 1,
                        shieldsActive = true, onShield = {}, onAddress = {}, onTabs = {}, onMenu = {}, onCopyLink = {},
                    )
                }
            }
        }
        shot("toolbar")
    }

    @Test fun siteControls() {
        compose.setContent {
            BreezyTheme(dark = true) {
                androidx.compose.material3.Surface {
                    androidx.compose.foundation.layout.Column(
                        androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    ) {
                        SiteControls(
                            host = "example.com",
                            config = dev.breezy.browser.data.SiteConfig(desktop = true, forceDark = false, textZoom = 120),
                            onChange = {}, onForget = {},
                        )
                    }
                }
            }
        }
        shot("site-controls")
    }

    private object NoHost : dev.breezy.browser.browser.TabHost {
        override fun openInNewTab(tab: dev.breezy.browser.browser.BrowserTab) {}
        override fun closeTab(tab: dev.breezy.browser.browser.BrowserTab) {}
        override fun showFileChooser(callback: android.webkit.ValueCallback<Array<android.net.Uri>>, params: android.webkit.WebChromeClient.FileChooserParams) = false
        override fun enterFullscreen(view: android.view.View, onExit: () -> Unit) {}
        override fun exitFullscreen() {}
        override fun askSitePermission(host: String, kinds: List<String>, onResult: (Boolean, Boolean) -> Unit) {}
        override fun requestAndroidPermissions(permissions: Array<String>, onResult: (Boolean) -> Unit) {}
        override fun onMediaStateChanged(tab: dev.breezy.browser.browser.BrowserTab) {}
        override fun onDownloadStarted(name: String) {}
        override fun openLinkInNewTab(url: String, private: Boolean) {}
        override fun onRendererGone(tab: dev.breezy.browser.browser.BrowserTab) {}
    }

    @Test fun tabGroups() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        dev.breezy.browser.data.SiteSettings.init(app)
        val m = dev.breezy.browser.browser.TabManager(app, NoHost)
        val urls = listOf("https://github.com/xrsn8r/Breezy", "https://www.amazon.com/", "https://www.ebay.com/", "https://example.com/", "https://news.ycombinator.com/")
        val t = urls.map { u -> m.newTab().also { it.deferLoad(u) } }
        val shop = m.createGroup("Shopping", 4, t[1]); m.moveToGroup(t[2], shop.id)
        m.createGroup("Dev", 0, t[0])
        compose.setContent {
            BreezyTheme(dark = true) {
                TabsSheet(tabs = m.tabs, current = t[0], onSelect = {}, onClose = {}, onNewTab = {}, onNewPrivateTab = {},
                    onDismiss = {}, groups = m.groups)
            }
        }
        shot("tab-groups")
        compose.onNodeWithText("Shopping · 2").performClick()
        shot("tab-groups-filtered")
    }

    @Test fun bookmarks() {
        compose.setContent { BreezyTheme(dark = true) { BookmarksScreen(onOpen = {}, onDismiss = {}) } }
        shot("bookmarks")
    }

    @Test fun omniboxFrosted() {
        // A colourful stand-in for a page snapshot.
        val bmp = android.graphics.Bitmap.createBitmap(206, 600, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint()
        p.shader = android.graphics.LinearGradient(0f, 0f, 206f, 600f, intArrayOf(0xFF7A2CFF.toInt(), 0xFFFF3D7F.toInt(), 0xFFFFCF3D.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 206f, 600f, p)
        p.shader = null; p.color = 0xFF19C37D.toInt(); c.drawCircle(60f, 120f, 40f, p)
        p.color = 0xFF3FB5FF.toInt(); c.drawCircle(150f, 300f, 55f, p)
        compose.setContent {
            BreezyTheme(dark = true) {
                Omnibox(initial = "https://example.com/", tabs = emptyList(), onGo = {}, onSwitchTab = {}, onDismiss = {},
                    backdrop = bmp.asImageBitmap())
            }
        }
        shot("omnibox-frosted")
    }

    @Test fun downloads() {
        compose.setContent { BreezyTheme(dark = true) { DownloadsScreen(onDismiss = {}) } }
        shot("downloads")
    }
}
