package dev.breezy.browser.browser

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

/** Holds all open tabs. Activity-scoped (the activity handles config changes itself). */
class TabManager(private val context: Context, private val host: TabHost) {
    val tabs = mutableStateListOf<BrowserTab>()
    var current by mutableStateOf<BrowserTab?>(null)
        private set

    private val prefs = context.getSharedPreferences("tabs", Context.MODE_PRIVATE)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** The most recently closed tab, kept alive briefly so "Undo" can restore it. */
    data class Closed(val tab: BrowserTab, val index: Int, val at: Long)
    var recentlyClosed by mutableStateOf<Closed?>(null)
        private set

    /** Pending site-permission question for the UI (camera / microphone / location). */
    data class PermissionPrompt(val host: String, val kinds: List<String>, val onResult: (Boolean, Boolean) -> Unit)
    var permissionPrompt by mutableStateOf<PermissionPrompt?>(null)

    /** Set when the UI should show the Downloads screen (e.g. tapped the download notification). */
    var showDownloads by mutableStateOf(false)

    // --- Tab groups ---------------------------------------------------------------------------

    /** A named, coloured set of tabs. [color] indexes the UI's group palette. */
    data class TabGroup(val id: Long, val name: String, val color: Int)
    val groups = mutableStateListOf<TabGroup>()

    /** Group for the next tab opened from the tab switcher (it was showing that group). */
    var pendingGroup: Long? = null

    fun group(id: Long?): TabGroup? = id?.let { g -> groups.firstOrNull { it.id == g } }

    /** Make a group; [tab] (if any) moves into it. */
    fun createGroup(name: String, color: Int, tab: BrowserTab? = null): TabGroup {
        val g = TabGroup((groups.maxOfOrNull { it.id } ?: 0L) + 1, name.trim().ifEmpty { "Group" }, color)
        groups.add(g)
        tab?.let { moveToGroup(it, g.id) }
        return g
    }

    fun updateGroup(group: TabGroup) {
        val i = groups.indexOfFirst { it.id == group.id }
        if (i >= 0) groups[i] = group.copy(name = group.name.trim().ifEmpty { groups[i].name })
    }

    fun moveToGroup(tab: BrowserTab, id: Long?) {
        tab.groupId = id?.takeIf { group(it) != null }
        pruneGroups()
    }

    /**
     * [dragged] was dropped onto [target] in the tab switcher: it joins [target]'s group, or the
     * two start a new group (coloured with the first unused colour, named by [nameFor]).
     */
    fun groupTogether(dragged: BrowserTab, target: BrowserTab, colors: Int, nameFor: (Int) -> String) {
        if (dragged === target) return
        val existing = group(target.groupId)
        if (existing != null) {
            moveToGroup(dragged, existing.id)
            return
        }
        val used = groups.map { it.color }.toSet()
        val color = (0 until colors).firstOrNull { it !in used } ?: (groups.size % colors)
        val g = createGroup(nameFor(color), color, target)
        moveToGroup(dragged, g.id)
    }

    /** Dissolve a group; its tabs stay open. */
    fun ungroup(id: Long) {
        tabs.filter { it.groupId == id }.forEach { it.groupId = null }
        groups.removeAll { it.id == id }
    }

    /** Close every tab in a group, and the group. */
    fun closeGroup(id: Long) {
        val closing = tabs.filter { it.groupId == id }
        val index = tabs.indexOf(current)
        val closingCurrent = current in closing
        tabs.removeAll(closing)
        groups.removeAll { it.id == id }
        if (closingCurrent) {
            current = null
            tabs.getOrNull(index.coerceAtMost(tabs.size - 1).coerceAtLeast(0))?.let { select(it) }
        }
        closing.forEach { it.onPause(); it.destroy() }
    }

    /** Drop groups no tab is in (a tab waiting for Undo still counts). */
    private fun pruneGroups() {
        val used = tabs.mapNotNull { it.groupId }.toSet() + listOfNotNull(recentlyClosed?.tab?.groupId)
        groups.removeAll { it.id !in used }
    }

    fun newTab(url: String? = null, select: Boolean = true, private: Boolean = false, group: Long? = null): BrowserTab {
        val tab = BrowserTab(context, host, isPrivate = private && BrowserTab.multiProfileSupported)
        tab.groupId = (group ?: pendingGroup)?.takeIf { group(it) != null }
        pendingGroup = null
        dev.breezy.browser.data.CrashReport.note("new tab #${tab.id}")
        add(tab, select)
        if (!url.isNullOrEmpty()) tab.load(url)
        return tab
    }

    private var lastCrash = 0L

