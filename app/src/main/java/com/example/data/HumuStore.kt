package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.humuDataStore: DataStore<Preferences> by preferencesDataStore(name = "humu_prefs")

class HumuStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SETTINGS = stringPreferencesKey("settings_json")
        val HISTORY = stringPreferencesKey("history_json")
        val FORGE_PROJECTS = stringPreferencesKey("forge_projects_json")
        val TRANSLATION_TURNS = stringPreferencesKey("translation_turns_json")
        val SCHEDULED_TASKS = stringPreferencesKey("scheduled_tasks_json")
        val AWAY_LOGS = stringPreferencesKey("away_logs_json")
    }

    val settingsFlow: Flow<HumuSettings> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.SETTINGS], HumuSettings())
    }

    val historyFlow: Flow<List<ConversationSession>> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.HISTORY], emptyList())
    }

    val forgeProjectsFlow: Flow<List<ForgeProject>> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.FORGE_PROJECTS], emptyList())
    }

    val translationTurnsFlow: Flow<List<TranslationTurn>> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.TRANSLATION_TURNS], emptyList())
    }

    val scheduledTasksFlow: Flow<List<ScheduledTask>> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.SCHEDULED_TASKS], emptyList())
    }

    val awayLogsFlow: Flow<List<AwayLogEntry>> = context.humuDataStore.data.map { prefs ->
        decodeOrDefault(prefs[Keys.AWAY_LOGS], emptyList())
    }

    suspend fun getSettings(): HumuSettings = settingsFlow.first()

    suspend fun saveSettings(settings: HumuSettings) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.SETTINGS] = json.encodeToString(settings)
        }
    }

    suspend fun saveHistory(sessions: List<ConversationSession>) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.HISTORY] = json.encodeToString(sessions.take(50))
        }
    }

    suspend fun saveForgeProjects(projects: List<ForgeProject>) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.FORGE_PROJECTS] = json.encodeToString(projects.take(30))
        }
    }

    suspend fun saveTranslationTurns(turns: List<TranslationTurn>) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.TRANSLATION_TURNS] = json.encodeToString(turns.take(100))
        }
    }

    suspend fun saveScheduledTasks(tasks: List<ScheduledTask>) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.SCHEDULED_TASKS] = json.encodeToString(tasks.take(50))
        }
    }

    suspend fun saveAwayLogs(logs: List<AwayLogEntry>) {
        context.humuDataStore.edit { prefs ->
            prefs[Keys.AWAY_LOGS] = json.encodeToString(logs.take(100))
        }
    }

    private inline fun <reified T> decodeOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { json.decodeFromString<T>(raw) }.getOrDefault(default)
    }
}
