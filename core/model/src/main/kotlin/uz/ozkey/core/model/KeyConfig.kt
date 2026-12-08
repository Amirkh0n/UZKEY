package uz.ozkey.core.model

import kotlinx.serialization.Serializable

/** One key of a layout, as defined in TZ section 6. */
@Serializable
data class KeyConfig(
    val id: String,
    val label: String,
    val action: KeyAction,
    val widthWeight: Float = 1f,
    val longPressAction: KeyAction? = null,
    val enabled: Boolean = true,
)

@Serializable
data class KeyRow(val keys: List<KeyConfig>, val heightWeight: Float = 1f)

@Serializable
data class KeyboardLayout(
    val schemaVersion: Int,
    val id: String,
    val layer: LayerId,
    val rows: List<KeyRow>,
)
