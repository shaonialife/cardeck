package io.github.shaonialife.cardeck.ui

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/**
 * 极简「流式行」：子 View 横向排列，放不下时整个子 View 折到下一行（行内垂直居中）。
 *
 * 用于「标题 + 小按钮」这类行：中文短，一行放得下，外观与横向 LinearLayout 一致；
 * 译文（德/英/俄）更长、或屏幕较窄时，按钮整体换到标题下方，而不是被挤成竖排单字。
 * 每个子 View 都按整行宽度测量（不足一行时自身可换行），间距用子 View 的 margin 表达。
 * `android:textAlignment="center"` 时每行水平居中，否则靠左。
 */
class WrapRowLayout
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
    ) : ViewGroup(context, attrs) {
        override fun onMeasure(
            widthMeasureSpec: Int,
            heightMeasureSpec: Int,
        ) {
            val widthMode = MeasureSpec.getMode(widthMeasureSpec)
            val maxLine =
                if (widthMode == MeasureSpec.UNSPECIFIED) {
                    Int.MAX_VALUE
                } else {
                    MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
                }
            var lineWidth = 0
            var lineHeight = 0
            var widest = 0
            var totalHeight = 0
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility == View.GONE) continue
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0)
                val lp = child.layoutParams as MarginLayoutParams
                val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
                val h = child.measuredHeight + lp.topMargin + lp.bottomMargin
                // 行首不加左 margin：折到新行的按钮应与标题左对齐
                val wInLine = if (lineWidth == 0) w - lp.leftMargin else w
                if (lineWidth > 0 && lineWidth + wInLine > maxLine) {
                    widest = maxOf(widest, lineWidth)
                    totalHeight += lineHeight
                    lineWidth = w - lp.leftMargin
                    lineHeight = h
                } else {
                    lineWidth += wInLine
                    lineHeight = maxOf(lineHeight, h)
                }
            }
            widest = maxOf(widest, lineWidth)
            totalHeight += lineHeight
            setMeasuredDimension(
                resolveSize(widest + paddingLeft + paddingRight, widthMeasureSpec),
                resolveSize(totalHeight + paddingTop + paddingBottom, heightMeasureSpec),
            )
        }

        override fun onLayout(
            changed: Boolean,
            l: Int,
            t: Int,
            r: Int,
            b: Int,
        ) {
            val maxLine = r - l - paddingLeft - paddingRight
            // 先分行，再按行高垂直居中摆放
            val lines = mutableListOf<MutableList<View>>(mutableListOf())
            var lineWidth = 0
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility == View.GONE) continue
                val lp = child.layoutParams as MarginLayoutParams
                val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
                val wInLine = if (lineWidth == 0) w - lp.leftMargin else w
                if (lineWidth > 0 && lineWidth + wInLine > maxLine) {
                    lines.add(mutableListOf(child))
                    lineWidth = w - lp.leftMargin
                } else {
                    lines.last().add(child)
                    lineWidth += wInLine
                }
            }
            var y = paddingTop
            for (line in lines) {
                val lineHeight =
                    line.maxOfOrNull {
                        val lp = it.layoutParams as MarginLayoutParams
                        it.measuredHeight + lp.topMargin + lp.bottomMargin
                    } ?: 0
                val usedWidth =
                    line.withIndex().sumOf { (index, child) ->
                        val lp = child.layoutParams as MarginLayoutParams
                        child.measuredWidth + lp.rightMargin + (if (index > 0) lp.leftMargin else 0)
                    }
                var x = paddingLeft
                if (textAlignment == View.TEXT_ALIGNMENT_CENTER) x += maxOf(0, (maxLine - usedWidth) / 2)
                line.forEachIndexed { index, child ->
                    val lp = child.layoutParams as MarginLayoutParams
                    if (index > 0) x += lp.leftMargin
                    val top = y + (lineHeight - child.measuredHeight - lp.topMargin - lp.bottomMargin) / 2 + lp.topMargin
                    child.layout(x, top, x + child.measuredWidth, top + child.measuredHeight)
                    x += child.measuredWidth + lp.rightMargin
                }
                y += lineHeight
            }
        }

        override fun generateLayoutParams(attrs: AttributeSet?): LayoutParams = MarginLayoutParams(context, attrs)

        override fun generateDefaultLayoutParams(): LayoutParams = MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)

        override fun generateLayoutParams(p: LayoutParams?): LayoutParams = MarginLayoutParams(p)

        override fun checkLayoutParams(p: LayoutParams?): Boolean = p is MarginLayoutParams
    }
