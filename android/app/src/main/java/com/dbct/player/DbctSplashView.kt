package com.dbct.player

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import kotlin.math.sin

class DbctSplashView(
    context: Context,
    private val appName: String = "DBCT PLAYER PRO",
    private val statusText: String = "Optimizing 4K/8K video engine...",
    private val iconResId: Int = R.mipmap.ic_launcher
) : View(context) {

    private val startMs = SystemClock.uptimeMillis()
    private val minMs = 1850L
    private val fadeMs = 340L
    private var closing = false
    private var closeStartMs = 0L
    private var removed = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpRect = RectF()
    private val tmpPath = Path()
    private val logoBmp: Bitmap? = try { BitmapFactory.decodeResource(resources, iconResId) } catch (_: Throwable) { null }

    private fun easeOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        val inv = 1f - c
        return 1f - inv * inv * inv
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN && !closing) {
            closing = true
            closeStartMs = SystemClock.uptimeMillis()
            invalidate()
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val now = SystemClock.uptimeMillis()
        val elapsed = (now - startMs) / 1000f
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f - h * 0.08f
        if (!closing && (now - startMs) >= minMs) {
            closing = true
            closeStartMs = now
        }
        var fadeAlpha = 1f
        if (closing) {
            val ft = (now - closeStartMs) / fadeMs.toFloat()
            if (ft >= 1f) {
                if (!removed) {
                    removed = true
                    post { (parent as? ViewGroup)?.removeView(this) }
                }
                return
            }
            fadeAlpha = (1f - ft).coerceAtLeast(0f)
        }

        paint.shader = null
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#040507")
        c.drawRect(0f, 0f, w, h, paint)

        val save = c.saveLayerAlpha(0f, 0f, w, h, (255 * fadeAlpha).toInt())
        val dp = resources.displayMetrics.density
        val pulse = 0.22f + 0.06f * sin(elapsed * 3.5f)
        paint.shader = RadialGradient(
            cx, cy, 170f * dp,
            intArrayOf(
                Color.argb((255 * pulse).toInt(), 16, 185, 129),
                Color.argb((100 * pulse).toInt(), 6, 182, 212),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        val ringR = 64f * dp
        tmpRect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * dp
        paint.color = Color.argb(26, 255, 255, 255)
        c.drawOval(tmpRect, paint)

        paint.strokeWidth = 3.2f * dp
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.parseColor("#10B981")
        c.drawArc(tmpRect, (elapsed * 215f) % 360f, 110f, false, paint)

        val outerR = 76f * dp
        tmpRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        paint.strokeWidth = 1.6f * dp
        paint.color = Color.argb(130, 34, 211, 238)
        c.drawArc(tmpRect, (-elapsed * 135f) % 360f, 75f, false, paint)

        val sc = easeOut(elapsed / 0.65f)
        val lSz = 88f * dp * (0.80f + 0.20f * sc)
        tmpRect.set(cx - lSz / 2f, cy - lSz / 2f, cx + lSz / 2f, cy + lSz / 2f)
        if (logoBmp != null) {
            val ls = c.save()
            tmpPath.reset()
            tmpPath.addRoundRect(tmpRect, 20f * dp, 20f * dp, Path.Direction.CW)
            c.clipPath(tmpPath)
            c.drawBitmap(logoBmp, null, tmpRect, paint)
            c.restoreToCount(ls)
        }

        val textT = easeOut((elapsed - 0.16f) / 0.55f)
        val yOff = (1f - textT) * 12f * dp
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.alpha = (255 * textT).toInt()
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.letterSpacing = 0.22f
        paint.textSize = 30f * dp
        paint.color = Color.parseColor("#FAFAFA")
        c.drawText("DBCT LIVE", cx, cy + 112f * dp + yOff, paint)

        paint.letterSpacing = 0.16f
        paint.textSize = 12f * dp
        paint.color = Color.parseColor("#34D399")
        c.drawText(appName, cx, cy + 138f * dp + yOff, paint)

        paint.letterSpacing = 0.14f
        paint.textSize = 9.5f * dp
        paint.color = Color.parseColor("#71717A")
        c.drawText("OFFICIAL APP BY DBCT LIVE", cx, cy + 158f * dp + yOff, paint)
        paint.letterSpacing = 0f
        paint.alpha = 255

        val barW = minOf(w - 72f * dp, 300f * dp)
        val barX = cx - barW / 2f
        val barY = h - 76f * dp
        val prog = if (closing) 1f else easeOut(elapsed / (minMs / 1000f))
        tmpRect.set(barX, barY, barX + barW, barY + 3.5f * dp)
        paint.color = Color.argb(28, 255, 255, 255)
        c.drawRoundRect(tmpRect, 2f * dp, 2f * dp, paint)
        tmpRect.set(barX, barY, barX + maxOf(8f * dp, barW * prog), barY + 3.5f * dp)
        paint.shader = LinearGradient(barX, 0f, barX + barW, 0f,
            Color.parseColor("#10B981"), Color.parseColor("#22D3EE"), Shader.TileMode.CLAMP)
        c.drawRoundRect(tmpRect, 2f * dp, 2f * dp, paint)
        paint.shader = null

        paint.textSize = 11f * dp
        paint.color = Color.parseColor("#A1A1AA")
        c.drawText(statusText, cx, barY + 22f * dp, paint)
        paint.textSize = 9.5f * dp
        paint.color = Color.argb(120, 161, 161, 170)
        c.drawText("Tap to skip", cx, h - 26f * dp, paint)

        c.restoreToCount(save)
        postInvalidateOnAnimation()
    }
}
