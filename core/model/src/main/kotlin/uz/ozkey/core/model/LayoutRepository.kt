package uz.ozkey.core.model

import kotlinx.coroutines.flow.Flow

interface LayoutRepository {
    val builtin: Map<LayerId, KeyboardLayout>

    /** Cyrillic letters layer used while the language is Russian. Not editable yet. */
    val russian: KeyboardLayout

    /** Built-in layouts with the user's saved layouts laid over them. */
    val layouts: Flow<Map<LayerId, KeyboardLayout>>

    /** @throws IllegalArgumentException when [LayoutValidator] rejects the layout. */
    suspend fun save(layout: KeyboardLayout)

    suspend fun reset(layer: LayerId)
}
