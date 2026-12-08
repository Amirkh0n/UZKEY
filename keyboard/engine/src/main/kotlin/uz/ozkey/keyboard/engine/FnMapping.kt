package uz.ozkey.keyboard.engine

import uz.ozkey.core.model.SpecialKey

/** What a key becomes while FN is active, or null when FN does not change it. */
fun fnKey(key: SpecialKey): SpecialKey? = when (key) {
    SpecialKey.LEFT -> SpecialKey.HOME
    SpecialKey.RIGHT -> SpecialKey.END
    SpecialKey.UP -> SpecialKey.PAGE_UP
    SpecialKey.DOWN -> SpecialKey.PAGE_DOWN
    SpecialKey.ESCAPE -> SpecialKey.INSERT
    SpecialKey.TAB -> SpecialKey.FORWARD_DELETE
    SpecialKey.BACKSPACE -> SpecialKey.FORWARD_DELETE
    else -> null
}
