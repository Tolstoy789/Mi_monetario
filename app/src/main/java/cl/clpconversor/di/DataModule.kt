package cl.clpconversor.di

import android.content.Context
import androidx.room.Room
import cl.clpconversor.data.ai.LiteRtModelRepository
import cl.clpconversor.data.local.AppDatabase
import cl.clpconversor.data.local.QuotesDao
import cl.clpconversor.data.repository.QuotesRepositoryImpl
import cl.clpconversor.domain.assistant.LocalModelRepository
import cl.clpconversor.domain.repository.QuotesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "clp_conversor.db")
            // Es sólo un caché: si cambia el esquema se puede rehacer desde internet.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideQuotesDao(db: AppDatabase): QuotesDao = db.quotesDao()

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemUTC()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindQuotesRepository(impl: QuotesRepositoryImpl): QuotesRepository

    @Binds
    @Singleton
    abstract fun bindLocalModelRepository(impl: LiteRtModelRepository): LocalModelRepository
}
