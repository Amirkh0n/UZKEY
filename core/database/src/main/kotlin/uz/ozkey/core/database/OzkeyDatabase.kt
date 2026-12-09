package uz.ozkey.core.database

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

/** User data. The read-only dictionary gets its own database in Sprint 6. */
@Database(
    entities = [
        LayoutEntity::class,
        KeyEntity::class,
        ThemeEntity::class,
        ProfileEntity::class,
        SnippetEntity::class,
        ProfileSnippetEntity::class,
        UserWordEntity::class,
        ClipboardItemEntity::class,
        AppProfileRuleEntity::class,
        TypingPreferenceEntity::class,
        LanguageSettingEntity::class,
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class OzkeyDatabase : RoomDatabase() {
    abstract fun layoutDao(): LayoutDao
    abstract fun profileDao(): ProfileDao
    abstract fun snippetDao(): SnippetDao
    abstract fun themeDao(): ThemeDao
    abstract fun appRuleDao(): AppRuleDao
    abstract fun userWordDao(): UserWordDao
    abstract fun clipboardDao(): ClipboardDao
}
