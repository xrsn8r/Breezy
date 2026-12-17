package dev.breezy.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SiteConfigTest {
    @Test fun roundTripsNewFields() {
        val c = SiteConfig(desktop = true, forceDark = false, textZoom = 120, camera = SitePermission.Block)
        assertEquals(c, SiteConfig.fromJson(c.toJson()))
        assertEquals(SiteConfig(forceDark = true), SiteConfig.fromJson(SiteConfig(forceDark = true).toJson()))
    }

    @Test fun oldSavedSettingsStillLoad() {
        // Saved by 1.0.x, before desktop / force dark existed.
        val old = org.json.JSONObject("""{"js":false,"cookies":true,"camera":"Ask","mic":"Ask","location":"Allow"}""")
        val c = SiteConfig.fromJson(old)
        assertEquals(false, c.desktop)
        assertEquals(null, c.forceDark)
        assertEquals(false, c.javascript)
    }

    @Test fun summaryDescribesChanges() {
        assertTrue(SiteConfig().summary().isEmpty())
        assertEquals(listOf("Desktop site", "No force dark", "Text 120%"),
            SiteConfig(desktop = true, forceDark = false, textZoom = 120).summary())
    }
}
