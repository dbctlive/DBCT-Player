package com.dbct.player

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.DownloadManager
import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.util.LruCache
import android.util.Rational
import android.util.Size
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

object PlayerRuntime {
    var activeWebView: WebView? = null
    var activeVlcPlayer: VlcMediaPlayer? = null
    var activeLibVlc: LibVLC? = null
    @Volatile var activeDownloadCount: Int = 0

    fun shutdownAll() {
        try {
            activeVlcPlayer?.stop()
            activeVlcPlayer?.detachViews()
            activeVlcPlayer?.release()
            activeVlcPlayer = null
        } catch (_: Exception) {}
        try {
            activeLibVlc?.release()
            activeLibVlc = null
        } catch (_: Exception) {}
        try {
            activeWebView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            activeWebView = null
        } catch (_: Exception) {}
    }
}

object ThemeManager {
    data class SkinPreset(val name: String, val accent: Int, val secondary: Int)

    val presets = listOf(
        SkinPreset("Cyber Cyan", Color.parseColor("#0EA5E9"), Color.parseColor("#6366F1")),
        SkinPreset("Soft Emerald", Color.parseColor("#10B981"), Color.parseColor("#0EA5E9")),
        SkinPreset("Gemini Violet", Color.parseColor("#8B5CF6"), Color.parseColor("#38BDF8")),
        SkinPreset("Soft Crimson", Color.parseColor("#EF4444"), Color.parseColor("#F97316")),
        SkinPreset("Neon Rose", Color.parseColor("#EC4899"), Color.parseColor("#8B5CF6"))
    )

    var accentColor: Int = Color.parseColor("#0EA5E9")
    var secondaryColor: Int = Color.parseColor("#6366F1")

    fun load(context: Context) {
        val sp = context.getSharedPreferences("dbct_player_prefs", Context.MODE_PRIVATE)
        accentColor = sp.getInt("accent", Color.parseColor("#0EA5E9"))
        secondaryColor = sp.getInt("secondary", Color.parseColor("#6366F1"))
    }

    fun save(context: Context, accent: Int, secondary: Int) {
        accentColor = accent
        secondaryColor = secondary
        context.getSharedPreferences("dbct_player_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("accent", accent)
            .putInt("secondary", secondary)
            .apply()
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun lighter(color: Int, factor: Float = 0.26f): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    fun darker(color: Int, factor: Float = 0.24f): Int =
        Color.rgb((Color.red(color) * factor).toInt(), (Color.green(color) * factor).toInt(), (Color.blue(color) * factor).toInt())
}

class DbctPlayerLogoView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val tri = Path()

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat().coerceAtLeast(1f)
        val accent = ThemeManager.accentColor
        val accentLight = ThemeManager.lighter(accent, 0.28f)

        val iconSz = h * 0.72f
        val left = 6f
        val top = (h - iconSz) * 0.5f

        rect.set(left, top, left + iconSz, top + iconSz)
        paint.style = Paint.Style.FILL
        paint.color = ThemeManager.withAlpha(ThemeManager.darker(accent, 0.25f), 220)
        canvas.drawRoundRect(rect, iconSz * 0.26f, iconSz * 0.26f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = accentLight
        canvas.drawRoundRect(rect, iconSz * 0.26f, iconSz * 0.26f, paint)

        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = iconSz * 0.23f
        tri.reset()
        tri.moveTo(cx - r * 0.65f, cy - r)
        tri.lineTo(cx + r * 0.95f, cy)
        tri.lineTo(cx - r * 0.65f, cy + r)
        tri.close()
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawPath(tri, paint)

        val tx = left + iconSz + 14f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        paint.textSize = h * 0.36f
        paint.color = Color.WHITE
        canvas.drawText("DBCT", tx, h * 0.46f, paint)
        val dbctW = paint.measureText("DBCT ")
        paint.color = accentLight
        canvas.drawText("PLAYER", tx + dbctW, h * 0.46f, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = h * 0.19f
        paint.color = Color.parseColor("#94A3B8")
        canvas.drawText("v3.5 PRO • ADAPTIVE • 4K/8K", tx, h * 0.75f, paint)
    }
}

/** Crisp themed vector Folder Icon for MX Player-style Folder List Browser. */
class FolderIconView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        val accent = ThemeManager.accentColor
        val light = ThemeManager.lighter(accent, 0.25f)
        paint.style = Paint.Style.FILL
        paint.color = ThemeManager.withAlpha(accent, 55)
        path.reset()
        path.moveTo(w * 0.08f, h * 0.22f)
        path.lineTo(w * 0.38f, h * 0.22f)
        path.lineTo(w * 0.48f, h * 0.34f)
        path.lineTo(w * 0.92f, h * 0.34f)
        path.lineTo(w * 0.92f, h * 0.84f)
        path.lineTo(w * 0.08f, h * 0.84f)
        path.close()
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = Math.max(2f, w * 0.055f)
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = light
        canvas.drawPath(path, paint)
    }
}

data class FolderSummary(val name: String, val count: Int, val totalBytes: Long)

/**
 * Razor-sharp Studio Vector Icons for the Player HUD (zero raw Unicode emojis!).
 * Scales cleanly at any phone or tablet DPI with smooth anti-aliasing.
 */
enum class PlayerIconType {
    BACK, PLAY, PAUSE, PREV, NEXT, REW10, FWD10, LOCK, UNLOCK,
    ROTATE, PIP, AUDIO, SUBTITLE, MORE, INFO, ENHANCE, ZOOM_RESET
}

