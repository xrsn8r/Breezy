package dev.breezy.browser.ui

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import dev.breezy.browser.AppSettings
import dev.breezy.browser.browser.BrowserTab
import dev.breezy.browser.browser.TabManager
import dev.breezy.browser.ui.theme.BreezyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h900dp-night-xhdpi")
class TabDragTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var m: TabManager
    private lateinit var tabs: List<BrowserTab>
    private var selected: BrowserTab? = null

    private object NoHost : dev.breezy.browser.browser.TabHost {
        override fun openInNewTab(tab: BrowserTab) {}
        override fun closeTab(tab: BrowserTab) {}
        override fun showFileChooser(callback: android.webkit.ValueCallback<Array<android.net.Uri>>, params: android.webkit.WebChromeClient.FileChooserParams) = false
        override fun enterFullscreen(view: android.view.View, onExit: () -> Unit) {}
        override fun exitFullscreen() {}
        override fun askSitePermission(host: String, kinds: List<String>, onResult: (Boolean, Boolean) -> Unit) {}
        override fun requestAndroidPermissions(permissions: Array<String>, onResult: (Boolean) -> Unit) {}
        override fun onMediaStateChanged(tab: BrowserTab) {}
        override fun onDownloadStarted(name: String) {}
        override fun openLinkInNewTab(url: String, private: Boolean) {}
        override fun onRendererGone(tab: BrowserTab) {}
    }

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(app)
        dev.breezy.browser.data.SiteSettings.init(app)
        dev.breezy.browser.data.Favicons.init(app)
        m = TabManager(app, NoHost)
        tabs = listOf("a.example", "b.example", "c.example").map { h -> m.newTab().also { it.deferLoad("https://$h/") } }
        compose.setContent {
            BreezyTheme(dark = true) {
                TabsSheet(
                    tabs = m.tabs, current = null, onSelect = { selected = it }, onClose = {}, onNewTab = {},
                    onNewPrivateTab = {}, onDismiss = {}, groups = m.groups,
                    actions = TabGroupActions(
                        onMove = m::moveToGroup,
                        onDropOnto = { d, t -> m.groupTogether(d, t, TabGroupColors.size) { TabGroupColors[it].first } },
                    ),
                )
            }
        }
        compose.waitForIdle()
    }

    /** Hold on [from]'s card, drag the finger onto [to]'s card, let go. */
    private fun dragOnto(from: String, to: String) {
        val target = compose.onNodeWithText(to).fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithText(from).performTouchInput {
            val start = center
            down(start)
            advanceEventTime(800) // hold
            val origin = visibleSize.let { Offset(0f, 0f) }
            // Move in steps from the card toward the other card (coordinates are this node's).
            val startRoot = compose.onNodeWithText(from).fetchSemanticsNode().boundsInRoot.center
            val delta = target - startRoot
            for (i in 1..10) moveTo(start + delta * (i / 10f) + origin)
            up()
        }
        compose.waitForIdle()
    }

    @Test fun dropOnUngroupedTabMakesAGroup() {
        dragOnto("a.example", "b.example")
        assertEquals(1, m.groups.size)
        assertEquals(m.groups[0].id, tabs[0].groupId)
        assertEquals(m.groups[0].id, tabs[1].groupId)
        assertNull(tabs[2].groupId)
        assertNull("a drag isn't a tap", selected)
    }

    @Test fun dropOnGroupedTabJoinsItsGroup() {
        val g = m.createGroup("Work", 2, tabs[1])
        compose.waitForIdle()
        dragOnto("c.example", "b.example")
        assertEquals(listOf(g.id), m.groups.map { it.id })
        assertEquals(g.id, tabs[2].groupId)
    }

    @Test fun holdWithoutMovingOpensMenuAndTapStillSelects() {
        compose.onNodeWithText("a.example").performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(800) // let the long-press timeout pass
        compose.onNodeWithText("a.example").performTouchInput { up() }
        compose.waitForIdle()
        compose.onNodeWithText("Add to group").assertExists()
        assertNull(selected)
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("c.example").performClick()
        compose.waitForIdle()
        assertTrue(selected === tabs[2])
    }
}
