package dev.breezy.browser.media

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Breezy's full-screen video player (Media3). Plays downloads, direct video links from a page,
 * and files other apps open with Breezy.
 *
 * Gestures on the video: swipe up/down on the left half for brightness, the right half for
 * volume; double-tap left/right to skip 10 s; tap to show the controls. The lock button turns all
 * of that off (for watching in bed) until it's unlocked.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private val audio by lazy { getSystemService(AudioManager::class.java) }

    // Overlay state (read by Compose).
    private var title by mutableStateOf("")
    private var controlsShown by mutableStateOf(true)
    private var locked by mutableStateOf(false)
    private var unlockHintAt by mutableLongStateOf(0L)
    private var indicator by mutableStateOf<Indicator?>(null)
    private var indicatorAt by mutableLongStateOf(0L)
    private var seekFlash by mutableStateOf<SeekFlash?>(null)
    private var seekFlashAt by mutableLongStateOf(0L)
    private var landscapeLocked by mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    private var inPip by mutableStateOf(false)

    data class Indicator(val icon: ImageVector, val level: Float, val label: String)
    data class SeekFlash(val forward: Boolean, val seconds: Int)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data ?: run { finish(); return }
        title = intent.getStringExtra(EXTRA_TITLE) ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemBars()

        player = buildPlayer(uri)
        playerView = PlayerView(this).apply {
            player = this@PlayerActivity.player
            setShowNextButton(false)
            setShowPreviousButton(false)
            setShowSubtitleButton(true)
            keepScreenOn = true
            setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v ->
                controlsShown = v == android.view.View.VISIBLE
            })
        }
        attachGestures()

        val overlay = ComposeView(this).apply { setContent { Overlay() } }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(playerView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(overlay, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })

        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                // Follow the video's shape unless the user picked an orientation.
                if (landscapeLocked != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED || videoSize.width == 0) return
                requestedOrientation = if (videoSize.width * videoSize.pixelWidthHeightRatio >= videoSize.height)
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
            override fun onMediaMetadataChanged(m: androidx.media3.common.MediaMetadata) {
                m.title?.toString()?.takeIf { it.isNotBlank() && intent.getStringExtra(EXTRA_TITLE) == null }?.let { title = it }
            }
        })
        player.prepare()
        player.playWhenReady = true
    }

    private fun buildPlayer(uri: Uri): ExoPlayer {
        val headers = intent.getStringArrayExtra(EXTRA_HEADERS)?.toList()?.chunked(2)
            ?.filter { it.size == 2 }?.associate { it[0] to it[1] }.orEmpty()
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers.filterKeys { !it.equals("User-Agent", true) })
            .apply { headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.let { setUserAgent(it.value) } }
        val item = MediaItem.Builder().setUri(uri).apply {
            if (intent.getBooleanExtra(EXTRA_HLS, false) || uri.path.orEmpty().endsWith(".m3u8", true)) {
                setMimeType(MimeTypes.APPLICATION_M3U8)
            }
        }.build()
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setSeekBackIncrementMs(SEEK_MS)
            .setSeekForwardIncrementMs(SEEK_MS)
            .build()
            .apply { setMediaItem(item) }
    }

    // --- Gestures ---------------------------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    private fun attachGestures() {
        var mode = 0 // 0 = undecided, 1 = brightness, 2 = volume, -1 = ignore (horizontal / edge)
        var volumeAcc = 0f
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                mode = 0
                volumeAcc = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (locked) unlockHintAt = System.currentTimeMillis()
                else playerView.performClick() // show / hide the controls
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (locked) return true
                val forward = e.x > playerView.width / 2f
                val target = (player.currentPosition + if (forward) SEEK_MS else -SEEK_MS)
                    .coerceIn(0L, player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
                player.seekTo(target)
                // Repeated double-taps on the same side add up: +10, +20, +30…
                val prev = seekFlash
                val stacking = prev != null && prev.forward == forward && System.currentTimeMillis() - seekFlashAt < 1200
                seekFlash = SeekFlash(forward, (if (stacking) prev!!.seconds else 0) + (SEEK_MS / 1000).toInt())
                seekFlashAt = System.currentTimeMillis()
                return true
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (locked || e1 == null) return false
                val h = playerView.height.toFloat().coerceAtLeast(1f)
                if (mode == 0) {
                    val totalX = e2.x - e1.x
                    val totalY = e2.y - e1.y
                    // Leave the screen edges to Android's own swipe gestures.
                    val edge = e1.y < h * 0.08f || e1.y > h * 0.92f
                    mode = when {
                        edge || abs(totalX) > abs(totalY) -> -1
                        e1.x < playerView.width / 2f -> 1
                        else -> 2
                    }
                }
                // A full swipe over ~70% of the screen height goes from min to max.
                val step = dy / (h * 0.7f)
                when (mode) {
                    1 -> changeBrightness(step)
                    2 -> {
                        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        volumeAcc = (volumeAcc + step * max).coerceIn(0f, max.toFloat())
                        val v = volumeAcc.roundToInt()
                        if (v != audio.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                        }
                        show(Indicator(Icons.AutoMirrored.Rounded.VolumeUp, volumeAcc / max, "${(volumeAcc / max * 100).roundToInt()}%"))
                    }
                }
                return mode > 0
            }
        })
        playerView.setOnTouchListener { _, ev -> detector.onTouchEvent(ev) }
    }

    private fun changeBrightness(step: Float) {
        val lp = window.attributes
        val current = if (lp.screenBrightness >= 0f) lp.screenBrightness else systemBrightness()
        val next = (current + step).coerceIn(0.01f, 1f)
        lp.screenBrightness = next
        window.attributes = lp
        show(Indicator(Icons.Rounded.BrightnessMedium, next, "${(next * 100).roundToInt()}%"))
    }

    /** The phone's brightness as 0–1 (a starting point; the player only changes its own window). */
    private fun systemBrightness(): Float =
        runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)

    private fun show(i: Indicator) {
        indicator = i
        indicatorAt = System.currentTimeMillis()
    }

    // --- Overlay --------------------------------------------------------------------------------

    @androidx.compose.runtime.Composable
    private fun Overlay() {
        // Fade the transient indicators out a moment after the last change.
        LaunchedEffect(indicatorAt) { if (indicator != null) { delay(900); indicator = null } }
        LaunchedEffect(seekFlashAt) { if (seekFlash != null) { delay(700); seekFlash = null } }
        LaunchedEffect(unlockHintAt) { if (unlockHintAt > 0) { delay(2500); unlockHintAt = 0 } }

        if (inPip) return // just the video in the small window
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Top bar with the controls: back, title, rotate, lock.
            AnimatedVisibility(controlsShown && !locked, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopStart)) {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { finish() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close player", tint = Color.White) }
                    Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = ::toggleRotation) { Icon(Icons.Rounded.ScreenRotation, "Rotate", tint = Color.White) }
                    IconButton(onClick = { locked = true; playerView.useController = false; controlsShown = false }) {
                        Icon(Icons.Rounded.Lock, "Lock controls", tint = Color.White)
                    }
                }
            }
            // While locked, a tap shows the unlock button for a few seconds.
            AnimatedVisibility(locked && unlockHintAt > 0, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = { locked = false; unlockHintAt = 0; playerView.useController = true; playerView.showController() },
                    modifier = Modifier.padding(16.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                ) { Icon(Icons.Rounded.LockOpen, "Unlock controls", tint = Color.White) }
            }
            indicator?.let { i ->
                Column(
                    Modifier.align(Alignment.Center).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(i.icon, null, tint = Color.White)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { i.level }, modifier = Modifier.width(120.dp), color = Color.White, trackColor = Color.White.copy(alpha = 0.25f))
                    Spacer(Modifier.height(6.dp))
                    Text(i.label, color = Color.White)
                }
            }
            seekFlash?.let { f ->
                Box(
                    Modifier.align(if (f.forward) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 48.dp)
                        .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).size(88.dp),
                    contentAlignment = Alignment.Center,
                ) { Text((if (f.forward) "+" else "−") + "${f.seconds} s", color = Color.White) }
            }
        }
    }

    private fun toggleRotation() {
        val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        landscapeLocked = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        requestedOrientation = landscapeLocked
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // Leaving the app while a video plays shrinks it into a picture-in-picture window.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!player.isPlaying || player.videoSize.width == 0) return
        val v = player.videoSize
        val ratio = android.util.Rational(v.width, v.height.coerceAtLeast(1))
        // Android only allows aspect ratios between 1:2.39 and 2.39:1.
        val clamped = when {
            ratio.toFloat() > 2.39f -> android.util.Rational(239, 100)
            ratio.toFloat() < 1 / 2.39f -> android.util.Rational(100, 239)
            else -> ratio
        }
        runCatching { enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(clamped).build()) }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        playerView.useController = !isInPictureInPictureMode && !locked
        if (isInPictureInPictureMode) playerView.hideController()
    }

    override fun onStop() {
        super.onStop()
        player.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::player.isInitialized) player.release()
    }

    companion object {
        private const val EXTRA_TITLE = "dev.breezy.player.TITLE"
        private const val EXTRA_HEADERS = "dev.breezy.player.HEADERS"
        private const val EXTRA_HLS = "dev.breezy.player.HLS"
        private const val SEEK_MS = 10_000L

        /** Play [uri] in Breezy's player. [headers] go with network requests (Referer, cookies…). */
        fun intent(context: Context, uri: Uri, title: String? = null, headers: Map<String, String> = emptyMap(), hls: Boolean = false): Intent =
            Intent(context, PlayerActivity::class.java)
                .setData(uri)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_HEADERS, headers.flatMap { listOf(it.key, it.value) }.toTypedArray())
                .putExtra(EXTRA_HLS, hls)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        fun canPlay(mime: String?): Boolean = mime != null && (mime.startsWith("video/") || mime.startsWith("audio/"))
    }
}