    /**
     * Swap a tab whose renderer died for a fresh one at the same position, reloading its page
     * unless it crashed again within 15 s (then it opens empty, to avoid a crash loop).
     */
    fun replaceCrashed(old: BrowserTab): Boolean {
        val index = tabs.indexOf(old)
        if (index < 0) { old.destroy(); return false }
        val now = System.currentTimeMillis()
        val reload = now - lastCrash > 15_000
        lastCrash = now
        val url = old.url
        val fresh = BrowserTab(context, host, isPrivate = old.isPrivate)
        fresh.groupId = old.groupId
        val wasCurrent = current === old
        tabs[index] = fresh
        if (wasCurrent) { current = fresh; fresh.onResume() }
        old.destroy()
        if (reload && url.startsWith("http")) fresh.load(url)
        return reload
    }

    fun add(tab: BrowserTab, select: Boolean = true) {
        dev.breezy.browser.data.CrashReport.note("add tab #${tab.id} (${tabs.size + 1} open)")
        val index = current?.let { tabs.indexOf(it) + 1 } ?: tabs.size
        tabs.add(index.coerceIn(0, tabs.size), tab)
        if (select) select(tab)
    }

    fun select(tab: BrowserTab) {
        if (current === tab) return
        current?.onPause()
        current = tab
        tab.onResume()
    }

    /** Close [tab] but keep it for a few seconds so it can be restored with [undoClose]. */
    fun closeWithUndo(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        recentlyClosed?.tab?.takeIf { it !== tab }?.destroy() // only one undo slot
        tabs.removeAt(index)
        if (current === tab) {
            current = null
            tabs.getOrNull(index.coerceAtMost(tabs.size - 1))?.let { select(it) }
        }
        tab.onPause()
        val closed = Closed(tab, index, System.currentTimeMillis())
        recentlyClosed = closed
        main.postDelayed({
            if (recentlyClosed === closed) {
                recentlyClosed = null
                tab.destroy()
                pruneGroups()
            }
        }, UNDO_WINDOW_MS)
    }

    fun undoClose() {
        val closed = recentlyClosed ?: return
        recentlyClosed = null
        if (group(closed.tab.groupId) == null) closed.tab.groupId = null
        tabs.add(closed.index.coerceIn(0, tabs.size), closed.tab)
        select(closed.tab)
    }


    fun closeAll() {
        recentlyClosed?.tab?.destroy()
        recentlyClosed = null
        tabs.toList().forEach { it.destroy() }
        tabs.clear()
        groups.clear()
        current = null
    }

    /** Rebuild every WebView (e.g. after toggling dark web pages), keeping each tab's URL. */
    fun recreateAll() {
        if (tabs.isEmpty()) return
        val selected = tabs.indexOf(current).coerceAtLeast(0)
        val urls = tabs.map { it.url }
        val privates = tabs.map { it.isPrivate }
        val groupIds = tabs.map { it.groupId }
        val keepGroups = groups.toList()
        closeAll()
        groups.addAll(keepGroups)
        urls.forEachIndexed { i, url ->
            val tab = BrowserTab(context, host, isPrivate = privates[i])
            tab.groupId = groupIds[i]
            tabs.add(tab)
            if (url.isNotEmpty()) tab.deferLoad(url)
            if (i != selected) tab.onPause()
        }
        select(tabs[selected])
    }

    fun save() {
        val kept = tabs.filter { !it.isPrivate }
        val urls = JSONArray()
        val tabGroups = JSONArray()
        kept.forEach { urls.put(it.url); tabGroups.put(it.groupId ?: 0L) }
        val used = kept.mapNotNull { it.groupId }.toSet()
        val groupDefs = JSONArray()
        groups.filter { it.id in used }.forEach {
            groupDefs.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color))
        }
        prefs.edit {
            putString("urls", urls.toString())
            putString("tab_groups", tabGroups.toString())
            putString("groups", groupDefs.toString())
            putInt("current", kept.indexOf(current))
        }
    }

    fun restore(): Boolean {
        val json = prefs.getString("urls", null) ?: return false
        val urls = runCatching { JSONArray(json) }.getOrNull() ?: return false
        val tabGroups = runCatching { JSONArray(prefs.getString("tab_groups", "[]")) }.getOrNull() ?: JSONArray()
        runCatching { JSONArray(prefs.getString("groups", "[]")) }.getOrNull()?.let { defs ->
            for (i in 0 until defs.length()) {
                val o = defs.optJSONObject(i) ?: continue
                groups.add(TabGroup(o.getLong("id"), o.optString("name", "Group"), o.optInt("color")))
            }
        }
        val selected = prefs.getInt("current", 0)
        var selectTab: BrowserTab? = null
        for (i in 0 until urls.length()) {
            val url = urls.optString(i)
            if (url.isEmpty()) continue // blank tabs aren't kept: the home page isn't a tab
            val tab = BrowserTab(context, host)
            tab.groupId = tabGroups.optLong(i, 0L).takeIf { it != 0L && group(it) != null }
            tabs.add(tab)
            tab.deferLoad(url)
            tab.onPause()
            if (i == selected) selectTab = tab
        }
        pruneGroups()
        if (tabs.isEmpty()) return false
        select(selectTab ?: tabs.last())
        return true
    }

    companion object {
        const val UNDO_WINDOW_MS = 6_000L
    }
}
