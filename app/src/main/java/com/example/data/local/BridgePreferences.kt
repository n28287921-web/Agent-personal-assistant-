package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AssistantLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.agentDataStore by preferencesDataStore(name = "agent_bridge_prefs")

data class BridgeSettings(
    val netlifyEndpointUrl: String = "https://your-ai-mobile-agent.netlify.app/.netlify/functions/agent-bridge",
    val netlifyBridgeToken: String = "",
    val assistantLanguage: AssistantLanguage = AssistantLanguage.AUTO,
    val autoSpeakReplies: Boolean = true,
    val whatsappPhoneNumberId: String = "",
    val whatsappAccessToken: String = "",
    val instagramAccountId: String = "",
    val instagramAccessToken: String = "",
    val lastSyncStatus: String = "Not synced yet",
    val lastSyncTimestamp: Long = 0L
)

class BridgePreferences(private val context: Context) {

    private object Keys {
        val NETLIFY_URL = stringPreferencesKey("netlify_endpoint_url")
        val NETLIFY_TOKEN = stringPreferencesKey("netlify_bridge_token")
        val ASSISTANT_LANG = stringPreferencesKey("assistant_language")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val WA_PHONE_ID = stringPreferencesKey("whatsapp_phone_number_id")
        val WA_TOKEN = stringPreferencesKey("whatsapp_access_token")
        val IG_ACCOUNT_ID = stringPreferencesKey("instagram_account_id")
        val IG_TOKEN = stringPreferencesKey("instagram_access_token")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
        val LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
    }

    val settingsFlow: Flow<BridgeSettings> = context.agentDataStore.data.map { prefs ->
        val langName = prefs[Keys.ASSISTANT_LANG] ?: AssistantLanguage.AUTO.name
        val lang = runCatching { AssistantLanguage.valueOf(langName) }
            .getOrDefault(AssistantLanguage.AUTO)
        BridgeSettings(
            netlifyEndpointUrl = prefs[Keys.NETLIFY_URL]
                ?: "https://your-ai-mobile-agent.netlify.app/.netlify/functions/agent-bridge",
            netlifyBridgeToken = prefs[Keys.NETLIFY_TOKEN].orEmpty(),
            assistantLanguage = lang,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            whatsappPhoneNumberId = prefs[Keys.WA_PHONE_ID].orEmpty(),
            whatsappAccessToken = prefs[Keys.WA_TOKEN].orEmpty(),
            instagramAccountId = prefs[Keys.IG_ACCOUNT_ID].orEmpty(),
            instagramAccessToken = prefs[Keys.IG_TOKEN].orEmpty(),
            lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "Not synced yet",
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIME] ?: 0L
        )
    }

    suspend fun updateNetlifyConfig(url: String, token: String) {
        context.agentDataStore.edit { prefs ->
            prefs[Keys.NETLIFY_URL] = url.trim()
            prefs[Keys.NETLIFY_TOKEN] = token.trim()
        }
    }

    suspend fun updateAssistantLanguage(language: AssistantLanguage) {
        context.agentDataStore.edit { prefs ->
            prefs[Keys.ASSISTANT_LANG] = language.name
        }
    }

    suspend fun updateAutoSpeak(enabled: Boolean) {
        context.agentDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun updateSocialCredentials(
        waPhoneId: String,
        waToken: String,
        igAccountId: String,
        igToken: String
    ) {
        context.agentDataStore.edit { prefs ->
            prefs[Keys.WA_PHONE_ID] = waPhoneId.trim()
            prefs[Keys.WA_TOKEN] = waToken.trim()
            prefs[Keys.IG_ACCOUNT_ID] = igAccountId.trim()
            prefs[Keys.IG_TOKEN] = igToken.trim()
        }
    }

    suspend fun updateSyncStatus(status: String, timestamp: Long = System.currentTimeMillis()) {
        context.agentDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_STATUS] = status
            prefs[Keys.LAST_SYNC_TIME] = timestamp
        }
    }
}
