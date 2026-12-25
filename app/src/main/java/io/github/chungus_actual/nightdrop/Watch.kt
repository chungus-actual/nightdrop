package io.github.chungus_actual.nightdrop

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * One web page, full screen: something on the home network worth watching from the couch (a 3D
 * printer's camera page, a dashboard). The address is `watch` in nightdrop.json; a build made with
 * -PwatchLabel puts it on the launcher as its own tile (app/build.gradle.kts). The screensaver
 * shows the same page in place of its visuals while the feed says there is something on (Dream.kt).
 *
 * The page is driven by the remote. The arrows and OK reach it as the arrow keys and Enter; the
 * transport keys, which a web view keeps to itself, are handed over as keydown events named the
 * way a keyboard names them (MediaPlayPause, MediaFastForward, MediaRewind, MediaTrackNext,
 * MediaTrackPrevious). Back goes back through the page's own history, then leaves.
 *
 * Music another app is already playing on the box is left alone: the transport keys go to that
 * player, and the page is told what is playing (WatchPage.heard) so it can name the song and keep
 * its own sound off.
 *
 * The screen is held on for Config.watchMinutes after the last key press, then the system's own
 * timer runs and the screensaver may take over. Leaving stops the page outright (its stream, its
 * sound), and coming back loads it fresh.
 */
class Watch : Activity() {

    private var page: WatchPage? = null
    private lateinit var status: TextView
    private lateinit var cfg: Config
    private lateinit var now: NowPlaying
    private val ui = Handler(Looper.getMainLooper())

    private val letSleep = Runnable { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    private val retry = Runnable { page?.load() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Config.load(this)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        status = TextView(this).apply {
            textSize = 20f
            setTextColor(Color.argb(210, 230, 236, 234))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        if (cfg.watch.isNotEmpty()) {
            page = WatchPage(this, cfg, dream = false) { failed ->
                if (failed) {
                    say("Nothing is answering at\n${Uri.parse(cfg.watch).host ?: cfg.watch}")
                    ui.removeCallbacks(retry)
                    ui.postDelayed(retry, RETRY_MS)
                } else {
                    status.visibility = View.GONE
                }
            }.also { root.addView(it.view, FrameLayout.LayoutParams(MATCH, MATCH)) }
        }
        root.addView(status, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)
        if (page == null) say("No page to watch.\nSet \"watch\" in nightdrop.json")
        // needs the same listener access as the track card; without it nothing is known about
        // other players and the page keeps the transport keys
        now = NowPlaying(this) { t -> ui.post { page?.heard(t) } }
    }

    override fun onStart() {
        super.onStart()
        page?.load()
        awake()
        now.start()
    }

    override fun onStop() {
        now.stop()
        ui.removeCallbacks(retry)
        ui.removeCallbacks(letSleep)
        page?.stop()                     // gone from the screen: the page's stream and sound go with it
        super.onStop()
    }

    override fun onDestroy() {
        page?.destroy()
        page = null
        super.onDestroy()
    }

    private fun say(msg: String) {
        status.text = msg
        status.visibility = View.VISIBLE
    }

    private fun awake() {
        ui.removeCallbacks(letSleep)
        if (cfg.watchMinutes <= 0) return
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ui.postDelayed(letSleep, cfg.watchMinutes * 60_000L)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val p = page ?: return super.dispatchKeyEvent(event)
        val down = event.action == KeyEvent.ACTION_DOWN
        if (down) awake()
        when (event.keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                if (down && !p.back()) finish()
                return true
            }
            // a remote's OK is "center", which a page does not hear as Enter
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A ->
                return p.view.dispatchKeyEvent(KeyEvent(event.downTime, event.eventTime, event.action,
                    KeyEvent.KEYCODE_ENTER, event.repeatCount))
        }
        MEDIA[event.keyCode]?.let { name ->
            if (p.elsewhere) {
                // something else is playing on this box: the transport keys are its, not the page's
                getSystemService(AudioManager::class.java).dispatchMediaKeyEvent(event)
            } else if (down) {
                p.key(name)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        const val RETRY_MS = 15_000L
        private const val MATCH = FrameLayout.LayoutParams.MATCH_PARENT
        val MEDIA = mapOf(
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "MediaPlayPause",
            KeyEvent.KEYCODE_MEDIA_PLAY to "MediaPlay",
            KeyEvent.KEYCODE_MEDIA_PAUSE to "MediaPause",
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD to "MediaFastForward",
            KeyEvent.KEYCODE_MEDIA_REWIND to "MediaRewind",
            KeyEvent.KEYCODE_MEDIA_NEXT to "MediaTrackNext",
            KeyEvent.KEYCODE_MEDIA_PREVIOUS to "MediaTrackPrevious",
        )
    }
}

/**
 * The watch page's web view, set up one way for the tile (Watch) and the screensaver (Dream).
 *
 * What a page can count on: the user agent ends "Nightdrop/<version> TV" (and " Dream" in the
 * screensaver, where nobody is holding the remote); it stays inside the site it was given, a link
 * to anywhere else is not followed; and `window` gets a `nightdrop:media` event whenever what the
 * box is playing changes, with detail {playing, title, artist, album, art}: `playing` is true only
 * for another app's sound on this box, `art` is a small JPEG as a data: address or "".
 *
 * [onState] hears true when the page itself could not be reached, false once it has loaded.
 */
@SuppressLint("SetJavaScriptEnabled")
class WatchPage(ctx: Context, private val cfg: Config, dream: Boolean, private val onState: (failed: Boolean) -> Unit) {

    var failed = false
        private set
    /** Another app is playing on this box. */
    var elsewhere = false
        private set
    private var fresh = false              // a load that should start the history over
    private var media = "{playing:false}"
    private val own = ctx.packageName

    val view: WebView = WebView(ctx).apply {
        val version = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "0" }
        setBackgroundColor(Color.BLACK)
        isFocusable = true
        isFocusableInTouchMode = true
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false      // a remote's OK is not a "gesture" to a web view
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
            userAgentString = "$userAgentString Nightdrop/$version TV" + if (dream) " Dream" else ""
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !sameSite(request.url)
            override fun onPageFinished(view: WebView, url: String) {
                if (url == BLANK) return
                // Back must leave from here, not step onto the blank page left by the last visit
                if (fresh) { view.clearHistory(); fresh = false }
                if (!failed) { view.requestFocus(); tell(); onState(false) }
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame || request.url.toString() == BLANK) return
                Log.w(AudioTap.TAG, "watch: ${request.url}: ${error.description}")
                failed = true
                onState(true)
            }
        }
    }

    fun load() {
        failed = false
        fresh = true
        view.loadUrl(cfg.watch)
    }

    fun stop() {
        view.stopLoading()
        view.loadUrl(BLANK)
        view.clearHistory()
    }

    fun destroy() {
        try { (view.parent as? android.view.ViewGroup)?.removeView(view); view.destroy() } catch (_: Exception) {}
    }

    /** One step back in the page's own history; false when there is nowhere to go back to. */
    fun back(): Boolean {
        if (failed || !view.canGoBack()) return false
        view.goBack()
        return true
    }

    /** A transport key, as the keydown a keyboard would send. */
    fun key(name: String) {
        view.evaluateJavascript("(document.activeElement||document).dispatchEvent(new KeyboardEvent('keydown'," +
            "{key:'$name',bubbles:true,cancelable:true}))", null)
    }

    /** What the box is playing just changed (NowPlaying). */
    fun heard(t: NowPlaying.Track?) {
        val on = t != null && t.playing && t.app != own
        elsewhere = on
        val next = JSONObject().apply {
            put("playing", on)
            if (on) {
                put("title", t!!.title)
                put("artist", t.artist)
                put("album", t.album)
                put("art", cover(t.art))
            }
        }.toString()
        if (next == media) return
        media = next
        tell()
    }

    private fun tell() {
        view.evaluateJavascript("window.dispatchEvent(new CustomEvent('nightdrop:media',{detail:$media}))", null)
    }

    /** The cover, small enough to hand a page as text. */
    private fun cover(art: Bitmap?): String {
        if (art == null || art.width <= 0 || art.height <= 0) return ""
        return try {
            val k = COVER_PX.toFloat() / maxOf(art.width, art.height)
            val small = if (k < 1f) Bitmap.createScaledBitmap(art, (art.width * k).toInt().coerceAtLeast(1),
                (art.height * k).toInt().coerceAtLeast(1), true) else art
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 82, out)
            "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            ""
        }
    }

    /** The same scheme, host and port as the page that was configured. */
    private fun sameSite(u: Uri): Boolean {
        val home = Uri.parse(cfg.watch)
        return u.scheme == home.scheme && u.host == home.host && u.port == home.port
    }

    companion object {
        const val BLANK = "about:blank"
        const val COVER_PX = 192
    }
}
