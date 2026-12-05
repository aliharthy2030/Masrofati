package sa.harithi.masrofati.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import sa.harithi.masrofati.core.common.FinancialPeriod

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    /** يوم بداية الشهر المالي (1–28)، مثل 27 لموعد الراتب. */
    val monthStartDay: Int = 1,
    /** الميزانية الشهرية العامة بالهللة؛ 0 = بلا ميزانية. */
    val monthlyBudget: Long = 0L,
    /** آخر تصنيف استُخدم، يُختار تلقائيًا لتسريع الإضافة. */
    val lastCategoryId: Long = 0L,
    /** اسم نمط الألوان (انظر AppPalette). */
    val palette: String = "TEAL",
)

// DataStore للإعدادات غير الحساسة فقط.
interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setMonthStartDay(day: Int)
    suspend fun setMonthlyBudget(halalas: Long)
    suspend fun setLastCategory(id: Long)
    suspend fun setPalette(name: String)
}

@Singleton
class UserSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val MONTH_START = intPreferencesKey("month_start_day")
        val BUDGET = longPreferencesKey("monthly_budget")
        val LAST_CATEGORY = longPreferencesKey("last_category")
        val PALETTE = stringPreferencesKey("palette")
    }

    override val settings: Flow<UserSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            UserSettings(
                themeMode = prefs[Keys.THEME]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[Keys.DYNAMIC] ?: false,
                monthStartDay = (prefs[Keys.MONTH_START] ?: 1)
                    .coerceIn(FinancialPeriod.MIN_START_DAY, FinancialPeriod.MAX_START_DAY),
                monthlyBudget = (prefs[Keys.BUDGET] ?: 0L).coerceAtLeast(0L),
                lastCategoryId = prefs[Keys.LAST_CATEGORY] ?: 0L,
                palette = prefs[Keys.PALETTE] ?: "TEAL",
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC] = enabled }
    }

    override suspend fun setMonthStartDay(day: Int) {
        dataStore.edit {
            it[Keys.MONTH_START] = day.coerceIn(FinancialPeriod.MIN_START_DAY, FinancialPeriod.MAX_START_DAY)
        }
    }

    override suspend fun setMonthlyBudget(halalas: Long) {
        dataStore.edit { it[Keys.BUDGET] = halalas.coerceAtLeast(0L) }
    }

    override suspend fun setLastCategory(id: Long) {
        dataStore.edit { it[Keys.LAST_CATEGORY] = id }
    }

    override suspend fun setPalette(name: String) {
        dataStore.edit { it[Keys.PALETTE] = name }
    }
}
