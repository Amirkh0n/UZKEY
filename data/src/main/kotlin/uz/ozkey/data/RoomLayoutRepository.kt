package uz.ozkey.data

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.Json
import uz.ozkey.core.database.KeyEntity
import uz.ozkey.core.database.LayoutDao
import uz.ozkey.core.database.LayoutEntity
import uz.ozkey.core.model.KeyAction
import uz.ozkey.core.model.KeyConfig
import uz.ozkey.core.model.KeyRow
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.LayerId
import uz.ozkey.core.model.LayoutRepository
import uz.ozkey.core.model.LayoutValidator

class RoomLayoutRepository(
    private val dao: LayoutDao,
    override val builtin: Map<LayerId, KeyboardLayout>,
    override val russian: KeyboardLayout,
    override val english: KeyboardLayout,
) : LayoutRepository {

    override val layouts = combine(dao.observeCustomLayouts(), dao.observeKeys()) { stored, keys ->
        val byLayout = keys.groupBy { it.layoutId }
        // A row that cannot be read falls back to the built-in layer instead of crashing the IME.
        builtin + stored.mapNotNull { entity ->
            runCatching { toLayout(entity, byLayout[entity.id].orEmpty()) }.getOrNull()
                ?.takeIf { LayoutValidator.problem(it) == null }
        }.associateBy { it.layer }
    }.distinctUntilChanged()

    override suspend fun save(layout: KeyboardLayout) {
        LayoutValidator.problem(layout)?.let { throw IllegalArgumentException(it) }
        val entity = LayoutEntity(
            name = layout.id, languageTag = "uz", layer = layout.layer.name, schemaVersion = layout.schemaVersion,
        )
        val keys = layout.rows.flatMapIndexed { rowIndex, row ->
            row.keys.mapIndexed { position, key ->
                KeyEntity(
                    layoutId = 0,
                    rowIndex = rowIndex,
                    position = position,
                    label = key.label,
                    // The whole key is stored so that its id survives; columns mirror it for queries.
                    actionJson = Json.encodeToString(key),
                    longPressJson = key.longPressAction?.let { Json.encodeToString<KeyAction>(it) },
                    widthWeight = key.widthWeight,
                    enabled = key.enabled,
                    rowHeight = row.heightWeight,
                )
            }
        }
        dao.replaceLayer(entity, keys)
    }

    override suspend fun reset(layer: LayerId) = dao.deleteLayer(layer.name)

    private fun toLayout(entity: LayoutEntity, keys: List<KeyEntity>) = KeyboardLayout(
        schemaVersion = entity.schemaVersion,
        id = entity.name,
        layer = LayerId.valueOf(entity.layer),
        rows = keys.groupBy { it.rowIndex }.toSortedMap().values.map { row ->
            KeyRow(row.sortedBy { it.position }.map { Json.decodeFromString<KeyConfig>(it.actionJson) }, row.first().rowHeight)
        },
    )
}
