package io.legado.neo.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View

/**
 * 自绘书籍封面：渐变底 + 书脊 + 内描边 + 作者 + 最多三行书名。
 * 有真实封面图后，只在此类内部叠加位图与 55% 黑遮罩，外部无需改布局。
 */
class BookCoverView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val rect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
        color = 0x42FFFFFF
    }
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

    fun bind(title: String, author: String, start: String, end: String) {
        bookTitle = title
        bookAuthor = author
        runCatching {
            startColor = Color.parseColor(start)
            endColor = Color.parseColor(end)
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = (width * 4.15f / 3f).toInt()
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0 || height == 0) return

        val radius = dp(14f)
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        fillPaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            startColor, endColor, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        val spine = dp(7f)
        canvas.save()
        canvas.clipRect(0f, 0f, spine, height.toFloat())
        canvas.drawRect(0f, 0f, spine, height.toFloat(), spinePaint)
        canvas.restore()

        rect.inset(dp(7f), dp(7f))
        canvas.drawRoundRect(rect, dp(8f), dp(8f), borderPaint)

        canvas.drawText(bookAuthor, dp(13f), dp(21f), authorPaint)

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
