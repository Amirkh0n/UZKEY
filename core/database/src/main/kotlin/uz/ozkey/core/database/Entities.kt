package uz.ozkey.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

// Enum-like values are stored as text so that renaming a Kotlin type cannot corrupt data.

@Entity(
    tableName = "keyboard_layouts",
)
data class LayoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "language_tag") val languageTag: String,
    val layer: String,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
)

@Entity(
    tableName = "key_configurations",
    foreignKeys = [
        ForeignKey(
            entity = LayoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["layout_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["layout_id", "row_index", "position"], unique = true)],
)
data class KeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "layout_id") val layoutId: Long,
    @ColumnInfo(name = "row_index") val rowIndex: Int,
    val position: Int,
    val label: String,
    @ColumnInfo(name = "action_json") val actionJson: String,
    @ColumnInfo(name = "long_press_json") val longPressJson: String? = null,
    @ColumnInfo(name = "width_weight") val widthWeight: Float = 1f,
    val enabled: Boolean = true,
    @ColumnInfo(name = "row_height", defaultValue = "1.0") val rowHeight: Float = 1f,
)

@Entity(tableName = "themes", indices = [Index(value = ["name"], unique = true)])
data class ThemeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
    @ColumnInfo(name = "colors_json") val colorsJson: String,
    @ColumnInfo(name = "corner_radius") val cornerRadius: Int,
    @ColumnInfo(name = "key_spacing") val keySpacing: Int,
    @ColumnInfo(name = "font_family") val fontFamily: String,
)

@Entity(
    tableName = "keyboard_profiles",
    foreignKeys = [
        // A layout in use cannot be deleted.
        ForeignKey(entity = LayoutEntity::class, parentColumns = ["id"], childColumns = ["layout_id"]),
        ForeignKey(
            entity = ThemeEntity::class,
            parentColumns = ["id"],
            childColumns = ["theme_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["name"], unique = true), Index("layout_id"), Index("theme_id")],
)
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    @ColumnInfo(name = "layout_id") val layoutId: Long,
    @ColumnInfo(name = "theme_id") val themeId: Long? = null,
    @ColumnInfo(name = "autocorrect_policy") val autocorrectPolicy: String,
    @ColumnInfo(name = "auto_pairing") val autoPairing: Boolean,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean = false,
)

@Entity(tableName = "snippets", indices = [Index("trigger"), Index("language")])
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val language: String,
    val category: String,
    val trigger: String? = null,
    val favorite: Boolean = false,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "profile_snippets",
    primaryKeys = ["profile_id", "snippet_id"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SnippetEntity::class,
            parentColumns = ["id"],
            childColumns = ["snippet_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("snippet_id")],
)
data class ProfileSnippetEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    @ColumnInfo(name = "snippet_id") val snippetId: Long,
)

@Entity(tableName = "user_dictionary", indices = [Index(value = ["normalized", "language_tag"], unique = true)])
data class UserWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val normalized: String,
    @ColumnInfo(name = "language_tag") val languageTag: String,
    val frequency: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "clipboard_items", indices = [Index("created_at")])
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val favorite: Boolean = false,
    @ColumnInfo(name = "is_code") val isCode: Boolean = false,
)

@Entity(
    tableName = "app_profile_rules",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profile_id")],
)
data class AppProfileRuleEntity(
    @PrimaryKey @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val enabled: Boolean = true,
)

@Entity(
    tableName = "typing_preferences",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class TypingPreferenceEntity(
    @PrimaryKey @ColumnInfo(name = "profile_id") val profileId: Long,
    @ColumnInfo(name = "tab_mode") val tabMode: String? = null,
    @ColumnInfo(name = "indent_size") val indentSize: Int? = null,
    @ColumnInfo(name = "auto_capitalize") val autoCapitalize: Boolean? = null,
    val suggestions: Boolean? = null,
)

@Entity(
    tableName = "language_settings",
    foreignKeys = [
        ForeignKey(
            entity = LayoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["layout_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("layout_id")],
)
data class LanguageSettingEntity(
    @PrimaryKey @ColumnInfo(name = "language_tag") val languageTag: String,
    val enabled: Boolean,
    val position: Int,
    @ColumnInfo(name = "layout_id") val layoutId: Long? = null,
)
