package com.example.myandroidapp.ui.reading

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 仿真翻页 View（整页位图 + 折痕反射 + 圆柱弧度 + 窄阴影）
 * 保持与 NovelReaderScreen 现有接入 API 兼容。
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
    var onCenterTap: (() -> Unit)? = null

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

    private var currentBitmap: Bitmap? = null
    private var nextBitmap: Bitmap? = null
    private var prevBitmap: Bitmap? = null
    private var cachedIndex = -1

    // touch / animation
    private var dragging = false
    private var dragFromRight = true
    private var animating = false
    private var animStartMs = 0L
    private val animDuration = 420L
    private var animFromX = 0f
    private var animToX = 0f
    private var animFromY = 0f
    private var animToY = 0f
    private var animToNext = true

    private val touch = PointF()
    private val corner = PointF()

    // geometry
    private var foldAx = 0f
    private var foldAy = 0f
    private var foldBx = 0f
    private var foldBy = 0f
    private var foldMx = 0f
    private var foldMy = 0f
    private val foldPath = Path()
    private val frontPath = Path()
    private val backPath = Path()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = Color.argb(70, 255, 255, 255)
    }

    private var velocityTracker: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var moved = false

    fun setPage(index: Int, notify: Boolean = true) {
        val maxIdx = ((provider?.pageCount() ?: 1) - 1).coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        if (currentIndex != clamped) {
            currentIndex = clamped
            cachedIndex = -1
            if (notify) provider?.onPageChanged(currentIndex)
        }
        invalidate()
    }

    fun nextPage(animated: Boolean = true) {
        val p = provider ?: return
        if (currentIndex >= p.pageCount() - 1) { onReachEnd?.invoke(); return }
        if (animated) startAnim(toNext = true) else { currentIndex++; cachedIndex = -1; provider?.onPageChanged(currentIndex); invalidate() }
    }

    fun prevPage(animated: Boolean = true) {
        val p = provider ?: return
        if (currentIndex <= 0) { onReachStart?.invoke(); return }
        if (animated) startAnim(toNext = false) else { currentIndex--; cachedIndex = -1; provider?.onPageChanged(currentIndex); invalidate() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        widthPx = w; heightPx = h
        invalidateCache()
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
        nextBitmap = if (currentIndex < p.pageCount() - 1) bmp(currentIndex + 1) else null
        prevBitmap = if (currentIndex > 0) bmp(currentIndex - 1) else null
        cachedIndex = currentIndex
    }

    private fun invalidateCache() {
        cachedIndex = -1
        currentBitmap?.recycle(); currentBitmap = null
        nextBitmap?.recycle(); nextBitmap = null
        prevBitmap?.recycle(); prevBitmap = null
    }

    private fun startAnim(toNext: Boolean) {
        if (animating) return
        val w = widthPx.toFloat(); val h = heightPx.toFloat()
        animToNext = toNext
        dragFromRight = toNext
        corner.set(if (toNext) w else 0f, h)
        animFromX = if (toNext) w - 2f else 2f
        animFromY = h * 0.72f
        animToX = if (toNext) -w * 0.15f else w * 1.15f
        animToY = h * 0.72f
        touch.set(animFromX, animFromY)
        animStartMs = System.currentTimeMillis()
        animating = true
        dragging = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureBitmaps()
        val cur = currentBitmap ?: run { canvas.drawColor(bgColor); return }

        if (animating) {
            val t = ((System.currentTimeMillis() - animStartMs).toFloat() / animDuration).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t) * (1f - t)
            touch.x = animFromX + (animToX - animFromX) * ease
            touch.y = animFromY + (animToY - animFromY) * ease
            drawTurn(canvas, cur)
            if (t < 1f) {
                postInvalidateOnAnimation()
            } else {
                animating = false
                if (animToNext) currentIndex++ else currentIndex--
                cachedIndex = -1
                provider?.onPageChanged(currentIndex)
                invalidate()
            }
            return
        }

        if (dragging && moved) {
            drawTurn(canvas, cur)
        } else {
            canvas.drawBitmap(cur, 0f, 0f, bitmapPaint)
        }
    }

    private fun drawTurn(canvas: Canvas, cur: Bitmap) {
        val next = if (dragFromRight) nextBitmap else prevBitmap
        // 底层
        if (next != null) canvas.drawBitmap(next, 0f, 0f, bitmapPaint) else canvas.drawColor(bgColor)

        calcFoldGeometry()
        if (!foldValid()) {
            canvas.drawBitmap(cur, 0f, 0f, bitmapPaint)
            return
        }

        buildPaths()

        // 底层阴影（折痕附近）
        drawUnderShadow(canvas)

        // 翻起背面
        canvas.save()
        canvas.clipPath(backPath)
        drawBackFace(canvas, cur)
        canvas.restore()

        // 正面剩余部分
        canvas.save()
        canvas.clipPath(frontPath)
        canvas.drawBitmap(cur, 0f, 0f, bitmapPaint)
        canvas.restore()

        // 折痕高光
        canvas.drawLine(foldBx, foldBy, foldAx, foldAy, linePaint)
    }

    private fun calcFoldGeometry() {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        corner.set(if (dragFromRight) w else 0f, h)
        val minX = if (dragFromRight) 0f else 0f
        val maxX = w
        touch.x = touch.x.coerceIn(minX, maxX)
        touch.y = touch.y.coerceIn(h * 0.35f, h)

        foldAx = touch.x
        foldAy = touch.y
        foldMx = (foldAx + corner.x) / 2f
        foldMy = (foldAy + corner.y) / 2f

        // 与顶边 y=0 的交点（基于 corner->touch 的垂直平分线）
        val dx = corner.x - foldAx
        val dy = corner.y - foldAy
        if (abs(dy) < 0.001f) {
            foldBx = foldMx
            foldBy = 0f
        } else {
            val t = (corner.y - foldMy) / dy
            foldBx = foldMx + dx * t
            foldBy = 0f
            // 防止折痕点跑太远，限制后再做轻微弧度偏移
            foldBx = foldBx.coerceIn(-w * 0.25f, w * 1.25f)
        }

        // 轻微圆柱弧度：将折痕中点向触摸点方向偏移（通过 path 控制点实现）
    }

    private fun foldValid(): Boolean {
        val w = widthPx.toFloat()
        val foldWidth = if (dragFromRight) (w - foldAx) else foldAx
        return foldWidth > 4f && foldWidth < w * 1.2f
    }

    private fun buildPaths() {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()

        // 曲线控制点（轻微卷曲）
        val cx = (foldBx + foldAx) / 2f
        val cy = (foldBy + foldAy) / 2f
        val bulge = ((if (dragFromRight) (corner.x - foldAx) else (foldAx - corner.x)) * 0.08f).coerceIn(0f, w * 0.06f)
        val ctrlX = if (dragFromRight) (cx - bulge) else (cx + bulge)
        val ctrlY = cy

        backPath.reset()
        frontPath.reset()

        if (dragFromRight) {
            // 背面：折痕右侧到右下角
            backPath.moveTo(foldBx, foldBy)
            backPath.quadTo(ctrlX, ctrlY, foldAx, foldAy)
            backPath.lineTo(w, h)
            backPath.lineTo(w, 0f)
            backPath.close()

            // 正面剩余：左侧到折痕
            frontPath.moveTo(0f, 0f)
            frontPath.lineTo(foldBx, foldBy)
            frontPath.quadTo(ctrlX, ctrlY, foldAx, foldAy)
            frontPath.lineTo(0f, h)
            frontPath.close()
        } else {
            // 左侧翻页
            backPath.moveTo(foldBx, foldBy)
            backPath.quadTo(ctrlX, ctrlY, foldAx, foldAy)
            backPath.lineTo(0f, h)
            backPath.lineTo(0f, 0f)
            backPath.close()

            frontPath.moveTo(w, 0f)
            frontPath.lineTo(foldBx, foldBy)
            frontPath.quadTo(ctrlX, ctrlY, foldAx, foldAy)
            frontPath.lineTo(w, h)
            frontPath.close()
        }
    }

    private fun drawBackFace(canvas: Canvas, cur: Bitmap) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        // 背面底色
        canvas.drawColor(bgColor)

        // 关于折痕线做 1:1 反射（避免横向压缩）
        val dx = foldAx - foldBx
        val dy = foldAy - foldBy
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len // 法向
        val ny = dx / len

        // 反射矩阵：P' = P - 2*((P-M)·n)*n
        // 用 Canvas matrix 组合：平移到折痕点 -> 旋转到折痕坐标系 -> scale(-1,1) -> 反旋转 -> 反平移
        val angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val matrix = Matrix()
        matrix.postTranslate(-foldBx, -foldBy)
        matrix.postRotate(-angle)
        matrix.postScale(-1f, 1f)
        matrix.postRotate(angle)
        matrix.postTranslate(foldBx, foldBy)

        // 轻微圆柱偏移：让背面更贴近卷曲（不改变比例）
        val foldWidth = if (dragFromRight) (w - foldAx).coerceAtLeast(0f) else foldAx.coerceAtLeast(0f)
        val shift = min(foldWidth * 0.08f, w * 0.03f)
        if (dragFromRight) matrix.postTranslate(shift * nx, shift * ny) else matrix.postTranslate(-shift * nx, -shift * ny)

        canvas.drawBitmap(cur, matrix, bitmapPaint)

        // 背面轻微暗化
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 0, 0, 0) }
        canvas.drawPath(backPath, dark)
    }

    private fun drawUnderShadow(canvas: Canvas) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val foldWidth = if (dragFromRight) (w - foldAx).coerceAtLeast(0f) else foldAx.coerceAtLeast(0f)
        if (foldWidth <= 1f) return
        val shadowW = min(36f, max(12f, foldWidth * 0.18f))

        val left: Float
        val right: Float
        val colors: IntArray
        if (dragFromRight) {
            // 阴影落在下一页（折痕左侧）
            val x = ((foldBx + foldAx) / 2f).coerceIn(0f, w)
            left = (x - shadowW).coerceAtLeast(0f)
            right = x.coerceAtMost(w)
            colors = intArrayOf(Color.TRANSPARENT, Color.argb(55, 0, 0, 0))
            shadowPaint.shader = LinearGradient(left, 0f, right, 0f, colors, null, Shader.TileMode.CLAMP)
        } else {
            val x = ((foldBx + foldAx) / 2f).coerceIn(0f, w)
            left = x.coerceAtLeast(0f)
            right = (x + shadowW).coerceAtMost(w)
            colors = intArrayOf(Color.argb(55, 0, 0, 0), Color.TRANSPARENT)
            shadowPaint.shader = LinearGradient(left, 0f, right, 0f, colors, null, Shader.TileMode.CLAMP)
        }

        canvas.save()
        // 只在底页可见区域画阴影
        val clip = Path()
        if (dragFromRight) {
            clip.addRect(0f, 0f, ((foldBx + foldAx) / 2f).coerceIn(0f, w), h, Path.Direction.CW)
        } else {
            clip.addRect(((foldBx + foldAx) / 2f).coerceIn(0f, w), 0f, w, h, Path.Direction.CW)
        }
        canvas.clipPath(clip)
        canvas.drawRect(left, 0f, right, h, shadowPaint)
        canvas.restore()
        shadowPaint.shader = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (animating) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain() else velocityTracker?.clear()
                velocityTracker?.addMovement(event)
                dragging = true
                moved = false
                downX = event.x
                downY = event.y
                dragFromRight = event.x > widthPx * 0.5f
                if (dragFromRight && currentIndex >= (provider?.pageCount() ?: 1) - 1) { dragging = false; onReachEnd?.invoke(); return true }
                if (!dragFromRight && currentIndex <= 0) { dragging = false; onReachStart?.invoke(); return true }
                corner.set(if (dragFromRight) widthPx.toFloat() else 0f, heightPx.toFloat())
                touch.set(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                velocityTracker?.addMovement(event)
                val dx = event.x - downX
                val dy = event.y - downY
                if (!moved && (abs(dx) > 8f || abs(dy) > 8f)) moved = true
                touch.set(event.x, event.y.coerceIn(heightPx * 0.25f, heightPx.toFloat()))
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return false
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                velocityTracker?.recycle(); velocityTracker = null
                val movedEnough = moved && abs(event.x - downX) > 12f
                dragging = false

                if (!movedEnough) {
                    val midStart = widthPx * 0.3f
                    val midEnd = widthPx * 0.7f
                    if (downX in midStart..midEnd) {
                        onCenterTap?.invoke()
                    } else if (downX > midEnd) {
                        nextPage(true)
                    } else {
                        prevPage(true)
                    }
                    invalidate()
                    return true
                }

                val shouldTurn = if (dragFromRight) (event.x < widthPx * 0.55f || vx < -700f) else (event.x > widthPx * 0.45f || vx > 700f)
                if (shouldTurn) {
                    animateTurnCommit(toNext = dragFromRight, fromX = event.x, fromY = event.y)
                } else {
                    animateTurnCancel(toNext = dragFromRight, fromX = event.x, fromY = event.y)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun animateTurnCommit(toNext: Boolean, fromX: Float, fromY: Float) {
        val w = widthPx.toFloat()
        val targetX = if (toNext) -w * 0.15f else w * 1.15f
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = animDuration
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                touch.x = fromX + (targetX - fromX) * t
                touch.y = fromY + (heightPx * 0.72f - fromY) * t
                animating = true
                dragFromRight = toNext
                moved = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    animating = false
                    if (toNext) currentIndex++ else currentIndex--
                    cachedIndex = -1
                    provider?.onPageChanged(currentIndex)
                    invalidate()
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    animating = false
                    invalidate()
                }
            })
        }
        animator.start()
    }

    private fun animateTurnCancel(toNext: Boolean, fromX: Float, fromY: Float) {
        val w = widthPx.toFloat()
        val targetX = if (toNext) w else 0f
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                touch.x = fromX + (targetX - fromX) * t
                touch.y = fromY + (heightPx * 0.78f - fromY) * t
                animating = true
                dragFromRight = toNext
                moved = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    animating = false
                    invalidate()
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    animating = false
                    invalidate()
                }
            })
        }
        animator.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        velocityTracker?.recycle(); velocityTracker = null
        invalidateCache()
    }
}
