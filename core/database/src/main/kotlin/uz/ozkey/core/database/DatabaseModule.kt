package uz.ozkey.core.database

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    // No destructive fallback: a missing migration must fail loudly, not erase user data.
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): OzkeyDatabase =
        Room.databaseBuilder<OzkeyDatabase>(context, "ozkey.db")
            .setDriver(AndroidSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
}
