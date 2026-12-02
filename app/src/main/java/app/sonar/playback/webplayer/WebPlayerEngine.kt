/* SPDX-License-Identifier: GPL-3.0-only */
package app.sonar.playback.webplayer

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class WebPlayerException(message: String) : Exception(message)

/** One state of the page's player, as the bridge script maps it (see assets/webplayer/bridge.js). */
data class WebPageState(
    val uri: String?,
    val ad: Boolean,
    val paused: Boolean,
    val buffering: Boolean,
    val positionMs: Long,
    val timestampMs: Long,
    val durationMs: Long,
) {
    companion object {
        fun parse(state: JSONObject): WebPageState {
            val track = state.optJSONObject("track")
            return WebPageState(
                uri = track?.optString("uri")?.takeIf { it.isNotEmpty() },
                ad = track?.optString("kind") == "ad",
                paused = state.optBoolean("isPaused", true),
                buffering = state.optBoolean("isBuffering"),
                positionMs = state.optLong("positionMs"),
                timestampMs = state.optLong("timestamp"),
                durationMs = state.optLong("durationMs"),
            )
        }
    }
}

/**
 * Spotify's own web player (open.spotify.com) in a hidden WebView, driven by the bridge script: the page
 * streams with the phone's Widevine and the signed-in web session, which is what a Free account can play
 * with. Ported from the hidden-page host of the web-player work this is adapted from. The view lives on
 * the main thread; calls are suspend.
 *
 * shortcut: no 401 token reload and no ad handling (ads play on the phone's own player, as on the web
 * page); a stale token shows as a failed call and the player falls back to YouTube Music.
 */
object WebPlayerEngine {
    private const val TAG = "SonarWebPlayer"
    private const val ORIGIN = "https://open.spotify.com"
    private const val CHANNEL = "SonarWebHost"
    private const val READY_TIMEOUT_MS = 45_000L

    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private var view: WebView? = null
    private var container: ViewGroup? = null
    private var script: String? = null
    private var loadedUrl = false
    private var generation = 0
    private val ids = AtomicInteger(0)
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<Any?>>()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private val _state = MutableStateFlow<WebPageState?>(null)
    val state: StateFlow<WebPageState?> = _state.asStateFlow()
    private val _premium = MutableStateFlow<Boolean?>(null)

    /** The plan the page reported: true Premium, false Free, null unknown. */
    val premium: StateFlow<Boolean?> = _premium.asStateFlow()
    private val _failedAt = MutableStateFlow(0L)
    val failedAt: StateFlow<Long> = _failedAt.asStateFlow()

    /** The last thing the engine said about itself, in words (also in the system log): why it fell back. */
    private val _lastNote = MutableStateFlow("")
    val lastNote: StateFlow<String> = _lastNote.asStateFlow()

    fun init(context: Context) { if (!::app.isInitialized) app = context.applicationContext }

    fun note(line: String) { android.util.Log.i(TAG, line); _lastNote.value = line }

    /** The signed-in web session: Spotify's sp_dc cookie in the WebView's cookie store. */
    fun hasSession(): Boolean = runCatching {
        WebPlayerPolicy.hasSession(CookieManager.getInstance().getCookie("$ORIGIN/"))
    }.getOrDefault(false)

    fun markFailed(reason: String) {
        _failedAt.value = System.currentTimeMillis()
        note("web player failed ($reason): using YouTube Music audio for a while")
    }

    // --- view ---------------------------------------------------------------------------------

