package com.glassos.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.glassos.glass.ThemeSnapshot
import com.glassos.util.Logger
import com.glassos.vault.SpeedDialContact
import com.glassos.vault.VaultPinHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.glassDataStore: DataStore<Preferences> by preferencesDataStore(name = "glassos_settings_v1")

/**
 * Future-proofing plugin contract for external widgets or visual effects.
 */
interface GlassPlugin {
    val pluginId: String
    val displayName: String
    val version: String
}

object ThemeBus {
    private val _events = MutableSharedFlow<ThemeSnapshot>(replay = 1, extraBufferCapacity = 16)
    val events: SharedFlow<ThemeSnapshot> = _events.asSharedFlow()

    fun publish(snapshot: ThemeSnapshot) {
        _events.tryEmit(snapshot)
    }
}

class SettingsStore(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val KEY_SNAPSHOT = stringPreferencesKey("theme_snapshot_json")
    private val KEY_SCHEMA_VERSION = intPreferencesKey("schema_version")
    private val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches_csv")
    private val KEY_ACTIVE_CC_TILES = stringPreferencesKey("active_cc_tiles")
    private val KEY_HIDDEN_APPS = stringPreferencesKey("hidden_apps_csv")
    private val KEY_LOCKED_APPS = stringPreferencesKey("locked_apps_csv")
    private val KEY_NOTES_WIDGET = stringPreferencesKey("notes_widget_text")
    private val KEY_MARKETPLACE_URL = stringPreferencesKey("theme_marketplace_url")
    private val KEY_GUEST_MODE_ENABLED = booleanPreferencesKey("guest_mode_enabled")
    private val KEY_GUEST_ALLOWED_APPS = stringPreferencesKey("guest_allowed_apps_csv")
    private val KEY_SPEED_DIAL_JSON = stringPreferencesKey("speed_dial_contacts_json")

    private val bootPrefs: SharedPreferences by lazy {
        context.getSharedPreferences("glassos_boot_flags", Context.MODE_PRIVATE)
    }

    private val _snapshot = MutableStateFlow(
        ThemeSnapshot(
            onboardingCompleted = context.getSharedPreferences("glassos_boot_flags", Context.MODE_PRIVATE)
                .getBoolean("onboarding_completed", false)
        )
    )
    val snapshot: StateFlow<ThemeSnapshot> = _snapshot.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _hiddenApps = MutableStateFlow<Set<String>>(emptySet())
    val hiddenApps: StateFlow<Set<String>> = _hiddenApps.asStateFlow()

    private val _lockedApps = MutableStateFlow<Set<String>>(emptySet())
    val lockedApps: StateFlow<Set<String>> = _lockedApps.asStateFlow()

    private val _guestModeEnabled = MutableStateFlow(false)
    val guestModeEnabled: StateFlow<Boolean> = _guestModeEnabled.asStateFlow()

    private val _guestAllowedApps = MutableStateFlow<Set<String>>(emptySet())
    val guestAllowedApps: StateFlow<Set<String>> = _guestAllowedApps.asStateFlow()

    private val _speedDialContacts = MutableStateFlow<List<SpeedDialContact>>(emptyList())
    val speedDialContacts: StateFlow<List<SpeedDialContact>> = _speedDialContacts.asStateFlow()

    private val _notesWidgetText = MutableStateFlow("Tap to jot a quick note…")
    val notesWidgetText: StateFlow<String> = _notesWidgetText.asStateFlow()

    private val _ccTiles = MutableStateFlow(
        listOf(
            "flashlight", "rotation", "dnd", "dark_mode",
            "battery_saver", "hotspot", "nfc", "location",
            "camera", "calculator", "timer", "screen_record"
        )
    )
    val ccTiles: StateFlow<List<String>> = _ccTiles.asStateFlow()

    private val _safeModeActive = MutableStateFlow(false)
    val safeModeActive: StateFlow<Boolean> = _safeModeActive.asStateFlow()

    private val _hasVaultPin = MutableStateFlow(false)
    val hasVaultPin: StateFlow<Boolean> = _hasVaultPin.asStateFlow()

    private val _lockVaultItself = MutableStateFlow(true)
    val lockVaultItself: StateFlow<Boolean> = _lockVaultItself.asStateFlow()

    private val encryptedPrefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "glassos_encrypted_keys",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (t: Throwable) {
            Logger.w("SettingsStore", "Falling back to private SharedPreferences for keys", t)
            context.getSharedPreferences("glassos_keys_fallback", Context.MODE_PRIVATE)
        }
    }

    init {
        scope.launch {
            _hasVaultPin.value = !encryptedPrefs.getString("vault_pin_hash", "").isNullOrBlank()
            _lockVaultItself.value = encryptedPrefs.getBoolean("vault_lock_self", true)
            context.glassDataStore.data.collect { prefs ->
                val savedVersion = prefs[KEY_SCHEMA_VERSION] ?: 1
                val raw = prefs[KEY_SNAPSHOT]
                if (!raw.isNullOrBlank()) {
                    try {
                        val decoded = json.decodeFromString<ThemeSnapshot>(raw)
                        var migrated = decoded
                        if (savedVersion < 2) {
                            migrated = migrated.copy(
                                iconStyle = com.glassos.glass.IconStyle.ORIGINAL,
                                useBuiltInIosDarkPack = false,
                                iconSizeScale = 1.0f,
                                iconSaturation = 1.02f
                            )
                        }
                        if (savedVersion < 3) {
                            migrated = migrated.copy(
                                themeMode = com.glassos.glass.ThemeMode.LIGHT,
                                glassPreset = com.glassos.glass.GlassPreset.LIQUID,
                                tintOpacity = 0.16f,
                                specularRimIntensity = 1.0f,
                                refractionStrength = 0.80f,
                                widgetCornerRadiusDp = 26f
                            )
                        }
                        bootPrefs.edit().putBoolean("onboarding_completed", migrated.onboardingCompleted).apply()
                        _snapshot.value = migrated
                        ThemeBus.publish(migrated)
                        if (savedVersion < 3) {
                            context.glassDataStore.edit { editPrefs ->
                                editPrefs[KEY_SCHEMA_VERSION] = 3
                                editPrefs[KEY_SNAPSHOT] = json.encodeToString(migrated)
                            }
                        }
                    } catch (t: Throwable) {
                        Logger.e("SettingsStore", "Failed decoding snapshot, keeping current", t)
                    }
                } else if (savedVersion < 3) {
                    context.glassDataStore.edit { editPrefs ->
                        editPrefs[KEY_SCHEMA_VERSION] = 3
                    }
                }
                prefs[KEY_RECENT_SEARCHES]?.let { csv ->
                    _recentSearches.value = csv.split("||").filter { it.isNotBlank() }
                }
                prefs[KEY_HIDDEN_APPS]?.let { csv ->
                    _hiddenApps.value = csv.split(",").filter { it.isNotBlank() }.toSet()
                }
                prefs[KEY_LOCKED_APPS]?.let { csv ->
                    _lockedApps.value = csv.split(",").filter { it.isNotBlank() }.toSet()
                }
                prefs[KEY_NOTES_WIDGET]?.let { _notesWidgetText.value = it }
                prefs[KEY_ACTIVE_CC_TILES]?.let { csv ->
                    val list = csv.split(",").filter { it.isNotBlank() }
                    if (list.isNotEmpty()) _ccTiles.value = list
                }
                _guestModeEnabled.value = prefs[KEY_GUEST_MODE_ENABLED] ?: false
                prefs[KEY_GUEST_ALLOWED_APPS]?.let { csv ->
                    _guestAllowedApps.value = csv.split(",").filter { it.isNotBlank() }.toSet()
                }
                prefs[KEY_SPEED_DIAL_JSON]?.let { rawSd ->
                    _speedDialContacts.value = decodeSpeedDialJson(rawSd)
                }
            }
        }
    }

    fun update(transform: (ThemeSnapshot) -> ThemeSnapshot) {
        val next = transform(_snapshot.value)
        bootPrefs.edit().putBoolean("onboarding_completed", next.onboardingCompleted).apply()
        _snapshot.value = next
        ThemeBus.publish(next)
        scope.launch {
            context.glassDataStore.edit { prefs ->
                prefs[KEY_SCHEMA_VERSION] = 3
                prefs[KEY_SNAPSHOT] = json.encodeToString(next)
            }
        }
    }

    fun replaceSnapshot(newSnapshot: ThemeSnapshot) {
        bootPrefs.edit().putBoolean("onboarding_completed", newSnapshot.onboardingCompleted).apply()
        _snapshot.value = newSnapshot
        ThemeBus.publish(newSnapshot)
        scope.launch {
            context.glassDataStore.edit { prefs ->
                prefs[KEY_SCHEMA_VERSION] = 3
                prefs[KEY_SNAPSHOT] = json.encodeToString(newSnapshot)
            }
        }
    }

    fun resetThemeOnly() {
        val cur = _snapshot.value
        replaceSnapshot(
            ThemeSnapshot(
                onboardingCompleted = cur.onboardingCompleted,
                appLanguageTag = cur.appLanguageTag
            )
        )
    }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _recentSearches.value.filterNot { it == clean }).take(12)
        _recentSearches.value = updated
        scope.launch {
            context.glassDataStore.edit { it[KEY_RECENT_SEARCHES] = updated.joinToString("||") }
        }
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        scope.launch {
            context.glassDataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
        }
    }

    fun toggleHiddenApp(packageName: String) {
        val next = _hiddenApps.value.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }
        _hiddenApps.value = next
        scope.launch {
            context.glassDataStore.edit { it[KEY_HIDDEN_APPS] = next.joinToString(",") }
        }
    }

    fun toggleLockedApp(packageName: String) {
        val next = _lockedApps.value.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }
        _lockedApps.value = next
        scope.launch {
            context.glassDataStore.edit { it[KEY_LOCKED_APPS] = next.joinToString(",") }
        }
    }

    fun updateNotesWidget(text: String) {
        _notesWidgetText.value = text
        scope.launch {
            context.glassDataStore.edit { it[KEY_NOTES_WIDGET] = text }
        }
    }

    fun updateCcTiles(tiles: List<String>) {
        _ccTiles.value = tiles
        scope.launch {
            context.glassDataStore.edit { it[KEY_ACTIVE_CC_TILES] = tiles.joinToString(",") }
        }
    }

    fun setGuestModeEnabled(enabled: Boolean) {
        _guestModeEnabled.value = enabled
        scope.launch {
            context.glassDataStore.edit { it[KEY_GUEST_MODE_ENABLED] = enabled }
        }
    }

    fun toggleGuestAllowedApp(packageName: String) {
        val next = _guestAllowedApps.value.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }
        _guestAllowedApps.value = next
        scope.launch {
            context.glassDataStore.edit { it[KEY_GUEST_ALLOWED_APPS] = next.joinToString(",") }
        }
    }

    fun setGuestAllowedApps(packages: Set<String>) {
        _guestAllowedApps.value = packages
        scope.launch {
            context.glassDataStore.edit { it[KEY_GUEST_ALLOWED_APPS] = packages.joinToString(",") }
        }
    }

    fun upsertSpeedDialContact(contact: SpeedDialContact) {
        val updated = (_speedDialContacts.value.filterNot { it.slotIndex == contact.slotIndex } + contact)
            .sortedBy { it.slotIndex }
        _speedDialContacts.value = updated
        val encoded = json.encodeToString(updated)
        scope.launch {
            context.glassDataStore.edit { it[KEY_SPEED_DIAL_JSON] = encoded }
        }
    }

    fun removeSpeedDialContact(slotIndex: Int) {
        val updated = _speedDialContacts.value.filterNot { it.slotIndex == slotIndex }
        _speedDialContacts.value = updated
        val encoded = json.encodeToString(updated)
        scope.launch {
            context.glassDataStore.edit { it[KEY_SPEED_DIAL_JSON] = encoded }
        }
    }

    companion object {
        private val speedDialJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }

        fun encodeSpeedDialJson(list: List<SpeedDialContact>): String =
            speedDialJson.encodeToString(list)

        fun decodeSpeedDialJson(raw: String): List<SpeedDialContact> = try {
            speedDialJson.decodeFromString<List<SpeedDialContact>>(raw)
                .filter { it.slotIndex in 0..3 && it.phone.isNotBlank() }
                .sortedBy { it.slotIndex }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun getApiKey(provider: String): String =
        encryptedPrefs.getString("api_key_$provider", "") ?: ""

    fun setApiKey(provider: String, key: String) {
        encryptedPrefs.edit().putString("api_key_$provider", key.trim()).apply()
    }

    fun getMarketplaceUrl(): String =
        encryptedPrefs.getString("marketplace_url", "") ?: ""

    fun setMarketplaceUrl(url: String) {
        encryptedPrefs.edit().putString("marketplace_url", url.trim()).apply()
    }

    fun hasVaultPin(): Boolean =
        !encryptedPrefs.getString("vault_pin_hash", "").isNullOrBlank()

    fun setVaultPin(pin: String) {
        if (!VaultPinHasher.isValidPinFormat(pin)) return
        val salt = VaultPinHasher.generateSaltHex()
        val hash = VaultPinHasher.hashPin(pin, salt)
        encryptedPrefs.edit()
            .putString("vault_pin_salt", salt)
            .putString("vault_pin_hash", hash)
            .apply()
        _hasVaultPin.value = true
    }

    fun verifyVaultPin(pin: String): Boolean {
        val salt = encryptedPrefs.getString("vault_pin_salt", "") ?: ""
        val hash = encryptedPrefs.getString("vault_pin_hash", "") ?: ""
        return VaultPinHasher.verifyPin(pin, salt, hash)
    }

    fun removeVaultPin() {
        encryptedPrefs.edit()
            .remove("vault_pin_salt")
            .remove("vault_pin_hash")
            .apply()
        _hasVaultPin.value = false
    }

    fun setLockVaultItself(enabled: Boolean) {
        encryptedPrefs.edit().putBoolean("vault_lock_self", enabled).apply()
        _lockVaultItself.value = enabled
    }

    // Launcher crash-loop safe mode protection (3 crashes within 60 seconds)
    fun recordLauncherStartAndCheckSafeMode(): Boolean {
        val prefs = context.getSharedPreferences("glassos_crash_guard", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val windowStart = prefs.getLong("window_start", 0L)
        var count = prefs.getInt("crash_count", 0)
        if (now - windowStart > 60_000L) {
            count = 1
            prefs.edit().putLong("window_start", now).putInt("crash_count", count).apply()
            _safeModeActive.value = false
            return false
        }
        count++
        prefs.edit().putInt("crash_count", count).apply()
        val tripped = count >= 4
        if (tripped) {
            _safeModeActive.value = true
            update { it.copy(reduceTransparency = true, glassPreset = com.glassos.glass.GlassPreset.SOLID) }
        }
        return tripped
    }

    fun markLauncherHealthy() {
        val prefs = context.getSharedPreferences("glassos_crash_guard", Context.MODE_PRIVATE)
        prefs.edit().putInt("crash_count", 0).putLong("window_start", 0L).apply()
        _safeModeActive.value = false
    }

    suspend fun getCustomFeedUrl(): String {
        return context.glassDataStore.data.map { it[KEY_MARKETPLACE_URL] ?: "" }.first()
    }

    fun encodeSnapshotJson(snap: ThemeSnapshot): String = json.encodeToString(snap)

    fun decodeSnapshotJson(raw: String): ThemeSnapshot? = try {
        json.decodeFromString<ThemeSnapshot>(raw)
    } catch (_: Throwable) {
        null
    }
}
