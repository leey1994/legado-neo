package io.legado.neo.ui.reader

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.legado.neo.R

/** 阅读设置：翻页方向、音量键、字体、字号、行距、段距、朗读语速，全部即时生效。 */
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
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(context.getColor(R.color.neo_on_surface))
        })

        root.addView(TextView(context).apply {
            text = "改动即时生效，无需确认"
            textSize = 12.5f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            setPadding(0, context.dp(4), 0, context.dp(12))
        })

        root.addView(
            segmentedRow(
                context = context,
                label = "翻页",
                options = listOf("左右翻章", "上下滑动"),
                selected = ReaderPrefs.pageMode(context),
                onSelect = { index ->
                    ReaderPrefs.savePageMode(context, index)
                    onStyleChanged()
                }
            )
        )

        root.addView(
            segmentedRow(
                context = context,
                label = "音量键",
                options = listOf("不接管", "翻章"),
                selected = if (ReaderPrefs.volumeKeys(context)) 1 else 0,
                onSelect = { index ->
                    ReaderPrefs.saveVolumeKeys(context, index == 1)
                }
            )
        )

        root.addView(
            segmentedRow(
                context = context,
                label = "字体",
                options = listOf("无衬线", "衬线"),
                selected = if (ReaderTheme.serif) 1 else 0,
                onSelect = { index ->
                    ReaderTheme.setSerif(context, index == 1)
                    onStyleChanged()
                }
            )
        )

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

        root.addView(
            sliderRow(
                context = context,
                label = "行际",
                min = 0,
                max = 20,
                progress = ReaderTheme.lineSpacingToProgress(ReaderTheme.lineSpacing),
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
                label = "段距",
                min = ReaderPrefs.GAP_MIN,
                max = ReaderPrefs.GAP_MAX,
                progress = ReaderTheme.paragraphGap,
                format = { GAP_LABELS.getOrElse(it) { GAP_LABELS[1] } },
                onValue = { value ->
                    ReaderTheme.setParagraphGap(context, value)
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
            text = "排版改动只作用于阅读器正文，不影响书架与详情"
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

    /** 多档胶囊切换，点击后立即重绘选中态。 */
    private fun segmentedRow(
        context: Context,
        label: String,
        options: List<String>,
        selected: Int,
        onSelect: (Int) -> Unit
    ): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(8), 0, context.dp(8))
        }

        row.addView(TextView(context).apply {
            text = label
            textSize = 13.5f
            setTextColor(context.getColor(R.color.neo_on_surface))
        })
        row.addView(View(context), LinearLayout.LayoutParams(0, 0, 1f))

        val chips = ArrayList<TextView>(options.size)
        options.forEachIndexed { index, option ->
            val chip = TextView(context).apply {
                text = option
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(context.dp(14), context.dp(6), context.dp(14), context.dp(6))
            }
            chips.add(chip)
            paintChip(context, chip, index == selected)

            chip.setOnClickListener {
                onSelect(index)
                chips.forEachIndexed { i, item -> paintChip(context, item, i == index) }
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { if (index > 0) marginStart = context.dp(8) }
            row.addView(chip, params)
        }

        return row
    }

    private fun paintChip(context: Context, chip: TextView, selected: Boolean) {
        chip.setTextColor(
            context.getColor(
                if (selected) R.color.neo_on_primary else R.color.neo_on_surface_variant
            )
        )
        chip.background = GradientDrawable().apply {
            cornerRadius = context.dp(18).toFloat()
            setColor(context.getColor(if (selected) R.color.neo_primary else R.color.neo_surface_sunken))
        }
    }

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

    private val GAP_LABELS = listOf("紧排", "一空行", "两空行")

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
