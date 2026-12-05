package io.legado.neo.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import coil.Coil
import coil.request.ImageRequest
import coil.target.Target
import kotlin.math.max

/**
 * 书籍封面：有真实封面图时居中裁剪铺满并叠底部渐变遮罩，否则用渐变占位。
 * 两种形态都保留书脊、内描边、作者与三行书名截断。
 */
class BookCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val rect = RectF()
    private val clipPath = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = 0x42FFFFFF
    }
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(14f)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt()
        textSize = dp(8.5f)
    }

    private var startColor: Int = 0xFF4B6A5C.toInt()
    private var endColor: Int = 0xFF1D2F28.toInt()
    private var bookTitle: String = ""
    private var bookAuthor: String = ""
    private var coverUrl: String? = null
    private var coverDrawable: Drawable? = null

    fun bind(
        title: String,
        author: String,
        start: String,
        end: String,
        url: String? = null
    ) {
        bookTitle = title
        bookAuthor = author
        runCatching {
            startColor = Color.parseColor(start)
            endColor = Color.parseColor(end)
        }

        val normalized = url?.takeIf { it.startsWith("http") }
        if (normalized != coverUrl) {
            coverUrl = normalized
            coverDrawable = null
            loadCover(normalized)
        }
        invalidate()
    }

    private fun loadCover(url: String?) {
        if (url.isNullOrEmpty()) return
        val request = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .crossfade(true)
            .target(CoverTarget(url))
            .build()
        runCatching { Coil.imageLoader(context).enqueue(request) }
    }

    /** 只接受当前请求的 URL，避免列表复用串图。 */
    private inner class CoverTarget(private val url: String) : Target {
        override fun onStart(placeholder: Drawable?) = Unit

        override fun onError(error: Drawable?) {
            if (coverUrl == url) {
                coverDrawable = null
                invalidate()
            }
        }

        override fun onSuccess(result: Drawable) {
            if (coverUrl == url) {
                coverDrawable = result
                invalidate()
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = (width * 4.15f / 3f).toInt()
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return

        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        val drawable = coverDrawable
        if (drawable != null && drawCover(canvas, drawable)) {
            drawSpine(canvas)
            drawBorder(canvas)
        } else {
            drawGradient(canvas)
            drawSpine(canvas)
            drawBorder(canvas)
            canvas.drawText(bookAuthor, dp(13f), dp(21f), authorPaint)
        }

        drawTitle(canvas)
    }

    private fun drawGradient(canvas: Canvas) {
        fillPaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            startColor, endColor, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, dp(14f), dp(14f), fillPaint)
    }

    /** 真实封面：圆角裁剪 + centerCrop + 底部渐变遮罩，保证书名可读。 */
    private fun drawCover(canvas: Canvas, drawable: Drawable): Boolean {
        val dw = drawable.intrinsicWidth
        val dh = drawable.intrinsicHeight
        if (dw <= 0 || dh <= 0) return false

        clipPath.reset()
        clipPath.addRoundRect(rect, dp(14f), dp(14f), Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)

        val scale = max(width.toFloat() / dw, height.toFloat() / dh)
        val targetWidth = (dw * scale).toInt()
        val targetHeight = (dh * scale).toInt()
        canvas.translate((width - targetWidth) / 2f, (height - targetHeight) / 2f)
        drawable.setBounds(0, 0, targetWidth, targetHeight)
        drawable.draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.clipPath(clipPath)
        scrimPaint.shader = LinearGradient(
            0f, height * 0.42f, 0f, height.toFloat(),
            0x00000000, 0xE6000000.toInt(), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, height * 0.42f, width.toFloat(), height.toFloat(), scrimPaint)
        canvas.restore()

        canvas.drawText(bookAuthor, dp(13f), dp(21f), authorPaint)
        return true
    }

    private fun drawSpine(canvas: Canvas) {
        val spine = dp(7f)
        canvas.save()
        canvas.clipRect(0f, 0f, spine, height.toFloat())
        canvas.drawRect(0f, 0f, spine, height.toFloat(), spinePaint)
        canvas.restore()
    }

    private fun drawBorder(canvas: Canvas) {
        rect.inset(dp(7f), dp(7f))
        canvas.drawRoundRect(rect, dp(8f), dp(8f), borderPaint)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
    }

    private fun drawTitle(canvas: Canvas) {
        val padding = dp(13f)
        val maxWidth = width - padding * 2
        if (maxWidth <= 0) return

        val lines = wrap(bookTitle, maxWidth, 3)
        val lineHeight = titlePaint.textSize * 1.32f
        var baseline = height - dp(12f)
        for (index in lines.indices.reversed()) {
            canvas.drawText(lines[index], padding, baseline, titlePaint)
            baseline -= lineHeight
        }
    }

    /** 按字符贪心换行，末行超长时加省略号。 */
    private fun wrap(text: String, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isEmpty() || maxLines <= 0) return emptyList()
        val lines = ArrayList<String>(maxLines)
        var rest = text
        while (rest.isNotEmpty() && lines.size < maxLines) {
            var count = titlePaint.breakText(rest, true, maxWidth, null)
            if (count <= 0) break
            if (lines.size == maxLines - 1 && count < rest.length) {
                var last = rest.substring(0, count)
                while (last.isNotEmpty() && titlePaint.measureText("$last\u2026") > maxWidth) {
                    last = last.dropLast(1)
                }
                lines.add("$last\u2026")
                break
            }
            lines.add(rest.substring(0, count))
            rest = rest.substring(count)
        }
        return lines
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
