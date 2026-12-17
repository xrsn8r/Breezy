package dev.breezy.browser.browser

import android.app.Application
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.test.core.app.ApplicationProvider
import dev.breezy.browser.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TabGroupsTest {
    private lateinit var app: Application

    private object Host : TabHost {
        override fun openInNewTab(tab: BrowserTab) {}
        override fun closeTab(tab: BrowserTab) {}
        override fun showFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams) = false
        override fun enterFullscreen(view: View, onExit: () -> Unit) {}
        override fun exitFullscreen() {}
        override fun askSitePermission(host: String, kinds: List<String>, onResult: (Boolean, Boolean) -> Unit) {}
        override fun requestAndroidPermissions(permissions: Array<String>, onResult: (Boolean) -> Unit) {}
        override fun onMediaStateChanged(tab: BrowserTab) {}
        override fun onDownloadStarted(name: String) {}
        override fun openLinkInNewTab(url: String, private: Boolean) {}
        override fun onRendererGone(tab: BrowserTab) {}
    }

    @Before fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        AppSettings.init(app)
        dev.breezy.browser.data.SiteSettings.init(app)
        dev.breezy.browser.data.History.init(app)
        dev.breezy.browser.data.Favicons.init(app)
    }

    @Test fun groupsSurviveSaveAndRestore() {
        val a = TabManager(app, Host)
        // Pages don't load under Robolectric, so give tabs their address directly.
        fun open(url: String) = a.newTab().also { it.deferLoad(url) }
        val t1 = open("https://example.com/1")
        val t2 = open("https://example.com/2")
        open("https://example.com/3")
        val g = a.createGroup("Shopping", 3, t1)
        a.moveToGroup(t2, g.id)
        a.save()

        val b = TabManager(app, Host)
        assertTrue(b.restore())
        assertEquals(listOf(TabManager.TabGroup(g.id, "Shopping", 3)), b.groups.toList())
        assertEquals(listOf(g.id, g.id, null), b.tabs.map { it.groupId })
    }

    @Test fun emptyGroupsDisappearAndNewTabsJoinPendingGroup() {
        val m = TabManager(app, Host)
        val t = m.newTab("https://example.com")
        val g = m.createGroup("Work", 0, t)
        m.pendingGroup = g.id
        val joined = m.newTab("https://example.org")
        assertEquals(g.id, joined.groupId)
        assertNull(m.pendingGroup)

        m.moveToGroup(t, null)
        m.moveToGroup(joined, null)
        assertTrue(m.groups.isEmpty())
    }

    @Test fun closingAGroupClosesItsTabs() {
        val m = TabManager(app, Host)
        val keep = m.newTab("https://example.com/keep")
        val t = m.newTab("https://example.com/a")
        val g = m.createGroup("Temp", 1, t)
        m.closeGroup(g.id)
        assertEquals(listOf(keep), m.tabs.toList())
        assertTrue(m.groups.isEmpty())
        assertEquals(keep, m.current)
    }
}
