package com.example.myandroidapp.ui.reading

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 简易仿真翻页 View（贝塞尔曲线 + 裁剪 + 阴影）
 * 支持触摸拖拽翻页，也可通过外部调用 nextPage/prevPage。
 */
class PageCurlView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    interface PageProvider {
        fun pageCount(): Int
        fun drawPage(canvas: Canvas, index: Int, width: Int, height: Int)
        fun onPageChanged(index: Int)
    }

    var onReachEnd: (() -> Unit)? = null
    var onReachStart: (() -> Unit)? = null

    var provider: PageProvider? = null
        set(value) {
            val changed = field !== value
            field = value
            if (changed) {
                currentIndex = 0
                invalidateCache()
                invalidate()
            }
        }

    var currentIndex: Int = 0
        set(value) {
            val maxIdx = ((provider?.pageCount() ?: 1) - 1).coerceAtLeast(0)
            field = value.coerceIn(0, maxIdx)
            invalidate()
        }

    var bgColor: Int = Color.parseColor("#F7F4EC")
        set(value) { field = value; invalidateCache(); invalidate() }

    private var widthPx = 0
    private var heightPx = 0

    // touch/animation state
    private val touch = PointF()
    private val corner = PointF() // dragging corner
    private val middle = PointF()
    private val bezierStart1 = PointF()
    private val bezierControl1 = PointF()
    private val bezierVertex1 = PointF()
    private val bezierEnd1 = PointF()
    private val bezierStart2 = PointF()
    private val bezierControl2 = PointF()
    private val bezierVertex2 = PointF()
    private val bezierEnd2 = PointF()

    private var dragging = false
    private var dragFromRight = true
    private var animating = false
    private var animToNext = false
    private var animStart = PointF()
    private var animEnd = PointF()
    private var animStartMs = 0L
    private val animDuration = 450L

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val backContentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val foldShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var backBuffer: Bitmap? = null
    private var backCanvas: Canvas? = null

    private var currentBitmap: Bitmap? = null
    private var nextBitmap: Bitmap? = null
    private var prevBitmap: Bitmap? = null
    private var cachedIndex = -1

    fun invalidateCache() {
        cachedIndex = -1
        currentBitmap?.recycle(); currentBitmap = null
        nextBitmap?.recycle(); nextBitmap = null
        prevBitmap?.recycle(); prevBitmap = null
    }

    fun setPage(index: Int, notify: Boolean = false) {
        currentIndex = index
        cachedIndex = -1
        if (notify) provider?.onPageChanged(currentIndex)
        invalidate()
    }

    fun nextPage(animated: Boolean = true) {
        val p = provider ?: return
        if (currentIndex >= p.pageCount() - 1) { onReachEnd?.invoke(); return }
        if (animated) startAnim(toNext = true) else { currentIndex++; cachedIndex = -1; provider?.onPageChanged(currentIndex); invalidate() }
    }

    fun prevPage(animated: Boolean = true) {
        if (currentIndex <= 0) { onReachStart?.invoke(); return }
        if (animated) startAnim(toNext = false) else { currentIndex--; cachedIndex = -1; provider?.onPageChanged(currentIndex); invalidate() }
    }

    private fun startAnim(toNext: Boolean) {
        animToNext = toNext
        dragFromRight = toNext
        animating = true
        dragging = false
        if (toNext) {
            corner.set(widthPx.toFloat(), heightPx.toFloat())
            animStart.set(widthPx * 0.98f, heightPx * 0.65f)
            animEnd.set(-widthPx * 0.25f, heightPx * 0.65f)
        } else {
            corner.set(0f, heightPx.toFloat())
            animStart.set(widthPx * 0.02f, heightPx * 0.65f)
            animEnd.set(widthPx * 1.25f, heightPx * 0.65f)
        }
        touch.set(animStart)
        animStartMs = System.currentTimeMillis()
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        widthPx = w; heightPx = h
        invalidateCache()
        backBuffer?.recycle()
        backBuffer = if (w > 0 && h > 0) Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) else null
        backCanvas = backBuffer?.let { Canvas(it) }
    }

    private fun ensureBitmaps() {
        val p = provider ?: return
        if (widthPx <= 0 || heightPx <= 0) return
        if (cachedIndex == currentIndex && currentBitmap != null) return
        fun bmp(idx: Int): Bitmap {
            val b = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawColor(bgColor)
            if (idx in 0 until p.pageCount()) p.drawPage(c, idx, widthPx, heightPx)
            return b
        }
        currentBitmap?.recycle(); nextBitmap?.recycle(); prevBitmap?.recycle()
        currentBitmap = bmp(currentIndex)
        nextBitmap = if (currentIndex + 1 < p.pageCount()) bmp(currentIndex + 1) else null
        prevBitmap = if (currentIndex - 1 >= 0) bmp(currentIndex - 1) else null
        cachedIndex = currentIndex
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureBitmaps()
        val cur = currentBitmap ?: run { canvas.drawColor(bgColor); return }

        if (animating) {
            val t = ((System.currentTimeMillis() - animStartMs).toFloat() / animDuration).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            touch.x = animStart.x + (animEnd.x - animStart.x) * ease
            touch.y = animStart.y + (animEnd.y - animStart.y) * ease
            drawCurl(canvas, cur)
            if (t >= 1f) {
                animating = false
                if (animToNext) currentIndex++ else currentIndex--
                cachedIndex = -1
                provider?.onPageChanged(currentIndex)
            } else {
                postInvalidateOnAnimation()
            }
            return
        }

        if (dragging) {
            drawCurl(canvas, cur)
        } else {
            canvas.drawBitmap(cur, 0f, 0f, null)
        }
    }

    private fun drawCurl(canvas: Canvas, cur: Bitmap) {
        val next = if (dragFromRight) nextBitmap else prevBitmap
        val buf = backBuffer
        val bc = backCanvas
        val target = if (buf != null && bc != null) bc else canvas
        if (target === bc) target.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        // draw next page as background
        if (next != null) target.drawBitmap(next, 0f, 0f, null) else target.drawColor(bgColor)

        calcPoints()

        // shadow cast by curled page onto next page
        drawShadowOnNext(target)

        // draw current page clipped (remaining area)
        val path = buildCurrentPagePath()
        target.save()
        target.clipPath(path)
        target.drawBitmap(cur, 0f, 0f, null)
        // edge shadow on current page
        drawEdgeShadow(target)
        target.restore()

        // draw back of curled page
        drawBackPage(target, cur)

        if (target === bc && buf != null) {
            canvas.drawBitmap(buf, 0f, 0f, null)
        }
    }

    private fun buildCurrentPagePath(): Path {
        val path = Path()
        path.moveTo(0f, 0f)
        path.lineTo(0f, heightPx.toFloat())
        path.lineTo(if (dragFromRight) widthPx.toFloat() else 0f, heightPx.toFloat())
        if (dragFromRight) {
            path.lineTo(bezierStart1.x, bezierStart1.y)
            path.quadTo(bezierControl1.x, bezierControl1.y, bezierEnd1.x, bezierEnd1.y)
            path.lineTo(touch.x, touch.y)
            path.lineTo(bezierEnd2.x, bezierEnd2.y)
            path.quadTo(bezierControl2.x, bezierControl2.y, bezierStart2.x, bezierStart2.y)
            path.lineTo(widthPx.toFloat(), 0f)
        } else {
            path.lineTo(bezierStart1.x, bezierStart1.y)
            path.quadTo(bezierControl1.x, bezierControl1.y, bezierEnd1.x, bezierEnd1.y)
            path.lineTo(touch.x, touch.y)
            path.lineTo(bezierEnd2.x, bezierEnd2.y)
            path.quadTo(bezierControl2.x, bezierControl2.y, bezierStart2.x, bezierStart2.y)
            path.lineTo(0f, 0f)
        }
        path.close()
        return path
    }

    private fun calcPoints() {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        // clamp touch
        val minX = if (dragFromRight) -w * 0.5f else 0f
        val maxX = if (dragFromRight) w else w * 1.5f
        touch.x = touch.x.coerceIn(minX, maxX)
        touch.y = touch.y.coerceIn(h * 0.15f, h)

        corner.set(if (dragFromRight) w else 0f, h)
        middle.x = (touch.x + corner.x) / 2f
        middle.y = (touch.y + corner.y) / 2f

        bezierControl1.set(middle.x, corner.y)
        val dx = (corner.x - middle.x).let { if (abs(it) < 0.01f) if (dragFromRight) -0.01f else 0.01f else it }
        bezierStart1.x = bezierControl1.x - (corner.y - middle.y) * (corner.y - middle.y) / dx
        bezierStart1.y = corner.y

        bezierControl2.set(corner.x, middle.y)
        val dy = (corner.y - middle.y).let { if (abs(it) < 0.01f) 0.01f else it }
        bezierStart2.x = corner.x
        bezierStart2.y = middle.y - (corner.x - middle.x) * (corner.x - middle.x) / dy

        // keep start points inside bounds and recompute controls proportionally
        if (dragFromRight) {
            if (bezierStart1.x < 0f) {
                bezierStart1.x = w - (w - bezierStart1.x).let { w } // clamp
                bezierStart1.x = 0f
            }
        } else {
            if (bezierStart1.x > w) bezierStart1.x = w
        }
        if (bezierStart2.y < 0f) {
            bezierStart2.y = 0f
        }

        val f1 = abs(corner.x - middle.x) * abs(corner.x - middle.x) / ((abs(corner.x - middle.x) * abs(corner.x - middle.x)) + (bezierStart1.x - middle.x).let { it * it }.coerceAtLeast(0.01f))
        bezierEnd1.set(
            middle.x + (bezierStart1.x - middle.x) * 0.6f,
            middle.y + (corner.y - middle.y) * 0.3f
        )
        bezierEnd2.set(
            middle.x + (corner.x - middle.x) * 0.3f,
            middle.y + (bezierStart2.y - middle.y) * 0.6f
        )
        bezierVertex1.set(
            (bezierStart1.x + 2 * bezierControl1.x + bezierEnd1.x) / 4f,
            (2 * bezierControl1.y + bezierStart1.y + bezierEnd1.y) / 4f
        )
        bezierVertex2.set(
            (2 * bezierControl2.x + bezierStart2.x + bezierEnd2.x) / 4f,
            (bezierStart2.y + 2 * bezierControl2.y + bezierEnd2.y) / 4f
        )
    }

    private fun foldPath(): Path {
        val p = Path()
        p.moveTo(bezierStart1.x, bezierStart1.y)
        p.quadTo(bezierControl1.x, bezierControl1.y, bezierEnd1.x, bezierEnd1.y)
        p.lineTo(touch.x, touch.y)
        p.lineTo(bezierEnd2.x, bezierEnd2.y)
        p.quadTo(bezierControl2.x, bezierControl2.y, bezierStart2.x, bezierStart2.y)
        // close along bottom-right/left edge
        p.lineTo(corner.x, corner.y)
        p.close()
        return p
    }

    private fun drawShadowOnNext(canvas: Canvas) {
        val p = foldPath()
        canvas.save()
        canvas.clipPath(p)
        val dx = corner.x - touch.x
        val dy = corner.y - touch.y
        val dist = max(1f, hypot(dx, dy))
        val shadowW = min(80f, dist / 2.2f)
        val left = min(bezierStart1.x, min(bezierStart2.x, touch.x)) - shadowW
        val right = max(bezierStart1.x, max(bezierStart2.x, touch.x)) + shadowW
        val top = min(bezierStart1.y, min(bezierStart2.y, touch.y)) - shadowW
        val bottom = max(bezierStart1.y, max(bezierStart2.y, touch.y)) + shadowW
        val shader = if (dragFromRight) {
            LinearGradient(right, bottom, left, top,
                intArrayOf(Color.argb(80, 0, 0, 0), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(left, bottom, right, top,
                intArrayOf(Color.argb(80, 0, 0, 0), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
        }
        foldShadowPaint.shader = shader
        canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), foldShadowPaint)
        foldShadowPaint.shader = null
        canvas.restore()
    }

    private fun drawEdgeShadow(canvas: Canvas) {
        val p = foldPath()
        canvas.save()
        canvas.clipPath(p)
        val dx = (corner.x - touch.x)
        val dy = (corner.y - touch.y)
        val dist = max(1f, hypot(dx, dy))
        val shadowWidth = min(50f, dist / 3f)
        // shadow along fold line (bezierStart1 -> bezierStart2)
        val angle = Math.atan2((bezierStart2.y - bezierStart1.y).toDouble(), (bezierStart2.x - bezierStart1.x).toDouble())
        val nx = (-Math.sin(angle)).toFloat()
        val ny = (Math.cos(angle)).toFloat()
        val midFx = (bezierStart1.x + bezierStart2.x) / 2f
        val midFy = (bezierStart1.y + bezierStart2.y) / 2f
        val toTouchX = touch.x - midFx
        val toTouchY = touch.y - midFy
        val sign = if (nx * toTouchX + ny * toTouchY > 0) -1f else 1f
        val colors = intArrayOf(Color.TRANSPARENT, Color.argb(70, 0, 0, 0), Color.argb(20, 0, 0, 0))
        val shader = LinearGradient(
            midFx, midFy,
            midFx + nx * shadowWidth * sign, midFy + ny * shadowWidth * sign,
            colors, floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP
        )
        shadowPaint.shader = shader
        canvas.drawPath(p, shadowPaint)
        shadowPaint.shader = null
        canvas.restore()
    }

    private fun drawBackPage(canvas: Canvas, cur: Bitmap) {
        val p = foldPath()
        canvas.save()
        canvas.clipPath(p)

        // Fill back paper color
        canvas.drawColor(Color.parseColor("#F3EEE3"))

        // Draw mirrored current page content onto the back side
        val matrix = Matrix()
        val ptsSrc = floatArrayOf(corner.x, corner.y, touch.x, touch.y, bezierStart2.x, bezierStart2.y)
        val ptsDst = floatArrayOf(corner.x, corner.y, touch.x, touch.y,
            bezierStart2.x + (corner.x - bezierStart2.x) * 0.95f,
            bezierStart2.y + (corner.y - bezierStart2.y) * 0.05f
        )
        // Mirror around fold axis (bezierStart1-bezierStart2)
        val ax = bezierStart2.x - bezierStart1.x
        val ay = bezierStart2.y - bezierStart1.y
        val len2 = (ax * ax + ay * ay).coerceAtLeast(0.01f)
        // Reflection matrix across line through bezierStart1 with direction (ax,ay)
        val a = ax * ax - ay * ay
        val b = 2f * ax * ay
        val m = Matrix()
        val values = floatArrayOf(
            a / len2, b / len2, 0f,
            b / len2, -a / len2, 0f,
            0f, 0f, 1f
        )
        m.setValues(values)
        // translate so reflection is around bezierStart1
        val pre = Matrix()
        pre.setTranslate(-bezierStart1.x, -bezierStart1.y)
        val post = Matrix()
        post.setTranslate(bezierStart1.x, bezierStart1.y)
        matrix.setConcat(post, m)
        matrix.preConcat(pre)

        canvas.save()
        canvas.concat(matrix)
        backContentPaint.alpha = 90
        canvas.drawBitmap(cur, 0f, 0f, backContentPaint)
        backContentPaint.alpha = 255
        canvas.restore()

        // back-side shading
        backPaint.shader = LinearGradient(
            touch.x, touch.y, corner.x, corner.y,
            intArrayOf(Color.argb(55, 0, 0, 0), Color.argb(10, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawPath(p, backPaint)
        backPaint.shader = null

        // light edge highlight
        backPaint.shader = LinearGradient(
            (bezierStart1.x + bezierStart2.x) / 2f, (bezierStart1.y + bezierStart2.y) / 2f,
            touch.x, touch.y,
            intArrayOf(Color.argb(40, 255, 255, 255), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(p, backPaint)
        backPaint.shader = null

        canvas.restore()
    }

    private var downX = 0f
    private var downY = 0f
    var onCenterTap: (() -> Unit)? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (animating) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                downX = event.x
                downY = event.y
                dragFromRight = event.x > widthPx * 0.5f
                // if no next/prev page available, hand off
                if (dragFromRight && currentIndex >= (provider?.pageCount() ?: 1) - 1) { dragging = false; onReachEnd?.invoke(); return true }
                if (!dragFromRight && currentIndex <= 0) { dragging = false; onReachStart?.invoke(); return true }
                corner.set(if (dragFromRight) widthPx.toFloat() else 0f, heightPx.toFloat())
                touch.set(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                // 贴近单页翻页手感：限制纵向卷曲幅度，避免角落撕页感过强
                val clampedY = (corner.y - (corner.y - event.y).coerceIn(0f, heightPx * 0.35f)).coerceIn(heightPx * 0.45f, heightPx.toFloat())
                touch.set(event.x, clampedY)
                // only start visible curl after small movement
                if (kotlin.math.abs(event.x - downX) > 8f || kotlin.math.abs(event.y - downY) > 8f) {
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return false
                dragging = false
                val dx = event.x - downX
                val dy = event.y - downY
                val isTap = kotlin.math.abs(dx) < 12f && kotlin.math.abs(dy) < 12f
                if (isTap) {
                    val x = event.x
                    when {
                        x < widthPx * 0.33f -> prevPage(true)
                        x > widthPx * 0.67f -> nextPage(true)
                        else -> onCenterTap?.invoke()
                    }
                    return true
                }
                val shouldTurn = if (dragFromRight) (event.x < widthPx * 0.6f) else (event.x > widthPx * 0.4f)
                if (shouldTurn) {
                    startAnim(toNext = dragFromRight)
                } else {
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
