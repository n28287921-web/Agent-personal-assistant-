package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAgentService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AssistantLanguage(val label: String, val localeTag: String) {
    AUTO("Auto (HI + EN)", "hi-IN"),
    HINDI("हिन्दी (Hindi)", "hi-IN"),
    ENGLISH("English (India)", "en-IN")
}

enum class AgentActionType {
    CHAT,
    LAUNCH_APP,
    WHATSAPP_MESSAGE,
    INSTAGRAM_SHARE,
    CALL_CONTACT,
    OPEN_CAMERA,
    PICK_PHOTO,
    ACCESSIBILITY_BACK,
    ACCESSIBILITY_HOME,
    ACCESSIBILITY_RECENTS,
    ACCESSIBILITY_NOTIFICATIONS,
    CREATE_TASK,
    SYNC_NETLIFY
}

data class AgentCommandResult(
    val replyText: String,
    val detectedLanguage: String,
    val actionType: AgentActionType,
    val targetName: String = "",
    val messageBody: String = ""
)

class GeminiAgentService {

    private val systemPrompt = content {
        text(
            """
            You are "Aria", a polite, intelligent bilingual Hindi + English female AI Mobile Agent for Android.
            Always respond naturally in the user's language (Hindi Devanagari if user speaks/writes Hindi, natural Hinglish or crisp English if user speaks/writes English).
            Keep spoken replies concise, warm, and helpful (1-3 sentences) so Text-to-Speech sounds natural.
            Classify the user's intent into one of these actionType values:
            - CHAT: general question, conversation, or explanation
            - LAUNCH_APP: user asks to open/launch an installed app (put app name in targetName, e.g. "WhatsApp", "Instagram", "YouTube", "Camera")
            - WHATSAPP_MESSAGE: user wants to send a WhatsApp message (put contact/phone in targetName and message in messageBody)
            - INSTAGRAM_SHARE: user wants to post/share a photo on Instagram (put caption in messageBody)
            - CALL_CONTACT: user wants to phone call someone (put contact name or number in targetName)
            - OPEN_CAMERA: user wants to open camera / take a photo
            - PICK_PHOTO: user wants to choose a photo from gallery/photo picker
            - ACCESSIBILITY_BACK: user asks to press Back / navigate back
            - ACCESSIBILITY_HOME: user asks to go Home screen
            - ACCESSIBILITY_RECENTS: user asks to open recent apps
            - ACCESSIBILITY_NOTIFICATIONS: user asks to pull down notifications
            - CREATE_TASK: user asks to schedule or create a background automation task (put task title in targetName)
            - SYNC_NETLIFY: user asks to sync with the Netlify web dashboard
            Never claim an external message/call has already been sent; remind the user that confirmation will be shown first.
            """.trimIndent()
        )
    }

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "Natural concise spoken reply in Hindi or English"),
            "detectedLanguage" to Schema.enumeration(
                values = listOf("hi", "en"),
                description = "Language code of replyText"
            ),
            "actionType" to Schema.enumeration(
                values = AgentActionType.entries.map { it.name },
                description = "Classified device action"
            ),
            "targetName" to Schema.string(description = "App name, contact name, phone number, or task title"),
            "messageBody" to Schema.string(description = "Message or post caption text if applicable")
        ),
        optionalProperties = listOf("targetName", "messageBody")
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun freeformConfig(level: ThinkingLevel) = generationConfig {
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = freeformConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = freeformConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun interpretCommand(
        userPrompt: String,
        preferredLanguage: AssistantLanguage,
        historyContext: List<Content> = emptyList()
    ): AgentCommandResult {
        val langHint = when (preferredLanguage) {
            AssistantLanguage.HINDI -> "Reply in Hindi (Devanagari script)."
            AssistantLanguage.ENGLISH -> "Reply in crisp English."
            AssistantLanguage.AUTO -> "Match the user's language (Hindi or English)."
        }

        val fullPrompt = "Preference: $langHint\nUser command: $userPrompt"
        val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
            val chat = model.startChat(history = historyContext)
            val buffer = StringBuilder()
            chat.sendMessageStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty structured response.")
        }

        val obj = JSONObject(jsonString)
        val replyText = obj.optString("replyText").ifBlank { "I understood your request." }
        val detectedLanguage = obj.optString("detectedLanguage", "en")
        val actionName = obj.optString("actionType", AgentActionType.CHAT.name)
        val actionType = runCatching { AgentActionType.valueOf(actionName) }
            .getOrDefault(AgentActionType.CHAT)

        return AgentCommandResult(
            replyText = replyText,
            detectedLanguage = detectedLanguage,
            actionType = actionType,
            targetName = obj.optString("targetName", ""),
            messageBody = obj.optString("messageBody", "")
        )
    }

    suspend fun analyzeImageStream(
        bitmap: Bitmap,
        userPrompt: String,
        preferredLanguage: AssistantLanguage,
        onPartialText: (String) -> Unit
    ): String {
        val langHint = when (preferredLanguage) {
            AssistantLanguage.HINDI -> "Respond in Hindi (Devanagari)."
            AssistantLanguage.ENGLISH -> "Respond in English."
            AssistantLanguage.AUTO -> "Respond in the same language as the prompt (Hindi or English)."
        }
        val promptContent = content {
            image(bitmap)
            text("$langHint\n${userPrompt.ifBlank { "Describe what is visible in this photo and suggest helpful actions." }}")
        }

        val result = runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (result.isBlank()) {
            throw IllegalStateException("Gemini vision returned an empty response.")
        }
        return result
    }
}
