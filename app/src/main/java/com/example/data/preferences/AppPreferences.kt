package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dhanvault_prefs")

enum class ThemeMode { LIGHT, DARK, AMOLED }

enum class AppFontOption(val displayName: String) {
    INTER("Inter"),
    PLUS_JAKARTA("Plus Jakarta"),
    DM_SANS("DM Sans"),
    ROBOTO("Roboto"),
    OPEN_SANS("Open Sans"),
    LATO("Lato")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val fontOption: AppFontOption = AppFontOption.INTER,
    val accentColorArgb: Int = 0xFF0F9D76.toInt(), // Emerald Jade
    val isPrivacyMasked: Boolean = false,
    val activeProfile: String = "All", // All, Personal, Family, Official
    val activeFamilyMember: String = "All", // All, Self, Spouse, Parents, Children
    val isFiscalYearAprMar: Boolean = true,
    val enableAutoSuggestions: Boolean = true,
    val enableLiveApiSync: Boolean = true,
    val enableSalaryModule: Boolean = true,
    val enableInsuranceVault: Boolean = true,
    val enableCalculators: Boolean = true,
    val enableQuickTools: Boolean = true,
    val suggestionClearedAtMillis: Long = 0L,
    val isAppLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val pinHash: String = "",
    val decoyPinHash: String = "",
    val lastBackupMillis: Long = 0L,
    val lastBackupSizeBytes: Long = 0L,
    val lastBackupLocation: String = "",
    // User-saved Gold & Silver Bullion rates (0.0 until user enters rates)
    val bullionCity: String = "Delhi",
    val gold24kPer10g: Double = 0.0,
    val gold22kPer10g: Double = 0.0,
    val silverPerKg: Double = 0.0,
    val bullionUpdatedMillis: Long = 0L,
    val currencyCode: String = "INR",
    val customCategoriesCsv: String = ""
)

