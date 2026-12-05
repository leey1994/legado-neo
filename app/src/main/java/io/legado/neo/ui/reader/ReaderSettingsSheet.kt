package io.legado.neo.ui.reader

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.legado.neo.R

/** 阅读设置：字号与行距滑杆，拖动即时生效并持久化。 */
object ReaderSettingsSheet {

    fun show(context: Context, onStyleChanged: () -> Unit) {
        val dialog = BottomSheetDialog(context, R.style.Theme_Neo_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(18), context.dp(10), context.dp(18), context.dp(26))
            setBackgroundColor(context.getColor(R.color.neo_surface))
        }

        root.addView(handle(context))

        root.addView(TextView(context).apply {
            text = "阅读设置"
            textSize = 18f
            setTextColor(context.getColor(R.color.neo_on_surface))
        })

        root.addView(TextView(context).apply {
            text = "改动即时生效，长按可回到默认值"
            textSize = 12.5f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            setPadding(0, context.dp(4), 0, context.dp(12))
        })

        root.addView(
            sliderRow(
                context = context,
                label = "字号",
                min = ReaderTheme.FONT_MIN,
                max = ReaderTheme.FONT_MAX,
                progress = ReaderTheme.fontSizeSp,
                format = { "${it}sp" },
                onValue = { value ->
                    ReaderTheme.setFontSize(context, value)
                    onStyleChanged()
                }
            )
        )

        val lineProgress = ReaderTheme.lineSpacingToProgress(ReaderTheme.lineSpacing)
        root.addView(
            sliderRow(
                context = context,
                label = "行际",
                min = 0,
                max = 20,
                progress = lineProgress,
                format = { String.format("%.2f", ReaderTheme.progressToLineSpacing(it)) },
                onValue = { value ->
                    ReaderTheme.setLineSpacing(context, ReaderTheme.progressToLineSpacing(value))
                    onStyleChanged()
                }
            )
        )

        root.addView(TextView(context).apply {
            text = "更多设置（字体、翻页动画、段距）将在下一版接入"
            textSize = 11.5f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            setPadding(0, context.dp(14), 0, 0)
        })

        dialog.setContentView(root)
        dialog.show()
    }

    private fun sliderRow(
        context: Context,
        label: String,
        min: Int,
        max: Int,
        progress: Int,
        format: (Int) -> String,
        onValue: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(10), 0, context.dp(10))
        }

        row.addView(TextView(context).apply {
            text = label
            textSize = 13f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            layoutParams = LinearLayout.LayoutParams(context.dp(44), LinearLayout.LayoutParams.WRAP_CONTENT)
        })

        val valueView = TextView(context).apply {
            text = format(progress)
            textSize = 12f
            gravity = Gravity.END
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            layoutParams = LinearLayout.LayoutParams(context.dp(52), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val bar = SeekBar(context).apply {
            this.min = min
            this.max = max
            this.progress = progress
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(context.dp(8), 0, context.dp(8), 0)
        }

        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                valueView.text = format(value)
                if (fromUser) onValue(value)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        row.addView(bar)
        row.addView(valueView)
        return row
    }

    private fun handle(context: Context): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(38), context.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = context.dp(2)
            bottomMargin = context.dp(12)
        }
        background = GradientDrawable().apply {
            cornerRadius = context.dp(9).toFloat()
            setColor(context.getColor(R.color.neo_surface_sunken))
        }
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