class PlayerIconView(
    context: Context,
    var icon: PlayerIconType,
    var iconColor: Int = Color.WHITE,
    var showCircleBg: Boolean = false
) : View(context) {
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val rect = RectF()
    var badgeText: String? = null

    fun updateIcon(newIcon: PlayerIconType, newColor: Int = iconColor) {
        icon = newIcon
        iconColor = newColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        val cx = w / 2f
        val cy = h / 2f
        val u = Math.min(w, h) * 0.25f

        if (showCircleBg) {
            fillPaint.color = Color.argb(120, 10, 14, 22)
            canvas.drawCircle(cx, cy, Math.min(w, h) * 0.46f, fillPaint)
            strokePaint.strokeWidth = Math.max(1.5f, Math.min(w, h) * 0.03f)
            strokePaint.color = Color.argb(85, 255, 255, 255)
            canvas.drawCircle(cx, cy, Math.min(w, h) * 0.46f, strokePaint)
        }

        strokePaint.color = iconColor
        fillPaint.color = iconColor
        strokePaint.strokeWidth = Math.max(2.2f, u * 0.24f)

        when (icon) {
            PlayerIconType.BACK -> {
                path.reset()
                path.moveTo(cx + u * 0.42f, cy - u * 0.85f)
                path.lineTo(cx - u * 0.42f, cy)
                path.lineTo(cx + u * 0.42f, cy + u * 0.85f)
                canvas.drawPath(path, strokePaint)
            }
            PlayerIconType.PLAY -> {
                path.reset()
                path.moveTo(cx - u * 0.55f, cy - u * 0.88f)
                path.lineTo(cx + u * 0.88f, cy)
                path.lineTo(cx - u * 0.55f, cy + u * 0.88f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            PlayerIconType.PAUSE -> {
                val bw = u * 0.36f
                val bh = u * 1.48f
                rect.set(cx - u * 0.62f, cy - bh / 2f, cx - u * 0.62f + bw, cy + bh / 2f)
                canvas.drawRoundRect(rect, bw * 0.4f, bw * 0.4f, fillPaint)
                rect.set(cx + u * 0.26f, cy - bh / 2f, cx + u * 0.26f + bw, cy + bh / 2f)
                canvas.drawRoundRect(rect, bw * 0.4f, bw * 0.4f, fillPaint)
            }
            PlayerIconType.PREV -> {
                fillPaint.color = iconColor
                val barW = u * 0.2f
                rect.set(cx - u * 0.78f, cy - u * 0.68f, cx - u * 0.78f + barW, cy + u * 0.68f)
                canvas.drawRoundRect(rect, barW / 2f, barW / 2f, fillPaint)
                path.reset()
                path.moveTo(cx + u * 0.72f, cy - u * 0.68f)
                path.lineTo(cx - u * 0.42f, cy)
                path.lineTo(cx + u * 0.72f, cy + u * 0.68f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            PlayerIconType.NEXT -> {
                fillPaint.color = iconColor
                val barW = u * 0.2f
                rect.set(cx + u * 0.58f, cy - u * 0.68f, cx + u * 0.58f + barW, cy + u * 0.68f)
                canvas.drawRoundRect(rect, barW / 2f, barW / 2f, fillPaint)
                path.reset()
                path.moveTo(cx - u * 0.72f, cy - u * 0.68f)
                path.lineTo(cx + u * 0.42f, cy)
                path.lineTo(cx - u * 0.72f, cy + u * 0.68f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            PlayerIconType.REW10 -> {
                rect.set(cx - u * 0.8f, cy - u * 0.75f, cx + u * 0.8f, cy + u * 0.85f)
                canvas.drawArc(rect, -110f, 275f, false, strokePaint)
                path.reset()
                path.moveTo(cx - u * 0.15f, cy - u * 1.05f)
                path.lineTo(cx - u * 0.52f, cy - u * 0.66f)
                path.lineTo(cx - u * 0.06f, cy - u * 0.42f)
                canvas.drawPath(path, strokePaint)
                fillPaint.textSize = u * 0.82f
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("10", cx, cy + u * 0.34f, fillPaint)
            }
            PlayerIconType.FWD10 -> {
                rect.set(cx - u * 0.8f, cy - u * 0.75f, cx + u * 0.8f, cy + u * 0.85f)
                canvas.drawArc(rect, -70f, -275f, false, strokePaint)
                path.reset()
                path.moveTo(cx + u * 0.15f, cy - u * 1.05f)
                path.lineTo(cx + u * 0.52f, cy - u * 0.66f)
                path.lineTo(cx + u * 0.06f, cy - u * 0.42f)
                canvas.drawPath(path, strokePaint)
                fillPaint.textSize = u * 0.82f
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("10", cx, cy + u * 0.34f, fillPaint)
            }
            PlayerIconType.LOCK, PlayerIconType.UNLOCK -> {
                rect.set(cx - u * 0.68f, cy - u * 0.08f, cx + u * 0.68f, cy + u * 0.88f)
                canvas.drawRoundRect(rect, u * 0.2f, u * 0.2f, strokePaint)
                path.reset()
                if (icon == PlayerIconType.LOCK) {
                    path.moveTo(cx - u * 0.4f, cy - u * 0.08f)
                    path.lineTo(cx - u * 0.4f, cy - u * 0.45f)
                    path.arcTo(RectF(cx - u * 0.4f, cy - u * 0.88f, cx + u * 0.4f, cy - u * 0.08f), 180f, 180f)
                    path.lineTo(cx + u * 0.4f, cy - u * 0.08f)
                } else {
                    path.moveTo(cx - u * 0.4f, cy - u * 0.08f)
                    path.lineTo(cx - u * 0.4f, cy - u * 0.52f)
                    path.arcTo(RectF(cx - u * 0.4f, cy - u * 0.94f, cx + u * 0.42f, cy - u * 0.14f), 180f, 145f)
                }
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(cx, cy + u * 0.4f, u * 0.13f, fillPaint)
            }
            PlayerIconType.ROTATE -> {
                rect.set(cx - u * 0.85f, cy - u * 0.5f, cx + u * 0.2f, cy + u * 0.72f)
                canvas.drawRoundRect(rect, u * 0.15f, u * 0.15f, strokePaint)
                rect.set(cx - u * 0.15f, cy - u * 0.85f, cx + u * 0.92f, cy + u * 0.2f)
                canvas.drawArc(rect, -90f, 95f, false, strokePaint)
                path.reset()
                path.moveTo(cx + u * 0.56f, cy - u * 0.02f)
                path.lineTo(cx + u * 0.92f, cy + u * 0.18f)
                path.lineTo(cx + u * 0.98f, cy - u * 0.24f)
                canvas.drawPath(path, strokePaint)
            }
            PlayerIconType.PIP -> {
                rect.set(cx - u * 0.92f, cy - u * 0.68f, cx + u * 0.92f, cy + u * 0.68f)
                canvas.drawRoundRect(rect, u * 0.2f, u * 0.2f, strokePaint)
                rect.set(cx + u * 0.05f, cy + u * 0.02f, cx + u * 0.68f, cy + u * 0.46f)
                canvas.drawRoundRect(rect, u * 0.1f, u * 0.1f, fillPaint)
            }
            PlayerIconType.AUDIO -> {
                path.reset()
                path.moveTo(cx - u * 0.72f, cy - u * 0.3f)
                path.lineTo(cx - u * 0.32f, cy - u * 0.3f)
                path.lineTo(cx + u * 0.14f, cy - u * 0.7f)
                path.lineTo(cx + u * 0.14f, cy + u * 0.7f)
                path.lineTo(cx - u * 0.32f, cy + u * 0.3f)
                path.lineTo(cx - u * 0.72f, cy + u * 0.3f)
                path.close()
                canvas.drawPath(path, fillPaint)
                rect.set(cx + u * 0.08f, cy - u * 0.44f, cx + u * 0.68f, cy + u * 0.44f)
                canvas.drawArc(rect, -55f, 110f, false, strokePaint)
            }
            PlayerIconType.SUBTITLE -> {
                rect.set(cx - u * 0.92f, cy - u * 0.64f, cx + u * 0.92f, cy + u * 0.64f)
                canvas.drawRoundRect(rect, u * 0.22f, u * 0.22f, strokePaint)
                canvas.drawLine(cx - u * 0.56f, cy + u * 0.12f, cx + u * 0.06f, cy + u * 0.12f, strokePaint)
                canvas.drawLine(cx + u * 0.28f, cy + u * 0.12f, cx + u * 0.56f, cy + u * 0.12f, strokePaint)
                canvas.drawLine(cx - u * 0.56f, cy + u * 0.38f, cx + u * 0.56f, cy + u * 0.38f, strokePaint)
            }
            PlayerIconType.MORE -> {
                val r = u * 0.17f
                canvas.drawCircle(cx, cy - u * 0.62f, r, fillPaint)
                canvas.drawCircle(cx, cy, r, fillPaint)
                canvas.drawCircle(cx, cy + u * 0.62f, r, fillPaint)
            }
            PlayerIconType.INFO -> {
                canvas.drawCircle(cx, cy, u * 0.78f, strokePaint)
                canvas.drawCircle(cx, cy - u * 0.34f, u * 0.12f, fillPaint)
                canvas.drawLine(cx, cy - u * 0.02f, cx, cy + u * 0.42f, strokePaint)
            }
            PlayerIconType.ENHANCE -> {
                path.reset()
                path.moveTo(cx, cy - u * 0.85f)
                path.lineTo(cx + u * 0.24f, cy - u * 0.24f)
                path.lineTo(cx + u * 0.85f, cy)
                path.lineTo(cx + u * 0.24f, cy + u * 0.24f)
                path.lineTo(cx, cy + u * 0.85f)
                path.lineTo(cx - u * 0.24f, cy + u * 0.24f)
                path.lineTo(cx - u * 0.85f, cy)
                path.lineTo(cx - u * 0.24f, cy - u * 0.24f)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            PlayerIconType.ZOOM_RESET -> {
                canvas.drawLine(cx - u * 0.62f, cy - u * 0.62f, cx - u * 0.22f, cy - u * 0.22f, strokePaint)
                canvas.drawLine(cx + u * 0.62f, cy + u * 0.62f, cx + u * 0.22f, cy + u * 0.22f, strokePaint)
                rect.set(cx - u * 0.75f, cy - u * 0.75f, cx + u * 0.75f, cy + u * 0.75f)
                canvas.drawRoundRect(rect, u * 0.18f, u * 0.18f, strokePaint)
            }
        }

        badgeText?.let { b ->
            if (b.isNotEmpty()) {
                fillPaint.color = ThemeManager.accentColor
                canvas.drawCircle(w - u * 0.55f, u * 0.55f, u * 0.44f, fillPaint)
                fillPaint.color = Color.WHITE
                fillPaint.textSize = u * 0.58f
                fillPaint.textAlign = Paint.Align.CENTER
                fillPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(b, w - u * 0.55f, u * 0.74f, fillPaint)
            }
        }
    }
}

/** Universal adaptive hardware capability snapshot — auto-tunes DBCT Player for ANY phone or tablet! */
data class DeviceProfile(
    val isTablet: Boolean,
    val ramGb: Double,
    val hasAv1Hw: Boolean,
    val hasVp9Hw: Boolean,
    val hasHevcHw: Boolean,
    val hasAvcHw: Boolean,
    val recommendedMaxHeight: Int,
    val fileCacheMs: Int,
    val netCacheMs: Int,
    val tierLabel: String
)

data class VideoItem(
    val id: Long,
    val title: String,
    val folder: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val uri: Uri,
    val path: String?
)

enum class EnhanceMode(val label: String) {
    NORMAL("NORMAL"),
    VIVID("VIVID"),
    NIGHT("NIGHT")
}

enum class AspectMode(val label: String) {
    FIT("FIT"),
    CROP("CROP"),
    FILL("FILL"),
    WIDE_16_9("16:9"),
    CLASSIC_4_3("4:3")
}

enum class SortMode(val label: String) {
    NEWEST("Newest"),
    NAME("Name A-Z"),
    SIZE("Size"),
    DURATION("Duration")
}

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("dbct_player_prefs", Context.MODE_PRIVATE) }
    private val uiHandler = Handler(Looper.getMainLooper())
    private val thumbExec = Executors.newFixedThreadPool(2)
    private val thumbCache = object : LruCache<String, Bitmap>(36) {}

    private var libVlc: LibVLC? = null
    private var vlcPlayer: VlcMediaPlayer? = null
    private var activePfd: ParcelFileDescriptor? = null
    private var triedSwFallback = false
    private var autoTranslateNextPickedSub = false

    private val allVideos = mutableListOf<VideoItem>()
    private val filteredVideos = mutableListOf<VideoItem>()
    private val folderItems = mutableListOf<FolderSummary>()
    private var selectedFolderFilter = "All"
    private var isFolderMode = true // MX Player default: clean Folder Browser first!
    private var isInsideFolder = false
    private lateinit var folderBackBar: LinearLayout
    private lateinit var folderBackTitle: TextView
    private lateinit var folderAdapter: FolderAdapter
    private var isYoutubeTab = false
    private var isPlayerOpen = false
    private var isControlsLocked = false
    private var isControlsVisible = true
    private var isSeeking = false
    private var isInPip = false

    private var currentVideo: VideoItem? = null
    private var useHwDecoder = true // HW+ by default (GPU video + FFmpeg audio/subs)
    private var enhanceMode = EnhanceMode.NORMAL
    private var aspectMode = AspectMode.FIT
    private var vlcBoostVolume = 100 // 100, 150, 200
    private var playbackSpeed = 1.0f
    private var savedSpeedBeforeHold = 1.0f
    private var isLongPress2x = false
    private var autoKillOnClose = true
    private var autoUpdateYtDlp = true
    private var autoLandscapeOnPlay = true
    private var keepAwakeOnPlay = true
    private var autoResumeEnabled = true
    private var sortMode = SortMode.NEWEST
    private val playGen = AtomicInteger(0)
    private val scanGen = AtomicInteger(0)
    private var pausedByAudioFocus = false
    private var audioFocusReq: AudioFocusRequest? = null
    private var ytCustomView: View? = null
    private var ytCustomViewCallback: WebChromeClient.CustomViewCallback? = null
    private lateinit var rootFrameRef: FrameLayout
    private lateinit var ytFullscreenWrap: FrameLayout
    private lateinit var sortBtn: Button
    private lateinit var helpBtn: Button
    private lateinit var gBarWrap: LinearLayout
    private lateinit var gBarIcon: TextView
    private lateinit var gBarProgress: ProgressBar
    private lateinit var gBarPct: TextView
    private var audioDelayMs: Long = 0L
    private var subDelayMs: Long = 0L
    private var subScalePct: Int = 100
    private var eqPresetIdx: Int = 0
    private var subColorHex: String = "#FFFFFF"
    private var loopStartMs: Long = -1L
    private var loopEndMs: Long = -1L
    private var sleepDeadlineMs: Long = 0L
    private var videoZoom: Float = 1.0f
    private var panX: Float = 0f
    private var panY: Float = 0f
    private var lastLiveSeekMs: Long = 0L
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var zoomResetBtn: Button
    private var lastExternalSubUri: Uri? = null
    private var lastExternalSubText: String? = null
    private var vlcSubSizeSp = 15f

    private var ytWebView: WebView? = null

    // Main Shell UI
    private lateinit var logoView: DbctPlayerLogoView
    private lateinit var tabLobbyBtn: Button
    private lateinit var tabYoutubeBtn: Button
    private lateinit var lobbyContainer: LinearLayout
    private lateinit var ytContainer: LinearLayout
    private lateinit var ytWebWrap: FrameLayout
    private lateinit var ytPlaceholder: TextView
    private lateinit var ytLinkInput: EditText
    private lateinit var resumeCard: LinearLayout
    private lateinit var resumeTitle: TextView
    private lateinit var resumeSub: TextView
    private lateinit var statsBadge: TextView
    private lateinit var searchInput: EditText
    private lateinit var folderChipsRow: LinearLayout
    private lateinit var videoListView: ListView
    private lateinit var videoAdapter: VideoAdapter
    private lateinit var emptyLabel: TextView
    private lateinit var themeBtn: Button
    private lateinit var settingsBtn: Button

    // Full-Screen libVLC Player Overlay UI
    private lateinit var playerOverlay: FrameLayout
    private lateinit var vlcVideoLayout: VLCVideoLayout
    private lateinit var enhanceTintView: View
    private lateinit var hudTv: TextView
    private lateinit var controlsOverlay: FrameLayout
    private lateinit var playerTopBar: LinearLayout
    private lateinit var playerBottomBar: LinearLayout
    private lateinit var pTitleTv: TextView
    private lateinit var pDecoderBtn: Button
    private lateinit var pAudioBtn: PlayerIconView
    private lateinit var pSubBtn: PlayerIconView
    private lateinit var pSeekBar: SeekBar
    private lateinit var pCurTv: TextView
    private lateinit var pTotTv: TextView
    private lateinit var pPlayBtn: PlayerIconView
    private lateinit var pEnhanceBtn: PlayerIconView
    private lateinit var pBoostBtn: Button
    private lateinit var pSpeedBtn: Button
    private lateinit var pAspectBtn: Button
    private lateinit var pLockBtn: PlayerIconView
    private lateinit var unlockOnlyBtn: Button

    private val pickCustomFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            prefs.edit().putString("custom_video_tree", treeUri.toString()).apply()
            Toast.makeText(this, "Custom folder saved & scanning...", Toast.LENGTH_SHORT).show()
            scanLocalVideos()
        }
    }

    private val pickYtDownloadFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            prefs.edit().putString("yt_download_tree", treeUri.toString()).apply()
            val label = treeUri.lastPathSegment?.substringAfter(':') ?: treeUri.toString()
            Toast.makeText(this, "Download folder: $label", Toast.LENGTH_SHORT).show()
        }
    }

    private val pickSubFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            val shouldTranslate = autoTranslateNextPickedSub
            autoTranslateNextPickedSub = false
            attachExternalSubtitleUri(uri, readText = true, translateToHindi = shouldTranslate)
        } else {
            autoTranslateNextPickedSub = false
        }
    }

    private val pickSubFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            prefs.edit().putString("custom_sub_tree", treeUri.toString()).apply()
            Toast.makeText(this, "Custom subtitle folder saved!", Toast.LENGTH_SHORT).show()
            currentVideo?.let { autoLoadSubtitleFromFolder(it) }
        }
    }

    private val hideControlsRunnable = Runnable {
        if (isPlayerOpen && !isControlsLocked && vlcPlayer?.isPlaying == true) {
            setControlsVisible(false)
        }
    }

    private val hideHudRunnable = Runnable { hudTv.visibility = View.GONE }

    private val playerTick = object : Runnable {
        override fun run() {
            val mp = vlcPlayer
            if (isPlayerOpen && !isSeeking && mp != null) {
                try {
                    val dur = mp.length.coerceAtLeast(0L)
                    val pos = mp.time.coerceAtLeast(0L)
                    if (dur > 0L) {
                        pSeekBar.max = dur.toInt()
                        pSeekBar.progress = pos.coerceAtMost(dur).toInt()
                        pCurTv.text = formatTime(pos)
                        pTotTv.text = formatTime(dur)
                    }
                    // A-B Repeat Loop
                    if (loopStartMs >= 0L && loopEndMs > loopStartMs + 500L && pos >= loopEndMs && mp.isPlaying) {
                        mp.time = loopStartMs
                    }
                    // Sleep Timer auto-pause
                    if (sleepDeadlineMs > 0L && System.currentTimeMillis() >= sleepDeadlineMs) {
                        sleepDeadlineMs = 0L
                        if (mp.isPlaying) {
                            mp.pause()
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            playerOverlay.keepScreenOn = false
                            showHud("😴 Sleep Timer: Paused")
                            hideHudDelayed(2000)
                        }
                    }
                    pPlayBtn.updateIcon(if (mp.isPlaying) PlayerIconType.PAUSE else PlayerIconType.PLAY)
                } catch (_: Exception) {}
            }
            uiHandler.postDelayed(this, 300)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.load(this)
        autoKillOnClose = prefs.getBoolean("auto_kill", true)
        autoUpdateYtDlp = prefs.getBoolean("yt_dlp_auto_update", true)
        autoLandscapeOnPlay = prefs.getBoolean("auto_landscape", true)
        keepAwakeOnPlay = prefs.getBoolean("keep_awake", true)
        autoResumeEnabled = prefs.getBoolean("auto_resume", true)
        sortMode = try {
            SortMode.valueOf(prefs.getString("sort_mode", "NEWEST") ?: "NEWEST")
        } catch (_: Exception) { SortMode.NEWEST }
        useHwDecoder = prefs.getBoolean("use_hw_decoder", true)
        subScalePct = prefs.getInt("sub_scale_pct", 100)
        eqPresetIdx = prefs.getInt("eq_preset_idx", 0)
        subColorHex = prefs.getString("sub_color_hex", "#FFFFFF") ?: "#FFFFFF"
        deviceProfile = detectDeviceProfile()
        enhanceMode = try {
            EnhanceMode.valueOf(prefs.getString("default_enhance", "NORMAL") ?: "NORMAL")
        } catch (_: Exception) { EnhanceMode.NORMAL }

        window.statusBarColor = Color.parseColor("#05070C")
        window.navigationBarColor = Color.parseColor("#05070C")

        startService(Intent(this, PlayerCleanupService::class.java))
        initLibVlc()
        buildUi()
        requestVideoPermissionAndScan()
        uiHandler.post(playerTick)

        intent?.let { handleExternalVideoIntent(it) }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    ytCustomView != null -> hideYoutubeCustomView()
                    isPlayerOpen && !isControlsLocked -> closePlayer()
                    isPlayerOpen && isControlsLocked -> Toast.makeText(this@MainActivity, "Tap unlock", Toast.LENGTH_SHORT).show()
                    isYoutubeTab && ytWebView?.canGoBack() == true -> ytWebView?.goBack()
                    isYoutubeTab -> switchTab(false)
                    isFolderMode && isInsideFolder -> {
                        isInsideFolder = false
                        selectedFolderFilter = "All"
                        applyFilter()
                    }
                    else -> finishAndKillIfEnabled()
                }
            }
        })
    }

    private fun detectDeviceProfile(): DeviceProfile {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val ramGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        val isTablet = resources.configuration.smallestScreenWidthDp >= 600
        val av1 = hasHardwareDecoder("video/av01")
        val vp9 = hasHardwareDecoder("video/x-vnd.on2.vp9")
        val hevc = hasHardwareDecoder("video/hevc")
        val avc = hasHardwareDecoder("video/avc")
        val maxH = when {
            (av1 || vp9) && ramGb >= 5.5 -> 2160
            (hevc || vp9) && ramGb >= 3.5 -> 1440
            avc -> 1080
            else -> 720
        }
        val fileCache = when {
            ramGb >= 7.5 -> 1800
            ramGb >= 5.0 -> 1300
            else -> 900
        }
        val netCache = when {
            ramGb >= 7.5 -> 2200
            ramGb >= 5.0 -> 1600
            else -> 1200
        }
        val form = if (isTablet) "TABLET" else "PHONE"
        val codecTag = listOfNotNull(
            if (av1) "AV1" else null,
            if (vp9) "VP9" else null,
            if (hevc) "HEVC" else null,
            if (avc) "H264" else null
        ).take(3).joinToString("/")
        val label = "$form • ${String.format(Locale.US, "%.0f", ramGb)}GB • ${codecTag.ifEmpty { "SW" }}"
        return DeviceProfile(isTablet, ramGb, av1, vp9, hevc, avc, maxH, fileCache, netCache, label)
    }

    private fun initLibVlc() {
        val prof = if (::deviceProfile.isInitialized) deviceProfile else detectDeviceProfile().also { deviceProfile = it }
        val freetypeColor = try { Color.parseColor(subColorHex) and 0xFFFFFF } catch (_: Exception) { 0xFFFFFF }
        val options = arrayListOf(
            "--drop-late-frames",
            "--skip-frames",
            "--input-fast-seek",
            "--avcodec-hw=any",
            "--avcodec-fast",
            "--avcodec-skiploopfilter=1",
            "--avcodec-threads=0",
            "--network-caching=${prof.netCacheMs}",
            "--file-caching=${prof.fileCacheMs}",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--sub-text-scale=$subScalePct",
            "--freetype-color=$freetypeColor",
            "--audio-time-stretch"
        )
        libVlc = LibVLC(this, options)
        vlcPlayer = VlcMediaPlayer(libVlc).apply {
            setEventListener { ev ->
                when (ev.type) {
                    VlcMediaPlayer.Event.Playing,
                    VlcMediaPlayer.Event.ESAdded,
                    VlcMediaPlayer.Event.ESDeleted -> {
                        runOnUiThread { updateTrackCountBadges() }
                    }
                    VlcMediaPlayer.Event.EncounteredError -> {
                        runOnUiThread {
                            val v = currentVideo
                            if (isPlayerOpen && v != null && useHwDecoder && !triedSwFallback) {
                                triedSwFallback = true
                                val pos = try { time.coerceAtLeast(0L) } catch (_: Exception) { 0L }
                                useHwDecoder = false
                                showHud("HW+ failed — Switching to SW...")
                                hideHudDelayed(1200)
                                openVideo(v, forceStartPosMs = pos, isFallbackRetry = true)
                            } else if (isPlayerOpen) {
                                Toast.makeText(this@MainActivity, "Playback error: format/file unreadable", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
        PlayerRuntime.activeLibVlc = libVlc
        PlayerRuntime.activeVlcPlayer = vlcPlayer
    }

    private fun updateTrackCountBadges() {
        val mp = vlcPlayer ?: return
        val aCount = mp.audioTracks?.count { it.id >= 0 } ?: 0
        val sCount = mp.spuTracks?.count { it.id >= 0 } ?: 0
        if (::pAudioBtn.isInitialized) {
            pAudioBtn.badgeText = if (aCount > 0) aCount.toString() else null
            pAudioBtn.invalidate()
        }
        if (::pSubBtn.isInitialized) {
            pSubBtn.badgeText = if (sCount > 0) sCount.toString() else null
            pSubBtn.invalidate()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) handleExternalVideoIntent(intent)
    }

    private fun handleExternalVideoIntent(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            val uri = intent.data!!
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
            openVideo(VideoItem(-999L, name, "External", 0L, 0L, 0, 0, uri, null))
        }
    }

    override fun onPause() {
        super.onPause()
        if (isPlayerOpen && !isInPip) {
            saveResumePos()
            try {
                if (vlcPlayer?.isPlaying == true) vlcPlayer?.pause()
                pPlayBtn.updateIcon(PlayerIconType.PLAY)
            } catch (_: Exception) {}
        }
        try {
            if (!isInPip) {
                ytWebView?.onPause()
                ytWebView?.pauseTimers()
            }
        } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        try {
            ytWebView?.onResume()
            ytWebView?.resumeTimers()
        } catch (_: Exception) {}
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focus ->
        val mp = vlcPlayer ?: return@OnAudioFocusChangeListener
        when (focus) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isPlayerOpen && mp.isPlaying) {
                    pausedByAudioFocus = true
                    runOnUiThread {
                        try { mp.pause(); pPlayBtn.updateIcon(PlayerIconType.PLAY) } catch (_: Exception) {}
                    }
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (isPlayerOpen) try { mp.volume = (vlcBoostVolume * 0.3f).toInt() } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (isPlayerOpen) {
                    try { mp.volume = vlcBoostVolume } catch (_: Exception) {}
                    if (pausedByAudioFocus) {
                        pausedByAudioFocus = false
                        runOnUiThread {
                            try { mp.play(); pPlayBtn.updateIcon(PlayerIconType.PAUSE) } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    }

    private fun requestVideoAudioFocus() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                audioFocusReq = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(audioFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        } catch (_: Exception) {}
    }

    private fun abandonVideoAudioFocus() {
        pausedByAudioFocus = false
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusReq?.let { am.abandonAudioFocusRequest(it) }
                audioFocusReq = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        } catch (_: Exception) {}
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
        if (isPlayerOpen) {
            controlsOverlay.visibility = if (isInPictureInPictureMode) View.GONE else View.VISIBLE
            unlockOnlyBtn.visibility = View.GONE
            if (!isInPictureInPictureMode) applyImmersiveFullscreen(true)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (isPlayerOpen) {
            applyAspectMode()
            if (!isInPip) applyImmersiveFullscreen(true)
        }
    }

    private fun finishAndKillIfEnabled() {
        saveResumePos()
        if (PlayerRuntime.activeDownloadCount > 0) {
            moveTaskToBack(true)
            Toast.makeText(this, "Download background mein chal raha hai...", Toast.LENGTH_SHORT).show()
            return
        }
        PlayerRuntime.shutdownAll()
        stopService(Intent(this, PlayerCleanupService::class.java))
        finish()
        if (autoKillOnClose) {
            uiHandler.postDelayed({ Process.killProcess(Process.myPid()) }, 120)
        }
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(playerTick)
        uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.removeCallbacks(hideHudRunnable)
        abandonVideoAudioFocus()
        saveResumePos()
        thumbExec.shutdownNow()
        PlayerRuntime.shutdownAll()
        vlcPlayer = null
        libVlc = null
        super.onDestroy()
        if (isFinishing && autoKillOnClose && PlayerRuntime.activeDownloadCount <= 0) {
            stopService(Intent(this, PlayerCleanupService::class.java))
            Process.killProcess(Process.myPid())
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun cardBg(stroke: Int, fill: Int, r: Float = 26f, sw: Int = 2): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = r
            setStroke(sw, stroke)
        }

    private fun pillBg(active: Boolean): GradientDrawable {
        val accent = ThemeManager.accentColor
        return if (active) {
            GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(ThemeManager.withAlpha(ThemeManager.darker(accent, 0.3f), 230), ThemeManager.withAlpha(accent, 195))
            ).apply {
                cornerRadius = 50f
                setStroke(2, ThemeManager.lighter(accent, 0.28f))
            }
        } else {
            GradientDrawable().apply {
                setColor(Color.parseColor("#CC0A0F1A"))
                cornerRadius = 50f
                setStroke(2, Color.parseColor("#1E293B"))
            }
        }
    }

    private fun circleBg(stroke: Int, fill: Int, sw: Int = 2): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            setStroke(sw, stroke)
        }

    private fun getDeviceTierLabel(): String {
        val prof = if (::deviceProfile.isInitialized) deviceProfile else detectDeviceProfile().also { deviceProfile = it }
        return prof.tierLabel
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildUi() {
        val rootFrame = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#05070C")) }
        rootFrameRef = rootFrame
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Top Branding Header
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(6))
            setBackgroundColor(Color.parseColor("#080C15"))
        }
        logoView = DbctPlayerLogoView(this)
        topBar.addView(logoView, LinearLayout.LayoutParams(0, dp(44), 1f))

        helpBtn = Button(this).apply {
            text = "❓"
            textSize = 14f
            setTextColor(Color.WHITE)
            setOnClickListener { showHelpGuideDialog() }
        }
        themeBtn = Button(this).apply {
            text = "🎨"
            textSize = 15f
            setOnClickListener { showThemePickerDialog() }
        }
        settingsBtn = Button(this).apply {
            text = "⚙"
            textSize = 16f
            setTextColor(Color.WHITE)
            setOnClickListener { showSettingsDialog() }
        }
        topBar.addView(helpBtn, LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(6) })
        topBar.addView(themeBtn, LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(6) })
        topBar.addView(settingsBtn, LinearLayout.LayoutParams(dp(38), dp(38)))
        shell.addView(topBar)

        // Tabs Row
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setBackgroundColor(Color.parseColor("#080C15"))
        }
        tabLobbyBtn = Button(this).apply {
            text = "🎬 Lobby"
            textSize = 13f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setOnClickListener { switchTab(false) }
        }
        tabYoutubeBtn = Button(this).apply {
            text = "🌐 YouTube"
            textSize = 13f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setOnClickListener { switchTab(true) }
        }
        tabRow.addView(tabLobbyBtn, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(8) })
        tabRow.addView(tabYoutubeBtn, LinearLayout.LayoutParams(0, dp(36), 1f))
        shell.addView(tabRow)

        val contentFrame = FrameLayout(this)

        // --- LOBBY TAB ---
        lobbyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val statRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        statsBadge = TextView(this).apply {
            text = "● ${getDeviceTierLabel()} • Scanning..."
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#34D399"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val rescanBtn = Button(this).apply {
            text = "⟳ Scan"
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setPadding(dp(10), 0, dp(10), 0)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#0F172A"), 18f, 2)
            setOnClickListener { requestVideoPermissionAndScan() }
        }
        sortBtn = Button(this).apply {
            text = "⇅ ${sortMode.label}"
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setPadding(dp(8), 0, dp(8), 0)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#0F172A"), 18f, 2)
            setOnClickListener { showSortDialog() }
        }
        val customFolderBtn = Button(this).apply {
            text = "📁 Folder"
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setPadding(dp(10), 0, dp(10), 0)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#0F172A"), 18f, 2)
            setOnClickListener { pickCustomFolderLauncher.launch(null) }
        }
        statRow.addView(statsBadge)
        statRow.addView(sortBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(5) })
        statRow.addView(rescanBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(5) })
        statRow.addView(customFolderBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)))
        lobbyContainer.addView(statRow)

        resumeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            visibility = View.GONE
            setOnClickListener { resumeLastVideo() }
        }
        val rCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        resumeTitle = TextView(this).apply {
            text = "▶ Continue Watching"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            maxLines = 1
        }
        resumeSub = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            maxLines = 1
        }
        rCol.addView(resumeTitle)
        rCol.addView(resumeSub)
        resumeCard.addView(rCol)
        resumeCard.addView(TextView(this).apply {
            text = "PLAY"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = pillBg(true)
        })
        lobbyContainer.addView(resumeCard, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })

        searchInput = EditText(this).apply {
            hint = "Search 4K / Dual Audio / Movies / Folders..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { applyFilter() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        lobbyContainer.addView(searchInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })

        val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        folderChipsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        chipScroll.addView(folderChipsRow)
        lobbyContainer.addView(chipScroll)

        // MX Player-style Back-to-Folders bar (visible when browsing inside a folder)
        folderBackBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(10), dp(6))
            visibility = View.GONE
            background = cardBg(Color.parseColor("#2A364F"), Color.parseColor("#0C1220"), 16f, 1)
            setOnClickListener {
                isInsideFolder = false
                selectedFolderFilter = "All"
                applyFilter()
            }
        }
        val fbIcon = PlayerIconView(this, PlayerIconType.BACK, Color.WHITE, false)
        folderBackTitle = TextView(this).apply {
            text = "All Folders"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) }
        }
        folderBackBar.addView(fbIcon, LinearLayout.LayoutParams(dp(30), dp(28)))
        folderBackBar.addView(folderBackTitle)
        lobbyContainer.addView(folderBackBar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })

        val listWrap = FrameLayout(this)
        folderAdapter = FolderAdapter()
        videoAdapter = VideoAdapter()
        videoListView = ListView(this).apply {
            adapter = folderAdapter
            divider = null
            dividerHeight = dp(8)
            setBackgroundColor(Color.TRANSPARENT)
            cacheColorHint = Color.TRANSPARENT
            itemsCanFocus = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        emptyLabel = TextView(this).apply {
            text = "No videos found.\nTap '📁 Folder' to scan a custom folder or grant storage permission."
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        listWrap.addView(videoListView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        listWrap.addView(emptyLabel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        lobbyContainer.addView(listWrap, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // --- YOUTUBE TAB WITH SLIM TOOLBAR + DOWNLOAD HELPER ---
        ytContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#05070C"))
        }
        val ytBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0B101C"))
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        fun ytBtn(lbl: String, act: () -> Unit) = Button(this).apply {
            text = lbl
            textSize = 11f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(8), 0, dp(8), 0)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#111827"), 14f, 2)
            setOnClickListener { act() }
        }
        ytBar.addView(ytBtn("←") { if (ytWebView?.canGoBack() == true) ytWebView?.goBack() }, LinearLayout.LayoutParams(dp(34), dp(30)).apply { rightMargin = dp(4) })
        ytBar.addView(ytBtn("↻") { ytWebView?.reload() }, LinearLayout.LayoutParams(dp(34), dp(30)).apply { rightMargin = dp(4) })
        ytBar.addView(ytBtn("🏠") { ytWebView?.loadUrl("https://m.youtube.com") }, LinearLayout.LayoutParams(dp(36), dp(30)).apply { rightMargin = dp(4) })
        ytBar.addView(ytBtn("⬇ Download") {
            val activeUrl = ytLinkInput.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: ytWebView?.url
                ?: "https://m.youtube.com"
            showYtDownloadSheet(activeUrl)
        }, LinearLayout.LayoutParams(0, dp(30), 1f).apply { rightMargin = dp(4) })
        ytBar.addView(ytBtn("📁 Saved") {
            try {
                startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            } catch (_: Exception) {
                Toast.makeText(this, "Saved in Downloads/DBCT Player", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)))
        ytContainer.addView(ytBar)

        // Paste YouTube Link Bar (Open directly from copied link OR Download)
        val ytLinkBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#080C15"))
            setPadding(dp(8), dp(4), dp(8), dp(6))
        }
        ytLinkInput = EditText(this).apply {
            hint = "Paste YouTube link here..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            textSize = 12f
            isSingleLine = true
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#0F172A"), 14f, 2)
        }
        ytLinkBar.addView(ytLinkInput, LinearLayout.LayoutParams(0, dp(34), 1f).apply { rightMargin = dp(4) })
        ytLinkBar.addView(ytBtn("📋") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim() ?: ""
            if (clipText.isNotEmpty()) {
                ytLinkInput.setText(clipText)
                ytLinkInput.setSelection(clipText.length)
                Toast.makeText(this, "Link pasted!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Clipboard empty", Toast.LENGTH_SHORT).show()
            }
        }, LinearLayout.LayoutParams(dp(36), dp(32)).apply { rightMargin = dp(4) })
        ytLinkBar.addView(ytBtn("▶ Open") {
            openUrlInYoutubeTab(ytLinkInput.text?.toString() ?: "")
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)).apply { rightMargin = dp(4) })
        ytLinkBar.addView(ytBtn("⬇") {
            val target = ytLinkInput.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: ytWebView?.url
                ?: ""
            showYtDownloadSheet(target)
        }, LinearLayout.LayoutParams(dp(34), dp(32)))
        ytContainer.addView(ytLinkBar)

        ytWebWrap = FrameLayout(this)
        ytPlaceholder = TextView(this).apply {
            text = "Loading YouTube with DBCT Ad-Shield..."
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }
        ytWebWrap.addView(ytPlaceholder, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        ytContainer.addView(ytWebWrap, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        contentFrame.addView(lobbyContainer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        contentFrame.addView(ytContainer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        shell.addView(contentFrame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        rootFrame.addView(shell, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        buildPlayerOverlay()
        rootFrame.addView(playerOverlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        ytFullscreenWrap = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
        }
        rootFrame.addView(ytFullscreenWrap, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        rootFrame.addView(DbctSplashView(this), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(rootFrame)
        applyTheme()
    }

    private fun applyTheme() {
        val accent = ThemeManager.accentColor
        val accentLight = ThemeManager.lighter(accent, 0.25f)
        helpBtn.background = circleBg(accent, Color.parseColor("#0F172A"), 2)
        themeBtn.background = circleBg(accent, Color.parseColor("#0F172A"), 2)
        settingsBtn.background = circleBg(accent, Color.parseColor("#0F172A"), 2)
        searchInput.background = cardBg(ThemeManager.withAlpha(accent, 140), Color.parseColor("#0B101C"), 22f, 2)
        resumeCard.background = cardBg(accentLight, ThemeManager.withAlpha(ThemeManager.darker(accent, 0.28f), 200), 22f, 2)
        tabLobbyBtn.background = pillBg(!isYoutubeTab)
        tabLobbyBtn.setTextColor(if (!isYoutubeTab) Color.WHITE else Color.parseColor("#94A3B8"))
        tabYoutubeBtn.background = pillBg(isYoutubeTab)
        tabYoutubeBtn.setTextColor(if (isYoutubeTab) Color.WHITE else Color.parseColor("#94A3B8"))
        if (::pSeekBar.isInitialized) {
            pSeekBar.progressTintList = ColorStateList.valueOf(accentLight)
            pSeekBar.thumbTintList = ColorStateList.valueOf(accentLight)
            pPlayBtn.invalidate()
        }
        logoView.invalidate()
        refreshFolderChips()
        if (::folderAdapter.isInitialized) folderAdapter.notifyDataSetChanged()
        videoAdapter.notifyDataSetChanged()
    }

    private fun switchTab(youtube: Boolean) {
        isYoutubeTab = youtube
        lobbyContainer.visibility = if (youtube) View.GONE else View.VISIBLE
        ytContainer.visibility = if (youtube) View.VISIBLE else View.GONE
        if (youtube) {
            ensureYoutubeInitialized()
            checkYtDlpUpdateIfNeeded(interactiveIfOutdated = true, forceCheck = false)
        }
        applyTheme()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureYoutubeInitialized() {
        if (ytWebView != null) return
        val wv = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#05070C"))
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                handleWebDownload(url, userAgent, contentDisposition, mimetype)
            })
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) return
                    if (ytCustomView != null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    ytCustomView = view
                    ytCustomViewCallback = callback
                    ytFullscreenWrap.removeAllViews()
                    ytFullscreenWrap.addView(view, FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    ))
                    ytFullscreenWrap.visibility = View.VISIBLE
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    applyImmersiveFullscreen(true)
                }

                override fun onHideCustomView() {
                    hideYoutubeCustomView()
                }
            }
            webViewClient = object : WebViewClient() {
                private val blocked = setOf(
                    "doubleclick.net", "googleadservices.com", "googlesyndication.com",
                    "adservice.google.com", "pagead2.googlesyndication.com", "tpc.googlesyndication.com"
                )
                override fun shouldInterceptRequest(view: WebView?, req: WebResourceRequest?): WebResourceResponse? {
                    val u = req?.url?.toString()?.lowercase(Locale.ROOT) ?: return null
                    val h = req.url.host?.lowercase(Locale.ROOT) ?: ""
                    if (blocked.any { h == it || h.endsWith(".$it") } ||
                        u.contains("/pagead/") || u.contains("/api/stats/ads") || u.contains("ad_break") || u.contains("/ptracking")
                    ) {
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return super.shouldInterceptRequest(view, req)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    ytPlaceholder.visibility = View.GONE
                    // Smart Anti-Freeze Ad-Shield: respects user manual mute (__dbctMutedByAd) & auto-resumes after skip!
                    view?.evaluateJavascript(
                        """
                        (function(){
                            if (window.__dbctYtAdV3) return;
                            window.__dbctYtAdV3 = true;
                            window.__dbctMutedByAd = false;
                            window.__dbctWasAd = false;
                            var style = document.createElement('style');
                            style.textContent = '.ytp-ad-overlay-container, ytd-ad-slot-renderer, ytd-in-feed-ad-layout-renderer, ytm-promoted-sparkles-web-renderer, ytm-companion-ad-renderer { display: none !important; }';
                            (document.head || document.documentElement).appendChild(style);
                            setInterval(function(){
                                var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern, .ytp-ad-skip-button-text, button[class*="skip"]');
                                if (skipBtn && skipBtn.offsetParent !== null) {
                                    try { skipBtn.click(); } catch(e) {}
                                }
                                var v = document.querySelector('video');
                                var ad = document.querySelector('.ad-showing, .ad-interrupting');
                                if (!v) return;
                                if (ad) {
                                    window.__dbctWasAd = true;
                                    if (!v.muted) { v.muted = true; window.__dbctMutedByAd = true; }
                                    if (v.readyState >= 2 && !v.seeking && v.duration && isFinite(v.duration) && v.duration > 0.5 && v.currentTime < v.duration - 0.3) {
                                        try { v.playbackRate = 16.0; v.currentTime = Math.max(0, v.duration - 0.15); } catch(e) {}
                                    }
                                } else {
                                    if (window.__dbctMutedByAd) {
                                        v.muted = false;
                                        window.__dbctMutedByAd = false;
                                    }
                                    if (window.__dbctWasAd) {
                                        window.__dbctWasAd = false;
                                        if (v.playbackRate > 4.0) v.playbackRate = 1.0;
                                        if (v.paused) { try { v.play().catch(function(){}); } catch(e) {} }
                                    }
                                }
                            }, 400);
                        })();
                        """.trimIndent(),
                        null
                    )
                }
            }
            loadUrl("https://m.youtube.com")
        }
        ytWebView = wv
        PlayerRuntime.activeWebView = wv
        ytWebWrap.addView(wv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun hideYoutubeCustomView() {
        val cb = ytCustomViewCallback
        ytCustomViewCallback = null
        ytCustomView = null
        ytFullscreenWrap.removeAllViews()
        ytFullscreenWrap.visibility = View.GONE
        try { cb?.onCustomViewHidden() } catch (_: Exception) {}
        if (!isPlayerOpen) {
            applyImmersiveFullscreen(false)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun openUrlInYoutubeTab(raw: String) {
        val url = normalizeUrl(raw)
        if (url.isEmpty()) {
            Toast.makeText(this, "Pehle YouTube link paste karein", Toast.LENGTH_SHORT).show()
            return
        }
        ensureYoutubeInitialized()
        ytPlaceholder.visibility = View.GONE
        ytWebView?.loadUrl(url)
        Toast.makeText(this, "Opening link...", Toast.LENGTH_SHORT).show()
    }

    private var ytDlInitialized = false
    @Volatile
    private var ytDlpUpdating = false
    @Volatile
    private var activeDlProcessId: String? = null

    private fun ensureYtDlInitialized(): Boolean {
        if (ytDlInitialized) return true
        return try {
            YoutubeDL.getInstance().init(applicationContext)
            FFmpeg.getInstance().init(applicationContext)
            ytDlInitialized = true
            true
        } catch (e: Exception) {
            runOnUiThread {
                Toast.makeText(this, "Download engine init error: ${e.message}", Toast.LENGTH_LONG).show()
            }
            false
        }
    }

    private fun getYtDlpVersionSafe(): String? {
        return try {
            if (!ytDlInitialized) {
                prefs.getString("yt_dlp_installed_ver", null)
            } else {
                val ver = YoutubeDL.getInstance().versionName(applicationContext)
                if (!ver.isNullOrBlank()) {
                    prefs.edit().putString("yt_dlp_installed_ver", ver).apply()
                }
                ver
            }
        } catch (_: Exception) {
            prefs.getString("yt_dlp_installed_ver", null)
        }
    }

    private fun parseYtDlpAgeDays(versionStr: String?): Long? {
        if (versionStr.isNullOrBlank()) return null
        val match = Regex("(\\d{4}\\.\\d{2}\\.\\d{2})").find(versionStr) ?: return null
        return try {
            val sdf = SimpleDateFormat("yyyy.MM.dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = sdf.parse(match.groupValues[1]) ?: return null
            val diffMs = System.currentTimeMillis() - parsed.time
            TimeUnit.MILLISECONDS.toDays(diffMs).coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchLatestYtDlpTagFromGitHub(): String? {
        return try {
            val url = URL("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DBCT-Player-Android")
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            JSONObject(body).optString("tag_name").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatYtDlpStatusText(ver: String?): String {
        if (ver.isNullOrBlank()) return "yt-dlp: Built-in (auto-checks on YouTube tab)"
        val age = parseYtDlpAgeDays(ver)
        return when {
            age != null && age >= 80 -> "⚠ yt-dlp $ver ($age days old — Update!)"
            age != null && age >= 30 -> "yt-dlp $ver ($age days old)"
            age != null -> "✅ yt-dlp $ver (${age}d old)"
            else -> "✅ yt-dlp $ver"
        }
    }

    private fun checkYtDlpUpdateIfNeeded(interactiveIfOutdated: Boolean, forceCheck: Boolean) {
        if (ytDlpUpdating) return
        val lastCheck = prefs.getLong("yt_dlp_last_check_ms", 0L)
        val now = System.currentTimeMillis()
        val cachedVer = prefs.getString("yt_dlp_installed_ver", null)
        val cachedAge = parseYtDlpAgeDays(cachedVer)
        val isOld = cachedAge != null && cachedAge >= 60

        // Check at most once every 24h unless forced or version is old (60+ days)
        if (!forceCheck && !isOld && (now - lastCheck) < TimeUnit.HOURS.toMillis(24)) {
            return
        }

        Thread {
            if (!ensureYtDlInitialized()) return@Thread
            val currentVer = YoutubeDL.getInstance().versionName(applicationContext)
            if (!currentVer.isNullOrBlank()) {
                prefs.edit().putString("yt_dlp_installed_ver", currentVer).apply()
            }
            val currentAge = parseYtDlpAgeDays(currentVer)
            val latestTag = fetchLatestYtDlpTagFromGitHub()
            prefs.edit().putLong("yt_dlp_last_check_ms", System.currentTimeMillis()).apply()

            val newerAvailable = !latestTag.isNullOrBlank() &&
                !currentVer.isNullOrBlank() &&
                !currentVer.contains(latestTag, ignoreCase = true) &&
                latestTag != currentVer
            val tooOld = currentAge != null && currentAge >= 60

            if (!newerAvailable && !tooOld) {
                if (forceCheck) {
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "✅ yt-dlp is up to date (${currentVer ?: "latest"})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                return@Thread
            }

            // Auto-update silently when enabled & not forcing interactive dialog
            if (autoUpdateYtDlp && !forceCheck) {
                performYtDlpUpdate(
                    channel = YoutubeDL.UpdateChannel.STABLE,
                    showProgressDialog = false,
                    onComplete = null
                )
                return@Thread
            }

            if (interactiveIfOutdated || forceCheck) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        showYtDlpUpdatePromptDialog(currentVer, latestTag, currentAge, null)
                    }
                }
            }
        }.start()
    }

    private fun showYtDlpUpdatePromptDialog(
        currentVer: String?,
        latestTag: String?,
        ageDays: Long?,
        retryAction: (() -> Unit)?
    ) {
        val ageText = if (ageDays != null) " ($ageDays days old)" else ""
        val msg = buildString {
            append("YouTube downloads ko smooth rakhne ke liye yt-dlp engine update karein.\n\n")
            append("• Installed: ${currentVer ?: "Unknown"}$ageText\n")
            if (!latestTag.isNullOrBlank()) append("• Latest: $latestTag\n")
            append("\nApp ke andar se direct update ho jayega — koi extra app nahi chahiye.")
        }

        val builder = AlertDialog.Builder(this)
            .setTitle("🔄 yt-dlp Update Available")
            .setMessage(msg)
            .setPositiveButton("Update Now (Stable)") { _, _ ->
                performYtDlpUpdate(YoutubeDL.UpdateChannel.STABLE, showProgressDialog = true, onComplete = { ok ->
                    if (ok && retryAction != null) retryAction()
                })
            }
            .setNeutralButton("Nightly Build") { _, _ ->
                performYtDlpUpdate(YoutubeDL.UpdateChannel.NIGHTLY, showProgressDialog = true, onComplete = { ok ->
                    if (ok && retryAction != null) retryAction()
                })
            }
            .setNegativeButton("Later", null)
        builder.show()
    }

    private fun performYtDlpUpdate(
        channel: YoutubeDL.UpdateChannel,
        showProgressDialog: Boolean,
        onComplete: ((Boolean) -> Unit)?
    ) {
        if (ytDlpUpdating) {
            if (showProgressDialog) {
                Toast.makeText(this, "yt-dlp update already running...", Toast.LENGTH_SHORT).show()
            }
            return
        }
        ytDlpUpdating = true
        val chLabel = if (channel == YoutubeDL.UpdateChannel.NIGHTLY) "Nightly" else "Stable"

        var dlg: AlertDialog? = null
        if (showProgressDialog) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(16), dp(20), dp(16))
                setBackgroundColor(Color.parseColor("#0A0E16"))
            }
            box.addView(TextView(this).apply {
                text = "🔄 Updating yt-dlp ($chLabel)..."
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(0, 0, 0, dp(6))
            })
            box.addView(TextView(this).apply {
                text = "Latest YouTube download engine downloading inside app...\nPlease wait 5–15 seconds."
                textSize = 12f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(0, 0, 0, dp(10))
            })
            box.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                isIndeterminate = true
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18)))
            dlg = AlertDialog.Builder(this).setView(box).setCancelable(false).create()
            dlg.show()
        }

        Thread {
            try {
                if (!ensureYtDlInitialized()) {
                    runOnUiThread {
                        dlg?.dismiss()
                        onComplete?.invoke(false)
                    }
                    return@Thread
                }
                val status = YoutubeDL.getInstance().updateYoutubeDL(applicationContext, channel)
                val newVer = YoutubeDL.getInstance().versionName(applicationContext)
                if (!newVer.isNullOrBlank()) {
                    prefs.edit()
                        .putString("yt_dlp_installed_ver", newVer)
                        .putLong("yt_dlp_last_check_ms", System.currentTimeMillis())
                        .apply()
                }
                runOnUiThread {
                    dlg?.dismiss()
                    val msg = when (status) {
                        YoutubeDL.UpdateStatus.DONE -> "✅ yt-dlp updated to ${newVer ?: "latest"} ($chLabel)!"
                        YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "✅ yt-dlp already latest (${newVer ?: chLabel})"
                        else -> "yt-dlp update: $status (${newVer ?: ""})"
                    }
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    onComplete?.invoke(true)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    dlg?.dismiss()
                    val err = e.message ?: "Network error"
                    if (showProgressDialog) {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Update Failed")
                            .setMessage("yt-dlp update fail ho gaya:\n$err\n\nInternet check karein ya Nightly build try karein.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                    onComplete?.invoke(false)
                }
            } finally {
                ytDlpUpdating = false
            }
        }.start()
    }

    private fun startDirectYoutubeDownload(url: String, formatLabel: String, formatSelector: String, audioOnly: Boolean) {
        val processId = "dbct_dl_${System.currentTimeMillis()}"
        activeDlProcessId = processId

        val dlgBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        val titleTv = TextView(this).apply {
            text = "⬇ Downloading ($formatLabel)"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(6))
        }
        val statusTv = TextView(this).apply {
            text = "Starting built-in yt-dlp + FFmpeg engine..."
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, dp(10))
        }
        val progBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = true
        }
        dlgBox.addView(titleTv)
        dlgBox.addView(statusTv)
        dlgBox.addView(progBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18)).apply { bottomMargin = dp(12) })

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        val dlg = AlertDialog.Builder(this)
            .setView(dlgBox)
            .setCancelable(true)
            .create()

        val hideBtn = Button(this).apply {
            text = "Run in Background"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#111724"), 16f, 2)
            setOnClickListener { dlg.dismiss() }
        }
        val cancelBtn = Button(this).apply {
            text = "Cancel"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.parseColor("#FCA5A5"))
            background = cardBg(Color.parseColor("#7F1D1D"), Color.parseColor("#2A0F12"), 16f, 2)
            setOnClickListener {
                activeDlProcessId?.let { id ->
                    try { YoutubeDL.getInstance().destroyProcessById(id) } catch (_: Exception) {}
                }
                activeDlProcessId = null
                dlg.dismiss()
                Toast.makeText(this@MainActivity, "Download cancelled", Toast.LENGTH_SHORT).show()
            }
        }
        btnRow.addView(hideBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)).apply { rightMargin = dp(8) })
        btnRow.addView(cancelBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)))
        dlgBox.addView(btnRow)
        dlg.show()

        Thread {
            PlayerRuntime.activeDownloadCount++
            val tmpDir = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "dbct_dl_${System.currentTimeMillis()}")
            try {
                if (!ensureYtDlInitialized()) {
                    runOnUiThread { dlg.dismiss() }
                    return@Thread
                }
                tmpDir.mkdirs()

                val request = YoutubeDLRequest(url).apply {
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    addOption("-o", "${tmpDir.absolutePath}/%(title).90s.%(ext)s")
                    if (audioOnly) {
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                        addOption("--audio-quality", "0")
                    } else {
                        addOption("-f", formatSelector)
                        addOption("--merge-output-format", "mp4")
                    }
                }

                runOnUiThread {
                    statusTv.text = "Fetching video info from YouTube..."
                }

                YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                    val pct = progress.toInt().coerceIn(0, 100)
                    runOnUiThread {
                        if (progBar.isIndeterminate && pct > 0) progBar.isIndeterminate = false
                        if (pct > 0) progBar.progress = pct
                        val etaTxt = if (etaInSeconds > 0) " • ETA ${etaInSeconds}s" else ""
                        statusTv.text = if (pct > 0) {
                            "$pct%$etaTxt\n${line.take(70)}".trim()
                        } else {
                            line.take(85).ifEmpty { "Processing..." }
                        }
                    }
                }

                val savedNames = mutableListOf<String>()
                val outFiles = tmpDir.listFiles()?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") } ?: emptyList()
                if (outFiles.isEmpty()) {
                    throw Exception("Output file not created")
                }

                for (src in outFiles) {
                    val mime = when (src.extension.lowercase(Locale.ROOT)) {
                        "mp3" -> "audio/mpeg"
                        "m4a" -> "audio/mp4"
                        "webm" -> "video/webm"
                        "mkv" -> "video/x-matroska"
                        else -> "video/mp4"
                    }
                    val savedName = saveFileToDownloadsDbct(src, mime)
                    if (savedName != null) savedNames.add(savedName)
                }

                activeDlProcessId = null
                runOnUiThread {
                    dlg.dismiss()
                    val first = savedNames.firstOrNull() ?: outFiles.first().name
                    Toast.makeText(
                        this@MainActivity,
                        "✅ Saved to Downloads/DBCT Player/\n$first",
                        Toast.LENGTH_LONG
                    ).show()
                    scanLocalVideos()
                }
            } catch (e: Exception) {
                activeDlProcessId = null
                runOnUiThread {
                    dlg.dismiss()
                    val msg = e.message ?: "Download failed"
                    if (!msg.contains("Cancel", ignoreCase = true) && !msg.contains("destroy", ignoreCase = true)) {
                        val isOutdatedErr = listOf(
                            "older than 90 days", "outdated", "signature", "nsig",
                            "http error 403", "unable to extract", "requested format"
                        ).any { msg.contains(it, ignoreCase = true) }

                        if (isOutdatedErr) {
                            val retryFn = {
                                startDirectYoutubeDownload(url, formatLabel, formatSelector, audioOnly)
                            }
                            val ver = getYtDlpVersionSafe()
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("⚠ YouTube Engine Update Needed")
                                .setMessage(
                                    "YouTube ne apna player update kar diya hai ya yt-dlp purana ho gaya hai" +
                                        (if (!ver.isNullOrBlank()) " ($ver)." else ".") +
                                        "\n\nKya abhi auto-update karke download dobara start karein?"
                                )
                                .setPositiveButton("🔄 Update & Retry") { _, _ ->
                                    performYtDlpUpdate(YoutubeDL.UpdateChannel.STABLE, showProgressDialog = true) { ok ->
                                        if (ok) retryFn()
                                    }
                                }
                                .setNeutralButton("⚡ Nightly & Retry") { _, _ ->
                                    performYtDlpUpdate(YoutubeDL.UpdateChannel.NIGHTLY, showProgressDialog = true) { ok ->
                                        if (ok) retryFn()
                                    }
                                }
                                .setNegativeButton("Details") { _, _ ->
                                    AlertDialog.Builder(this@MainActivity)
                                        .setTitle("Error Details")
                                        .setMessage(msg)
                                        .setPositiveButton("OK", null)
                                        .show()
                                }
                                .show()
                        } else {
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Download Failed")
                                .setMessage("$msg\n\nTip: Agar YouTube update aaya ho to Download menu se 'Update yt-dlp Engine' try karein.")
                                .setPositiveButton("Update yt-dlp") { _, _ ->
                                    performYtDlpUpdate(YoutubeDL.UpdateChannel.STABLE, showProgressDialog = true, onComplete = null)
                                }
                                .setNegativeButton("OK", null)
                                .show()
                        }
                    }
                }
            } finally {
                PlayerRuntime.activeDownloadCount = (PlayerRuntime.activeDownloadCount - 1).coerceAtLeast(0)
                try { tmpDir.deleteRecursively() } catch (_: Exception) {}
            }
        }.start()
    }

    private fun sanitizeFileName(raw: String): String {
        val ext = raw.substringAfterLast('.', "")
        val stem = if (ext.isNotEmpty() && ext != raw) raw.substringBeforeLast('.') else raw
        val cleaned = stem
            .replace('\uFF5C', '-') // fullwidth pipe ｜ breaks libVLC raw path creation!
            .replace(Regex("[\\\\/:*?\"<>|]+"), "-")
            .replace(Regex("[^\\x20-\\x7E]"), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '.', '-')
            .take(85)
            .ifEmpty { "DBCT_Video_${System.currentTimeMillis()}" }
        return if (ext.isNotEmpty() && ext != raw) "$cleaned.$ext" else cleaned
    }

    private fun saveFileToDownloadsDbct(src: File, mime: String): String? {
        val fileName = sanitizeFileName(src.name)
        // Honor user's chosen Custom Download Folder (SAF tree) if set!
        val customTreeStr = prefs.getString("yt_download_tree", null)
        if (!customTreeStr.isNullOrBlank()) {
            try {
                val treeUri = Uri.parse(customTreeStr)
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val created = DocumentsContract.createDocument(contentResolver, parentUri, mime, fileName)
                if (created != null) {
                    contentResolver.openOutputStream(created)?.use { out ->
                        FileInputStream(src).use { input -> input.copyTo(out, 64 * 1024) }
                    }
                    return fileName
                }
            } catch (_: Exception) {
                // Fall back safely to Downloads/DBCT Player if permission expired
            }
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DBCT Player")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = contentResolver
            val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(src).use { input -> input.copyTo(out, 64 * 1024) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            fileName
        } else {
            val destDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DBCT Player")
            destDir.mkdirs()
            val dest = File(destDir, fileName)
            FileInputStream(src).use { input ->
                dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            MediaScannerConnection.scanFile(this, arrayOf(dest.absolutePath), arrayOf(mime), null)
            dest.name
        }
    }

    private fun showYtDownloadSheet(rawUrl: String) {
        val url = normalizeUrl(rawUrl)
        if (url.isEmpty() || url == "https://m.youtube.com" || url == "https://m.youtube.com/") {
            Toast.makeText(this, "Pehle koi YouTube video kholein ya link paste karein", Toast.LENGTH_SHORT).show()
            return
        }

        // Keep link copied too for convenience
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("YouTube URL", url))

        val lower = url.lowercase(Locale.ROOT)
        val isDirectMedia = listOf(".mp4", ".mkv", ".webm", ".mov", ".mp3", ".m4a", ".wav").any {
            lower.substringBefore('?').endsWith(it)
        }
        if (isDirectMedia) {
            handleWebDownload(url, "Mozilla/5.0", "", "video/mp4")
            return
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        box.addView(TextView(this).apply {
            text = "⬇ Direct YouTube Download"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(4))
        })
        val prof = if (::deviceProfile.isInitialized) deviceProfile else detectDeviceProfile().also { deviceProfile = it }
        val hwTip = when {
            prof.hasAv1Hw -> "Auto: AV1/VP9 HW ✓ (${prof.tierLabel})"
            prof.hasVp9Hw -> "Auto: VP9/H.264 HW ✓ (${prof.tierLabel})"
            prof.hasHevcHw -> "Auto: H.264/HEVC HW ✓ (${prof.tierLabel})"
            else -> "Auto: H.264 Safe ✓ (${prof.tierLabel})"
        }
        box.addView(TextView(this).apply {
            text = "Built-in yt-dlp + FFmpeg • $hwTip\n${formatYtDlpStatusText(getYtDlpVersionSafe())}\n$url"
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            maxLines = 4
            setPadding(0, 0, 0, dp(10))
        })

        var dlg: AlertDialog? = null
        fun opt(lbl: String, primary: Boolean = false, action: () -> Unit) {
            box.addView(Button(this).apply {
                text = lbl
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = if (primary) pillBg(true) else cardBg(Color.parseColor("#334155"), Color.parseColor("#111724"), 18f, 2)
                setOnClickListener { dlg?.dismiss(); action() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { bottomMargin = dp(8) })
        }

        val noAv1 = if (prof.hasAv1Hw) "" else "[vcodec!^=av01]"
        val prefMax = prof.recommendedMaxHeight
        val prefLbl = if (prefMax >= 2160) "4K" else if (prefMax >= 1440) "2K" else "${prefMax}p"
        val bestFmt = when {
            prof.hasAv1Hw -> "bestvideo[height<=$prefMax]+bestaudio/best[height<=$prefMax]"
            prof.hasVp9Hw -> "bestvideo[height<=$prefMax][vcodec^=vp9]+bestaudio/bestvideo[height<=$prefMax][vcodec^=avc1]+bestaudio/bestvideo[height<=$prefMax]${noAv1}+bestaudio/best[height<=$prefMax]"
            else -> "bestvideo[height<=$prefMax][vcodec^=avc1]+bestaudio[ext=m4a]/bestvideo[height<=$prefMax]${noAv1}+bestaudio/best[height<=$prefMax]"
        }
        opt("Best $prefLbl HW-Smooth (Auto-Tuned)", true) {
            startDirectYoutubeDownload(url, "$prefLbl HW-Smooth", bestFmt, false)
        }
        opt("Max 8K (${if (prof.hasAv1Hw) "AV1/VP9" else "VP9 — Heavy!"})") {
            startDirectYoutubeDownload(
                url,
                "8K Max",
                if (prof.hasAv1Hw) "bestvideo+bestaudio/best" else "bestvideo[vcodec^=vp9]+bestaudio/bestvideo[vcodec!^=av01]+bestaudio/best",
                false
            )
        }
        opt("📺 Full HD 1080p (Fast H.264)") {
            startDirectYoutubeDownload(
                url,
                "1080p MP4",
                "bestvideo[height<=1080][vcodec^=avc1]+bestaudio[ext=m4a]/bestvideo[height<=1080]${noAv1}+bestaudio/best[height<=1080]",
                false
            )
        }
        opt("📺 HD 720p (MP4)") {
            startDirectYoutubeDownload(
                url,
                "720p MP4",
                "bestvideo[height<=720][vcodec^=avc1]+bestaudio[ext=m4a]/bestvideo[height<=720]${noAv1}+bestaudio/best[height<=720]",
                false
            )
        }
        opt("📱 Fast 480p (Low Data)") {
            startDirectYoutubeDownload(
                url,
                "480p MP4",
                "bestvideo[height<=480]${noAv1}+bestaudio/best[height<=480]",
                false
            )
        }
        opt("🎵 Audio Only (MP3)") {
            startDirectYoutubeDownload(url, "MP3 Audio", "", true)
        }
        opt("🔄 Update yt-dlp Engine (Stable / Check)") {
            checkYtDlpUpdateIfNeeded(interactiveIfOutdated = true, forceCheck = true)
        }
        opt("⚡ Force Nightly yt-dlp (Latest Fix)") {
            performYtDlpUpdate(YoutubeDL.UpdateChannel.NIGHTLY, showProgressDialog = true, onComplete = null)
        }
        opt("📁 Open Downloads/DBCT Player") {
            try {
                startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            } catch (_: Exception) {
                Toast.makeText(this, "Open Files app -> Downloads/DBCT Player", Toast.LENGTH_SHORT).show()
            }
        }

        dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.show()
    }

    private fun handleWebDownload(url: String, userAgent: String, contentDisposition: String, mimetype: String) {
        try {
            val fname = URLUtil.guessFileName(url, contentDisposition, mimetype)
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimetype)
                addRequestHeader("User-Agent", userAgent)
                setTitle(fname)
                setDescription("Saving via DBCT Player")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "DBCT Player/$fname")
            }
            dm.enqueue(req)
            Toast.makeText(this, "Downloading to Downloads/DBCT Player/$fname", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Download not supported for this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showThemePickerDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        box.addView(TextView(this).apply {
            text = "🎨 Choose Theme / Custom Color"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(10))
        })
        var dlg: AlertDialog? = null
        for (p in ThemeManager.presets) {
            val btn = Button(this).apply {
                text = "●  ${p.name}"
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(ThemeManager.lighter(p.accent, 0.28f))
                setTypeface(null, Typeface.BOLD)
                background = cardBg(p.accent, Color.parseColor("#111724"), 20f, 2)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                setOnClickListener {
                    ThemeManager.save(this@MainActivity, p.accent, p.secondary)
                    applyTheme()
                    dlg?.dismiss()
                }
            }
            box.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })
        }

        box.addView(TextView(this).apply {
            text = "Custom Color Slider:"
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(6), 0, dp(4))
        })
        var customColor = ThemeManager.accentColor
        val previewBox = View(this).apply {
            background = cardBg(customColor, customColor, 16f, 2)
        }
        box.addView(previewBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)).apply { bottomMargin = dp(6) })

        val hsvInit = FloatArray(3)
        Color.colorToHSV(customColor, hsvInit)
        val hueSlider = SeekBar(this).apply {
            max = 360
            progress = hsvInit[0].toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    customColor = Color.HSVToColor(floatArrayOf(progress.toFloat(), 0.80f, 0.92f))
                    previewBox.background = cardBg(customColor, customColor, 16f, 2)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        box.addView(hueSlider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        box.addView(Button(this).apply {
            text = "Apply Custom Color"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(true)
            setOnClickListener {
                val hsv = FloatArray(3)
                Color.colorToHSV(customColor, hsv)
                val sec = Color.HSVToColor(floatArrayOf((hsv[0] + 45f) % 360f, 0.75f, 0.88f))
                ThemeManager.save(this@MainActivity, customColor, sec)
                applyTheme()
                dlg?.dismiss()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)))

        dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.show()
    }

    private fun showHelpGuideDialog() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0A0E16")) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }
        box.addView(TextView(this).apply {
            text = "❓ DBCT Player v3.3 — Help & Features Guide"
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ThemeManager.lighter(ThemeManager.accentColor, 0.3f))
            setPadding(0, 0, 0, dp(10))
        })

        fun section(title: String, body: String) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = cardBg(Color.parseColor("#1E293B"), Color.parseColor("#0F172A"), 16f, 2)
            }
            card.addView(TextView(this).apply {
                text = title
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(0, 0, 0, dp(4))
            })
            card.addView(TextView(this).apply {
                text = body
                textSize = 11.5f
                setTextColor(Color.parseColor("#CBD5E1"))
                setLineSpacing(dp(2).toFloat(), 1f)
            })
            box.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) })
        }

        section("🎬 Lobby, Search & Sort", "• Auto-scans all device videos (hides audio-only files).\n• '📁 Folder': Scan any custom SD/internal folder.\n• '⇅ Sort': Newest, Name (A–Z), Size, ya Duration.\n• Smart Resume: Pichli 50 videos ka exact timestamp alag-alag yaad rakhta hai!\n• '⋮' button ya long-press: Play, Media Info, Share, Delete.")
        section("👆 MX Player Pro Gestures + Zoom", "• 2-Finger Pinch: Smooth Zoom (1.0x – 4.0x) + 1-finger Pan!\n• Left side up/down swipe: Screen Brightness (live bar).\n• Right side up/down swipe: Volume (live bar).\n• Left/Right swipe: Live Smooth Video Slide Seek!\n• Double-Tap Left / Right: -10s / +10s.\n• Long-Press anywhere: 2.0x Fast Forward.\n• Single-Tap: Controls Show / Hide.")
        section("⚡ 4K / 8K Decoders (HW+ / SW)", "• HW+ (Default): GPU/MediaCodec zero-copy smooth decode for 4K/8K HEVC & Dual Audio.\n• SW: Full CPU fallback agar koi rare file HW+ mein na chale (auto-fallback bhi built-in hai!).\n• Top bar ke 'HW+/SW' chip se live switch karein.")
        section("🎵 Audio, Sync & Subtitles", "• '🎵': Multi-audio track switch + Audio Sync Delay (±ms).\n• 'CC': Turn OFF, Embedded tracks, External .srt/.vtt/.ass, Subtitle Delay (±ms), aur '🇮🇳 Auto-Translate → Hindi'.\n• '200%' Boost: Side pill se 100% / 150% / 200% loud audio.\n• AudioFocus: Call ya WhatsApp aate hi video auto-pause!")
        section("🌐 YouTube + Anti-Freeze Ad-Shield + DL", "• Smart Ad-Shield: Ads auto-skip + manual mute safe + skip ke baad video freeze nahi hoti (auto-resume!).\n• True Fullscreen button works natively (auto-landscape!).\n• '⬇ Download': Built-in yt-dlp + FFmpeg se direct 4K/1080p/720p/480p MP4 ya MP3 download!\n• Auto-Update yt-dlp: Settings se Stable/Nightly 1-tap update.")
        section("🔒 Privacy, PiP & Battery", "• '🔓 Lock': Touch lock (unlock pill top-left).\n• '⟳ Rotate': Auto-landscape override for vertical Reels.\n• '🪟 PiP': Floating mini-window.\n• '😴 Sleep Timer': 15/30/60 min baad auto-pause.\n• '🔁 A–B Repeat': Kisi bhi dialogue/step ko 2 taps mein loop karein.\n• '🎚 Audio EQ': Flat / Bass Boost / Vocal / Night / Cinema.\n• '🌐 Network Stream': Direct HTTP/RTSP/SMB link play karein.\n• Auto-Kill on Close: 0% background RAM (active YouTube download safely chalta rehta hai!).")

        var dlg: AlertDialog? = null
        box.addView(Button(this).apply {
            text = "Samajh Aa Gaya ✓"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(true)
            setOnClickListener { dlg?.dismiss() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(4) })

        scroll.addView(box)
        dlg = AlertDialog.Builder(this).setView(scroll).create()
        dlg.show()
    }

    private fun showSortDialog() {
        val modes = SortMode.values()
        val labels = modes.map { m -> (if (m == sortMode) "✓ " else "") + m.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("⇅ Sort Videos")
            .setItems(labels) { _, which ->
                sortMode = modes[which]
                prefs.edit().putString("sort_mode", sortMode.name).apply()
                if (::sortBtn.isInitialized) sortBtn.text = "⇅ ${sortMode.label}"
                applyFilter()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSettingsDialog() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0A0E16")) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }
        box.addView(TextView(this).apply {
            text = "⚙ DBCT Player Settings (v3.3 PRO)"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(6))
        })
        val dlFolderPref = prefs.getString("yt_download_tree", null)
        val dlLabel = dlFolderPref?.let { Uri.parse(it).lastPathSegment?.substringAfter(':') } ?: "Downloads/DBCT Player (Auto)"
        val ytVerStatus = formatYtDlpStatusText(getYtDlpVersionSafe())
        val prof = if (::deviceProfile.isInitialized) deviceProfile else detectDeviceProfile().also { deviceProfile = it }
        box.addView(TextView(this).apply {
            text = "Adaptive: ${prof.tierLabel} • Cache: ${prof.fileCacheMs}ms\nDecoder: libVLC (${if (useHwDecoder) "HW+ GPU" else "SW CPU"}) • DL: $dlLabel\n$ytVerStatus"
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, dp(10))
        })
        var dlg: AlertDialog? = null
        fun opt(lbl: String, primary: Boolean = false, action: () -> Unit) {
            box.addView(Button(this).apply {
                text = lbl
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = if (primary) pillBg(true) else cardBg(ThemeManager.accentColor, Color.parseColor("#111724"), 18f, 2)
                setOnClickListener { dlg?.dismiss(); action() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { bottomMargin = dp(7) })
        }
        fun toggle(lbl: String, checked: Boolean, onChange: (Boolean) -> Unit) {
            box.addView(Switch(this).apply {
                text = lbl
                isChecked = checked
                setTextColor(Color.WHITE)
                textSize = 12.5f
                setPadding(dp(4), dp(4), dp(4), dp(4))
                setOnCheckedChangeListener { _, c -> onChange(c) }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
        }
        fun hdr(t: String) {
            box.addView(TextView(this).apply {
                text = t
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ThemeManager.lighter(ThemeManager.accentColor, 0.28f))
                setPadding(0, dp(6), 0, dp(4))
            })
        }

        opt("❓ Help & Features Guide (Har Button Ki Jankari)", true) { showHelpGuideDialog() }

        hdr("PLAYBACK & DISPLAY")
        toggle("Default HW+ GPU Decoder (4K/8K Smooth)", useHwDecoder) { c ->
            useHwDecoder = c; prefs.edit().putBoolean("use_hw_decoder", c).apply()
        }
        toggle("Auto-Landscape When Video Plays", autoLandscapeOnPlay) { c ->
            autoLandscapeOnPlay = c; prefs.edit().putBoolean("auto_landscape", c).apply()
        }
        toggle("Keep Screen Awake While Playing", keepAwakeOnPlay) { c ->
            keepAwakeOnPlay = c; prefs.edit().putBoolean("keep_awake", c).apply()
        }
        toggle("Remember Resume Position (50 Videos)", autoResumeEnabled) { c ->
            autoResumeEnabled = c; prefs.edit().putBoolean("auto_resume", c).apply()
        }
        opt("🌐 Play Network / LAN Stream URL") { showNetworkStreamDialog() }
        opt("🎨 Themes & Custom Color") { showThemePickerDialog() }
        opt("⇅ Default Sort (${sortMode.label})") { showSortDialog() }
        opt("💬 Subtitle Size (${subScalePct}%)") { showSubSizeDialog() }
        opt("🎚 Audio EQ Preset") { showEqDialog() }
        opt("😴 Sleep Timer") { showSleepTimerDialog() }

        hdr("FOLDERS & STORAGE")
        opt("📁 Change Download Folder (Custom)") { pickYtDownloadFolderLauncher.launch(null) }
        opt("🔍 Add / Change Custom Scan Folder") { pickCustomFolderLauncher.launch(null) }
        opt("💬 Set Custom Subtitle Folder") { pickSubFolderLauncher.launch(null) }

        hdr("YOUTUBE ENGINE (yt-dlp)")
        toggle("Auto-Update yt-dlp Engine (Recommended)", autoUpdateYtDlp) { c ->
            autoUpdateYtDlp = c; prefs.edit().putBoolean("yt_dlp_auto_update", c).apply()
        }
        opt("🔄 Check / Update yt-dlp Engine Now") {
            checkYtDlpUpdateIfNeeded(interactiveIfOutdated = true, forceCheck = true)
        }

        hdr("SYSTEM & BATTERY")
        toggle("Auto-Kill on Close (Keeps Active Downloads Safe)", autoKillOnClose) { c ->
            autoKillOnClose = c; prefs.edit().putBoolean("auto_kill", c).apply()
        }

        box.addView(Button(this).apply {
            text = "Close"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = cardBg(Color.parseColor("#334155"), Color.parseColor("#111724"), 18f, 2)
            setOnClickListener { dlg?.dismiss() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)).apply { topMargin = dp(6) })

        scroll.addView(box)
        dlg = AlertDialog.Builder(this).setView(scroll).create()
        dlg.show()
    }

    private fun requestVideoPermissionAndScan() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        if (perms.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 301)
        } else {
            scanLocalVideos()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 301) scanLocalVideos()
    }

    private fun scanLocalVideos() {
        val myScan = scanGen.incrementAndGet()
        Thread {
            val found = mutableListOf<VideoItem>()
            val seen = HashSet<String>()
            val proj = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.DATA
            )
            try {
                val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                contentResolver.query(uri, proj, null, null, "${MediaStore.Video.Media.DATE_MODIFIED} DESC")?.use { c ->
                    val idC = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameC = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                    val durC = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                    val sizeC = c.getColumnIndex(MediaStore.Video.Media.SIZE)
                    val wC = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
                    val hC = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                    val bucketC = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    val dataC = c.getColumnIndex(MediaStore.Video.Media.DATA)
                    while (c.moveToNext()) {
                        val id = c.getLong(idC)
                        val name = (if (nameC >= 0) c.getString(nameC) else null) ?: "Video $id"
                        val dur = if (durC >= 0) c.getLong(durC) else 0L
                        val sz = if (sizeC >= 0) c.getLong(sizeC) else 0L
                        val vw = if (wC >= 0) c.getInt(wC) else 0
                        val vh = if (hC >= 0) c.getInt(hC) else 0
                        val folder = (if (bucketC >= 0) c.getString(bucketC) else null)?.ifBlank { "Videos" } ?: "Videos"
                        val path = if (dataC >= 0) c.getString(dataC) else null
                        val ext = (path ?: name).substringAfterLast('.', "").lowercase(Locale.ROOT)
                        // Strictly hide audio-only files inside video lobby
                        val audioOnlyExts = setOf(
                            "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma",
                            "amr", "mid", "midi", "aiff", "alac", "ape", "wv", "mpc",
                            "ac3", "eac3", "dts", "ra", "ram", "au", "snd", "caf",
                            "spx", "tta", "mka", "mp2", "mp1"
                        )
                        if (ext in audioOnlyExts) continue
                        val key = path ?: "ms:$id"
                        if (seen.add(key)) {
                            found.add(VideoItem(id, name.substringBeforeLast('.'), folder, dur, sz, vw, vh, ContentUris.withAppendedId(uri, id), path))
                        }
                    }
                }
            } catch (_: Exception) {}

            val customTree = prefs.getString("custom_video_tree", null)
            if (!customTree.isNullOrEmpty()) {
                try {
                    val treeUri = Uri.parse(customTree)
                    scanCustomSafVideos(treeUri, DocumentsContract.getTreeDocumentId(treeUri), seen, found)
                } catch (_: Exception) {}
            }

            runOnUiThread {
                if (scanGen.get() != myScan) return@runOnUiThread
                allVideos.clear()
                allVideos.addAll(found)
                val folders = found.map { it.folder }.distinct().size
                statsBadge.text = "● ${getDeviceTierLabel()} • ${found.size} videos • $folders folders"
                refreshFolderChips()
                applyFilter()
                updateResumeCard()
            }
        }.start()
    }

    private fun scanCustomSafVideos(treeUri: Uri, parentDocId: String, seen: HashSet<String>, out: MutableList<VideoItem>, depth: Int = 0) {
        if (depth > 3) return
        val exts = setOf("mp4", "mkv", "avi", "mov", "webm", "flv", "m4v", "3gp", "ts", "m2ts", "wmv", "vob", "mpg", "mpeg", "ogv")
        val audioOnlyExts = setOf(
            "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma",
            "amr", "mid", "midi", "aiff", "alac", "ape", "wv", "mpc",
            "ac3", "eac3", "dts", "ra", "ram", "au", "snd", "caf",
            "spx", "tta", "mka", "mp2", "mp1"
        )
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        try {
            contentResolver.query(childrenUri, proj, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    val sz = if (!c.isNull(3)) c.getLong(3) else 0L
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        scanCustomSafVideos(treeUri, id, seen, out, depth + 1)
                    } else {
                        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (mime.startsWith("audio/") || ext in audioOnlyExts) continue
                        if (mime.startsWith("video/") || ext in exts) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                            val key = docUri.toString()
                            if (seen.add(key)) {
                                val synthId = -((key.hashCode().toLong() and 0x7FFFFFFFL) + 50000L)
                                out.add(VideoItem(synthId, name.substringBeforeLast('.'), "Custom", 0L, sz, 0, 0, docUri, null))
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun refreshFolderChips() {
        folderChipsRow.removeAllViews()
        // Quick toggle chips: Folders (MX View) vs All Videos
        val modeBtn1 = Button(this).apply {
            text = "Folders"
            textSize = 11f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (isFolderMode) Color.WHITE else Color.parseColor("#CBD5E1"))
            background = pillBg(isFolderMode)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                isFolderMode = true
                isInsideFolder = false
                selectedFolderFilter = "All"
                refreshFolderChips()
                applyFilter()
            }
        }
        val modeBtn2 = Button(this).apply {
            text = "All (${allVideos.size})"
            textSize = 11f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (!isFolderMode) Color.WHITE else Color.parseColor("#CBD5E1"))
            background = pillBg(!isFolderMode)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                isFolderMode = false
                isInsideFolder = false
                selectedFolderFilter = "All"
                refreshFolderChips()
                applyFilter()
            }
        }
        folderChipsRow.addView(modeBtn1, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(6) })
        folderChipsRow.addView(modeBtn2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(8) })

        val folders = allVideos.map { it.folder }.distinct().sorted()
        for (f in folders) {
            val active = isInsideFolder && f == selectedFolderFilter
            val chip = Button(this).apply {
                text = f
                textSize = 11f
                isAllCaps = false
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (active) Color.WHITE else Color.parseColor("#CBD5E1"))
                background = pillBg(active)
                setPadding(dp(12), 0, dp(12), 0)
                setOnClickListener {
                    selectedFolderFilter = f
                    isInsideFolder = true
                    refreshFolderChips()
                    applyFilter()
                }
            }
            folderChipsRow.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(6) })
        }
    }

    private fun applyFilter() {
        val q = searchInput.text?.toString()?.trim()?.lowercase(Locale.ROOT) ?: ""

        // Show clean MX Player-style Folder cards when in Folder Mode at root & not searching
        val showFolders = isFolderMode && !isInsideFolder && q.isEmpty()
        if (::folderBackBar.isInitialized) {
            folderBackBar.visibility = if (isFolderMode && isInsideFolder && q.isEmpty()) View.VISIBLE else View.GONE
            if (isInsideFolder) {
                val cnt = allVideos.count { it.folder == selectedFolderFilter }
                folderBackTitle.text = "$selectedFolderFilter  ($cnt videos)"
            }
        }

        if (showFolders) {
            folderItems.clear()
            val grouped = allVideos.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            grouped.forEach { (name, list) ->
                folderItems.add(FolderSummary(name, list.size, list.sumOf { it.sizeBytes }))
            }
            if (videoListView.adapter !== folderAdapter) videoListView.adapter = folderAdapter
            emptyLabel.visibility = if (folderItems.isEmpty()) View.VISIBLE else View.GONE
            folderAdapter.notifyDataSetChanged()
            return
        }

        if (videoListView.adapter !== videoAdapter) videoListView.adapter = videoAdapter
        filteredVideos.clear()
        val matched = allVideos.filter { v ->
            val okFolder = (selectedFolderFilter == "All") || (v.folder == selectedFolderFilter)
            val okQuery = q.isEmpty() || v.title.lowercase(Locale.ROOT).contains(q) || v.folder.lowercase(Locale.ROOT).contains(q)
            okFolder && okQuery
        }
        val sorted = when (sortMode) {
            SortMode.NAME -> matched.sortedBy { it.title.lowercase(Locale.ROOT) }
            SortMode.SIZE -> matched.sortedByDescending { it.sizeBytes }
            SortMode.DURATION -> matched.sortedByDescending { it.durationMs }
            SortMode.NEWEST -> matched
        }
        filteredVideos.addAll(sorted)
        emptyLabel.visibility = if (filteredVideos.isEmpty()) View.VISIBLE else View.GONE
        videoAdapter.notifyDataSetChanged()
    }

    private inner class FolderAdapter : BaseAdapter() {
        override fun getCount(): Int = folderItems.size
        override fun getItem(position: Int): Any = folderItems[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row: LinearLayout
            val ic: FolderIconView
            val titleTv: TextView
            val subTv: TextView
            if (convertView == null) {
                row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(12), dp(14), dp(12))
                }
                ic = FolderIconView(this@MainActivity)
                val col = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(14) }
                }
                titleTv = TextView(this@MainActivity).apply {
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    maxLines = 1
                }
                subTv = TextView(this@MainActivity).apply {
                    textSize = 11.5f
                    setTextColor(Color.parseColor("#94A3B8"))
                    setPadding(0, dp(2), 0, 0)
                }
                col.addView(titleTv)
                col.addView(subTv)
                val chev = TextView(this@MainActivity).apply {
                    text = "›"
                    textSize = 22f
                    setTextColor(Color.parseColor("#64748B"))
                }
                row.addView(ic, LinearLayout.LayoutParams(dp(44), dp(40)))
                row.addView(col)
                row.addView(chev)
                row.tag = arrayOf<View>(ic, titleTv, subTv)
            } else {
                row = convertView as LinearLayout
                @Suppress("UNCHECKED_CAST")
                val h = row.tag as Array<View>
                ic = h[0] as FolderIconView
                titleTv = h[1] as TextView
                subTv = h[2] as TextView
            }
            val item = folderItems[position]
            row.background = cardBg(ThemeManager.withAlpha(ThemeManager.accentColor, 95), Color.parseColor("#0B101B"), 20f, 2)
            ic.invalidate()
            titleTv.text = item.name
            val word = if (item.count == 1) "video" else "videos"
            subTv.text = "${item.count} $word • ${formatSize(item.totalBytes)}"
            row.setOnClickListener {
                selectedFolderFilter = item.name
                isInsideFolder = true
                refreshFolderChips()
                applyFilter()
            }
            return row
        }
    }

    private fun updateResumeCard() {
        val lastUri = prefs.getString("last_video_uri", null)
        val lastTitle = prefs.getString("last_video_title", null)
        val lastPos = prefs.getLong("last_video_pos_l", 0L)
        if (!lastUri.isNullOrEmpty() && !lastTitle.isNullOrEmpty() && lastPos > 3000L) {
            resumeTitle.text = "▶ $lastTitle"
            resumeSub.text = "Resume at ${formatTime(lastPos)}"
            resumeCard.visibility = View.VISIBLE
        } else {
            resumeCard.visibility = View.GONE
        }
    }

    private fun resumeLastVideo() {
        val lastUri = prefs.getString("last_video_uri", null) ?: return
        val savedPos = getResumePosFor(lastUri)
        val match = allVideos.find { it.uri.toString() == lastUri }
        if (match != null) {
            openVideo(match, forceStartPosMs = savedPos)
        } else {
            val lastTitle = prefs.getString("last_video_title", "Video") ?: "Video"
            openVideo(VideoItem(-998L, lastTitle, "Recent", 0L, 0L, 0, 0, Uri.parse(lastUri), null), forceStartPosMs = savedPos)
        }
    }

    private fun clearResumePosFor(uriStr: String) {
        try {
            val map = getResumePosMap()
            map.remove(uriStr)
            val ed = prefs.edit().putString("resume_map_json", map.toString())
            if (prefs.getString("last_video_uri", null) == uriStr) {
                ed.remove("last_video_uri").remove("last_video_title").remove("last_video_pos_l")
            }
            ed.apply()
        } catch (_: Exception) {}
    }

    /** MX Player Pro-style prompt when reopening any video with a saved timestamp (>3s). */
    private fun confirmOrOpenVideo(v: VideoItem) {
        val savedPos = getResumePosFor(v.uri.toString())
        val nearEnd = v.durationMs > 10_000L && savedPos >= v.durationMs - 5_000L
        if (!autoResumeEnabled || savedPos <= 3000L || nearEnd) {
            openVideo(v, forceStartPosMs = 0L)
            return
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        box.addView(TextView(this).apply {
            text = "Resume Video?"
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(6))
        })
        box.addView(TextView(this).apply {
            text = "${v.title}\n\nPichli baar aap ${formatTime(savedPos)} par ruke the."
            textSize = 12.5f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, 0, 0, dp(14))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        var dlg: AlertDialog? = null
        val startOverBtn = Button(this).apply {
            text = "Start Over"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = cardBg(Color.parseColor("#475569"), Color.parseColor("#111724"), 18f, 2)
            setOnClickListener {
                dlg?.dismiss()
                clearResumePosFor(v.uri.toString())
                openVideo(v, forceStartPosMs = 0L)
            }
        }
        val resumeBtn = Button(this).apply {
            text = "Resume (${formatTime(savedPos)})"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(true)
            setOnClickListener {
                dlg?.dismiss()
                openVideo(v, forceStartPosMs = savedPos)
            }
        }
        row.addView(startOverBtn, LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(8) })
        row.addView(resumeBtn, LinearLayout.LayoutParams(0, dp(42), 1.25f))
        box.addView(row)
        dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.show()
    }

    private inner class VideoAdapter : BaseAdapter() {
        override fun getCount(): Int = filteredVideos.size
        override fun getItem(position: Int): Any = filteredVideos[position]
        override fun getItemId(position: Int): Long = filteredVideos[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row: LinearLayout
            val thumbIv: ImageView
            val titleTv: TextView
            val metaTv: TextView
            val moreTv: TextView

            if (convertView == null) {
                row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(8), dp(10), dp(8))
                }
                thumbIv = ImageView(this@MainActivity).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(Color.parseColor("#111827"))
                }
                val col = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(10) }
                }
                titleTv = TextView(this@MainActivity).apply {
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    maxLines = 2
                }
                metaTv = TextView(this@MainActivity).apply {
                    textSize = 11f
                    setTextColor(Color.parseColor("#94A3B8"))
                    setPadding(0, dp(3), 0, 0)
                }
                col.addView(titleTv)
                col.addView(metaTv)
                moreTv = TextView(this@MainActivity).apply {
                    text = "⋮"
                    textSize = 18f
                    setTextColor(Color.parseColor("#94A3B8"))
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(36))
                }
                row.addView(thumbIv, LinearLayout.LayoutParams(dp(92), dp(58)))
                row.addView(col)
                row.addView(moreTv)
                row.tag = arrayOf(thumbIv, titleTv, metaTv, moreTv)
            } else {
                row = convertView as LinearLayout
                @Suppress("UNCHECKED_CAST")
                val h = row.tag as Array<View>
                thumbIv = h[0] as ImageView
                titleTv = h[1] as TextView
                metaTv = h[2] as TextView
                moreTv = h[3] as TextView
            }

            val v = filteredVideos[position]
            row.background = cardBg(Color.parseColor("#1E293B"), Color.parseColor("#0B101B"), 20f, 2)
            titleTv.text = v.title
            val resTxt = if (v.width > 0 && v.height > 0) "${v.height}p • " else ""
            metaTv.text = "${v.folder} • ${resTxt}${formatTime(v.durationMs)} • ${formatSize(v.sizeBytes)}"

            val cacheKey = v.uri.toString()
            thumbIv.tag = cacheKey
            val cached = thumbCache.get(cacheKey)
            if (cached != null) {
                thumbIv.setImageBitmap(cached)
            } else {
                thumbIv.setImageDrawable(null)
                thumbExec.execute {
                    try {
                        val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            contentResolver.loadThumbnail(v.uri, Size(240, 150), null)
                        } else null
                        if (bmp != null) {
                            thumbCache.put(cacheKey, bmp)
                            runOnUiThread { if (thumbIv.tag == cacheKey) thumbIv.setImageBitmap(bmp) }
                        }
                    } catch (_: Exception) {}
                }
            }

            row.setOnClickListener { confirmOrOpenVideo(v) }
            row.setOnLongClickListener { showVideoOptionsDialog(v); true }
            moreTv.setOnClickListener { showVideoOptionsDialog(v) }
            return row
        }
    }

    private fun showVideoOptionsDialog(v: VideoItem) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        box.addView(TextView(this).apply {
            text = v.title
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(10))
        })
        var dlg: AlertDialog? = null
        fun opt(label: String, accent: Boolean = false, action: () -> Unit) {
            box.addView(Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = if (accent) pillBg(true) else cardBg(Color.parseColor("#334155"), Color.parseColor("#111724"), 18f, 2)
                setOnClickListener { dlg?.dismiss(); action() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { bottomMargin = dp(8) })
        }
        opt("▶  Play Video (libVLC HW+)", true) { confirmOrOpenVideo(v) }
        opt("ℹ  Media Info") { showMediaInfoDialog(v) }
        opt("📤  Share Video") { shareVideo(v) }
        opt("🗑  Delete Video") { confirmDeleteVideo(v) }
        dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.show()
    }

    private fun confirmDeleteVideo(v: VideoItem) {
        AlertDialog.Builder(this)
            .setTitle("Delete Video?")
            .setMessage("Kya aap '${v.title}' delete karna chahte hain?")
            .setPositiveButton("Delete") { _, _ ->
                try {
                    val rows = contentResolver.delete(v.uri, null, null)
                    if (rows > 0 || (!v.path.isNullOrEmpty() && File(v.path).delete())) {
                        Toast.makeText(this, "Deleted!", Toast.LENGTH_SHORT).show()
                        scanLocalVideos()
                    } else {
                        Toast.makeText(this, "Permission required / cannot delete", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: Exception) {
                    Toast.makeText(this, "Cannot delete this file on Android 11+", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMediaInfoDialog(v: VideoItem) {
        val mp = vlcPlayer
        val audioCount = mp?.audioTracks?.count { it.id >= 0 } ?: 0
        val subCount = mp?.spuTracks?.count { it.id >= 0 } ?: 0
        val msg = "Title: ${v.title}\nFolder: ${v.folder}\nResolution: ${if (v.width > 0) "${v.width}x${v.height}" else "Auto"}\nDuration: ${formatTime(v.durationMs)}\nSize: ${formatSize(v.sizeBytes)}\nEngine: libVLC (${if (useHwDecoder) "HW+ GPU" else "SW CPU"})\nAudio Tracks: $audioCount\nSubtitle Tracks: $subCount"
        AlertDialog.Builder(this)
            .setTitle("Media Info")
            .setMessage(msg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun shareVideo(v: VideoItem) {
        try {
            val shareUri = if (v.uri.scheme == "file" && !v.path.isNullOrEmpty()) {
                FileProvider.getUriForFile(this, "$packageName.fileprovider", File(v.path))
            } else v.uri
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share Video"))
        } catch (_: Exception) {
            Toast.makeText(this, "Cannot share this video", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPlayerOverlay() {
        playerOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
            isClickable = true
        }
        vlcVideoLayout = VLCVideoLayout(this)
        playerOverlay.addView(vlcVideoLayout, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER
        ))

        enhanceTintView = View(this).apply {
            isClickable = false
            isFocusable = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        playerOverlay.addView(enhanceTintView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        hudTv = TextView(this).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = cardBg(ThemeManager.accentColor, Color.parseColor("#CC070B14"), 24f, 2)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            visibility = View.GONE
        }
        playerOverlay.addView(hudTv, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))

        // MX Player Pro Visual Edge Bar (Brightness / Volume live meter!)
        gBarWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(Color.parseColor("#55FFFFFF"), Color.parseColor("#CC070B14"), 20f, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            visibility = View.GONE
        }
        gBarIcon = TextView(this).apply { text = "☀"; textSize = 15f; setTextColor(Color.WHITE); setPadding(0, 0, dp(8), 0) }
        gBarProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 50
            progressTintList = ColorStateList.valueOf(ThemeManager.lighter(ThemeManager.accentColor, 0.3f))
        }
        gBarPct = TextView(this).apply { text = "50%"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding(dp(8), 0, 0, 0) }
        gBarWrap.addView(gBarIcon)
        gBarWrap.addView(gBarProgress, LinearLayout.LayoutParams(dp(140), dp(8)))
        gBarWrap.addView(gBarPct)
        playerOverlay.addView(gBarWrap, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = dp(64) })

        controlsOverlay = FrameLayout(this)

        // --- STUDIO VECTOR TOP BAR (Zero thick borders, zero emojis — Infuse/Netflix grade!) ---
        playerTopBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#E606080E"), Color.parseColor("#8806080E"), Color.TRANSPARENT)
            )
            setPadding(dp(8), dp(10), dp(12), dp(22))
        }
        val backBtn = PlayerIconView(this, PlayerIconType.BACK, Color.WHITE, showCircleBg = false).apply {
            setOnClickListener { closePlayer() }
        }
        pTitleTv = TextView(this).apply {
            text = "DBCT Player"
            textSize = 15f
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4); rightMargin = dp(10) }
        }
        pDecoderBtn = mxTopChip(if (useHwDecoder) "HW+" else "SW") { toggleDecoderMode() }
        pAudioBtn = PlayerIconView(this, PlayerIconType.AUDIO, Color.WHITE, false).apply {
            setOnClickListener { showAudioTrackDialog(); scheduleHideControls() }
        }
        pSubBtn = PlayerIconView(this, PlayerIconType.SUBTITLE, Color.WHITE, false).apply {
            setOnClickListener { showSubtitleMenuDialog(); scheduleHideControls() }
        }
        val moreBtn = PlayerIconView(this, PlayerIconType.MORE, Color.WHITE, false).apply {
            setOnClickListener { showMxMoreMenu(); scheduleHideControls() }
        }
        val topIcSz = if (::deviceProfile.isInitialized && deviceProfile.isTablet) dp(42) else dp(38)
        playerTopBar.addView(backBtn, LinearLayout.LayoutParams(dp(44), dp(44)))
        playerTopBar.addView(pTitleTv)
        playerTopBar.addView(pDecoderBtn, LinearLayout.LayoutParams(dp(48), dp(30)).apply { rightMargin = dp(8) })
        playerTopBar.addView(pAudioBtn, LinearLayout.LayoutParams(topIcSz, topIcSz).apply { rightMargin = dp(4) })
        playerTopBar.addView(pSubBtn, LinearLayout.LayoutParams(topIcSz, topIcSz).apply { rightMargin = dp(2) })
        playerTopBar.addView(moreBtn, LinearLayout.LayoutParams(dp(36), topIcSz))
        controlsOverlay.addView(playerTopBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP
        ))

        // Floating Zoom Reset pill (visible only when pinched > 1.05x)
        zoomResetBtn = Button(this).apply {
            text = "100%"
            textSize = 11f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            minimumWidth = 0; minWidth = 0; minimumHeight = 0; minHeight = 0
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = cardBg(ThemeManager.accentColor, Color.parseColor("#CC080C14"), 20f, 1)
            visibility = View.GONE
            setOnClickListener { resetVideoZoom(); scheduleHideControls() }
        }
        playerOverlay.addView(zoomResetBtn, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(30), Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply { topMargin = dp(62) })

        // --- SLEEK SIDE VECTOR STRIPS (Left: Lock + Rotate | Right: PiP + Speed + Boost + Enhance) ---
        val sideSz = if (::deviceProfile.isInitialized && deviceProfile.isTablet) dp(42) else dp(38)
        val leftStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        pLockBtn = PlayerIconView(this, PlayerIconType.UNLOCK, Color.WHITE, showCircleBg = true).apply {
            setOnClickListener { toggleLock(true) }
        }
        val rotBtn = PlayerIconView(this, PlayerIconType.ROTATE, Color.WHITE, showCircleBg = true).apply {
            setOnClickListener { toggleRotation(); scheduleHideControls() }
        }
        leftStrip.addView(pLockBtn, LinearLayout.LayoutParams(sideSz, sideSz).apply { bottomMargin = dp(12) })
        leftStrip.addView(rotBtn, LinearLayout.LayoutParams(sideSz, sideSz))
        controlsOverlay.addView(leftStrip, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL
        ).apply { leftMargin = dp(16) })

        val rightStrip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val pipBtn = PlayerIconView(this, PlayerIconType.PIP, Color.WHITE, showCircleBg = true).apply {
            setOnClickListener { enterPipNow(); scheduleHideControls() }
        }
        pSpeedBtn = mxSidePill("${playbackSpeed}x") { cycleSpeed() }
        pBoostBtn = mxSidePill("${vlcBoostVolume}%") { cycleBoost() }
        pEnhanceBtn = PlayerIconView(this, PlayerIconType.ENHANCE, Color.WHITE, showCircleBg = true).apply {
            setOnClickListener { cycleEnhance(); scheduleHideControls() }
        }
        rightStrip.addView(pipBtn, LinearLayout.LayoutParams(sideSz, sideSz).apply { bottomMargin = dp(10) })
        rightStrip.addView(pSpeedBtn, LinearLayout.LayoutParams(dp(48), dp(28)).apply { bottomMargin = dp(10) })
        rightStrip.addView(pBoostBtn, LinearLayout.LayoutParams(dp(48), dp(28)).apply { bottomMargin = dp(10) })
        rightStrip.addView(pEnhanceBtn, LinearLayout.LayoutParams(sideSz, sideSz))
        controlsOverlay.addView(rightStrip, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL
        ).apply { rightMargin = dp(16) })

        // --- STUDIO FROSTED BOTTOM BAR ---
        playerBottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#AA06080E"), Color.parseColor("#EE06080E"))
            )
            setPadding(dp(18), dp(24), dp(18), dp(14))
        }
        val seekRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pCurTv = TextView(this).apply { text = "0:00"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) }
        pSeekBar = SeekBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(10); rightMargin = dp(10)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        val t = formatTime(p.toLong())
                        pCurTv.text = t
                        showHud("$t  /  ${pTotTv.text}")
                        val now = System.currentTimeMillis()
                        if (now - lastLiveSeekMs >= 130L) {
                            lastLiveSeekMs = now
                            try { vlcPlayer?.time = p.toLong() } catch (_: Exception) {}
                        }
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) { isSeeking = true; uiHandler.removeCallbacks(hideControlsRunnable) }
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    isSeeking = false
                    try { vlcPlayer?.time = (sb?.progress ?: 0).toLong() } catch (_: Exception) {}
                    hideHudDelayed(350)
                    scheduleHideControls()
                }
            })
        }
        pTotTv = TextView(this).apply { text = "0:00"; textSize = 11.5f; setTextColor(Color.parseColor("#94A3B8")) }
        seekRow.addView(pCurTv)
        seekRow.addView(pSeekBar)
        seekRow.addView(pTotTv)
        playerBottomBar.addView(seekRow)

        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(2))
        }
        val icSz = if (::deviceProfile.isInitialized && deviceProfile.isTablet) dp(44) else dp(40)
        val infoBtn = PlayerIconView(this, PlayerIconType.INFO, Color.parseColor("#CBD5E1"), false).apply {
            setOnClickListener { currentVideo?.let { showMediaInfoDialog(it) }; scheduleHideControls() }
        }
        val prevVidBtn = PlayerIconView(this, PlayerIconType.PREV, Color.WHITE, false).apply {
            setOnClickListener { playAdjacentVideo(-1); scheduleHideControls() }
        }
        val back10Btn = PlayerIconView(this, PlayerIconType.REW10, Color.WHITE, false).apply {
            setOnClickListener { seekBy(-10_000L); scheduleHideControls() }
        }
        pPlayBtn = PlayerIconView(this, PlayerIconType.PAUSE, Color.WHITE, showCircleBg = true).apply {
            setOnClickListener { togglePlayPause() }
        }
        val fwd10Btn = PlayerIconView(this, PlayerIconType.FWD10, Color.WHITE, false).apply {
            setOnClickListener { seekBy(10_000L); scheduleHideControls() }
        }
        val nextVidBtn = PlayerIconView(this, PlayerIconType.NEXT, Color.WHITE, false).apply {
            setOnClickListener { playAdjacentVideo(1); scheduleHideControls() }
        }
        pAspectBtn = mxTopChip(aspectMode.label) { cycleAspect() }
        ctrlRow.addView(infoBtn, LinearLayout.LayoutParams(dp(38), icSz).apply { rightMargin = dp(10) })
        ctrlRow.addView(prevVidBtn, LinearLayout.LayoutParams(icSz, icSz).apply { rightMargin = dp(12) })
        ctrlRow.addView(back10Btn, LinearLayout.LayoutParams(icSz + dp(4), icSz).apply { rightMargin = dp(18) })
        ctrlRow.addView(pPlayBtn, LinearLayout.LayoutParams(dp(58), dp(58)).apply { rightMargin = dp(18) })
        ctrlRow.addView(fwd10Btn, LinearLayout.LayoutParams(icSz + dp(4), icSz).apply { rightMargin = dp(12) })
        ctrlRow.addView(nextVidBtn, LinearLayout.LayoutParams(icSz, icSz).apply { rightMargin = dp(12) })
        ctrlRow.addView(pAspectBtn, LinearLayout.LayoutParams(dp(52), dp(32)))
        playerBottomBar.addView(ctrlRow)

        controlsOverlay.addView(playerBottomBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
        ))
        playerOverlay.addView(controlsOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        unlockOnlyBtn = Button(this).apply {
            text = "🔒 Unlock"
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = cardBg(ThemeManager.accentColor, Color.parseColor("#CC070B14"), 22f, 2)
            visibility = View.GONE
            setOnClickListener { toggleLock(false) }
        }
        playerOverlay.addView(unlockOnlyBtn, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(38), Gravity.TOP or Gravity.START
        ).apply { leftMargin = dp(14); topMargin = dp(14) })

        attachPlayerGestures()
    }

    private fun hasHardwareDecoder(mime: String): Boolean {
        return try {
            val list = android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                !info.isEncoder &&
                    info.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated
                    } else {
                        !info.name.lowercase(Locale.ROOT).startsWith("omx.google.") &&
                            !info.name.lowercase(Locale.ROOT).startsWith("c2.android.")
                    }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun mxTopChip(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.WHITE)
        minimumWidth = 0
        minWidth = 0
        minimumHeight = 0
        minHeight = 0
        setPadding(dp(10), 0, dp(10), 0)
        gravity = Gravity.CENTER
        background = cardBg(Color.parseColor("#55FFFFFF"), Color.parseColor("#66070B14"), 18f, 1)
        setOnClickListener { onClick(); scheduleHideControls() }
    }

    private fun mxCircleBtn(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 15f
        isAllCaps = false
        setTextColor(Color.WHITE)
        minimumWidth = 0
        minWidth = 0
        minimumHeight = 0
        minHeight = 0
        setPadding(0, 0, 0, 0)
        gravity = Gravity.CENTER
        background = circleBg(Color.parseColor("#66FFFFFF"), Color.parseColor("#88070B14"), 2)
        setOnClickListener { onClick(); scheduleHideControls() }
    }

    private fun mxSidePill(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 10.5f
        isAllCaps = false
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.WHITE)
        minimumWidth = 0
        minWidth = 0
        minimumHeight = 0
        minHeight = 0
        setPadding(dp(6), 0, dp(6), 0)
        gravity = Gravity.CENTER
        background = cardBg(Color.parseColor("#55FFFFFF"), Color.parseColor("#88070B14"), 16f, 1)
        setOnClickListener { onClick(); scheduleHideControls() }
    }

    private fun showMxMoreMenu() {
        val v = currentVideo
        val abTxt = when {
            loopStartMs >= 0L && loopEndMs > loopStartMs -> "🔁 A–B Repeat (${formatTime(loopStartMs)}–${formatTime(loopEndMs)}) — Clear"
            loopStartMs >= 0L -> "🔁 A–B Repeat (Set B • A=${formatTime(loopStartMs)})"
            else -> "🔁 A–B Repeat (Set A)"
        }
        val sleepLeft = if (sleepDeadlineMs > System.currentTimeMillis()) {
            "${((sleepDeadlineMs - System.currentTimeMillis()) / 60000L) + 1}m left"
        } else "OFF"
        val items = arrayOf(
            "Decoder: ${if (useHwDecoder) "HW+ (GPU/4K/8K)" else "SW (CPU)"} — Switch",
            "Playback Speed (${playbackSpeed}x) — Cycle",
            "Volume Boost (${vlcBoostVolume}%) — Cycle",
            "Audio EQ Preset",
            "Audio Sync Delay (${audioDelayMs} ms)",
            "Subtitle Sync Delay (${subDelayMs} ms)",
            "Subtitle Size (${subScalePct}%)",
            abTxt,
            "😴 Sleep Timer ($sleepLeft)",
            "Enhance Mode (${enhanceMode.label}) — Cycle",
            "Aspect / Crop (${aspectMode.label}) — Cycle",
            "Rotate Screen (Portrait / Landscape)",
            "Picture-in-Picture (PiP)",
            "Media Information",
            "Share Video",
            "❓ Help & Features Guide"
        )
        AlertDialog.Builder(this)
            .setTitle("⚙ Player Menu")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> toggleDecoderMode()
                    1 -> cycleSpeed()
                    2 -> cycleBoost()
                    3 -> showEqDialog()
                    4 -> showSyncDelayDialog(isAudio = true)
                    5 -> showSyncDelayDialog(isAudio = false)
                    6 -> showSubSizeDialog()
                    7 -> handleAbRepeatClick()
                    8 -> showSleepTimerDialog()
                    9 -> cycleEnhance()
                    10 -> cycleAspect()
                    11 -> toggleRotation()
                    12 -> enterPipNow()
                    13 -> v?.let { showMediaInfoDialog(it) }
                    14 -> v?.let { shareVideo(it) }
                    15 -> showHelpGuideDialog()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun handleAbRepeatClick() {
        val mp = vlcPlayer ?: return
        val cur = try { mp.time.coerceAtLeast(0L) } catch (_: Exception) { 0L }
        when {
            loopStartMs < 0L -> {
                loopStartMs = cur
                loopEndMs = -1L
                showHud("🔁 Point A set: ${formatTime(cur)}")
            }
            loopEndMs <= loopStartMs -> {
                if (cur > loopStartMs + 500L) {
                    loopEndMs = cur
                    showHud("🔁 Loop: ${formatTime(loopStartMs)} → ${formatTime(loopEndMs)}")
                } else {
                    loopStartMs = -1L
                    loopEndMs = -1L
                    showHud("🔁 A–B cleared (B must be after A)")
                }
            }
            else -> {
                loopStartMs = -1L
                loopEndMs = -1L
                showHud("🔁 A–B Repeat OFF")
            }
        }
        hideHudDelayed(1100)
    }

    private fun showSleepTimerDialog() {
        val labels = arrayOf("OFF", "15 Minutes", "30 Minutes", "45 Minutes", "60 Minutes")
        val mins = intArrayOf(0, 15, 30, 45, 60)
        AlertDialog.Builder(this)
            .setTitle("😴 Sleep Timer (Auto-Pause)")
            .setItems(labels) { _, which ->
                val m = mins[which]
                if (m <= 0) {
                    sleepDeadlineMs = 0L
                    showHud("😴 Sleep Timer OFF")
                } else {
                    sleepDeadlineMs = System.currentTimeMillis() + m * 60_000L
                    showHud("😴 Auto-pause in $m min")
                }
                hideHudDelayed(1100)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSubSizeDialog() {
        val opts = intArrayOf(75, 100, 125, 150)
        val labels = opts.map { pct -> (if (pct == subScalePct) "✓ " else "") + "$pct%" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("💬 Subtitle Size")
            .setItems(labels) { _, which ->
                subScalePct = opts[which]
                prefs.edit().putInt("sub_scale_pct", subScalePct).apply()
                Toast.makeText(this, "Subtitle size $subScalePct% applied", Toast.LENGTH_SHORT).show()
                if (isPlayerOpen) {
                    val v = currentVideo
                    val pos = try { vlcPlayer?.time ?: 0L } catch (_: Exception) { 0L }
                    try {
                        vlcPlayer?.stop(); vlcPlayer?.detachViews(); vlcPlayer?.release()
                        libVlc?.release()
                    } catch (_: Exception) {}
                    libVlc = null; vlcPlayer = null
                    initLibVlc()
                    if (v != null) openVideo(v, forceStartPosMs = pos, isFallbackRetry = true)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEqDialog() {
        val names = arrayOf("Flat (Default)", "Bass Boost", "Vocal / Dialogue", "Night Mode", "Cinema")
        val presets = arrayOf(
            floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            floatArrayOf(7f, 6f, 4f, 2f, 0f, -1f, 0f, 1f, 2f, 3f),
            floatArrayOf(-2f, -1f, 0f, 3f, 5f, 5f, 3f, 1f, 0f, -1f),
            floatArrayOf(-3f, -2f, 1f, 3f, 4f, 3f, 1f, -2f, -3f, -4f),
            floatArrayOf(5f, 4f, 2f, 0f, -1f, 1f, 2f, 4f, 5f, 4f)
        )
        val labels = names.mapIndexed { i, n -> (if (i == eqPresetIdx) "✓ " else "") + n }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("🎚 Audio Equalizer Preset")
            .setItems(labels) { _, which ->
                eqPresetIdx = which
                prefs.edit().putInt("eq_preset_idx", which).apply()
                applyEqPreset(presets[which], which != 0)
                showHud("🎚 EQ: ${names[which]}")
                hideHudDelayed(1000)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun applyEqPreset(gains: FloatArray, enabled: Boolean) {
        val mp = vlcPlayer ?: return
        try {
            if (!enabled) {
                mp.setEqualizer(null)
            } else {
                val eq = VlcMediaPlayer.Equalizer.create()
                eq.preAmp = 0f
                for (i in 0 until gains.size.coerceAtMost(VlcMediaPlayer.Equalizer.getBandCount())) {
                    eq.setAmp(i, gains[i])
                }
                mp.setEqualizer(eq)
            }
        } catch (_: Exception) {}
    }

    private fun showNetworkStreamDialog() {
        val et = EditText(this).apply {
            hint = "http://192.168.1.x:8080/movie.mp4 or rtsp://..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            setBackgroundColor(Color.parseColor("#111724"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        AlertDialog.Builder(this)
            .setTitle("🌐 Play Network / LAN Stream")
            .setMessage("Direct HTTP / HTTPS / RTSP / SMB video link daalein:")
            .setView(et)
            .setPositiveButton("Play") { _, _ ->
                val raw = et.text?.toString()?.trim() ?: ""
                if (raw.isNotEmpty()) {
                    openVideo(VideoItem(-997L, raw.substringAfterLast('/').ifEmpty { "Network Stream" }, "Stream", 0L, 0L, 0, 0, Uri.parse(raw), null))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSyncDelayDialog(isAudio: Boolean) {
        val mp = vlcPlayer ?: return
        val cur = if (isAudio) audioDelayMs else subDelayMs
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        val titleTv = TextView(this).apply {
            text = (if (isAudio) "🎵 Audio Sync Delay: " else "💬 Subtitle Sync Delay: ") + "$cur ms"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(10))
        }
        box.addView(titleTv)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun adj(lbl: String, delta: Long) = Button(this).apply {
            text = lbl
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = cardBg(ThemeManager.accentColor, Color.parseColor("#111724"), 16f, 2)
            setOnClickListener {
                val next = ((if (isAudio) audioDelayMs else subDelayMs) + delta).coerceIn(-10000L, 10000L)
                if (isAudio) {
                    audioDelayMs = next
                    try { mp.audioDelay = next * 1000L } catch (_: Exception) {}
                } else {
                    subDelayMs = next
                    try { mp.spuDelay = next * 1000L } catch (_: Exception) {}
                }
                titleTv.text = (if (isAudio) "🎵 Audio Sync Delay: " else "💬 Subtitle Sync Delay: ") + "$next ms"
            }
        }
        row.addView(adj("-200", -200), LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(5) })
        row.addView(adj("-50", -50), LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(5) })
        row.addView(adj("0", if (isAudio) -audioDelayMs else -subDelayMs), LinearLayout.LayoutParams(0, dp(38), 0.7f).apply { rightMargin = dp(5) })
        row.addView(adj("+50", 50), LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(5) })
        row.addView(adj("+200", 200), LinearLayout.LayoutParams(0, dp(38), 1f))
        box.addView(row)
        AlertDialog.Builder(this).setView(box).setPositiveButton("Done", null).show()
    }

    private fun smallPlayerBtn(label: String, onClick: () -> Unit): Button = mxTopChip(label, onClick)

    private fun resetVideoZoom() {
        videoZoom = 1.0f
        panX = 0f
        panY = 0f
        if (::vlcVideoLayout.isInitialized) {
            vlcVideoLayout.animate().scaleX(1f).scaleY(1f).translationX(0f).translationY(0f).setDuration(140).start()
        }
        if (::zoomResetBtn.isInitialized) zoomResetBtn.visibility = View.GONE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachPlayerGestures() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        var downX = 0f
        var downY = 0f
        var lastPanX = 0f
        var lastPanY = 0f
        var startVol = 0
        var startBright = 0.5f
        var startPos = 0L
        var mode = 0
        var isPinching = false

        val scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                if (isControlsLocked) return false
                isPinching = true
                mode = 4
                return true
            }
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (isControlsLocked) return false
                videoZoom = (videoZoom * detector.scaleFactor).coerceIn(1.0f, 4.0f)
                vlcVideoLayout.scaleX = videoZoom
                vlcVideoLayout.scaleY = videoZoom
                if (videoZoom <= 1.04f) {
                    panX = 0f; panY = 0f
                    vlcVideoLayout.translationX = 0f
                    vlcVideoLayout.translationY = 0f
                    zoomResetBtn.visibility = View.GONE
                } else {
                    val maxX = playerOverlay.width * (videoZoom - 1f) * 0.5f
                    val maxY = playerOverlay.height * (videoZoom - 1f) * 0.5f
                    panX = panX.coerceIn(-maxX, maxX)
                    panY = panY.coerceIn(-maxY, maxY)
                    vlcVideoLayout.translationX = panX
                    vlcVideoLayout.translationY = panY
                    zoomResetBtn.text = "${(videoZoom * 100).toInt()}% • Reset"
                    zoomResetBtn.visibility = View.VISIBLE
                }
                showHud("Zoom ${(videoZoom * 100).toInt()}%")
                return true
            }
            override fun onScaleEnd(detector: ScaleGestureDetector) {
                hideHudDelayed(600)
                isPinching = false
            }
        })

        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isControlsLocked) {
                    unlockOnlyBtn.visibility = if (unlockOnlyBtn.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                } else {
                    setControlsVisible(!isControlsVisible)
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isControlsLocked) return true
                val w = playerOverlay.width.coerceAtLeast(1)
                if (e.x < w / 2f) {
                    seekBy(-10_000L)
                    showHud("−10s")
                } else {
                    seekBy(10_000L)
                    showHud("+10s")
                }
                hideHudDelayed(650)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                if (isControlsLocked || isPinching) return
                isLongPress2x = true
                savedSpeedBeforeHold = playbackSpeed
                try { vlcPlayer?.rate = 2.0f } catch (_: Exception) {}
                showHud("2.0x Speed")
            }
        })

        playerOverlay.setOnTouchListener { _, ev ->
            scaleDetector.onTouchEvent(ev)
            if (ev.pointerCount >= 2 || isPinching) {
                return@setOnTouchListener true
            }
            gd.onTouchEvent(ev)
            if (isControlsLocked) return@setOnTouchListener true
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    lastPanX = ev.x
                    lastPanY = ev.y
                    mode = 0
                    startVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    startBright = window.attributes.screenBrightness.let { if (it < 0f) 0.5f else it }
                    startPos = try { vlcPlayer?.time ?: 0L } catch (_: Exception) { 0L }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isLongPress2x) return@setOnTouchListener true
                    // When zoomed in, 1-finger drag smoothly pans around the video!
                    if (videoZoom > 1.06f) {
                        val pdx = ev.x - lastPanX
                        val pdy = ev.y - lastPanY
                        lastPanX = ev.x; lastPanY = ev.y
                        val maxX = playerOverlay.width * (videoZoom - 1f) * 0.5f
                        val maxY = playerOverlay.height * (videoZoom - 1f) * 0.5f
                        panX = (panX + pdx).coerceIn(-maxX, maxX)
                        panY = (panY + pdy).coerceIn(-maxY, maxY)
                        vlcVideoLayout.translationX = panX
                        vlcVideoLayout.translationY = panY
                        mode = 5
                        return@setOnTouchListener true
                    }
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (mode == 0 && (abs(dx) > 22f || abs(dy) > 22f)) {
                        mode = if (abs(dx) > abs(dy)) 3 else if (downX < playerOverlay.width / 2f) 1 else 2
                    }
                    when (mode) {
                        1 -> {
                            val delta = -dy / (playerOverlay.height.coerceAtLeast(1) * 0.65f)
                            val newB = (startBright + delta).coerceIn(0.05f, 1f)
                            val lp = window.attributes
                            lp.screenBrightness = newB
                            window.attributes = lp
                            showGestureBar("☀", (newB * 100).toInt())
                        }
                        2 -> {
                            val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val delta = (-dy / (playerOverlay.height.coerceAtLeast(1) * 0.65f) * maxV).toInt()
                            val newV = (startVol + delta).coerceIn(0, maxV)
                            am.setStreamVolume(AudioManager.STREAM_MUSIC, newV, 0)
                            showGestureBar("🔊", (newV * 100 / maxV))
                        }
                        3 -> {
                            val dur = try { (vlcPlayer?.length ?: 1L).coerceAtLeast(1L) } catch (_: Exception) { 1L }
                            val deltaMs = (dx / playerOverlay.width.coerceAtLeast(1) * 90_000f).toLong()
                            val target = (startPos + deltaMs).coerceIn(0L, dur)
                            val diffSec = (target - startPos) / 1000L
                            val sign = if (diffSec >= 0) "+" else ""
                            pSeekBar.progress = target.toInt()
                            pCurTv.text = formatTime(target)
                            showHud("${formatTime(target)}  (${sign}${diffSec}s)")
                            // Butter-smooth live throttled fast-keyframe seek while sliding!
                            val now = System.currentTimeMillis()
                            if (now - lastLiveSeekMs >= 140L) {
                                lastLiveSeekMs = now
                                try { vlcPlayer?.time = target } catch (_: Exception) {}
                            }
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isLongPress2x) {
                        isLongPress2x = false
                        try { vlcPlayer?.rate = savedSpeedBeforeHold } catch (_: Exception) {}
                        hideHudDelayed(250)
                    } else if (mode == 3) {
                        val dx = ev.x - downX
                        val dur = try { (vlcPlayer?.length ?: 1L).coerceAtLeast(1L) } catch (_: Exception) { 1L }
                        val target = (startPos + (dx / playerOverlay.width.coerceAtLeast(1) * 90_000f).toLong()).coerceIn(0L, dur)
                        try { vlcPlayer?.time = target } catch (_: Exception) {}
                        hideHudDelayed(400)
                    } else if (mode == 1 || mode == 2) {
                        hideHudDelayed(450)
                    }
                    mode = 0
                }
            }
            true
        }
    }

    private fun showHud(text: String) {
        uiHandler.removeCallbacks(hideHudRunnable)
        hudTv.text = text
        hudTv.visibility = View.VISIBLE
    }

    private fun showGestureBar(icon: String, pct: Int) {
        uiHandler.removeCallbacks(hideHudRunnable)
        gBarIcon.text = icon
        gBarProgress.progress = pct.coerceIn(0, 100)
        gBarPct.text = "${pct.coerceIn(0, 100)}%"
        gBarWrap.visibility = View.VISIBLE
        hudTv.visibility = View.GONE
    }

    private fun hideHudDelayed(ms: Long = 800) {
        uiHandler.removeCallbacks(hideHudRunnable)
        uiHandler.postDelayed({
            hudTv.visibility = View.GONE
            if (::gBarWrap.isInitialized) gBarWrap.visibility = View.GONE
        }, ms)
    }

    private fun cleanOldTempSubs() {
        try {
            cacheDir.listFiles()?.forEach { f ->
                if (f.isFile && (f.name.startsWith("ext_sub_") || f.name.startsWith("hindi_translated_"))) {
                    f.delete()
                }
            }
        } catch (_: Exception) {}
    }

    private fun getResumePosMap(): JSONObject {
        return try {
            JSONObject(prefs.getString("resume_map_json", "{}") ?: "{}")
        } catch (_: Exception) { JSONObject() }
    }

    private fun getResumePosFor(uriStr: String): Long {
        if (!autoResumeEnabled) return 0L
        return try {
            val map = getResumePosMap()
            if (map.has(uriStr)) map.optLong(uriStr, 0L)
            else if (prefs.getString("last_video_uri", null) == uriStr) prefs.getLong("last_video_pos_l", 0L)
            else 0L
        } catch (_: Exception) { 0L }
    }

    private fun closeActivePfd() {
        try { activePfd?.close() } catch (_: Exception) {}
        activePfd = null
    }

    private fun applyImmersiveFullscreen(enable: Boolean) {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (enable) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
        } else {
            WindowCompat.setDecorFitsSystemWindows(window, true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                window.attributes = lp
            }
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && isPlayerOpen && !isInPip) {
            applyImmersiveFullscreen(true)
        }
    }

    private fun openVideo(v: VideoItem, forceStartPosMs: Long? = null, isFallbackRetry: Boolean = false) {
        if (libVlc == null || vlcPlayer == null || libVlc!!.isReleased || vlcPlayer!!.isReleased) {
            initLibVlc()
        }
        val vlc = libVlc ?: return
        val mp = vlcPlayer ?: return

        if (!isFallbackRetry) {
            triedSwFallback = false
            useHwDecoder = prefs.getBoolean("use_hw_decoder", true)
            loopStartMs = -1L
            loopEndMs = -1L
        }

        val myGen = playGen.incrementAndGet()
        cleanOldTempSubs()
        audioDelayMs = 0L
        subDelayMs = 0L
        currentVideo = v
        lastExternalSubUri = null
        lastExternalSubText = null
        hudTv.visibility = View.GONE
        if (::gBarWrap.isInitialized) gBarWrap.visibility = View.GONE
        uiHandler.removeCallbacks(hideHudRunnable)
        isPlayerOpen = true
        isControlsLocked = false
        pTitleTv.text = v.title
        pDecoderBtn.text = if (useHwDecoder) "HW+" else "SW"
        pAudioBtn.badgeText = null; pAudioBtn.invalidate()
        pSubBtn.badgeText = null; pSubBtn.invalidate()
        resetVideoZoom()
        playerOverlay.visibility = View.VISIBLE
        if (keepAwakeOnPlay) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            playerOverlay.keepScreenOn = true
        }
        if (!isFallbackRetry && autoLandscapeOnPlay) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        requestVideoAudioFocus()
        applyImmersiveFullscreen(true)
        setControlsVisible(true)
        applyEnhanceMode()

        try {
            mp.stop()
            closeActivePfd()
            mp.detachViews()
            mp.attachViews(vlcVideoLayout, null, true, false)

            // 3-tier Unicode/Scoped-Storage-safe Media loader (fixes "Can't create VLCObject instance"
            // caused by fullwidth Unicode chars like ｜ in YouTube titles or invalid raw paths!)
            val pathFile = if (!v.path.isNullOrEmpty()) File(v.path) else null
            var media: Media? = null
            val isNetwork = v.uri.scheme in listOf("http", "https", "rtsp", "smb", "ftp")

            if (isNetwork) {
                media = try { Media(vlc, v.uri) } catch (_: Exception) { null }
            }
            if (media == null && pathFile != null && pathFile.exists() && pathFile.canRead()) {
                val isAsciiPath = pathFile.absolutePath.all { it.code in 32..126 }
                media = try {
                    if (isAsciiPath) Media(vlc, pathFile.absolutePath) else Media(vlc, Uri.fromFile(pathFile))
                } catch (_: Exception) { null }
            }
            if (media == null) {
                val pfd = try { contentResolver.openFileDescriptor(v.uri, "r") } catch (_: Exception) { null }
                if (pfd != null) {
                    activePfd = pfd
                    media = try { Media(vlc, pfd.fileDescriptor) } catch (_: Exception) {
                        closeActivePfd()
                        null
                    }
                }
            }
            if (media == null) {
                media = Media(vlc, v.uri)
            }
            // Smooth zero-copy MediaCodec HW+ (:mediacodec-dr ONLY — removed tunneled playback
            // which caused black screens, broken seeks & A/V desync on Snapdragon/MIUI tablets!)
            media.setHWDecoderEnabled(useHwDecoder, useHwDecoder)
            if (useHwDecoder) {
                media.addOption(":mediacodec-dr")
            } else {
                media.addOption(":avcodec-skiploopfilter=2")
            }
            mp.media = media
            media.release()

            mp.volume = vlcBoostVolume
            mp.rate = playbackSpeed
            applyAspectMode()
            if (eqPresetIdx > 0) {
                val presets = arrayOf(
                    floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                    floatArrayOf(7f, 6f, 4f, 2f, 0f, -1f, 0f, 1f, 2f, 3f),
                    floatArrayOf(-2f, -1f, 0f, 3f, 5f, 5f, 3f, 1f, 0f, -1f),
                    floatArrayOf(-3f, -2f, 1f, 3f, 4f, 3f, 1f, -2f, -3f, -4f),
                    floatArrayOf(5f, 4f, 2f, 0f, -1f, 1f, 2f, 4f, 5f, 4f)
                )
                if (eqPresetIdx < presets.size) applyEqPreset(presets[eqPresetIdx], true)
            }
            mp.play()
            pPlayBtn.updateIcon(PlayerIconType.PAUSE)

            val resumeTarget = forceStartPosMs ?: 0L
            if (resumeTarget > 3000L) {
                uiHandler.postDelayed({
                    try {
                        if (isPlayerOpen && playGen.get() == myGen && mp.time < 2500L) {
                            mp.time = resumeTarget
                        }
                    } catch (_: Exception) {}
                }, 550)
            }
            uiHandler.postDelayed({
                if (isPlayerOpen && playGen.get() == myGen) {
                    updateTrackCountBadges()
                    autoLoadSubtitleFromFolder(v, myGen)
                }
            }, 900)
            scheduleHideControls()
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot play video: ${e.message}", Toast.LENGTH_SHORT).show()
            closePlayer()
        }
    }

    private fun toggleDecoderMode() {
        val v = currentVideo ?: return
        val curPos = try { vlcPlayer?.time ?: 0L } catch (_: Exception) { 0L }
        useHwDecoder = !useHwDecoder
        prefs.edit().putBoolean("use_hw_decoder", useHwDecoder).apply()
        triedSwFallback = true
        pDecoderBtn.text = if (useHwDecoder) "HW+" else "SW"
        showHud(if (useHwDecoder) "HW+ Decoder (GPU + FFmpeg)" else "SW Decoder (Full CPU)")
        hideHudDelayed(1100)
        openVideo(v, forceStartPosMs = curPos, isFallbackRetry = true)
    }

    private fun closePlayer() {
        playGen.incrementAndGet()
        saveResumePos()
        abandonVideoAudioFocus()
        isPlayerOpen = false
        hudTv.visibility = View.GONE
        if (::gBarWrap.isInitialized) gBarWrap.visibility = View.GONE
        uiHandler.removeCallbacks(hideHudRunnable)
        try {
            vlcPlayer?.stop()
            vlcPlayer?.detachViews()
        } catch (_: Exception) {}
        closeActivePfd()
        cleanOldTempSubs()
        resetVideoZoom()
        playerOverlay.visibility = View.GONE
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        playerOverlay.keepScreenOn = false
        applyImmersiveFullscreen(false)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        updateResumeCard()
    }

    private fun saveResumePos() {
        val v = currentVideo ?: return
        try {
            val pos = vlcPlayer?.time ?: 0L
            if (pos > 2000L) {
                val map = getResumePosMap()
                map.put(v.uri.toString(), pos)
                // Keep latest 50 entries
                while (map.length() > 50) {
                    val firstKey = map.keys().next()
                    map.remove(firstKey)
                }
                prefs.edit()
                    .putString("resume_map_json", map.toString())
                    .putString("last_video_uri", v.uri.toString())
                    .putString("last_video_title", v.title)
                    .putLong("last_video_pos_l", pos)
                    .apply()
            }
        } catch (_: Exception) {}
    }

    private fun playAdjacentVideo(step: Int) {
        val cur = currentVideo ?: return
        val idx = filteredVideos.indexOfFirst { it.id == cur.id }
        if (idx < 0 || filteredVideos.isEmpty()) return
        val next = (idx + step + filteredVideos.size) % filteredVideos.size
        openVideo(filteredVideos[next])
    }

    private fun showAudioTrackDialog() {
        val mp = vlcPlayer ?: return
        val tracks = mp.audioTracks?.filter { it.id >= 0 } ?: emptyList()
        if (tracks.isEmpty()) {
            Toast.makeText(this, "No audio tracks detected yet (wait 1 sec)", Toast.LENGTH_SHORT).show()
            return
        }
        val currentId = mp.audioTrack
        val labels = tracks.map { t ->
            val mark = if (t.id == currentId) "✓ " else ""
            "$mark🎵 ${t.name ?: "Audio Track ${t.id}"}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Audio Tracks (${tracks.size}) — ${if (useHwDecoder) "HW+" else "SW"}")
            .setItems(labels) { _, which ->
                val chosen = tracks[which]
                mp.audioTrack = chosen.id
                showHud("🎵 ${chosen.name ?: "Track ${chosen.id}"}")
                hideHudDelayed(900)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showSubtitleMenuDialog() {
        val mp = vlcPlayer ?: return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#0A0E16"))
        }
        box.addView(TextView(this).apply {
            text = "💬 Subtitles (libVLC — All Formats)"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(10))
        })
        var dlg: AlertDialog? = null
        fun addOpt(label: String, primary: Boolean = false, action: () -> Unit) {
            box.addView(Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = if (primary) pillBg(true) else cardBg(Color.parseColor("#334155"), Color.parseColor("#111724"), 18f, 2)
                setOnClickListener { dlg?.dismiss(); action() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { bottomMargin = dp(8) })
        }

        val spuTracks = mp.spuTracks?.filter { it.id >= 0 } ?: emptyList()
        val currentSpu = mp.spuTrack
        addOpt(if (currentSpu == -1) "✓ 🚫 Subtitles OFF (Disabled)" else "🚫 Turn Subtitles OFF", currentSpu == -1) {
            try {
                mp.spuTrack = -1
                mp.setSpuTrack(-1)
            } catch (_: Exception) {}
            lastExternalSubUri = null
            lastExternalSubText = null
            updateTrackCountBadges()
            showHud("Subtitles OFF")
            hideHudDelayed(800)
        }
        if (spuTracks.isNotEmpty()) {
            for (t in spuTracks) {
                val mark = if (t.id == currentSpu) "✓ " else ""
                addOpt("$mark💬 ${t.name ?: "Subtitle ${t.id}"}") {
                    mp.spuTrack = t.id
                    showHud("💬 ${t.name ?: "Sub ${t.id}"}")
                    hideHudDelayed(900)
                }
            }
        } else {
            box.addView(TextView(this).apply {
                text = "No embedded subtitle track in this video (or still loading)."
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(0, 0, 0, dp(8))
            })
        }

        addOpt("📂 Open External Subtitle (.srt / .vtt / .ass)", true) {
            autoTranslateNextPickedSub = false
            pickSubFileLauncher.launch(arrayOf("*/*"))
        }
        addOpt("🇮🇳 Auto-Translate Sub → Hindi (Always Available)", true) {
            if (!lastExternalSubText.isNullOrBlank()) {
                translateExternalSubtitleToHindi(lastExternalSubText!!)
            } else {
                Toast.makeText(this, "Select English .srt / .vtt to translate to Hindi", Toast.LENGTH_SHORT).show()
                autoTranslateNextPickedSub = true
                pickSubFileLauncher.launch(arrayOf("*/*"))
            }
        }
        addOpt("📁 Pick Custom Subtitle Folder") {
            pickSubFolderLauncher.launch(null)
        }
        addOpt("🎨 Subtitle Color (White / Yellow / Cyan)") {
            val cols = arrayOf("White", "Yellow", "Cyan")
            val hexes = arrayOf("#FFFFFF", "#FDE047", "#38BDF8")
            AlertDialog.Builder(this)
                .setTitle("Subtitle Color")
                .setItems(cols) { _, w ->
                    subColorHex = hexes[w]
                    prefs.edit().putString("sub_color_hex", subColorHex).apply()
                    if (isPlayerOpen) {
                        val v = currentVideo
                        val pos = try { vlcPlayer?.time ?: 0L } catch (_: Exception) { 0L }
                        try { vlcPlayer?.stop(); vlcPlayer?.detachViews(); vlcPlayer?.release(); libVlc?.release() } catch (_: Exception) {}
                        libVlc = null; vlcPlayer = null
                        initLibVlc()
                        if (v != null) openVideo(v, forceStartPosMs = pos, isFallbackRetry = true)
                    }
                    Toast.makeText(this, "Subtitle color: ${cols[w]}", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.show()
    }

    private fun attachExternalSubtitleUri(uri: Uri, readText: Boolean, translateToHindi: Boolean = false) {
        val mp = vlcPlayer ?: return
        try {
            val tmpFile = File(cacheDir, "ext_sub_${System.currentTimeMillis()}.srt")
            val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            if (text != null) {
                tmpFile.writeText(text, Charsets.UTF_8)
                if (readText) lastExternalSubText = text
                lastExternalSubUri = Uri.fromFile(tmpFile)
                if (translateToHindi) {
                    translateExternalSubtitleToHindi(text)
                } else {
                    mp.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(tmpFile), true)
                    Toast.makeText(this, "Subtitle attached!", Toast.LENGTH_SHORT).show()
                }
            } else {
                mp.addSlave(IMedia.Slave.Type.Subtitle, uri, true)
                Toast.makeText(this, "Subtitle attached!", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Could not attach subtitle", Toast.LENGTH_SHORT).show()
        }
    }

    private fun autoLoadSubtitleFromFolder(v: VideoItem, expectedGen: Int = playGen.get()) {
        Thread {
            if (playGen.get() != expectedGen) return@Thread
            if (!v.path.isNullOrEmpty()) {
                val base = v.path.substringBeforeLast('.')
                for (ext in listOf(".srt", ".vtt", ".ass", ".ssa")) {
                    val f = File(base + ext)
                    if (f.exists() && f.canRead()) {
                        runOnUiThread {
                            if (playGen.get() != expectedGen || !isPlayerOpen) return@runOnUiThread
                            try {
                                lastExternalSubText = f.readText(Charsets.UTF_8)
                                vlcPlayer?.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(f), true)
                            } catch (_: Exception) {}
                        }
                        return@Thread
                    }
                }
            }
            val treeStr = prefs.getString("custom_sub_tree", null) ?: return@Thread
            try {
                val treeUri = Uri.parse(treeStr)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
                val targetStem = v.title.lowercase(Locale.ROOT)
                contentResolver.query(childrenUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        if (playGen.get() != expectedGen) return@Thread
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        val low = name.lowercase(Locale.ROOT)
                        if ((low.endsWith(".srt") || low.endsWith(".vtt") || low.endsWith(".ass")) && low.substringBeforeLast('.') == targetStem) {
                            val subUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                            runOnUiThread {
                                if (playGen.get() == expectedGen && isPlayerOpen) {
                                    attachExternalSubtitleUri(subUri, readText = true)
                                }
                            }
                            return@Thread
                        }
                    }
                }
            } catch (_: Exception) {}
        }.start()
    }

    private fun translateExternalSubtitleToHindi(raw: String) {
        Toast.makeText(this, "Translating subtitle to Hindi...", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val blocks = raw.replace("\r\n", "\n").split("\n\n")
                val outBlocks = mutableListOf<String>()
                val toTranslateIdx = mutableListOf<Int>()
                val toTranslateTxt = mutableListOf<String>()

                blocks.forEach { b ->
                    val lines = b.lines()
                    val tIdx = lines.indexOfFirst { it.contains("-->") }
                    if (tIdx >= 0 && tIdx + 1 < lines.size) {
                        val body = lines.drop(tIdx + 1).joinToString(" ").replace(Regex("<[^>]*>"), "").trim()
                        if (body.isNotEmpty()) {
                            toTranslateIdx.add(outBlocks.size)
                            toTranslateTxt.add(body)
                        }
                    }
                    outBlocks.add(b)
                }

                val batchSize = 18
                var i = 0
                while (i < toTranslateTxt.size) {
                    val end = (i + batchSize).coerceAtMost(toTranslateTxt.size)
                    val slice = toTranslateTxt.subList(i, end)
                    val joined = slice.joinToString("\n|||\n")
                    val enc = URLEncoder.encode(joined, "UTF-8")
                    val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=hi&dt=t&q=$enc")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 10000
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    conn.disconnect()

                    val arr = JSONArray(resp).getJSONArray(0)
                    val sb = StringBuilder()
                    for (j in 0 until arr.length()) sb.append(arr.getJSONArray(j).getString(0))
                    val parts = sb.toString().split(Regex("\\s*\\|\\|\\|\\s*"))

                    for (k in 0 until slice.size) {
                        val bIdx = toTranslateIdx[i + k]
                        val lines = outBlocks[bIdx].lines()
                        val tIdx = lines.indexOfFirst { it.contains("-->") }
                        val hi = parts.getOrNull(k)?.trim()?.ifEmpty { slice[k] } ?: slice[k]
                        if (tIdx >= 0) {
                            outBlocks[bIdx] = (lines.take(tIdx + 1) + hi).joinToString("\n")
                        }
                    }
                    i = end
                }

                val hiFile = File(cacheDir, "hindi_translated_${System.currentTimeMillis()}.srt")
                hiFile.writeText(outBlocks.joinToString("\n\n"), Charsets.UTF_8)
                runOnUiThread {
                    vlcPlayer?.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(hiFile), true)
                    showHud("🇮🇳 Hindi Subtitles Ready!")
                    hideHudDelayed(1200)
                }
            } catch (_: Exception) {
                runOnUiThread { Toast.makeText(this, "Translation needs internet", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }

    private fun togglePlayPause() {
        val mp = vlcPlayer ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                pPlayBtn.updateIcon(PlayerIconType.PLAY)
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                playerOverlay.keepScreenOn = false
            } else {
                mp.play()
                pPlayBtn.updateIcon(PlayerIconType.PAUSE)
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                playerOverlay.keepScreenOn = true
            }
        } catch (_: Exception) {}
        scheduleHideControls()
    }

    private fun seekBy(deltaMs: Long) {
        val mp = vlcPlayer ?: return
        try {
            val dur = mp.length.coerceAtLeast(1L)
            mp.time = (mp.time + deltaMs).coerceIn(0L, dur)
        } catch (_: Exception) {}
    }

    private fun cycleEnhance() {
        val modes = EnhanceMode.values()
        enhanceMode = modes[(enhanceMode.ordinal + 1) % modes.size]
        prefs.edit().putString("default_enhance", enhanceMode.name).apply()
        applyEnhanceMode()
        showHud("✨ Enhance: ${enhanceMode.label}")
        hideHudDelayed()
    }

    private fun applyEnhanceMode() {
        if (::pEnhanceBtn.isInitialized) {
            val c = when (enhanceMode) {
                EnhanceMode.NORMAL -> Color.WHITE
                EnhanceMode.VIVID -> Color.parseColor("#38BDF8")
                EnhanceMode.NIGHT -> Color.parseColor("#FBBF24")
            }
            pEnhanceBtn.updateIcon(PlayerIconType.ENHANCE, c)
        }
        when (enhanceMode) {
            EnhanceMode.NORMAL -> enhanceTintView.setBackgroundColor(Color.TRANSPARENT)
            EnhanceMode.VIVID -> enhanceTintView.setBackgroundColor(Color.argb(18, 56, 189, 248))
            EnhanceMode.NIGHT -> enhanceTintView.setBackgroundColor(Color.argb(72, 255, 145, 45))
        }
    }

    private fun cycleBoost() {
        vlcBoostVolume = when (vlcBoostVolume) {
            100 -> 150
            150 -> 200
            else -> 100
        }
        pBoostBtn.text = "${vlcBoostVolume}%"
        try { vlcPlayer?.volume = vlcBoostVolume } catch (_: Exception) {}
        showHud("🔊 Volume Boost: ${vlcBoostVolume}%")
        hideHudDelayed()
    }

    private fun cycleSpeed() {
        val speeds = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val idx = speeds.indexOfFirst { abs(it - playbackSpeed) < 0.05f }
        playbackSpeed = speeds[(idx + 1) % speeds.size]
        try { vlcPlayer?.rate = playbackSpeed } catch (_: Exception) {}
        pSpeedBtn.text = "${playbackSpeed}x"
        showHud("⏩ Speed: ${playbackSpeed}x")
        hideHudDelayed()
    }

    private fun cycleAspect() {
        resetVideoZoom()
        val modes = AspectMode.values()
        aspectMode = modes[(aspectMode.ordinal + 1) % modes.size]
        pAspectBtn.text = aspectMode.label
        applyAspectMode()
        showHud("Aspect: ${aspectMode.label}")
        hideHudDelayed()
    }

    private fun applyAspectMode() {
        val mp = vlcPlayer ?: return
        mp.videoScale = when (aspectMode) {
            AspectMode.FIT -> VlcMediaPlayer.ScaleType.SURFACE_BEST_FIT
            AspectMode.CROP -> VlcMediaPlayer.ScaleType.SURFACE_FIT_SCREEN  // True crop-to-fill (preserves aspect!)
            AspectMode.FILL -> VlcMediaPlayer.ScaleType.SURFACE_FILL        // Stretch to fill entire screen
            AspectMode.WIDE_16_9 -> VlcMediaPlayer.ScaleType.SURFACE_16_9
            AspectMode.CLASSIC_4_3 -> VlcMediaPlayer.ScaleType.SURFACE_4_3
        }
        if (::pAspectBtn.isInitialized) pAspectBtn.text = aspectMode.label
    }

    private fun toggleRotation() {
        val toPortrait = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (toPortrait) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        showHud(if (toPortrait) "📱 Portrait Mode" else "📺 Landscape Mode")
        hideHudDelayed(700)
    }

    private fun toggleLock(lock: Boolean) {
        isControlsLocked = lock
        controlsOverlay.visibility = if (lock) View.GONE else View.VISIBLE
        if (::zoomResetBtn.isInitialized) {
            zoomResetBtn.visibility = if (!lock && videoZoom > 1.04f) View.VISIBLE else View.GONE
        }
        if (::pLockBtn.isInitialized) {
            pLockBtn.updateIcon(if (lock) PlayerIconType.LOCK else PlayerIconType.UNLOCK, if (lock) ThemeManager.accentColor else Color.WHITE)
        }
        unlockOnlyBtn.visibility = if (lock) View.VISIBLE else View.GONE
        if (lock) applyImmersiveFullscreen(true)
        showHud(if (lock) "Screen Locked" else "Screen Unlocked")
        hideHudDelayed()
    }

    private fun enterPipNow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
            } catch (_: Exception) {
                Toast.makeText(this, "PiP not supported on this device", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setControlsVisible(show: Boolean) {
        isControlsVisible = show
        controlsOverlay.visibility = if (show && !isControlsLocked) View.VISIBLE else View.GONE
        if (isPlayerOpen && !isInPip) {
            applyImmersiveFullscreen(true)
        }
        if (show) scheduleHideControls()
    }

    private fun scheduleHideControls() {
        uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.postDelayed(hideControlsRunnable, 3500)
    }

    private fun formatTime(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.US, "%d:%02d", m, sec)
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val mb = bytes / (1024.0 * 1024.0)
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }
}
