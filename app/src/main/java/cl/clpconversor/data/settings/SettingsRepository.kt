package cl.clpconversor.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cl.clpconversor.domain.model.Instrument
import cl.clpconversor.domain.model.LastConversion
import cl.clpconversor.domain.model.SyncInterval
import cl.clpconversor.domain.model.SyncSettings
import cl.clpconversor.domain.model.ThemeMode
import cl.clpconversor.domain.usecase.Afp
import cl.clpconversor.domain.usecase.ContractType
import cl.clpconversor.domain.usecase.HealthPlan
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Preferencias del usuario: apariencia, actualización, favoritos y última conversión. */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val intervalKey = stringPreferencesKey("sync_interval")
    private val wifiOnlyKey = booleanPreferencesKey("sync_wifi_only")
    private val favoritesKey = stringPreferencesKey("favorites")
    private val lastInputKey = stringPreferencesKey("last_input")
    private val lastFromKey = stringPreferencesKey("last_from")
    private val lastToKey = stringPreferencesKey("last_to")
    private val salaryKey = stringPreferencesKey("salary_profile")

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        prefs[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK
    }.distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[themeKey] = mode.name }
    }

    val syncSettings: Flow<SyncSettings> = dataStore.data.map { prefs ->
        SyncSettings(
            interval = prefs[intervalKey]?.let { runCatching { SyncInterval.valueOf(it) }.getOrNull() } ?: SyncInterval.H1,
            wifiOnly = prefs[wifiOnlyKey] ?: false,
        )
    }.distinctUntilChanged()

    suspend fun setSyncInterval(interval: SyncInterval) {
        dataStore.edit { it[intervalKey] = interval.name }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        dataStore.edit { it[wifiOnlyKey] = enabled }
    }

    /** Monedas de los chips del conversor, en el orden elegido. */
    val favorites: Flow<List<Instrument>> = dataStore.data.map { prefs ->
        prefs[favoritesKey]?.let(::decodeInstruments) ?: Instrument.DEFAULT_FAVORITES
    }.distinctUntilChanged()

    suspend fun toggleFavorite(instrument: Instrument) {
        dataStore.edit { prefs ->
            val current = prefs[favoritesKey]?.let(::decodeInstruments) ?: Instrument.DEFAULT_FAVORITES
            val next = if (instrument in current) current - instrument else (current + instrument).take(MAX_FAVORITES)
            prefs[favoritesKey] = next.joinToString(",") { it.name }
        }
    }

    suspend fun lastConversion(): LastConversion? {
        val prefs = dataStore.data.first()
        val input = prefs[lastInputKey] ?: return null
        return LastConversion(
            input = input,
            from = Instrument.fromName(prefs[lastFromKey]),
            to = Instrument.fromName(prefs[lastToKey]),
        )
    }

    suspend fun saveLastConversion(value: LastConversion) {
        dataStore.edit { prefs ->
            prefs[lastInputKey] = value.input
            // Texto vacío = pesos chilenos.
            prefs[lastFromKey] = value.from?.name ?: ""
            prefs[lastToKey] = value.to?.name ?: ""
        }
    }

    /** Datos del sueldo que no cambian de un mes a otro (AFP, salud, contrato). */
    val salaryProfile: Flow<SalaryProfile> = dataStore.data.map { prefs ->
        prefs[salaryKey]?.let(::decodeSalary) ?: SalaryProfile()
    }.distinctUntilChanged()

    /** Cambia el perfil leyendo el valor guardado en la misma operación (sin pisar cambios seguidos). */
    suspend fun updateSalaryProfile(change: (SalaryProfile) -> SalaryProfile) {
        dataStore.edit { prefs ->
            val current = prefs[salaryKey]?.let(::decodeSalary) ?: SalaryProfile()
            prefs[salaryKey] = encodeSalary(change(current))
        }
    }

    private fun encodeSalary(profile: SalaryProfile): String =
        listOf(profile.afp.name, profile.health.name, profile.isaprePlanUf.toString(), profile.contract.name)
            .joinToString("|")

    private fun decodeSalary(text: String): SalaryProfile {
        val parts = text.split('|')
        return SalaryProfile(
            afp = Afp.entries.firstOrNull { it.name == parts.getOrNull(0) } ?: Afp.UNO,
            health = HealthPlan.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: HealthPlan.FONASA,
            isaprePlanUf = parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0,
            contract = ContractType.entries.firstOrNull { it.name == parts.getOrNull(3) } ?: ContractType.INDEFINIDO,
        )
    }

    private fun decodeInstruments(text: String): List<Instrument> =
        text.split(',').mapNotNull { Instrument.fromName(it.trim()) }.distinct()

    companion object {
        const val MAX_FAVORITES = 8
    }
}

data class SalaryProfile(
    val afp: Afp = Afp.UNO,
    val health: HealthPlan = HealthPlan.FONASA,
    val isaprePlanUf: Double = 0.0,
    val contract: ContractType = ContractType.INDEFINIDO,
)
