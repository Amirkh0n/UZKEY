package uz.ozkey.keyboard.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import java.util.Locale
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyConfig
import uz.ozkey.core.model.KeyboardSettings
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.ModifierKey
import uz.ozkey.core.model.ModifierState
import uz.ozkey.core.model.OneHandMode
import uz.ozkey.core.model.SpecialKey
import uz.ozkey.keyboard.engine.KeyboardState
import uz.ozkey.keyboard.engine.Point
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
    private class Touch(val cell: Cell, var consumed: Boolean = false, var timer: Runnable? = null) {
        var anchorX = 0f
        var anchorY = 0f
        var axis = 0 // 0 undecided, 1 horizontal, 2 vertical
        var trace: MutableList<Point>? = null
        var swiping = false
    }

    /** Letter centres and key width accompany the trace so the caller can recognise the word. */
    var onSwipe: ((List<Point>, Map<Char, Point>, Float) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val touches = LinkedHashMap<Int, Touch>()
    private var cells = emptyList<Cell>()
    private var bottomInset = 0
    private var keyboardLeft = 0f
    private var keyboardWidth = 0f
    private val background = Paint()

    var style = KeyboardStyle.from(KeyboardSettings(), null, resources.configuration)
        set(value) {
            field = value
            paint.typeface = value.typeface
            requestLayout()
            layoutCells()
            invalidate()
        }

    /** Panel buttons and the active profile's words; null hides the row. */
    var spaceLabel: String = ""
        set(value) { field = value; invalidate() }

    var profileRow: List<KeyConfig>? = null
        set(value) { field = value; cancelTouches(); requestLayout(); layoutCells(); invalidate() }

    private fun profileHeight() =
        if (profileRow != null && state.policy.developerModeAllowed && !state.policy.rawTerminal ||
            profileRow != null && state.policy.rawTerminal) TOOLBAR_DP * density else 0f

    var state = KeyboardState()
        set(value) {
            val relayout = value.layer != field.layer || showsToolbar(value) != showsToolbar(field)
            val reword = value.suggestions != field.suggestions
            field = value
            if (reword && !relayout) layoutCells()
            if (relayout) {
                cancelTouches()
                requestLayout()
                layoutCells()
            }
            invalidate()
        }

    var layouts = initialLayouts
        set(value) { field = value; cancelTouches(); layoutCells(); invalidate() }


    private fun showsToolbar(s: KeyboardState) = style.developerRow && s.policy.developerModeAllowed
    private fun toolbarHeight() = if (showsToolbar(state)) TOOLBAR_DP * density else 0f

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val height = style.rowsHeightDp * density + profileHeight() + toolbarHeight() + bottomInset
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
        // A narrower keyboard sits in the middle or on the side chosen by one-hand mode.
        keyboardWidth = width * style.widthPercent / 100f
        keyboardLeft = when (style.oneHandMode) {
            OneHandMode.LEFT -> 0f
            OneHandMode.RIGHT -> width - keyboardWidth
            OneHandMode.OFF -> (width - keyboardWidth) / 2
        }
        fun addRow(keys: List<KeyConfig>, top: Float, height: Float, units: Float) {
            val total = keys.sumOf { it.widthWeight.toDouble() }.toFloat()
            val unit = keyboardWidth / maxOf(units, total)
            var x = keyboardLeft + (keyboardWidth - total * unit) / 2
            for (key in keys) {
                result += Cell(key, RectF(x, top, x + key.widthWeight * unit, top + height))
                x += key.widthWeight * unit
            }
        }
        val extra = profileHeight()
        if (extra > 0) {
            val row = if (state.suggestions.isEmpty()) profileRow else suggestionKeys(state.suggestions)
            row?.takeIf { it.isNotEmpty() }?.let { addRow(it, 0f, extra, 0f) }
        }
        val toolbar = extra + toolbarHeight()
        if (toolbarHeight() > 0) {
            layouts[LayerId.DEVELOPER]?.rows?.firstOrNull()?.let { addRow(it.keys, extra, toolbarHeight(), 0f) }
        }
        layouts[state.layer]?.rows?.let { rows ->
            val scale = style.rowsHeightDp * density / rows.sumOf { it.heightWeight.toDouble() }.toFloat()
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
        val theme = style.theme
        background.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            theme.background.argb(), theme.backgroundEnd.argb(), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), background)
        val gap = style.keySpacingDp * density / 2
        val radius = style.cornerRadiusDp * density
        val pressed = touches.values.map { it.cell.key.id }
        for (cell in cells) {
            val modifier = (cell.key.action as? KeyAction.ToggleModifier)?.modifier
            val modifierState = modifier?.let(state::stateOf) ?: ModifierState.INACTIVE
            val fill = when {
                modifierState == ModifierState.LOCKED -> theme.accent
                cell.key.action is KeyAction.Enter && cell.key.id !in pressed -> theme.accent
                modifierState != ModifierState.INACTIVE || cell.key.id in pressed -> theme.pressed
                else -> theme.key
            }.argb()
            val b = cell.bounds
            paint.style = Paint.Style.FILL
            paint.color = fill
            paint.alpha = Color.alpha(fill) * style.keyOpacityPercent / 100
            canvas.drawRoundRect(b.left + gap, b.top + gap, b.right - gap, b.bottom - gap, radius, radius, paint)
            val border = theme.border.argb()
            if (Color.alpha(border) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = density
                paint.color = border
                canvas.drawRoundRect(b.left + gap, b.top + gap, b.right - gap, b.bottom - gap, radius, radius, paint)
                paint.style = Paint.Style.FILL
            }
            val label = label(cell.key)
            paint.color = (if (cell.key.id in SPECIAL_LETTERS) theme.specialText else theme.keyText).argb()
            if (!cell.key.enabled) paint.alpha = 90
            val size = if (label.length > 1) style.fontSizeSp * 0.6f else style.fontSizeSp.toFloat()
            paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, resources.displayMetrics)
            // Long words shrink until they fit their key.
            val room = b.width() - gap * 2 - 4 * density
            val wanted = paint.measureText(label)
            if (wanted > room) paint.textSize *= room / wanted
            val hint = (cell.key.longPressAction as? KeyAction.CommitText)?.text
                ?.takeIf { cell.key.action is KeyAction.CommitText && label.length == 1 }
            val shift = if (hint != null) -b.height() * 0.1f else 0f
            canvas.drawText(label, b.centerX(), b.centerY() + shift - (paint.ascent() + paint.descent()) / 2, paint)
            if (hint != null) {
                paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, style.fontSizeSp * 0.5f, resources.displayMetrics)
                paint.color = theme.keyText.argb()
                paint.alpha = 140
                canvas.drawText(hint, b.centerX(), b.bottom - gap - 3 * density - paint.descent(), paint)
            }
        }
    }

    private fun String.argb() = Color.parseColor(this)

    private fun label(key: KeyConfig): String {
        val special = (key.action as? KeyAction.SendKey)?.key
        if (special != null && state.isActive(ModifierKey.FN)) {
            fnKey(special)?.let { return FN_LABELS.getValue(it) }
        }
        if (key.id == " " && spaceLabel.isNotEmpty()) return spaceLabel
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
                touch.anchorX = x
                touch.anchorY = y
                if (onSwipe != null && cell.letter() != null && event.pointerCount == 1) {
                    touch.trace = mutableListOf(Point(x, y))
                }
                touches[id] = touch
                onPress(this)
                schedule(touch)
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                touches[event.getPointerId(i)]?.let { move(it, event.getX(i), event.getY(i)) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> touches.remove(id)?.let(::release)
            MotionEvent.ACTION_CANCEL -> cancelTouches()
        }
        invalidate()
        return true
    }

    private fun Cell.letter() = (key.action as? KeyAction.CommitText)?.text?.singleOrNull()?.takeIf(Char::isLetter)

    private fun move(touch: Touch, x: Float, y: Float) {
        val key = touch.cell.key
        val isSpace = (key.action as? KeyAction.CommitText)?.text == " "
        if (isSpace) {
            // One long slide along the space bar switches the language.
            if (!touch.consumed && kotlin.math.abs(x - touch.anchorX) >= LANGUAGE_SLIDE_DP * density) {
                touch.consumed = true
                onKey(KeyAction.NextLanguage)
            }
            return
        }
        // Sliding over the keys moves the cursor, unless swipe typing owns letter keys.
        if (touch.trace == null && key.action != KeyAction.Backspace && !touch.consumed || touch.axis != 0) {
            val dx = x - touch.anchorX
            val dy = y - touch.anchorY
            if (touch.axis == 0 && maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) >= CURSOR_START_DP * density) {
                touch.axis = if (kotlin.math.abs(dx) >= kotlin.math.abs(dy)) 1 else 2
                touch.timer?.let(::removeCallbacks)
                touch.consumed = true
            }
            when (touch.axis) {
                1 -> {
                    val step = CURSOR_STEP_X_DP * density
                    while (kotlin.math.abs(x - touch.anchorX) >= step) {
                        val right = x > touch.anchorX
                        touch.anchorX += if (right) step else -step
                        onKey(KeyAction.SendKey(if (right) SpecialKey.RIGHT else SpecialKey.LEFT))
                    }
                }
                2 -> {
                    val step = CURSOR_STEP_Y_DP * density
                    while (kotlin.math.abs(y - touch.anchorY) >= step) {
                        val down = y > touch.anchorY
                        touch.anchorY += if (down) step else -step
                        onKey(KeyAction.SendKey(if (down) SpecialKey.DOWN else SpecialKey.UP))
                    }
                }
            }
            if (touch.axis != 0) return
        }
        val trace = touch.trace ?: return
        trace += Point(x, y)
        if (!touch.swiping && !touch.cell.bounds.contains(x, y) &&
            kotlin.math.abs(x - touch.cell.bounds.centerX()) + kotlin.math.abs(y - touch.cell.bounds.centerY()) >
            touch.cell.bounds.width() * 1.2f
        ) {
            touch.swiping = true
            touch.timer?.let(::removeCallbacks)
        }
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
        val trace = touch.trace
        if (touch.swiping && trace != null && !touch.consumed) {
            touch.consumed = true
            val letters = cells.mapNotNull { c -> c.letter()?.let { it to Point(c.bounds.centerX(), c.bounds.centerY()) } }
            onSwipe?.invoke(trace, letters.toMap(), touch.cell.bounds.width())
            return
        }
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

    companion object {
        const val TOOLBAR_DP = 40
        private const val LONG_PRESS_MS = 400L
        private const val REPEAT_MS = 60L
        private const val LANGUAGE_SLIDE_DP = 60
        private const val CURSOR_START_DP = 22
        private const val CURSOR_STEP_X_DP = 16
        private const val CURSOR_STEP_Y_DP = 30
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
