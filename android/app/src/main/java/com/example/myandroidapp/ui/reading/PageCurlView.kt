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
        // 当前页剩余区域（未被翻起的部分）
        val p = Path()
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val foldX = foldX()
        if (dragFromRight) {
            p.moveTo(0f, 0f)
            p.lineTo(foldX, 0f)
            p.lineTo(foldX, h)
            p.lineTo(0f, h)
        } else {
            p.moveTo(foldX, 0f)
            p.lineTo(w, 0f)
            p.lineTo(w, h)
            p.lineTo(foldX, h)
        }
        p.close()
        return p
    }

    private fun foldX(): Float {
        val w = widthPx.toFloat().coerceAtLeast(1f)
        return touch.x.coerceIn(0f, w)
    }

    private fun foldWidth(): Float {
        val w = widthPx.toFloat()
        val fx = foldX()
        return if (dragFromRight) (w - fx).coerceAtLeast(0f) else fx.coerceAtLeast(0f)
    }

    private fun calcPoints() {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        touch.x = touch.x.coerceIn(-w * 0.1f, w * 1.1f)
        touch.y = touch.y.coerceIn(0f, h)
        corner.set(if (dragFromRight) w else 0f, h)
    }

    private fun foldPath(): Path {
        val p = Path()
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val fx = foldX()
        val fw = foldWidth()
        if (fw <= 0f) return p
        if (dragFromRight) p.addRect(fx, 0f, (fx + fw).coerceAtMost(w), h, Path.Direction.CW)
        else p.addRect((fx - fw).coerceAtLeast(0f), 0f, fx, h, Path.Direction.CW)
        return p
    }

    private fun drawShadowOnNext(canvas: Canvas) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val fx = foldX()
        val fw = foldWidth()
        if (fw <= 1f) return
        val shadowW = min(48f, fw * 0.35f)
        val shader = if (dragFromRight) {
            LinearGradient(fx, 0f, fx + shadowW, 0f,
                intArrayOf(Color.argb(90, 0, 0, 0), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(fx, 0f, fx - shadowW, 0f,
                intArrayOf(Color.argb(90, 0, 0, 0), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
        }
        shadowPaint.shader = shader
        if (dragFromRight) canvas.drawRect(fx, 0f, (fx + shadowW).coerceAtMost(w), h, shadowPaint)
        else canvas.drawRect((fx - shadowW).coerceAtLeast(0f), 0f, fx, h, shadowPaint)
        shadowPaint.shader = null
    }

    private fun drawEdgeShadow(canvas: Canvas) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val fx = foldX()
        val fw = foldWidth()
        if (fw <= 1f) return
        val edgeW = min(24f, fw * 0.2f)
        val shader = if (dragFromRight) {
            LinearGradient(fx - edgeW, 0f, fx, 0f,
                intArrayOf(Color.TRANSPARENT, Color.argb(40, 0, 0, 0)),
                null, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(fx, 0f, fx + edgeW, 0f,
                intArrayOf(Color.argb(40, 0, 0, 0), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP)
        }
        shadowPaint.shader = shader
        if (dragFromRight) canvas.drawRect((fx - edgeW).coerceAtLeast(0f), 0f, fx, h, shadowPaint)
        else canvas.drawRect(fx, 0f, (fx + edgeW).coerceAtMost(w), h, shadowPaint)
        shadowPaint.shader = null
    }

    private fun drawBackPage(canvas: Canvas, cur: Bitmap) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val fx = foldX()
        val fw = foldWidth()
        if (fw <= 1f) return

        val left: Float
        val right: Float
        if (dragFromRight) {
            left = fx
            right = (fx + fw).coerceAtMost(w)
        } else {
            left = (fx - fw).coerceAtLeast(0f)
            right = fx
        }

        canvas.save()
        canvas.clipRect(left, 0f, right, h)
        canvas.drawColor(bgColor)

        // mirrored current page content
        val matrix = Matrix()
        matrix.postScale(-1f, 1f, fx, h / 2f)
        if (dragFromRight) {
            matrix.postTranslate((right - left), 0f)
        } else {
            matrix.postTranslate(-(right - left), 0f)
        }
        backPaint.isFilterBitmap = true
        canvas.drawBitmap(cur, matrix, backPaint)

        val shader = if (dragFromRight) {
            LinearGradient(left, 0f, right, 0f,
                intArrayOf(Color.argb(30, 0, 0, 0), Color.argb(8, 0, 0, 0)),
                null, Shader.TileMode.CLAMP)
        } else {
            LinearGradient(right, 0f, left, 0f,
                intArrayOf(Color.argb(30, 0, 0, 0), Color.argb(8, 0, 0, 0)),
                null, Shader.TileMode.CLAMP)
        }
        shadowPaint.shader = shader
        canvas.drawRect(left, 0f, right, h, shadowPaint)
        shadowPaint.shader = null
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
