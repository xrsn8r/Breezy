# Changelog

Each release's notes on GitHub (and in Breezy's update prompt) come from its section here.

## 1.0.9
Test build for 1.1: Breezy's own video player.

- **Video player** (built on Google's Media3). Opens when you tap a downloaded video or audio file,
  when you tap ▶ next to a video in the media sheet (plays the stream directly, no download), and
  from other apps' "Open with" for video and audio files.
- **Gestures**: swipe up/down on the left half for brightness, the right half for volume;
  double-tap left/right to skip 10 s (keep tapping to skip further); tap to show the controls.
- **Lock** (top right) ignores every touch until you tap the screen and press unlock — for watching
  in bed. **Rotate** switches between portrait and landscape; otherwise the player follows the
  video's shape.
- Speed, quality and subtitles are under the ⚙ button. Picture-in-picture when you leave the app
  while a video is playing. Pauses when headphones are unplugged.

Test build for 1.1: drag to group.

- **Drag a tab onto another to group them.** In the tab switcher, hold a tab until it lifts, drag
  it onto another tab and let go. If that tab is in a group, the dragged tab joins it; otherwise
  the two start a new group (rename it with the pencil). The tab under your finger shrinks and
  lights up, with a tick, when it's a valid drop.
- Holding a tab without dragging still opens **Add to group**.

Test build for 1.1: tab groups.

- **Tab groups.** Long-press a tab in the switcher → **Add to group** → pick a group or make a new
  one (name + colour). Grouped tabs get an outline in their group's colour.
- **Filter by group** with the chips at the top of the switcher. While a group is showing,
  **New tab** opens inside it, and the pencil lets you rename or recolour the group, ungroup it
  (tabs stay open) or close all its tabs.
- Links opened in a new tab join the group of the page they came from.
- Groups are saved with your tabs and come back after restarting Breezy. A group disappears when
  its last tab leaves it.
- **Animations**: tab cards slide into place as tabs open, close or move between groups.
- **Pull to refresh** gives a haptic tick when you've pulled far enough to refresh (and a softer
  one if you pull back).

Test build for 1.1: one screen per site.

- **Shields is now the site's settings screen.** Tap the shield: everything Breezy remembers for
  the site you're on is under **This site**, and the global blocking options are under
  **Everywhere** below it.
- **Desktop site is remembered per site.** Turn it on once (from Shields or the menu) and that site
  always loads its desktop version, in every tab, until you turn it off.
- **Force dark per site.** Default / On / Off: recolor a site that has no dark theme, or stop
  recoloring one that breaks, without changing the setting for every site. (Shown while
  dark websites are on.)
- **Text size** is on the same screen, plus a **Reset site settings** button.
- **Settings → Shields → Customized sites** lists every site you've changed (Shields down, desktop,
  dark, JavaScript, permissions…) with a button to reset each one.

- Fixed extra empty space under some sites' bottom bars (YouTube's Home / Subscriptions / You
  bar, for example). Breezy was telling pages the gesture bar overlapped them when it doesn't.

## 1.0.4
- The tab count now sits exactly centred in its box on the toolbar.

## 1.0.3
- **Search lives in the address bar**: the separate search button is gone. Tap the address to
  search or type a URL; on the home page it shows a search icon. The address has more room.

## 1.0.2
- **Smaller toolbar**, closer to Safari's bottom bar: the frosted bar and the search button are
  now 48dp tall instead of 64dp, with slightly smaller icons. It still collapses while you scroll,
  moves when you hold and drag it, and opens tabs on a swipe up.

## 1.0.1
- Fixed a crash while typing in the address bar when the search engine suggested the same
  thing twice (for example "ublock origin").

## 1.0.0
Breezy 1.0: a face-lift on top of everything from the 0.x releases.

- **Frosted glass everywhere**: the menu, tab switcher, Shields and media sheets blur the page
  behind them live, like the toolbar, with translucent cards and a highlight edge that fades down
  the sides. The page above a sheet stays sharp. The search screen sits on a blurred snapshot of
  the page. Real blur on Android 16+; solid on older versions.
- **One Frosted surfaces switch** (Settings → Appearance) now covers the toolbar too, and it's on
  by default.
- Tap the empty space above search suggestions to go back to the page.
- On the home page, press Back twice to exit.
- Fixed a crash when Breezy closed while media played in the background.
- Fixed a possible crash if reader mode's page crashed, and reader mode no longer leaks memory.
- Code cleanup: removed temporary diagnostics, unused code and old blur code; all tests and
  Android's lint checks pass.

