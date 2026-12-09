package uz.ozkey.data

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import uz.ozkey.core.database.OzkeyDatabase
import uz.ozkey.core.model.AppRuleRepository
import uz.ozkey.core.model.ClipboardRepository
import uz.ozkey.core.model.DictionaryRepository
import uz.ozkey.core.model.KeyboardLayout
import uz.ozkey.core.model.ProfileRepository
import uz.ozkey.core.model.SnippetRepository
import uz.ozkey.core.model.LayoutRepository
import uz.ozkey.core.model.ThemeRepository

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideLayoutRepository(
        @ApplicationContext context: Context,
        database: OzkeyDatabase,
    ): LayoutRepository {
        val builtin = listOf("letters", "numbers", "symbols", "developer")
            .map { name -> context.assets.open("layouts/$name.json").bufferedReader().use { it.readText() } }
            .map { Json.decodeFromString<KeyboardLayout>(it) }
            .associateBy { it.layer }
        return RoomLayoutRepository(database.layoutDao(), builtin, Json.decodeFromString(context.asset("layouts/letters_ru.json")),
            Json.decodeFromString(context.asset("layouts/letters_en.json")))
    }

    @Provides
    @Singleton
    fun provideThemeRepository(database: OzkeyDatabase): ThemeRepository = RoomThemeRepository(database.themeDao())

    @Provides
    @Singleton
    fun provideSnippetRepository(@ApplicationContext context: Context, database: OzkeyDatabase): SnippetRepository =
        RoomSnippetRepository(database, Json.decodeFromString(context.asset("snippets.json")))

    @Provides
    @Singleton
    fun provideProfileRepository(@ApplicationContext context: Context, database: OzkeyDatabase): ProfileRepository =
        RoomProfileRepository(database, Json.decodeFromString(context.asset("profiles.json")))

    @Provides
    @Singleton
    fun provideClipboardRepository(database: OzkeyDatabase): ClipboardRepository = RoomClipboardRepository(database)

    @Provides
    @Singleton
    fun provideDictionaryRepository(@ApplicationContext context: Context, database: OzkeyDatabase): DictionaryRepository =
        RoomDictionaryRepository(database.userWordDao()) { language -> context.asset("dict/$language.txt") }

    @Provides
    @Singleton
    fun provideAppRuleRepository(database: OzkeyDatabase): AppRuleRepository = RoomAppRuleRepository(database.appRuleDao())

    private fun Context.asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }
}