class AppPreferencesRepository(private val context: Context) {
    private val syncPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("dhanvault_prefs_sync", Context.MODE_PRIVATE)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_OPTION = stringPreferencesKey("font_option")
        val ACCENT_COLOR = intPreferencesKey("accent_color")
        val PRIVACY_MASKED = booleanPreferencesKey("privacy_masked")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val ACTIVE_FAMILY = stringPreferencesKey("active_family")
        val FISCAL_YEAR = booleanPreferencesKey("fiscal_year_apr_mar")
        val ENABLE_AUTO_SUGGESTIONS = booleanPreferencesKey("enable_auto_suggestions")
        val ENABLE_LIVE_API = booleanPreferencesKey("enable_live_api")
        val ENABLE_SALARY = booleanPreferencesKey("enable_salary")
        val ENABLE_INSURANCE = booleanPreferencesKey("enable_insurance")
        val ENABLE_CALCULATORS = booleanPreferencesKey("enable_calculators")
        val ENABLE_QUICK_TOOLS = booleanPreferencesKey("enable_quick_tools")
        val SUGGESTION_CLEARED_AT = longPreferencesKey("suggestion_cleared_at")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val DECOY_PIN_HASH = stringPreferencesKey("decoy_pin_hash")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val LAST_BACKUP_SIZE = longPreferencesKey("last_backup_size")
        val LAST_BACKUP_LOCATION = stringPreferencesKey("last_backup_location")
        val BULLION_CITY = stringPreferencesKey("bullion_city")
        val GOLD_24K_10G = doublePreferencesKey("gold_24k_10g")
        val GOLD_22K_10G = doublePreferencesKey("gold_22k_10g")
        val SILVER_1KG = doublePreferencesKey("silver_1kg")
        val BULLION_UPDATED_MILLIS = longPreferencesKey("bullion_updated_millis")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val CUSTOM_CATEGORIES_CSV = stringPreferencesKey("custom_categories_csv")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        val resolved = UserPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME_MODE] ?: syncPrefs.getString("theme_mode", "DARK") ?: "DARK")
            }.getOrDefault(ThemeMode.DARK),
            fontOption = runCatching {
                AppFontOption.valueOf(p[Keys.FONT_OPTION] ?: syncPrefs.getString("font_option", "INTER") ?: "INTER")
            }.getOrDefault(AppFontOption.INTER),
            accentColorArgb = p[Keys.ACCENT_COLOR] ?: syncPrefs.getInt("accent_color", 0xFF0F9D76.toInt()),
            isPrivacyMasked = p[Keys.PRIVACY_MASKED] ?: syncPrefs.getBoolean("privacy_masked", false),
            activeProfile = p[Keys.ACTIVE_PROFILE] ?: syncPrefs.getString("active_profile", "All") ?: "All",
            activeFamilyMember = p[Keys.ACTIVE_FAMILY] ?: syncPrefs.getString("active_family", "All") ?: "All",
            isFiscalYearAprMar = p[Keys.FISCAL_YEAR] ?: syncPrefs.getBoolean("fiscal_year_apr_mar", true),
            enableAutoSuggestions = p[Keys.ENABLE_AUTO_SUGGESTIONS] ?: syncPrefs.getBoolean("enable_auto_suggestions", true),
            enableLiveApiSync = p[Keys.ENABLE_LIVE_API] ?: syncPrefs.getBoolean("enable_live_api", true),
            enableSalaryModule = p[Keys.ENABLE_SALARY] ?: syncPrefs.getBoolean("enable_salary", true),
            enableInsuranceVault = p[Keys.ENABLE_INSURANCE] ?: syncPrefs.getBoolean("enable_insurance", true),
            enableCalculators = p[Keys.ENABLE_CALCULATORS] ?: syncPrefs.getBoolean("enable_calculators", true),
            enableQuickTools = p[Keys.ENABLE_QUICK_TOOLS] ?: syncPrefs.getBoolean("enable_quick_tools", true),
            suggestionClearedAtMillis = p[Keys.SUGGESTION_CLEARED_AT] ?: syncPrefs.getLong("suggestion_cleared_at", 0L),
            isAppLockEnabled = p[Keys.APP_LOCK_ENABLED] ?: syncPrefs.getBoolean("app_lock_enabled", false),
            isBiometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: syncPrefs.getBoolean("biometric_enabled", false),
            pinHash = p[Keys.PIN_HASH] ?: syncPrefs.getString("pin_hash", "") ?: "",
            decoyPinHash = p[Keys.DECOY_PIN_HASH] ?: syncPrefs.getString("decoy_pin_hash", "") ?: "",
            lastBackupMillis = p[Keys.LAST_BACKUP_MILLIS] ?: syncPrefs.getLong("last_backup_millis", 0L),
            lastBackupSizeBytes = p[Keys.LAST_BACKUP_SIZE] ?: syncPrefs.getLong("last_backup_size", 0L),
            lastBackupLocation = p[Keys.LAST_BACKUP_LOCATION] ?: syncPrefs.getString("last_backup_location", "") ?: "",
            bullionCity = p[Keys.BULLION_CITY] ?: syncPrefs.getString("bullion_city", "Delhi") ?: "Delhi",
            gold24kPer10g = p[Keys.GOLD_24K_10G] ?: Double.fromBits(syncPrefs.getLong("gold_24k_10g_bits", 0.0.toRawBits())),
            gold22kPer10g = p[Keys.GOLD_22K_10G] ?: Double.fromBits(syncPrefs.getLong("gold_22k_10g_bits", 0.0.toRawBits())),
            silverPerKg = p[Keys.SILVER_1KG] ?: Double.fromBits(syncPrefs.getLong("silver_1kg_bits", 0.0.toRawBits())),
            bullionUpdatedMillis = p[Keys.BULLION_UPDATED_MILLIS] ?: syncPrefs.getLong("bullion_updated_millis", 0L),
            currencyCode = p[Keys.CURRENCY_CODE] ?: syncPrefs.getString("currency_code", "INR") ?: "INR",
            customCategoriesCsv = p[Keys.CUSTOM_CATEGORIES_CSV] ?: syncPrefs.getString("custom_categories_csv", "") ?: ""
        )
        writeSnapshotToSyncPrefs(resolved)
        resolved
    }

    /**
     * Reads the exact last saved settings synchronously for the very first Compose frame,
     * preventing any theme, font, accent, or currency flash/reset when reopening the app.
     */
    fun readSnapshotSync(): UserPreferences {
        if (syncPrefs.getBoolean("has_snapshot", false)) {
            return UserPreferences(
                themeMode = runCatching { ThemeMode.valueOf(syncPrefs.getString("theme_mode", "DARK") ?: "DARK") }.getOrDefault(ThemeMode.DARK),
                fontOption = runCatching { AppFontOption.valueOf(syncPrefs.getString("font_option", "INTER") ?: "INTER") }.getOrDefault(AppFontOption.INTER),
                accentColorArgb = syncPrefs.getInt("accent_color", 0xFF0F9D76.toInt()),
                isPrivacyMasked = syncPrefs.getBoolean("privacy_masked", false),
                activeProfile = syncPrefs.getString("active_profile", "All") ?: "All",
                activeFamilyMember = syncPrefs.getString("active_family", "All") ?: "All",
                isFiscalYearAprMar = syncPrefs.getBoolean("fiscal_year_apr_mar", true),
                enableAutoSuggestions = syncPrefs.getBoolean("enable_auto_suggestions", true),
                enableLiveApiSync = syncPrefs.getBoolean("enable_live_api", true),
                enableSalaryModule = syncPrefs.getBoolean("enable_salary", true),
                enableInsuranceVault = syncPrefs.getBoolean("enable_insurance", true),
                enableCalculators = syncPrefs.getBoolean("enable_calculators", true),
                enableQuickTools = syncPrefs.getBoolean("enable_quick_tools", true),
                suggestionClearedAtMillis = syncPrefs.getLong("suggestion_cleared_at", 0L),
                isAppLockEnabled = syncPrefs.getBoolean("app_lock_enabled", false),
                isBiometricEnabled = syncPrefs.getBoolean("biometric_enabled", false),
                pinHash = syncPrefs.getString("pin_hash", "") ?: "",
                decoyPinHash = syncPrefs.getString("decoy_pin_hash", "") ?: "",
                lastBackupMillis = syncPrefs.getLong("last_backup_millis", 0L),
                lastBackupSizeBytes = syncPrefs.getLong("last_backup_size", 0L),
                lastBackupLocation = syncPrefs.getString("last_backup_location", "") ?: "",
                bullionCity = syncPrefs.getString("bullion_city", "Delhi") ?: "Delhi",
                gold24kPer10g = Double.fromBits(syncPrefs.getLong("gold_24k_10g_bits", 0.0.toRawBits())),
                gold22kPer10g = Double.fromBits(syncPrefs.getLong("gold_22k_10g_bits", 0.0.toRawBits())),
                silverPerKg = Double.fromBits(syncPrefs.getLong("silver_1kg_bits", 0.0.toRawBits())),
                bullionUpdatedMillis = syncPrefs.getLong("bullion_updated_millis", 0L),
                currencyCode = syncPrefs.getString("currency_code", "INR") ?: "INR",
                customCategoriesCsv = syncPrefs.getString("custom_categories_csv", "") ?: ""
            )
        }
        return runCatching {
            runBlocking(Dispatchers.IO) { preferencesFlow.first() }
        }.getOrDefault(UserPreferences())
    }

    private fun writeSnapshotToSyncPrefs(u: UserPreferences) {
        syncPrefs.edit()
            .putBoolean("has_snapshot", true)
            .putString("theme_mode", u.themeMode.name)
            .putString("font_option", u.fontOption.name)
            .putInt("accent_color", u.accentColorArgb)
            .putBoolean("privacy_masked", u.isPrivacyMasked)
            .putString("active_profile", u.activeProfile)
            .putString("active_family", u.activeFamilyMember)
            .putBoolean("fiscal_year_apr_mar", u.isFiscalYearAprMar)
            .putBoolean("enable_auto_suggestions", u.enableAutoSuggestions)
            .putBoolean("enable_live_api", u.enableLiveApiSync)
            .putBoolean("enable_salary", u.enableSalaryModule)
            .putBoolean("enable_insurance", u.enableInsuranceVault)
            .putBoolean("enable_calculators", u.enableCalculators)
            .putBoolean("enable_quick_tools", u.enableQuickTools)
            .putLong("suggestion_cleared_at", u.suggestionClearedAtMillis)
            .putBoolean("app_lock_enabled", u.isAppLockEnabled)
            .putBoolean("biometric_enabled", u.isBiometricEnabled)
            .putString("pin_hash", u.pinHash)
            .putString("decoy_pin_hash", u.decoyPinHash)
            .putLong("last_backup_millis", u.lastBackupMillis)
            .putLong("last_backup_size", u.lastBackupSizeBytes)
            .putString("last_backup_location", u.lastBackupLocation)
            .putString("bullion_city", u.bullionCity)
            .putLong("gold_24k_10g_bits", u.gold24kPer10g.toRawBits())
            .putLong("gold_22k_10g_bits", u.gold22kPer10g.toRawBits())
            .putLong("silver_1kg_bits", u.silverPerKg.toRawBits())
            .putLong("bullion_updated_millis", u.bullionUpdatedMillis)
            .putString("currency_code", u.currencyCode)
            .putString("custom_categories_csv", u.customCategoriesCsv)
            .apply()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putString("theme_mode", mode.name).apply()
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontOption(font: AppFontOption) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putString("font_option", font.name).apply()
        context.dataStore.edit { it[Keys.FONT_OPTION] = font.name }
    }

    suspend fun setAccentColor(argb: Int) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putInt("accent_color", argb).apply()
        context.dataStore.edit { it[Keys.ACCENT_COLOR] = argb }
    }

    suspend fun togglePrivacyMasked(masked: Boolean) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putBoolean("privacy_masked", masked).apply()
        context.dataStore.edit { it[Keys.PRIVACY_MASKED] = masked }
    }

    suspend fun setActiveProfile(profile: String) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putString("active_profile", profile).apply()
        context.dataStore.edit { it[Keys.ACTIVE_PROFILE] = profile }
    }

    suspend fun setActiveFamilyMember(member: String) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putString("active_family", member).apply()
        context.dataStore.edit { it[Keys.ACTIVE_FAMILY] = member }
    }

    suspend fun setFiscalYearMode(isAprMar: Boolean) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putBoolean("fiscal_year_apr_mar", isAprMar).apply()
        context.dataStore.edit { it[Keys.FISCAL_YEAR] = isAprMar }
    }

    suspend fun setModuleToggle(moduleKey: String, enabled: Boolean) {
        val syncKey = when (moduleKey) {
            "auto_suggestions" -> "enable_auto_suggestions"
            "live_api" -> "enable_live_api"
            "salary" -> "enable_salary"
            "insurance" -> "enable_insurance"
            "calculators" -> "enable_calculators"
            "quick_tools" -> "enable_quick_tools"
            else -> null
        }
        if (syncKey != null) {
            syncPrefs.edit().putBoolean("has_snapshot", true).putBoolean(syncKey, enabled).apply()
        }
        context.dataStore.edit {
            when (moduleKey) {
                "auto_suggestions" -> it[Keys.ENABLE_AUTO_SUGGESTIONS] = enabled
                "live_api" -> it[Keys.ENABLE_LIVE_API] = enabled
                "salary" -> it[Keys.ENABLE_SALARY] = enabled
                "insurance" -> it[Keys.ENABLE_INSURANCE] = enabled
                "calculators" -> it[Keys.ENABLE_CALCULATORS] = enabled
                "quick_tools" -> it[Keys.ENABLE_QUICK_TOOLS] = enabled
            }
        }
    }

    suspend fun clearSuggestionHistory() {
        val now = System.currentTimeMillis()
        syncPrefs.edit().putBoolean("has_snapshot", true).putLong("suggestion_cleared_at", now).apply()
        context.dataStore.edit { it[Keys.SUGGESTION_CLEARED_AT] = now }
    }

    suspend fun saveAppLock(enabled: Boolean, pinHash: String, decoyPinHash: String) {
        syncPrefs.edit()
            .putBoolean("has_snapshot", true)
            .putBoolean("app_lock_enabled", enabled)
            .putString("pin_hash", pinHash)
            .putString("decoy_pin_hash", decoyPinHash)
            .apply { if (!enabled) putBoolean("biometric_enabled", false) }
            .apply()
        context.dataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = enabled
            it[Keys.PIN_HASH] = pinHash
            it[Keys.DECOY_PIN_HASH] = decoyPinHash
            if (!enabled) it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        syncPrefs.edit().putBoolean("has_snapshot", true).putBoolean("biometric_enabled", enabled).apply()
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun saveBullionRates(city: String, gold24k10g: Double, gold22k10g: Double, silverKg: Double) {
        val now = System.currentTimeMillis()
        val g24 = gold24k10g.coerceAtLeast(0.0)
        val g22 = gold22k10g.coerceAtLeast(0.0)
        val sil = silverKg.coerceAtLeast(0.0)
        syncPrefs.edit()
            .putBoolean("has_snapshot", true)
            .putString("bullion_city", city)
            .putLong("gold_24k_10g_bits", g24.toRawBits())
            .putLong("gold_22k_10g_bits", g22.toRawBits())
            .putLong("silver_1kg_bits", sil.toRawBits())
            .putLong("bullion_updated_millis", now)
            .apply()
        context.dataStore.edit {
            it[Keys.BULLION_CITY] = city
            it[Keys.GOLD_24K_10G] = g24
            it[Keys.GOLD_22K_10G] = g22
            it[Keys.SILVER_1KG] = sil
            it[Keys.BULLION_UPDATED_MILLIS] = now
        }
    }

    suspend fun setCurrencyCode(code: String) {
        val upper = code.uppercase()
        syncPrefs.edit().putBoolean("has_snapshot", true).putString("currency_code", upper).apply()
        context.dataStore.edit { it[Keys.CURRENCY_CODE] = upper }
    }

    suspend fun addCustomCategory(categoryName: String) {
        val cleaned = categoryName.trim().replace("|", "")
        if (cleaned.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.CUSTOM_CATEGORIES_CSV] ?: "")
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableList()
            if (current.none { it.equals(cleaned, ignoreCase = true) }) {
                current.add(cleaned)
                val joined = current.joinToString("|")
                prefs[Keys.CUSTOM_CATEGORIES_CSV] = joined
                syncPrefs.edit().putBoolean("has_snapshot", true).putString("custom_categories_csv", joined).apply()
            }
        }
    }

    suspend fun recordBackupMetadata(sizeBytes: Long, locationLabel: String) {
        val now = System.currentTimeMillis()
        syncPrefs.edit()
            .putBoolean("has_snapshot", true)
            .putLong("last_backup_millis", now)
            .putLong("last_backup_size", sizeBytes)
            .putString("last_backup_location", locationLabel)
            .apply()
        context.dataStore.edit {
            it[Keys.LAST_BACKUP_MILLIS] = now
            it[Keys.LAST_BACKUP_SIZE] = sizeBytes
            it[Keys.LAST_BACKUP_LOCATION] = locationLabel
        }
    }
}