## 0.11.9 (test build)
- Tapping the empty space above the search suggestions goes back to the page.
- On the home page, press Back twice to exit ("Press back again to exit").

## 0.11.8 (test build)
- **Every sheet is frosted with Haze now**: the tab switcher, Shields and media sheets join the
  menu (Android 16+, solid on older versions).
- The README lists the Android versions Breezy supports (8.0 to 17) and which features need newer ones.

## 0.11.7 (test build)
- **The menu is now frosted with Haze**, the same live blur as the toolbar: the page shows
  through the menu blurred while the page above it stays sharp. Android 16+ (solid on older
  versions). Closes with a tap above it or Back. The other sheets follow once this looks right.

## 0.11.6 (test build)
- Fixed a crash when Breezy closed while media was playing in the background (the playback
  notification service was stopped before it could start).
- The Shields and media sheets are frosted too.

## 0.11.5 (test build)
- Fixed: the frosted search screen flickered over pages playing video. It now blurs a still
  snapshot of the page taken as the search opens, so nothing behind it can flicker.

## 0.11.4 (test build)
- **Frosted search screen**: the page behind the search box and suggestions is blurred, and the
  suggestions sit on frosted glass. Follows the Frosted surfaces setting.

## 0.11.3 (test build)
- The frosted area now follows the sheet's rounded corners (no more square corner peeking out).
- The highlight edge is brightest along the top and fades into the sheet down the sides.

## 0.11.2 (test build)
- A thin highlight edge around the menu and tab switcher, like light catching the glass.

## 0.11.1 (test build)
- Cards and buttons inside the menu and tab switcher are frosted too, as darker translucent glass.
- Fixed: the tab count and private-tab icon in the tab switcher were black in dark mode.

## 0.11.0 (test build)
- **Frosted menu and tab switcher**: the area behind them is frosted like the toolbar while the
  page above stays sharp (Android 12+). Done by the system, so it can't cause blank pages.
  Settings → Appearance → Frosted surfaces turns it off; battery saver turns it off by itself.
- The tab switcher closes with a tap outside or Back (swiping a tab card still closes that tab).

## 0.10.6
- **Update checks no longer hit GitHub's rate limit.** Breezy finds the newest release through
  GitHub's normal release page instead of its API (which allows only 60 checks an hour), and
  explains the limit in plain words if it's ever reached.

## 0.10.5
- **Fixed: menu items sometimes ignored taps.** The menu could be dragged between half and full
  height, and small finger movements while tapping were taken as drags, swallowing the tap
  (diagnostics showed the menu bouncing between heights). The menu now opens at full height and
  can't be dragged; close it by tapping outside it or with Back.

## 0.10.4
- More detailed diagnostics for the unresponsive-menu issue: what happened to each touch, the
  menu's animation state, and the app window's lifecycle and focus.

## 0.10.3
- Diagnostics: menu taps and touches, and ad-block engine rebuilds, are recorded in
  Settings → Advanced → Share diagnostics, to track down a rare case where menu rows stopped
  responding for a few minutes.
- Tap tests for the menu and Settings run on every build.

## 0.10.2
- **Updated Android components**: list rows, sliders, the tab switcher sheet and swipe-to-close
  now use the current Material 3 APIs (no more deprecated building blocks). Screens look the same.
- Fixed: two bookmarks added at the same moment could crash the bookmarks list.
- New screenshot tests render the main screens on every build, to catch visual regressions.

## 0.10.1
- **Bookmarks**: tap the star in the menu to save a page (tap again to remove). Menu →
  Bookmarks lists them with search and folders; edit, add to home or delete from each one's
  menu. Matching bookmarks show first in search suggestions.
- **Backup & restore** (Settings → Advanced): save settings, home shortcuts, bookmarks,
  Shields and your element-picker filters to a file, and restore them on this or another phone.
  History, cookies and tabs aren't included.
- **Harder to detect**: everything Breezy adds to web pages now has random names that change
  each time the app starts, so sites can't check for "Breezy" to single you out.

## 0.10.0
- **Security**: Breezy's page scripts now talk to the app over a channel that knows who's asking.
  Ads and other sites' embedded frames can no longer add fake downloads, change the media
  notification, start translations or run Breezy's site fixes; only the page you're on can.
