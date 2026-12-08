package uz.ozkey.core.model

/** Position of a key inside a layout. */
data class KeyPosition(val row: Int, val index: Int)

fun KeyboardLayout.keyAt(p: KeyPosition): KeyConfig? = rows.getOrNull(p.row)?.keys?.getOrNull(p.index)

private fun KeyboardLayout.editRow(row: Int, change: (KeyRow) -> KeyRow) =
    copy(rows = rows.mapIndexed { i, r -> if (i == row) change(r) else r })

fun KeyboardLayout.replaceKey(p: KeyPosition, key: KeyConfig) =
    editRow(p.row) { r -> r.copy(keys = r.keys.mapIndexed { i, k -> if (i == p.index) key else k }) }

fun KeyboardLayout.swapKeys(a: KeyPosition, b: KeyPosition): KeyboardLayout {
    val first = keyAt(a) ?: return this
    val second = keyAt(b) ?: return this
    return replaceKey(a, second).replaceKey(b, first)
}

/** Inserts a new text key after [p]. */
fun KeyboardLayout.addKeyAfter(p: KeyPosition): KeyboardLayout {
    val used = rows.flatMap { it.keys }.map { it.id }.toSet()
    val id = generateSequence(1) { it + 1 }.map { "custom$it" }.first { it !in used }
    val key = KeyConfig(id = id, label = "?", action = KeyAction.CommitText("?"))
    return editRow(p.row) { r -> r.copy(keys = r.keys.toMutableList().apply { add(p.index + 1, key) }) }
}

/** Removes a key; a row left empty disappears. */
fun KeyboardLayout.removeKey(p: KeyPosition): KeyboardLayout {
    val changed = editRow(p.row) { r -> r.copy(keys = r.keys.filterIndexed { i, _ -> i != p.index }) }
    return changed.copy(rows = changed.rows.filter { it.keys.isNotEmpty() })
}

fun KeyboardLayout.setRowHeight(row: Int, weight: Float) = editRow(row) { it.copy(heightWeight = weight) }
