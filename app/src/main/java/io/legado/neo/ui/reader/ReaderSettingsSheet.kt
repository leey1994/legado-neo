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

/** 阅读设置：字号、行距、朗读语速，拖动即时生效并持久化。 */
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
            text = "改动即时生效，无需确认"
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

        root.addView(
            sliderRow(
                context = context,
                label = "语速",
                min = 0,
                max = ReaderPrefs.RATE_STEPS,
                progress = rateToProgress(ReaderPrefs.speechRate(context)),
                format = { String.format("%.2fx", progressToRate(it)) },
                onValue = { value ->
                    ReaderPrefs.saveSpeechRate(context, progressToRate(value))
                    onStyleChanged()
                }
            )
        )

        root.addView(TextView(context).apply {
            text = "语速仅对朗读生效；字体、翻页动画、段距将在下一版接入"
            textSize = 11.5f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            setPadding(0, context.dp(14), 0, 0)
        })

        dialog.setContentView(root)
        dialog.show()
    }

    fun progressToRate(progress: Int): Float =
        (ReaderPrefs.RATE_MIN + progress * ReaderPrefs.RATE_STEP)
            .coerceIn(ReaderPrefs.RATE_MIN, ReaderPrefs.RATE_MAX)

    fun rateToProgress(rate: Float): Int =
        (((rate - ReaderPrefs.RATE_MIN) / ReaderPrefs.RATE_STEP).toInt())
            .coerceIn(0, ReaderPrefs.RATE_STEPS)

    private fun sliderRow(
        context: Context,
        label: String,
        min: Int,
        max: Int,
        progress: Int,
        format: (Int) -> String,
        onValue: (Int) -> Unit
    ): View {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, context.dp(6), 0, context.dp(6))
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        header.addView(TextView(context).apply {
            text = label
            textSize = 13.5f
            setTextColor(context.getColor(R.color.neo_on_surface))
        })

        header.addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))

        val valueView = TextView(context).apply {
            text = format(progress)
            textSize = 13f
            setTextColor(context.getColor(R.color.neo_primary))
        }
        header.addView(valueView)
        column.addView(header)

        val bar = SeekBar(context).apply {
            this.max = max - min
            this.progress = (progress - min).coerceIn(0, max - min)
            setPadding(0, context.dp(6), 0, context.dp(6))
        }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                val actual = min + value
                valueView.text = format(actual)
                if (fromUser) onValue(actual)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        column.addView(bar)
        return column
    }

    private fun handle(context: Context): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(36), context.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = context.dp(6)
            bottomMargin = context.dp(10)
        }
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dp(2).toFloat()
            setColor(Color.parseColor("#33000000"))
        }
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
