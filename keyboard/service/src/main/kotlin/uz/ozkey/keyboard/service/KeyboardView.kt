package uz.ozkey.keyboard.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import java.util.Locale
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyConfig
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.keyboard.engine.KeyboardState
import uz.ozkey.keyboard.engine.fnKey

/** Draws the whole keyboard on one canvas. TalkBack support is not implemented yet. */
@SuppressLint("ViewConstructor")
class KeyboardView(
    context: Context,
    initialLayouts: Map<LayerId, KeyboardLayout>,
    private val onKey: (KeyAction) -> Unit,
    private val onPress: (View) -> Unit,
) : View(context) {

    private class Cell(val key: KeyConfig, val bounds: RectF)
    private class Touch(val cell: Cell, var consumed: Boolean = false, var timer: Runnable? = null)

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val touches = LinkedHashMap<Int, Touch>()
    private var cells = emptyList<Cell>()
    private var bottomInset = 0
    private val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES

    var state = KeyboardState()
        set(value) {
            val relayout = value.layer != field.layer || showsToolbar(value) != showsToolbar(field)
            field = value
            if (relayout) {
                cancelTouches()
                requestLayout()
                layoutCells()
            }
            invalidate()
        }

    var layouts = initialLayouts
        set(value) { field = value; cancelTouches(); layoutCells(); invalidate() }

    var rowsHeightDp = 220
        set(value) { field = value; requestLayout() }

    var developerRow = true
        set(value) { field = value; requestLayout(); layoutCells(); invalidate() }

    private fun showsToolbar(s: KeyboardState) = developerRow && s.policy.developerModeAllowed
    private fun toolbarHeight() = if (showsToolbar(state)) TOOLBAR_DP * density else 0f

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val height = rowsHeightDp * density + toolbarHeight() + bottomInset
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), height.toInt())
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            if (bottom != bottomInset) { bottomInset = bottom; requestLayout() }
        }
        return insets
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutCells()

    private fun layoutCells() {
        val result = mutableListOf<Cell>()
        fun addRow(keys: List<KeyConfig>, top: Float, height: Float, units: Float) {
            val total = keys.sumOf { it.widthWeight.toDouble() }.toFloat()
            val unit = width / maxOf(units, total)
            var x = (width - total * unit) / 2
            for (key in keys) {
                result += Cell(key, RectF(x, top, x + key.widthWeight * unit, top + height))
                x += key.widthWeight * unit
            }
        }
        val toolbar = toolbarHeight()
        if (toolbar > 0) layouts[LayerId.DEVELOPER]?.rows?.firstOrNull()?.let { addRow(it.keys, 0f, toolbar, 0f) }
        layouts[state.layer]?.rows?.let { rows ->
            val scale = rowsHeightDp * density / rows.sumOf { it.heightWeight.toDouble() }.toFloat()
            val units = rows.maxOf { row -> row.keys.sumOf { it.widthWeight.toDouble() }.toFloat() }
            var y = toolbar
            for (row in rows) {
                addRow(row.keys, y, row.heightWeight * scale, units)
                y += row.heightWeight * scale
            }
        }
        cells = result
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(if (dark) 0xFF121416.toInt() else 0xFFE1E4E8.toInt())
        val gap = 2 * density
        val pressed = touches.values.map { it.cell.key.id }
        for (cell in cells) {
            val modifier = (cell.key.action as? KeyAction.ToggleModifier)?.modifier
            val modifierState = modifier?.let(state::stateOf) ?: ModifierState.INACTIVE
            paint.color = when {
                modifierState == ModifierState.LOCKED -> 0xFF00897B.toInt()
                modifierState != ModifierState.INACTIVE || cell.key.id in pressed -> 0xFF4DB6AC.toInt()
                dark -> 0xFF2A2E33.toInt()
                else -> 0xFFFFFFFF.toInt()
            }
            val b = cell.bounds
            canvas.drawRoundRect(b.left + gap, b.top + gap, b.right - gap, b.bottom - gap, 6 * density, 6 * density, paint)
            val label = label(cell.key)
            paint.color = when {
                !cell.key.enabled -> 0xFF777B80.toInt()
                cell.key.id in SPECIAL_LETTERS -> if (dark) 0xFF7FD1C1.toInt() else 0xFF00695A.toInt()
                dark -> 0xFFE3E5E8.toInt()
                else -> 0xFF191C1E.toInt()
            }
            paint.textSize = (if (label.length > 1) 12 else 20) * resources.displayMetrics.scaledDensityCompat()
            canvas.drawText(label, b.centerX(), b.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }

    private fun label(key: KeyConfig): String {
        val special = (key.action as? KeyAction.SendKey)?.key
        if (special != null && state.isActive(ModifierKey.FN)) {
            fnKey(special)?.let { return FN_LABELS.getValue(it) }
        }
        val upper = state.isActive(ModifierKey.SHIFT) && key.action is KeyAction.CommitText && key.label.length == 1
        return if (upper) key.label.uppercase(Locale.ROOT) else key.label
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Fast typing: a new finger commits the keys still held, keeping their order.
                touches.values.toList().forEach(::release)
                val x = event.getX(index)
                val y = event.getY(index)
                val cell = cells.firstOrNull { it.bounds.contains(x, y) && it.key.enabled } ?: return true
                val touch = Touch(cell)
                touches[id] = touch
                onPress(this)
                schedule(touch)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> touches.remove(id)?.let(::release)
            MotionEvent.ACTION_CANCEL -> cancelTouches()
        }
        invalidate()
        return true
    }

    private fun schedule(touch: Touch) {
        val action = touch.cell.key.action
        val repeats = action == KeyAction.Backspace ||
            action is KeyAction.SendKey && action.key != SpecialKey.TAB && action.key != SpecialKey.ESCAPE
        val long = touch.cell.key.longPressAction
        // A one-shot modifier applies to a single press, so such a key must not auto-repeat.
        val oneShot = state.modifiers.values.any { it == ModifierState.LATCHED }
        if (repeats && oneShot || !repeats && long == null) return
        val timer = object : Runnable {
            override fun run() {
                touch.consumed = true
                if (repeats) {
                    onKey(action)
                    postDelayed(this, REPEAT_MS)
                } else {
                    long?.let(onKey)
                }
            }
        }
        touch.timer = timer
        postDelayed(timer, LONG_PRESS_MS)
    }

    private fun release(touch: Touch) {
        touch.timer?.let(::removeCallbacks)
        if (!touch.consumed) {
            touch.consumed = true
            onKey(touch.cell.key.action)
        }
    }

    fun cancelTouches() {
        touches.values.forEach { t -> t.timer?.let(::removeCallbacks); t.consumed = true }
        touches.clear()
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        super.onDetachedFromWindow()
    }

    private fun android.util.DisplayMetrics.scaledDensityCompat() =
        android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f, this)

    companion object {
        const val TOOLBAR_DP = 40
        private const val LONG_PRESS_MS = 400L
        private const val REPEAT_MS = 60L
        private val FN_LABELS = mapOf(
            SpecialKey.HOME to "HOME",
            SpecialKey.END to "END",
            SpecialKey.PAGE_UP to "PGUP",
            SpecialKey.PAGE_DOWN to "PGDN",
            SpecialKey.INSERT to "INS",
            SpecialKey.FORWARD_DELETE to "DEL",
        )
        private val SPECIAL_LETTERS = setOf("ö", "ğ", "ş", "ç")
    }
}