- **Fingerprinting protection can't be undone**: the per-site noise seed used to be readable by
  the page, which would let a site reverse the noise. It's now built into the protection script
  itself and is never exposed. Seeds are per top-level site (as in Brave), so embedded trackers
  get the same noise as the page.
- **Home shortcut icons**: every icon sits in the same small circle, and Breezy fetches sharp
  versions from the site's own icon list and web app manifest when the saved one is blurry
  (YouTube's is now crisp).

## 0.9.5
- **Site icons on home shortcuts**: shortcuts show just the site's own colour icon, like the tab
  switcher, instead of a letter in a shape. Shortcuts without an icon use a plain circle. Icons are saved as you browse (never from private tabs); a
  shortcut to a site you haven't visited fetches its icon once.

## 0.9.4
- **Swipe up on the toolbar** to open the tab switcher. (Long-press and drag still moves the
  toolbar.)

## 0.9.3
- **Smarter language detection**: Breezy reads the page's text to decide its language (on your
  device, nothing is sent), instead of trusting what the site declares. Pages like French
  articles on politico.eu, which label everything English, now get the translate button.
  Single-page sites are re-checked as you move around them.

## 0.9.2
- **Translate button in the toolbar**: when a page is in another language, a translate button
  appears next to Shields. Tap it to translate; tap again to show the original. Nothing is
  translated until you tap it.
- **Swipe to close tabs**: swipe a tab sideways in the tab switcher to close it (Undo still
  works). Can be turned off in Settings → Search & browsing.

## 0.9.1
- **SponsorBlock fixed**: segments are now caught even when YouTube's player hides playback
  events from other scripts, the "Skipped" bar shows in fullscreen, and real segments are no
  longer ignored when the video's length differs slightly from SponsorBlock's records.
- SponsorBlock lookups and skips are listed in Settings → Advanced → Share diagnostics.

## 0.9.0
- **SponsorBlock for YouTube**: sponsors, self-promotion and subscribe reminders are skipped
  automatically, with **Undo**. Choose categories (intros, outros, previews, filler...) in
  Settings → Downloads & media. Lookups are anonymous: YouTube video ids are never sent.
- **Translate pages**: Menu → **Translate page** translates in place, including content that
  loads later, and **Show original** switches back. Breezy offers it when a page is in another
  language. Choose the language in Settings → Search & browsing.
- **Fingerprinting protection** (Shields): canvas, WebGL and audio get invisible noise that's
  different for every site and every session, so sites can't recognise your device. Off when
  Shields are down for a site.
- **Global Privacy Control**: tells sites not to sell or share your data (on by default), plus an
  optional Do Not Track signal. Settings → Privacy & security.

## 0.8.1
- **What's new in updates**: release pages list the changes in each version, and Breezy's update
  prompt shows them before you install.

## 0.8.0
- **In-app updates**: Breezy checks for a new release once a day and offers **Update**. It
  downloads the APK, checks it against the published checksum and opens the installer.
  Settings → Advanced has **Check for updates** and an option to turn the daily check off.

## 0.7.4
- Search suggestions: pages you've visited now sit right above the search box, then search
  suggestions, then open tabs, so the best matches are a quick tap away.

## 0.7.3
- **Install APKs from the browser**: a "Downloaded · Install" bar appears when an APK finishes,
  and tapping the notification or the file in Downloads opens the installer.
- "View on Reddit" and other links inside embedded posts open as a normal new tab (fixes the app
  closing).
- Crash reports are offered after any unexpected exit; Settings → Advanced → Share diagnostics.
- Settings: more space above the first group.

## 0.7.2
- Themed (Pixel "minimal") icon shows the breeze waves cut out of the shield.

## 0.7.1
- Breezy no longer closes when a web page crashes; the tab reloads instead.

## 0.7.0
- **Settings reorganised** into collapsible groups with a summary of each group's settings.
- **Theme**: System, Light or Dark, plus **Pure black (AMOLED)**.
- Downloads slow down and retry when a server says "too many requests" (HTTP 429) instead of failing.

## 0.6.1
- Video downloads from embedded players (e.g. on anime sites) send the player's own referrer, so
  servers stop refusing them with HTTP 403.

## 0.6.0
- **Download manager** with multi-connection downloads, pause/resume and retry.
- **Media detection**: download videos, audio and HLS streams that a page plays.
- **Secure DNS (DNS over HTTPS)**: Cloudflare, Quad9, Mullvad, AdGuard, Google or custom.