    @SuppressLint("SetJavaScriptEnabled")
    private fun createView(): WebView {
        val web = AwakeWebView(android.content.MutableContextWrapper(app))
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            // The desktop site is the one with the web player; a phone's page has none.
            userAgentString = desktopAgent(WebSettings.getDefaultUserAgent(app))
        }
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(web, true) }
        web.addJavascriptInterface(object {
            @JavascriptInterface fun postMessage(json: String) {
                // Any frame of the page (an ad's) can reach this: bounded, parsed defensively.
                if (json.length <= 262_144) main.post { runCatching { handle(json) } }
            }
        }, CHANNEL)
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                val ours = request.origin.toString().trimEnd('/') == ORIGIN
                if (ours && PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID in request.resources) {
                    request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                } else request.deny()
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                if (url.startsWith(ORIGIN)) inject()
            }

            // The hidden page never leaves Spotify's own sites.
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val host = request.url.host.orEmpty()
                return request.isForMainFrame && host != "open.spotify.com" && host != "accounts.spotify.com"
            }

            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                note("web player page died (crashed=${detail.didCrash()})")
                pageGone()
                if (view === v) {
                    (v.parent as? ViewGroup)?.removeView(v)
                    view = null
                    loadedUrl = false
                }
                runCatching { v.destroy() }
                return true
            }
        }
        return web
    }

    private fun desktopAgent(native: String): String {
        val chrome = Regex("Chrome/[\\d.]+").find(native)?.value ?: "Chrome/120.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) $chrome Safari/537.36"
    }

    private fun theView(): WebView = view ?: createView().also {
        view = it
        container?.let { box -> attachTo(box, it) }
    }

    private fun attachTo(box: ViewGroup, v: WebView) {
        (v.parent as? ViewGroup)?.removeView(v)
        // A WebView that never was in a window plays no media: 1 px, invisible, attached.
        box.addView(v, ViewGroup.LayoutParams(1, 1))
        v.visibility = View.INVISIBLE
        v.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        v.isFocusable = false
    }

    /** Keeps the page in [box] (the activity's root) so Chromium plays; the page outlives the activity. */
    fun attach(box: ViewGroup) {
        main.post {
            container = box
            view?.let { attachTo(box, it) }
        }
    }

    fun detach(box: ViewGroup) {
        main.post {
            if (container !== box) return@post
            container = null
            view?.let { (it.parent as? ViewGroup)?.removeView(it) }
        }
    }

    private fun script(): String =
        script ?: app.assets.open("webplayer/bridge.js").bufferedReader().use { it.readText() }.also { script = it }

    private fun inject() {
        view?.evaluateJavascript("window.__swPageGen = $generation; window.__swReannounce = ${!_ready.value}; ${script()}", null)
    }

    private fun pageGone() {
        generation++
        _ready.value = false
        _state.value = null
        _premium.value = null
        val failed = pending.values.toList()
        pending.clear()
        failed.forEach { it.completeExceptionally(WebPlayerException("page reloaded")) }
    }

    private fun handle(raw: String) {
        val msg = JSONObject(raw)
        when (msg.optString("type")) {
            "ready" -> { _ready.value = true; android.util.Log.i(TAG, "page ready") }
            "state" -> msg.optJSONObject("state")?.let { _state.value = WebPageState.parse(it) }
            "error" -> note("web player page: ${msg.optString("error")}")
            "result" -> {
                val waiter = pending.remove(msg.optInt("id", -1)) ?: return
                if (msg.optBoolean("ok")) waiter.complete(msg.opt("value")?.takeIf { it != JSONObject.NULL })
                else waiter.completeExceptionally(WebPlayerException(msg.optString("error", "page error")))
            }
        }
    }

    // --- use ----------------------------------------------------------------------------------

    /**
     * Loads the page when needed and waits until it is ready, signed in and its plan known.
     * False (with a [note] saying why) when it cannot play: no session, signed out, no player.
     */
    suspend fun ensureReady(): Boolean {
        if (!::app.isInitialized) return false
        if (!hasSession()) { note("web player: no Spotify web session (sign in under Settings)"); return false }
        if (!_ready.value) {
            onMain { if (!loadedUrl) { loadedUrl = true; pageGone(); theView().loadUrl("$ORIGIN/") } }
            val ok = withTimeoutOrNull(READY_TIMEOUT_MS) { ready.first { it } } != null
            if (!ok) { note("web player: the page did not become ready"); onMain { loadedUrl = false }; return false }
        }
        if (_premium.value == null) {
            val token = runCatching { call("token.get") as? JSONObject }.getOrNull()
            if (token == null || token.optBoolean("isAnonymous", true)) {
                note("web player: the web session is signed out")
                return false
            }
            val answer = runCatching {
                call("gql.query", JSONObject().put("name", "accountAttributes").put("hash", WebAccountPlan.QUERY_HASH))
            }.getOrNull()
            _premium.value = WebAccountPlan.premiumFromAnswer(answer?.toString())
            note("web player: account plan " + when (_premium.value) { true -> "Premium"; false -> "Free"; null -> "unknown" })
        }
        return true
    }

    /** Calls [method] of the bridge script; its value (JSON object, array, primitive or null). */
    suspend fun call(method: String, args: JSONObject = JSONObject(), timeoutMs: Long = 15_000): Any? {
        if (!_ready.value) throw WebPlayerException("not ready")
        val page = generation
        val id = ids.incrementAndGet()
        val waiter = CompletableDeferred<Any?>()
        pending[id] = waiter
        try {
            val name = JSONObject.quote(method)
            onMain {
                if (page != generation) throw WebPlayerException("page reloaded")
                val v = view ?: throw WebPlayerException("no page")
                v.evaluateJavascript(
                    "(window.SonarWeb && window.__swPageGen === $page) ? (window.SonarWeb.call($id, $name, $args).catch(function(){}), true) : false",
                    null,
                )
            }
            return withTimeoutOrNull(timeoutMs) { waiter.await() } ?: throw WebPlayerException("$method: no answer")
        } finally {
            pending.remove(id)
        }
    }

    /** Plays [uris] from [index] (the page plays them in order, gapless) at [positionMs]. */
    suspend fun play(uris: List<String>, index: Int, positionMs: Long) {
        val args = JSONObject().put("contextUri", uris[index]).put("trackUri", uris[index])
            .put("order", JSONArray(uris.subList(index, uris.size)))
        if (positionMs > 0) args.put("positionMs", positionMs)
        call("player.play", args, timeoutMs = 30_000)
    }

    suspend fun pause() { if (_ready.value) runCatching { call("player.pause") } }
    suspend fun resume() { call("player.resume") }
    suspend fun seek(positionMs: Long) { call("player.seek", JSONObject().put("positionMs", positionMs)) }

    /** Nothing plays any more: the page is paused and let go (the next play loads it again). */
    fun release() {
        main.post {
            view?.evaluateJavascript("window.SonarWeb && window.SonarWeb.call(0,'player.pause',{})", null)
            loadedUrl = false
            pageGone()
            view?.loadUrl("about:blank")
        }
    }

    private suspend fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val done = CompletableDeferred<T>()
        main.post { runCatching(block).fold(done::complete, done::completeExceptionally) }
        return done.await()
    }
}

/**
 * Chromium is told the view and its window stay visible, and a detach from the window is held back:
 * leaving the app must not pause the page's audio (the foreground service keeps the process).
 */
private class AwakeWebView(context: Context) : WebView(context) {
    private var detachHeld = false

    override fun getVisibility(): Int = View.VISIBLE
    override fun getWindowVisibility(): Int = View.VISIBLE
    override fun onWindowVisibilityChanged(visibility: Int) = super.onWindowVisibilityChanged(View.VISIBLE)

    override fun onDetachedFromWindow() { detachHeld = true }

    override fun onAttachedToWindow() {
        if (detachHeld) { detachHeld = false; super.onDetachedFromWindow() }
        super.onAttachedToWindow()
    }
}
