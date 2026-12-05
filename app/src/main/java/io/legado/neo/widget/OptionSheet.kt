package io.legado.neo.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.legado.neo.R

/**
 * 统一底部选项弹层：替代上游 97 个 Dialog 中的 OptionSheet 族（条目 <= 7 时优先使用）。
 * 无确定按钮，点即生效；危险项放在最后并使用错误色。
 */
object OptionSheet {

    data class Item(
        val label: String,
        val sub: String? = null,
        val danger: Boolean = false,
        val onClick: () -> Unit = {}
    )

    fun show(context: Context, title: String, subtitle: String?, items: List<Item>) {
        val dialog = BottomSheetDialog(context, R.style.Theme_Neo_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(18), context.dp(10), context.dp(18), context.dp(26))
            setBackgroundColor(context.getColor(R.color.neo_surface))
        }

        root.addView(handle(context))
        root.addView(titleView(context, title))
        if (!subtitle.isNullOrBlank()) root.addView(subtitleView(context, subtitle))

        items.forEachIndexed { index, item ->
            if (index > 0) root.addView(divider(context))
            root.addView(row(context, item) {
                dialog.dismiss()
                item.onClick()
            })
        }

        dialog.setContentView(root)
        dialog.show()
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

    private fun titleView(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 18f
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setTextColor(context.getColor(R.color.neo_on_surface))
    }

    private fun subtitleView(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 12.5f
        setTextColor(context.getColor(R.color.neo_on_surface_variant))
        setPadding(0, context.dp(4), 0, context.dp(8))
    }

    private fun divider(context: Context): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, context.dp(1)
        )
        setBackgroundColor(context.getColor(R.color.neo_outline))
    }

    private fun row(context: Context, item: Item, onPick: () -> Unit): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(13), 0, context.dp(13))
            isClickable = true
            isFocusable = true
            setOnClickListener { onPick() }
        }

        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        texts.addView(TextView(context).apply {
            text = item.label
            textSize = 14.5f
            setTextColor(
                context.getColor(if (item.danger) R.color.neo_error else R.color.neo_on_surface)
            )
        })

        if (!item.sub.isNullOrBlank()) {
            texts.addView(TextView(context).apply {
                text = item.sub
                textSize = 11.5f
                setTextColor(context.getColor(R.color.neo_on_surface_variant))
                setPadding(0, context.dp(2), 0, 0)
            })
        }

        row.addView(texts)
        row.addView(TextView(context).apply {
            text = "\u203A"
            textSize = 18f
            setTextColor(Color.parseColor("#8A948D"))
        })
        return row
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
