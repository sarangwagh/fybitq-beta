package com.fybitq.beta.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.fybitq.beta.R
import com.fybitq.beta.domain.DayStatus
import com.fybitq.beta.domain.HabitDayCell
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max

class HabitActivityGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var cells: List<HabitDayCell> = emptyList()
        private set

    var selectedDate: LocalDate? = null
        private set

    var onCellSelectedListener: ((HabitDayCell) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val cellSizePx = 14f * density
    private val cellGapPx = 4f * density
    private val cornerRadiusPx = 4f * density
    private val gridPaddingPx = 4f * density
    private val strokeWidthPx = 1.5f * density

    private val donePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.sanctuary_tertiary)
    }

    private val missedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.sanctuary_error)
    }

    private val outOfRangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.sanctuary_surface_container_high)
    }

    private val todayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.sanctuary_surface_container_lowest)
    }

    private val todayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        color = ContextCompat.getColor(context, R.color.sanctuary_primary)
    }

    private val selectedStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
        color = ContextCompat.getColor(context, R.color.sanctuary_on_surface)
    }

    private val cellRect = RectF()
    private val strokeRect = RectF()

    fun setGridCells(cells: List<HabitDayCell>) {
        this.cells = cells.toList()
        if (selectedDate != null && this.cells.none { it.date == selectedDate }) {
            selectedDate = null
        }
        updateAccessibilityDescription()
        requestLayout()
        invalidate()
    }

    fun selectDate(date: LocalDate): HabitDayCell? {
        val match = cells.firstOrNull { it.date == date } ?: return null
        selectedDate = match.date
        updateAccessibilityDescription()
        invalidate()
        onCellSelectedListener?.invoke(match)
        return match
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val numWeeks = if (cells.isEmpty()) 0 else ceil(cells.size / 7.0).toInt()
        val contentWidth = if (numWeeks == 0) {
            0f
        } else {
            gridPaddingPx * 2f + numWeeks * cellSizePx + max(0, numWeeks - 1) * cellGapPx
        }
        val contentHeight = gridPaddingPx * 2f + 7f * cellSizePx + 6f * cellGapPx

        val desiredWidth = (paddingLeft + paddingRight + ceil(contentWidth)).toInt()
        val desiredHeight = (paddingTop + paddingBottom + ceil(contentHeight)).toInt()

        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cells.isEmpty()) return

        val startX = paddingLeft + gridPaddingPx
        val startY = paddingTop + gridPaddingPx
        val step = cellSizePx + cellGapPx
        val halfStroke = strokeWidthPx / 2f

        for (index in cells.indices) {
            val cell = cells[index]
            val col = index / 7
            val row = index % 7
            val left = startX + col * step
            val top = startY + row * step
            cellRect.set(left, top, left + cellSizePx, top + cellSizePx)

            when (cell.status) {
                DayStatus.DONE -> {
                    canvas.drawRoundRect(cellRect, cornerRadiusPx, cornerRadiusPx, donePaint)
                }
                DayStatus.MISSED -> {
                    canvas.drawRoundRect(cellRect, cornerRadiusPx, cornerRadiusPx, missedPaint)
                }
                DayStatus.TODAY_PENDING -> {
                    canvas.drawRoundRect(cellRect, cornerRadiusPx, cornerRadiusPx, todayFillPaint)
                    strokeRect.set(
                        cellRect.left + halfStroke,
                        cellRect.top + halfStroke,
                        cellRect.right - halfStroke,
                        cellRect.bottom - halfStroke
                    )
                    canvas.drawRoundRect(strokeRect, cornerRadiusPx, cornerRadiusPx, todayStrokePaint)
                }
                DayStatus.OUT_OF_RANGE -> {
                    canvas.drawRoundRect(cellRect, cornerRadiusPx, cornerRadiusPx, outOfRangePaint)
                }
            }

            if (cell.date == selectedDate) {
                strokeRect.set(
                    cellRect.left + halfStroke,
                    cellRect.top + halfStroke,
                    cellRect.right - halfStroke,
                    cellRect.bottom - halfStroke
                )
                canvas.drawRoundRect(strokeRect, cornerRadiusPx, cornerRadiusPx, selectedStrokePaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                val cell = findCellAt(event.x, event.y)
                if (cell != null) {
                    selectDate(cell.date)
                    performClick()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun findCellAt(x: Float, y: Float): HabitDayCell? {
        if (cells.isEmpty()) return null
        val relX = x - (paddingLeft + gridPaddingPx)
        val relY = y - (paddingTop + gridPaddingPx)
        if (relX < 0f || relY < 0f) return null

        val step = cellSizePx + cellGapPx
        val col = (relX / step).toInt()
        val row = (relY / step).toInt()
        if (row !in 0..6) return null

        val inCellX = relX - col * step
        val inCellY = relY - row * step
        if (inCellX > cellSizePx || inCellY > cellSizePx) return null

        val index = col * 7 + row
        return cells.getOrNull(index)
    }

    private fun updateAccessibilityDescription() {
        val doneCount = cells.count { it.status == DayStatus.DONE }
        val missedCount = cells.count { it.status == DayStatus.MISSED }
        val selected = selectedDate?.let { d -> cells.firstOrNull { it.date == d } }
        contentDescription = if (selected != null) {
            "Done: $doneCount, Missed: $missedCount, Selected: ${selected.date} ${statusLabel(selected.status)}"
        } else {
            "Done: $doneCount, Missed: $missedCount"
        }
    }

    companion object {
        fun statusLabel(status: DayStatus): String {
            return when (status) {
                DayStatus.DONE -> "Done"
                DayStatus.MISSED -> "Missed"
                DayStatus.TODAY_PENDING -> "Today"
                DayStatus.OUT_OF_RANGE -> "Outside range"
            }
        }
    }
}
