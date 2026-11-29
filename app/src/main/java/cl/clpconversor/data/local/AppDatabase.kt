package cl.clpconversor.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Caché local. Versión 2: indicadores en % y valores futuros de la UF.
 * Al cambiar de versión se borra y se vuelve a descargar (ver DatabaseModule);
 * las alertas y ajustes del usuario viven en DataStore, así que no se pierden.
 */
@Database(
    entities = [QuoteEntity::class, HistoryEntity::class, RateEntity::class, FutureValueEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun quotesDao(): QuotesDao
}
