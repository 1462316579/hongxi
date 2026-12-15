package com.example.myandroidapp.ui.reading

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.*

/**
 * 仿真翻页 View
 * - 整页预渲染 Bitmap（避免文本裁剪撕裂）
 * - 折痕几何：右下角 C 固定，A 为触摸点，折痕为 AC 垂直平分线
 * - 折痕边使用贝塞尔曲线
 * - 背面使用 drawBitmapMesh 做圆柱卷曲 + 反射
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
    private var animFromX = 0f
    private var animToX = 0f
    private var animFromY = 0f
    private var animToY = 0f
    private var animToNext = true
    private val animDuration = 450L

    private val touch = PointF()
    private val corner = PointF() // C 固定角

    // fold geometry
    private var foldBx = 0f
    private var foldBy = 0f
    private var foldDx = 0f
    private var foldDy = 0f
    private var foldCtrlX = 0f
    private var foldCtrlY = 0f
    private var foldCtrl2X = 0f
    private var foldCtrl2Y = 0f
    private var foldAngleRad = 0f
    private var foldLineValid = false

    private val frontPath = Path()
    private val backPath = Path()
    private val shadowPath = Path()

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true; isDither = true }
    private val backTintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(0x15, 0, 0, 0) }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        color = Color.argb(90, 255, 255, 255)
    }

    // mesh
    private val GRID = 20
    private val meshVerts = FloatArray((GRID + 1) * (GRID + 1) * 2)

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
        recycleBitmaps()
        currentBitmap = bmp(currentIndex)
        nextBitmap = if (currentIndex < p.pageCount() - 1) bmp(currentIndex + 1) else null
        prevBitmap = if (currentIndex > 0) bmp(currentIndex - 1) else null
        cachedIndex = currentIndex
    }

    private fun recycleBitmaps() {
        currentBitmap?.recycle(); currentBitmap = null
        nextBitmap?.recycle(); nextBitmap = null
        prevBitmap?.recycle(); prevBitmap = null
    }

    private fun invalidateCache() {
        cachedIndex = -1
        recycleBitmaps()
    }

    private fun startAnim(toNext: Boolean) {
        if (animating) return
        val w = widthPx.toFloat(); val h = heightPx.toFloat()
        animToNext = toNext
        dragFromRight = toNext
        corner.set(if (toNext) w else 0f, h)
        animFromX = if (toNext) w - 1f else 1f
        animFromY = h * 0.78f
        animToX = if (toNext) -w * 0.2f else w * 1.2f
        animToY = h * 0.78f
        touch.set(animFromX, animFromY)
        animating = true
        dragging = false
        animateTurn(fromX = animFromX, fromY = animFromY, toX = animToX, toY = animToY, toNext = toNext, duration = animDuration, commit = true)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        ensureBitmaps()
        val cur = currentBitmap ?: run { canvas.drawColor(bgColor); return }

        if (animating) {
            drawTurn(canvas, cur)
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
        if (next != null) canvas.drawBitmap(next, 0f, 0f, bitmapPaint) else canvas.drawColor(bgColor)

        if (!calcFoldGeometry()) {
            canvas.drawBitmap(cur, 0f, 0f, bitmapPaint)
            return
        }
        buildPaths()

        // 底页阴影（在折痕内侧）
        drawUnderShadow(canvas)

        // 背面（翻起部分）
        canvas.save()
        canvas.clipPath(backPath)
        drawBackFace(canvas, cur)
        canvas.restore()

        // 正面剩余
        canvas.save()
        canvas.clipPath(frontPath)
        canvas.drawBitmap(cur, 0f, 0f, bitmapPaint)
        canvas.restore()

        // 折痕高光
        drawSpineHighlight(canvas)
    }

    /**
     * 计算折痕几何。
     * 右翻：C 固定在右下角 (w,h)，A 为触摸点。
     * 折痕为 AC 的垂直平分线，与页面边界求交得到 B(上/左边) 和 D(右/下边)。
     */
    private fun calcFoldGeometry(): Boolean {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        if (w <= 0f || h <= 0f) return false

        corner.set(if (dragFromRight) w else 0f, h)

        // 触摸点钳制
        touch.x = touch.x.coerceIn(0f, w)
        touch.y = touch.y.coerceIn(0f, h)

        val ax = touch.x
        val ay = touch.y
        val cx = corner.x
        val cy = corner.y

        val dxAC = cx - ax
        val dyAC = cy - ay
        val distAC = hypot(dxAC, dyAC)
        if (distAC < 1f) { foldLineValid = false; return false }

        // 中点 M
        val mx = (ax + cx) / 2f
        val my = (ay + cy) / 2f

        // 垂直平分线方向（AC 的法向）
        // AC = (dxAC, dyAC), perp = (-dyAC, dxAC)
        val px = -dyAC
        val py = dxAC
        val plen = hypot(px, py)
        if (plen < 0.001f) { foldLineValid = false; return false }
        val dirX = px / plen
        val dirY = py / plen

        // 求折痕线与边界交点：M + t * dir
        // 我们需要两个交点：一个在上边(y=0)或左/右边，一个在右边(x=w)/左边(x=0)或下边附近
        val candidates = ArrayList<Pair<Float, Float>>(4)

        // 与 y=0 交
        if (abs(dirY) > 0.0001f) {
            val t = (0f - my) / dirY
            val x = mx + t * dirX
            if (x >= -w * 0.2f && x <= w * 1.2f) candidates.add(x to 0f)
        }
        // 与 y=h 交
        if (abs(dirY) > 0.0001f) {
            val t = (h - my) / dirY
            val x = mx + t * dirX
            if (x >= -w * 0.2f && x <= w * 1.2f) candidates.add(x to h)
        }
        // 与 x=0 交
        if (abs(dirX) > 0.0001f) {
            val t = (0f - mx) / dirX
            val y = my + t * dirY
            if (y >= -h * 0.2f && y <= h * 1.2f) candidates.add(0f to y)
        }
        // 与 x=w 交
        if (abs(dirX) > 0.0001f) {
            val t = (w - mx) / dirX
            val y = my + t * dirY
            if (y >= -h * 0.2f && y <= h * 1.2f) candidates.add(w to y)
        }

        if (candidates.size < 2) { foldLineValid = false; return false }

        // 选择两个最合适的点：右翻时通常是上边点和右边点
        // 按位置挑：一个靠近顶部/左侧，一个靠近右侧/底部
        val unique = candidates.distinctBy { "${(it.first * 10).toInt()}_${(it.second * 10).toInt()}" }
        if (unique.size < 2) { foldLineValid = false; return false }

        // 选 y 最小的作为 B（上端），另一个作为 D（下/右端）
        val sorted = unique.sortedWith(compareBy({ it.second }, { it.first }))
        val top = sorted.first()
        val bottom = sorted.last()

        // 对右翻，B应在上边附近，D应在右边附近；若不合理则取最接近的组合
        if (dragFromRight) {
            val topEdge = unique.filter { abs(it.second) < 0.1f }.minByOrNull { abs(it.first - w * 0.5f) }
            val rightEdge = unique.filter { abs(it.first - w) < 0.1f }.minByOrNull { abs(it.second - h * 0.5f) }
            val leftEdge = unique.filter { abs(it.first) < 0.1f }.minByOrNull { abs(it.second - h * 0.5f) }
            val bottomEdge = unique.filter { abs(it.second - h) < 0.1f }.minByOrNull { abs(it.first - w * 0.5f) }

            when {
                topEdge != null && rightEdge != null -> { foldBx = topEdge.first; foldBy = topEdge.second; foldDx = rightEdge.first; foldDy = rightEdge.second }
                topEdge != null && bottomEdge != null -> { foldBx = topEdge.first; foldBy = topEdge.second; foldDx = bottomEdge.first; foldDy = bottomEdge.second }
                leftEdge != null && rightEdge != null -> { foldBx = leftEdge.first; foldBy = leftEdge.second; foldDx = rightEdge.first; foldDy = rightEdge.second }
                else -> { foldBx = top.first; foldBy = top.second; foldDx = bottom.first; foldDy = bottom.second }
            }
        } else {
            val topEdge = unique.filter { abs(it.second) < 0.1f }.minByOrNull { abs(it.first - w * 0.5f) }
            val leftEdge = unique.filter { abs(it.first) < 0.1f }.minByOrNull { abs(it.second - h * 0.5f) }
            val rightEdge = unique.filter { abs(it.first - w) < 0.1f }.minByOrNull { abs(it.second - h * 0.5f) }
            val bottomEdge = unique.filter { abs(it.second - h) < 0.1f }.minByOrNull { abs(it.first - w * 0.5f) }
            when {
                topEdge != null && leftEdge != null -> { foldBx = topEdge.first; foldBy = topEdge.second; foldDx = leftEdge.first; foldDy = leftEdge.second }
                topEdge != null && bottomEdge != null -> { foldBx = topEdge.first; foldBy = topEdge.second; foldDx = bottomEdge.first; foldDy = bottomEdge.second }
                leftEdge != null && rightEdge != null -> { foldBx = leftEdge.first; foldBy = leftEdge.second; foldDx = rightEdge.first; foldDy = rightEdge.second }
                else -> { foldBx = top.first; foldBy = top.second; foldDx = bottom.first; foldDy = bottom.second }
            }
        }

        // 折痕方向与法向
        val fdx = foldDx - foldBx
        val fdy = foldDy - foldBy
        val flen = hypot(fdx, fdy)
        if (flen < 1f) { foldLineValid = false; return false }
        foldAngleRad = atan2(fdy, fdx)

        // 控制点：让折痕边向内弯曲（圆柱卷曲）
        val midFx = (foldBx + foldDx) / 2f
        val midFy = (foldBy + foldDy) / 2f
        // 法向（指向触摸点 A 所在的翻起侧）
        var nx = -fdy / flen
        var ny = fdx / flen
        // 确保法向朝向 A
        val toA = (ax - midFx) * nx + (ay - midFy) * ny
        if (toA < 0f) { nx = -nx; ny = -ny }

        val foldWidth = distAC / 2f
        val bulge = (foldWidth * 0.18f).coerceIn(0f, min(w, h) * 0.12f)
        // 两个控制点（cubic）使曲线更自然
        val t1 = 0.25f
        val t2 = 0.75f
        val p1x = foldBx + fdx * t1
        val p1y = foldBy + fdy * t1
        val p2x = foldBx + fdx * t2
        val p2y = foldBy + fdy * t2
        foldCtrlX = p1x + nx * bulge
        foldCtrlY = p1y + ny * bulge
        foldCtrl2X = p2x + nx * bulge
        foldCtrl2Y = p2y + ny * bulge

        foldLineValid = true
        return true
    }

    private fun buildPaths() {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        frontPath.reset()
        backPath.reset()
        shadowPath.reset()

        // 折痕曲线（共用）
        fun Path.foldCurve() {
            // B -> D 沿折痕曲线
            this.moveTo(foldBx, foldBy)
            this.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
        }
        fun Path.foldCurveReverse() {
            // D -> B
            this.moveTo(foldDx, foldDy)
            this.cubicTo(foldCtrl2X, foldCtrl2Y, foldCtrlX, foldCtrlY, foldBx, foldBy)
        }

        if (dragFromRight) {
            // backPath: 折痕曲线 B->D，然后沿页面右/下边到 C(右下角)再到右上，再到 B
            backPath.moveTo(foldBx, foldBy)
            backPath.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
            // D 在右边(x==w)或下边(y==h)
            if (abs(foldDx - w) < 0.5f) {
                // D on right edge
                backPath.lineTo(w, h)
                backPath.lineTo(w, 0f)
            } else {
                // D on bottom edge
                backPath.lineTo(w, h)
                backPath.lineTo(w, 0f)
            }
            if (abs(foldBy - 0f) < 0.5f) {
                // B on top edge
                // already at (w,0), go to B
                // (w,0) -> B is along top edge
            } else {
                // B on left edge
                backPath.lineTo(0f, 0f)
            }
            backPath.close()

            // 更稳妥：按 D/B 实际位置构建
            backPath.reset()
            backPath.moveTo(foldBx, foldBy)
            backPath.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
            when {
                abs(foldDx - w) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    // D on right edge, B on top edge
                    backPath.lineTo(w, h)
                    backPath.lineTo(w, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                abs(foldDx - w) < 0.5f && abs(foldBx - 0f) < 0.5f -> {
                    // D on right edge, B on left edge
                    backPath.lineTo(w, h)
                    backPath.lineTo(0f, h)
                    backPath.lineTo(0f, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                abs(foldDy - h) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    // D on bottom edge, B on top edge
                    backPath.lineTo(w, h)
                    backPath.lineTo(w, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                else -> {
                    // fallback
                    backPath.lineTo(w, h)
                    backPath.lineTo(w, 0f)
                    backPath.lineTo(0f, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
            }
            backPath.close()

            // frontPath: 整页减去 backPath 侧（左/上剩余）
            frontPath.moveTo(foldBx, foldBy)
            frontPath.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
            when {
                abs(foldDx - w) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    frontPath.lineTo(w, h)
                    frontPath.lineTo(0f, h)
                    frontPath.lineTo(0f, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
                abs(foldDx - w) < 0.5f && abs(foldBx - 0f) < 0.5f -> {
                    frontPath.lineTo(w, h)
                    frontPath.lineTo(w, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
                abs(foldDy - h) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    frontPath.lineTo(foldDx, foldDy)
                    frontPath.lineTo(0f, h)
                    frontPath.lineTo(0f, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
                else -> {
                    frontPath.lineTo(0f, h)
                    frontPath.lineTo(0f, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
            }
            frontPath.close()
        } else {
            // 左翻（镜像情况）
            backPath.moveTo(foldBx, foldBy)
            backPath.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
            when {
                abs(foldDx - 0f) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    // D on left edge, B on top edge
                    backPath.lineTo(0f, h)
                    backPath.lineTo(0f, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                abs(foldDx - 0f) < 0.5f && abs(foldBx - w) < 0.5f -> {
                    // D on left edge, B on right edge
                    backPath.lineTo(0f, h)
                    backPath.lineTo(w, h)
                    backPath.lineTo(w, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                abs(foldDy - h) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    backPath.lineTo(0f, h)
                    backPath.lineTo(0f, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
                else -> {
                    backPath.lineTo(0f, h)
                    backPath.lineTo(0f, 0f)
                    backPath.lineTo(w, 0f)
                    backPath.lineTo(foldBx, foldBy)
                }
            }
            backPath.close()

            frontPath.moveTo(foldBx, foldBy)
            frontPath.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
            when {
                abs(foldDx - 0f) < 0.5f && abs(foldBy - 0f) < 0.5f -> {
                    frontPath.lineTo(0f, h)
                    frontPath.lineTo(w, h)
                    frontPath.lineTo(w, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
                abs(foldDx - 0f) < 0.5f && abs(foldBx - w) < 0.5f -> {
                    frontPath.lineTo(0f, h)
                    frontPath.lineTo(0f, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
                else -> {
                    frontPath.lineTo(w, h)
                    frontPath.lineTo(w, 0f)
                    frontPath.lineTo(foldBx, foldBy)
                }
            }
            frontPath.close()
        }
    }
    private fun drawBackFace(canvas: Canvas, cur: Bitmap) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        if (w <= 0f || h <= 0f) return

        // 纸张底色
        canvas.drawColor(bgColor)

        // 背面内容：先画镜像位图（带网格卷曲），再压暗
        drawBackMesh(canvas, cur)

        // 轻微压暗
        canvas.drawRect(0f, 0f, w, h, backTintPaint)
    }

    private fun drawBackMesh(canvas: Canvas, bitmap: Bitmap) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val fdx = foldDx - foldBx
        val fdy = foldDy - foldBy
        val flen = hypot(fdx, fdy)
        if (flen < 1f) return

        // 单位方向与法向
        val ux = fdx / flen
        val uy = fdy / flen
        var nx = -uy
        var ny = ux

        // 让法向指向“翻起侧”（A 所在侧）
        val ax = touch.x.coerceIn(0f, w)
        val ay = touch.y.coerceIn(0f, h)
        val aSide = (ax - foldBx) * nx + (ay - foldBy) * ny
        if (aSide < 0f) { nx = -nx; ny = -ny }

        // C 侧（被翻折的原始页区域）与 A 侧相反
        val cxSide = ((corner.x - foldBx) * nx + (corner.y - foldBy) * ny)
        // corner should be on the opposite side of A relative to fold line
        // folded source points are those on corner side: sign same as cxSide
        val cornerSign = if (cxSide >= 0f) 1f else -1f

        val foldWidth = hypot(corner.x - ax, corner.y - ay) / 2f
        val bulge = (foldWidth * 0.35f).coerceIn(0f, min(w, h) * 0.18f)

        var idx = 0
        for (row in 0..GRID) {
            val sy = h * row / GRID.toFloat()
            for (col in 0..GRID) {
                val sx = w * col / GRID.toFloat()

                val signed = (sx - foldBx) * nx + (sy - foldBy) * ny
                val onFoldedSide = if (cornerSign >= 0f) signed >= -0.5f else signed <= 0.5f

                var dx = sx
                var dy = sy

                if (onFoldedSide) {
                    // 反射到折痕另一侧
                    val dist = signed
                    dx = sx - 2f * dist * nx
                    dy = sy - 2f * dist * ny

                    // 圆柱卷曲偏移：沿法向（朝A侧）叠加 sin(u*pi)*bulge
                    // u: 该点到折痕线的距离 / 最大折叠宽度
                    val distAbs = abs(dist)
                    val u = (distAbs / foldWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val curl = sin((u * Math.PI).toFloat()) * bulge
                    // 向 A 侧外拱（即 -cornerSign 方向）
                    val curlDir = -cornerSign
                    dx += nx * curl * curlDir
                    dy += ny * curl * curlDir
                }

                meshVerts[idx++] = dx
                meshVerts[idx++] = dy
            }
        }

        // 绘制网格（行优先）
        canvas.drawBitmapMesh(bitmap, GRID, GRID, meshVerts, 0, null, 0, bitmapPaint)
    }
    private fun drawUnderShadow(canvas: Canvas) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        if (!foldLineValid) return

        val ax = touch.x.coerceIn(0f, w)
        val ay = touch.y.coerceIn(0f, h)
        val distAC = hypot(corner.x - ax, corner.y - ay)
        val foldWidth = (distAC / 2f).coerceAtLeast(1f)
        val shadowW = (foldWidth * 0.18f).coerceIn(12f, 30f)
        val alpha = (28 + (foldWidth / w) * 38).toInt().coerceIn(20, 58)

        // 在折痕线两侧画窄阴影：主要落在底页（正面剩余侧）靠近折痕处
        val fdx = foldDx - foldBx
        val fdy = foldDy - foldBy
        val flen = hypot(fdx, fdy)
        if (flen < 1f) return
        val ux = fdx / flen
        val uy = fdy / flen
        var nx = -uy
        var ny = ux
        // nx 指向 A 侧
        val aSide = (ax - foldBx) * nx + (ay - foldBy) * ny
        if (aSide < 0f) { nx = -nx; ny = -ny }

        // 底页侧是 -nx 方向（即 C 侧）
        // 构造一个沿折痕的窄矩形带
        val p1x = foldBx - nx * shadowW
        val p1y = foldBy - ny * shadowW
        val p2x = foldDx - nx * shadowW
        val p2y = foldDy - ny * shadowW
        val p3x = foldDx
        val p3y = foldDy
        val p4x = foldBx
        val p4y = foldBy

        shadowPath.reset()
        shadowPath.moveTo(p1x, p1y)
        shadowPath.lineTo(p2x, p2y)
        shadowPath.lineTo(p3x, p3y)
        shadowPath.lineTo(p4x, p4y)
        shadowPath.close()

        // 渐变：从折痕处较暗到远离折痕透明
        val midX = (foldBx + foldDx) / 2f
        val midY = (foldBy + foldDy) / 2f
        val startX = midX
        val startY = midY
        val endX = midX - nx * shadowW
        val endY = midY - ny * shadowW
        shadowPaint.shader = LinearGradient(
            startX, startY, endX, endY,
            intArrayOf(Color.argb(alpha, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.save()
        // 阴影只画在正面剩余区域（底页露出部分）
        canvas.clipPath(frontPath)
        canvas.drawPath(shadowPath, shadowPaint)
        canvas.restore()
        shadowPaint.shader = null
    }

    private fun drawSpineHighlight(canvas: Canvas) {
        if (!foldLineValid) return
        val path = Path()
        path.moveTo(foldBx, foldBy)
        path.cubicTo(foldCtrlX, foldCtrlY, foldCtrl2X, foldCtrl2Y, foldDx, foldDy)
        canvas.drawPath(path, edgePaint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (animating) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain() else velocityTracker?.clear()
                velocityTracker?.addMovement(event)
                dragging = true
                moved = false
                downX = event.x.coerceIn(0f, widthPx.toFloat())
                downY = event.y.coerceIn(0f, heightPx.toFloat())
                dragFromRight = downX > widthPx * 0.5f
                if (dragFromRight && currentIndex >= (provider?.pageCount() ?: 1) - 1) { dragging = false; onReachEnd?.invoke(); return true }
                if (!dragFromRight && currentIndex <= 0) { dragging = false; onReachStart?.invoke(); return true }
                corner.set(if (dragFromRight) widthPx.toFloat() else 0f, heightPx.toFloat())
                touch.set(downX, downY)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return false
                velocityTracker?.addMovement(event)
                val x = event.x.coerceIn(0f, widthPx.toFloat())
                val y = event.y.coerceIn(0f, heightPx.toFloat())
                val dx = x - downX
                val dy = y - downY
                if (!moved && (abs(dx) > 8f || abs(dy) > 8f)) moved = true
                touch.set(x, y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) return false
                velocityTracker?.addMovement(event)
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                velocityTracker?.recycle(); velocityTracker = null
                val upX = event.x.coerceIn(0f, widthPx.toFloat())
                val upY = event.y.coerceIn(0f, heightPx.toFloat())
                val movedEnough = moved && (abs(upX - downX) > 24f || abs(upY - downY) > 24f)
                dragging = false

                if (!movedEnough) {
                    val midStart = widthPx * 0.3f
                    val midEnd = widthPx * 0.7f
                    when {
                        downX in midStart..midEnd -> onCenterTap?.invoke()
                        downX > midEnd -> nextPage(true)
                        else -> prevPage(true)
                    }
                    invalidate()
                    return true
                }

                val shouldTurn = if (dragFromRight) (upX < widthPx * 0.60f || vx < -650f) else (upX > widthPx * 0.40f || vx > 650f)
                if (shouldTurn) {
                    animateTurnCommit(toNext = dragFromRight, fromX = upX, fromY = upY)
                } else {
                    animateTurnCancel(toNext = dragFromRight, fromX = upX, fromY = upY)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun animateTurn(fromX: Float, fromY: Float, toX: Float, toY: Float, toNext: Boolean, duration: Long, commit: Boolean) {
        animating = true
        dragFromRight = toNext
        moved = true
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                touch.x = (fromX + (toX - fromX) * t).coerceIn(0f, widthPx.toFloat())
                touch.y = (fromY + (toY - fromY) * t).coerceIn(0f, heightPx.toFloat())
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animating = false
                    if (commit) {
                        if (toNext) currentIndex++ else currentIndex--
                        cachedIndex = -1
                        provider?.onPageChanged(currentIndex)
                    }
                    invalidate()
                }
                override fun onAnimationCancel(animation: Animator) {
                    animating = false
                    invalidate()
                }
            })
        }
        animator.start()
    }

    private fun animateTurnCommit(toNext: Boolean, fromX: Float, fromY: Float) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val targetX = if (toNext) -w * 0.15f else w * 1.15f
        val targetY = h * 0.78f
        animateTurn(fromX, fromY, targetX, targetY, toNext, animDuration, commit = true)
    }

    private fun animateTurnCancel(toNext: Boolean, fromX: Float, fromY: Float) {
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val targetX = if (toNext) w - 1f else 1f
        val targetY = h * 0.82f
        animateTurn(fromX, fromY, targetX, targetY, toNext, 220L, commit = false)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        velocityTracker?.recycle(); velocityTracker = null
        invalidateCache()
    }
}
