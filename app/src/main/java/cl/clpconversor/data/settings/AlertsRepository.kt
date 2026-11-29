package cl.clpconversor.data.settings

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cl.clpconversor.domain.model.AlertCondition
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.PriceAlert
import cl.clpconversor.domain.model.Quote
import cl.clpconversor.domain.usecase.AlertEvaluator
import cl.clpconversor.domain.usecase.AlertFiring
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Alertas de precio, guardadas como JSON en el DataStore de ajustes.
 * (No van en Room porque esa base es un caché que se puede borrar al cambiar de versión.)
 */
@Singleton
class AlertsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {
    private val alertsKey = stringPreferencesKey("price_alerts")
    private val serializer = ListSerializer(PriceAlert.serializer())

    val alerts: Flow<List<PriceAlert>> = dataStore.data.map { decode(it[alertsKey]) }.distinctUntilChanged()

    suspend fun add(instrument: Instrument, condition: AlertCondition, threshold: Double) {
        val alert = PriceAlert(
            id = UUID.randomUUID().toString(),
            instrument = instrument.name,
            condition = condition,
            threshold = threshold,
            createdAtMillis = System.currentTimeMillis(),
        )
        update { it + alert }
    }

    suspend fun remove(id: String) = update { list -> list.filterNot { it.id == id } }

    suspend fun setEnabled(id: String, enabled: Boolean) = update { list ->
        list.map { if (it.id == id) it.copy(enabled = enabled, armed = true) else it }
    }

    /** Revisa las alertas con los valores nuevos, guarda su estado y devuelve las que hay que avisar. */
    suspend fun evaluate(quotes: List<Quote>): List<AlertFiring> {
        var firings: List<AlertFiring> = emptyList()
        val byInstrument = quotes.associateBy { it.instrument }
        update { list ->
            val evaluation = AlertEvaluator.evaluate(list, byInstrument)
            firings = evaluation.firings
            evaluation.updated
        }
        return firings
    }

    private suspend fun update(transform: (List<PriceAlert>) -> List<PriceAlert>) {
        dataStore.edit { prefs ->
            val next = transform(decode(prefs[alertsKey]))
            prefs[alertsKey] = json.encodeToString(serializer, next)
        }
    }

    private fun decode(text: String?): List<PriceAlert> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(serializer, text) }
            .onFailure { Log.w("AlertsRepository", "Alertas ilegibles, se ignoran", it) }
            .getOrDefault(emptyList())
    }
}
