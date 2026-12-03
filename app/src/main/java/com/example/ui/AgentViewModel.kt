package com.example.ui

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AgentActionType
import com.example.ai.AssistantLanguage
import com.example.ai.GeminiAgentService
import com.example.data.local.AgentActivityLogEntity
import com.example.data.local.AgentDatabase
import com.example.data.local.AutomationTaskEntity
import com.example.data.local.BridgePreferences
import com.example.data.local.BridgeSettings
import com.example.data.local.CapturedNotificationEntity
import com.example.data.remote.AgentSyncRequest
import com.example.data.remote.CommandAckRequest
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.NotificationSnapshotPayload
import com.example.data.remote.RemoteCommandDto
import com.example.device.ContactEntry
import com.example.device.DeviceActionExecutor
import com.example.device.LaunchableAppInfo
import com.example.device.PermissionInspector
import com.example.device.PermissionStatusItem
import com.example.service.AccessibilityContextSnapshot
import com.example.service.AgentAccessibilityService
import com.example.service.AgentAutomationJobService
import com.example.service.AgentBridgeForegroundService
import com.example.service.AgentNotificationListenerService
import com.example.voice.VoiceAssistantManager
import com.example.voice.VoiceUiState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AgentViewModel"

data class ChatEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val badge: String? = null,
    val imageUri: Uri? = null,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface AiTurnState {
    data object Idle : AiTurnState
    data object Loading : AiTurnState
    data class Streaming(val text: String) : AiTurnState
    data class Error(val message: String) : AiTurnState
}

sealed interface PendingConfirmation {
    data class CallContact(
        val displayName: String,
        val phoneNumber: String
    ) : PendingConfirmation

    data class SendWhatsApp(
        val recipientLabel: String,
        val phoneNumber: String,
        val message: String,
        val useCloudApi: Boolean
    ) : PendingConfirmation

    data class ShareInstagram(
        val imageUri: Uri?,
        val publicImageUrl: String,
        val caption: String,
        val useGraphApi: Boolean
    ) : PendingConfirmation

    data class UploadAndAnalyzePhoto(
        val imageUri: Uri,
        val prompt: String
    ) : PendingConfirmation
}

class AgentViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val db = AgentDatabase.getInstance(appContext)
    private val dao = db.agentDao()
    private val prefs = BridgePreferences(appContext)
    private val gemini = GeminiAgentService()

    private val conversationHistory = mutableListOf<Content>()

    val voiceManager = VoiceAssistantManager(appContext) { transcript ->
        submitCommand(transcript)
    }

    val voiceState: StateFlow<VoiceUiState> = voiceManager.state

    val settings: StateFlow<BridgeSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BridgeSettings())

    val tasks: StateFlow<List<AutomationTaskEntity>> = dao.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<CapturedNotificationEntity>> = dao.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<AgentActivityLogEntity>> = dao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accessibilitySnapshot: StateFlow<AccessibilityContextSnapshot> =
        AgentAccessibilityService.snapshot

    val notificationServiceConnected: StateFlow<Boolean> =
        AgentNotificationListenerService.isConnected

    val foregroundBridgeRunning: StateFlow<Boolean> =
        AgentBridgeForegroundService.isRunning

    private val _aiState = MutableStateFlow<AiTurnState>(AiTurnState.Idle)
    val aiState: StateFlow<AiTurnState> = _aiState.asStateFlow()

    private val _messages = MutableStateFlow(
        listOf(
            ChatEntry(
                isUser = false,
                text = "नमस्ते! मैं Aria हूँ — आपकी AI Mobile Agent 2.0। आप मुझसे Hindi या English में बात कर सकते हैं, ऐप खोल सकते हैं, WhatsApp/Instagram ड्राफ्ट बना सकते हैं या Netlify डैशबोर्ड सिंक कर सकते हैं।",
                badge = "HI + EN Ready"
            )
        )
    )
    val messages: StateFlow<List<ChatEntry>> = _messages.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionInspector.inspectAll(appContext))
    val permissions: StateFlow<List<PermissionStatusItem>> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<LaunchableAppInfo>>(emptyList())
    val installedApps: StateFlow<List<LaunchableAppInfo>> = _installedApps.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _selectedMediaUri = MutableStateFlow<Uri?>(null)
    val selectedMediaUri: StateFlow<Uri?> = _selectedMediaUri.asStateFlow()

    private val _remoteCommands = MutableStateFlow<List<RemoteCommandDto>>(emptyList())
    val remoteCommands: StateFlow<List<RemoteCommandDto>> = _remoteCommands.asStateFlow()

    private val _bannerStatus = MutableStateFlow<String?>(null)
    val bannerStatus: StateFlow<String?> = _bannerStatus.asStateFlow()

    private val _navigateToCameraSignal = MutableStateFlow(0)
    val navigateToCameraSignal: StateFlow<Int> = _navigateToCameraSignal.asStateFlow()

    val permissionGrantedCount: StateFlow<Pair<Int, Int>> = combine(_permissions) { arr ->
        val list = arr.first()
        list.count { it.isGranted } to list.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0 to 9)

    init {
        refreshPermissions()
        loadInstalledApps()
        seedDefaultTaskIfEmpty()
    }

    private fun seedDefaultTaskIfEmpty() {
        viewModelScope.launch {
            val current = dao.observeTasks().first()
            if (current.isEmpty()) {
                dao.insertTask(
                    AutomationTaskEntity(
                        title = "Netlify HTTPS Telemetry Heartbeat",
                        triggerType = "PERIODIC_SYNC",
                        actionType = "SYNC_NETLIFY",
                        payload = "Sync permissions & recent notification summary",
                        intervalMinutes = 30,
                        isEnabled = true,
                        lastStatus = "Ready (JobScheduler)"
                    )
                )
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionInspector.inspectAll(appContext)
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = DeviceActionExecutor.queryInstalledApps(appContext)
        }
    }

    fun searchContacts(query: String = "") {
        viewModelScope.launch {
            _contacts.value = DeviceActionExecutor.searchContacts(appContext, query)
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            prefs.updateAssistantLanguage(language)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            prefs.updateAutoSpeak(enabled)
            if (!enabled) voiceManager.stopSpeaking()
        }
    }

    fun setSelectedMedia(uri: Uri?) {
        _selectedMediaUri.value = uri
    }

    fun clearBanner() {
        _bannerStatus.value = null
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        _messages.value = _messages.value + ChatEntry(isUser = true, text = text)
        _aiState.value = AiTurnState.Loading

        viewModelScope.launch {
            try {
                val currentSettings = settings.value
                val result = gemini.interpretCommand(
                    userPrompt = text,
                    preferredLanguage = currentSettings.assistantLanguage,
                    historyContext = conversationHistory.takeLast(8)
                )

                conversationHistory.add(content("user") { text(text) })
                conversationHistory.add(content("model") { text(result.replyText) })

                val badge = executeClassifiedAction(result)
                _messages.value = _messages.value + ChatEntry(
                    isUser = false,
                    text = result.replyText,
                    badge = badge
                )
                _aiState.value = AiTurnState.Idle

                dao.insertLog(
                    AgentActivityLogEntity(
                        source = "GEMINI",
                        title = "${result.actionType.name} (${result.detectedLanguage.uppercase()})",
                        detail = text.take(120)
                    )
                )

                if (currentSettings.autoSpeakReplies) {
                    voiceManager.speak(result.replyText, result.detectedLanguage)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini command timed out", e)
                _aiState.value = AiTurnState.Error("Gemini request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini command failed", e)
                _aiState.value = AiTurnState.Error(
                    e.localizedMessage ?: "Failed to reach Gemini AI via Firebase AI Logic."
                )
            }
        }
    }

    private suspend fun executeClassifiedAction(result: com.example.ai.AgentCommandResult): String? {
        return when (result.actionType) {
            AgentActionType.CHAT -> "Gemini AI"
            AgentActionType.LAUNCH_APP -> {
                val res = DeviceActionExecutor.launchAppByName(appContext, result.targetName)
                res.fold(
                    onSuccess = {
                        _bannerStatus.value = it
                        "Launched ${result.targetName}"
                    },
                    onFailure = {
                        _bannerStatus.value = it.message
                        "App Lookup"
                    }
                )
            }
            AgentActionType.WHATSAPP_MESSAGE -> {
                val contactMatches = DeviceActionExecutor.searchContacts(appContext, result.targetName)
                val phone = contactMatches.firstOrNull()?.phoneNumber ?: result.targetName
                val label = contactMatches.firstOrNull()?.name ?: result.targetName.ifBlank { "WhatsApp Recipient" }
                _pendingConfirmation.value = PendingConfirmation.SendWhatsApp(
                    recipientLabel = label,
                    phoneNumber = phone,
                    message = result.messageBody.ifBlank { "Hello from AI Mobile Agent 2.0" },
                    useCloudApi = settings.value.whatsappPhoneNumberId.isNotBlank() &&
                        settings.value.whatsappAccessToken.isNotBlank()
                )
                "Confirmation Pending"
            }
            AgentActionType.INSTAGRAM_SHARE -> {
                _pendingConfirmation.value = PendingConfirmation.ShareInstagram(
                    imageUri = _selectedMediaUri.value,
                    publicImageUrl = "",
                    caption = result.messageBody,
                    useGraphApi = false
                )
                "Confirmation Pending"
            }
            AgentActionType.CALL_CONTACT -> {
                val contactMatches = DeviceActionExecutor.searchContacts(appContext, result.targetName)
                val matched = contactMatches.firstOrNull()
                val phone = matched?.phoneNumber ?: result.targetName
                _pendingConfirmation.value = PendingConfirmation.CallContact(
                    displayName = matched?.name ?: result.targetName.ifBlank { "Phone Number" },
                    phoneNumber = phone
                )
                "Call Confirmation"
            }
            AgentActionType.OPEN_CAMERA, AgentActionType.PICK_PHOTO -> {
                _navigateToCameraSignal.value += 1
                "Media Studio"
            }
            AgentActionType.ACCESSIBILITY_BACK -> {
                val ok = AgentAccessibilityService.performPermittedGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_BACK
                )
                if (!ok) _bannerStatus.value = "Enable Accessibility Service in Permissions tab first."
                if (ok) "A11y Back" else "A11y Off"
            }
            AgentActionType.ACCESSIBILITY_HOME -> {
                val ok = AgentAccessibilityService.performPermittedGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_HOME
                )
                if (!ok) _bannerStatus.value = "Enable Accessibility Service in Permissions tab first."
                if (ok) "A11y Home" else "A11y Off"
            }
            AgentActionType.ACCESSIBILITY_RECENTS -> {
                val ok = AgentAccessibilityService.performPermittedGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_RECENTS
                )
                if (!ok) _bannerStatus.value = "Enable Accessibility Service in Permissions tab first."
                if (ok) "A11y Recents" else "A11y Off"
            }
            AgentActionType.ACCESSIBILITY_NOTIFICATIONS -> {
                val ok = AgentAccessibilityService.performPermittedGlobalAction(
                    AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                )
                if (!ok) _bannerStatus.value = "Enable Accessibility Service in Permissions tab first."
                if (ok) "A11y Shades" else "A11y Off"
            }
            AgentActionType.CREATE_TASK -> {
                val title = result.targetName.ifBlank { "Scheduled Agent Sync" }
                addAutomationTask(title, "PERIODIC_SYNC", "SYNC_NETLIFY", 30)
                "Task Scheduled"
            }
            AgentActionType.SYNC_NETLIFY -> {
                syncWithNetlify()
                "Netlify Sync"
            }
        }
    }

    fun requestPhotoAnalysisConfirmation(uri: Uri, prompt: String) {
        _pendingConfirmation.value = PendingConfirmation.UploadAndAnalyzePhoto(
            imageUri = uri,
            prompt = prompt.ifBlank { "Analyze this image and summarize key details." }
        )
    }

    fun requestCallConfirmation(name: String, phone: String) {
        _pendingConfirmation.value = PendingConfirmation.CallContact(name, phone)
    }

    fun requestWhatsAppConfirmation(
        recipientLabel: String,
        phone: String,
        message: String,
        useCloudApi: Boolean
    ) {
        _pendingConfirmation.value = PendingConfirmation.SendWhatsApp(
            recipientLabel = recipientLabel,
            phoneNumber = phone,
            message = message,
            useCloudApi = useCloudApi
        )
    }

    fun requestInstagramConfirmation(
        imageUri: Uri?,
        publicImageUrl: String,
        caption: String,
        useGraphApi: Boolean
    ) {
        _pendingConfirmation.value = PendingConfirmation.ShareInstagram(
            imageUri = imageUri,
            publicImageUrl = publicImageUrl,
            caption = caption,
            useGraphApi = useGraphApi
        )
    }

    fun confirmAndExecutePendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null

        viewModelScope.launch {
            when (pending) {
                is PendingConfirmation.CallContact -> {
                    val res = DeviceActionExecutor.placeConfirmedCall(appContext, pending.phoneNumber)
                    val msg = res.getOrElse { it.message ?: "Call failed." }
                    _bannerStatus.value = msg
                    dao.insertLog(AgentActivityLogEntity(source = "CALL", title = "Confirmed Call", detail = msg))
                }
                is PendingConfirmation.SendWhatsApp -> {
                    val res = if (pending.useCloudApi) {
                        DeviceActionExecutor.sendWhatsAppCloudMessage(
                            phoneNumberId = settings.value.whatsappPhoneNumberId,
                            accessToken = settings.value.whatsappAccessToken,
                            recipientE164 = pending.phoneNumber,
                            message = pending.message
                        )
                    } else {
                        DeviceActionExecutor.openWhatsAppOfficialIntent(
                            context = appContext,
                            phoneOrBlank = pending.phoneNumber,
                            message = pending.message
                        )
                    }
                    val msg = res.getOrElse { it.message ?: "WhatsApp action failed." }
                    _bannerStatus.value = msg
                    dao.insertLog(AgentActivityLogEntity(source = "WHATSAPP", title = "Confirmed WhatsApp", detail = msg))
                }
                is PendingConfirmation.ShareInstagram -> {
                    val res = if (pending.useGraphApi) {
                        DeviceActionExecutor.publishInstagramGraphPost(
                            igUserId = settings.value.instagramAccountId,
                            accessToken = settings.value.instagramAccessToken,
                            publicImageUrl = pending.publicImageUrl,
                            caption = pending.caption
                        )
                    } else {
                        val uri = pending.imageUri
                        if (uri == null) {
                            Result.failure(IllegalStateException("Please pick or capture a photo first."))
                        } else {
                            DeviceActionExecutor.sharePhotoToInstagramIntent(
                                context = appContext,
                                imageUri = uri,
                                caption = pending.caption
                            )
                        }
                    }
                    val msg = res.getOrElse { it.message ?: "Instagram share failed." }
                    _bannerStatus.value = msg
                    dao.insertLog(AgentActivityLogEntity(source = "INSTAGRAM", title = "Confirmed Instagram", detail = msg))
                }
                is PendingConfirmation.UploadAndAnalyzePhoto -> {
                    analyzeConfirmedPhoto(pending.imageUri, pending.prompt)
                }
            }
        }
    }

    private fun analyzeConfirmedPhoto(uri: Uri, prompt: String) {
        _messages.value = _messages.value + ChatEntry(
            isUser = true,
            text = prompt,
            imageUri = uri
        )
        _aiState.value = AiTurnState.Loading

        viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri) }
                val finalReply = gemini.analyzeImageStream(
                    bitmap = bitmap,
                    userPrompt = prompt,
                    preferredLanguage = settings.value.assistantLanguage,
                    onPartialText = { partial ->
                        _aiState.value = AiTurnState.Streaming(partial)
                    }
                )
                _messages.value = _messages.value + ChatEntry(
                    isUser = false,
                    text = finalReply,
                    badge = "Vision AI"
                )
                _aiState.value = AiTurnState.Idle
                dao.insertLog(
                    AgentActivityLogEntity(
                        source = "VISION",
                        title = "Analyzed Photo",
                        detail = prompt.take(100)
                    )
                )
                if (settings.value.autoSpeakReplies) {
                    val lang = if (finalReply.any { it in '\u0900'..'\u097F' }) "hi" else "en"
                    voiceManager.speak(finalReply, lang)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vision timed out", e)
                _aiState.value = AiTurnState.Error("Photo analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision failed", e)
                _aiState.value = AiTurnState.Error(e.localizedMessage ?: "Photo analysis failed.")
            }
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(appContext.contentResolver, uri)
        }
        val maxDim = 1280
        if (raw.width <= maxDim && raw.height <= maxDim) return raw
        val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
        return Bitmap.createScaledBitmap(
            raw,
            (raw.width * ratio).toInt().coerceAtLeast(1),
            (raw.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    fun launchApp(packageName: String) {
        val res = DeviceActionExecutor.launchAppByPackage(appContext, packageName)
        _bannerStatus.value = res.getOrElse { it.message ?: "Unable to open app." }
    }

    fun performAccessibilityAction(globalAction: Int, label: String) {
        val ok = AgentAccessibilityService.performPermittedGlobalAction(globalAction)
        _bannerStatus.value = if (ok) {
            "Accessibility action '$label' executed."
        } else {
            "Accessibility Service is OFF. Enable it in the Permissions tab."
        }
        viewModelScope.launch {
            dao.insertLog(
                AgentActivityLogEntity(
                    source = "ACCESSIBILITY",
                    title = label,
                    detail = if (ok) "Executed" else "Service not enabled"
                )
            )
        }
    }

    fun addAutomationTask(title: String, trigger: String, action: String, intervalMinutes: Int) {
        viewModelScope.launch {
            dao.insertTask(
                AutomationTaskEntity(
                    title = title.trim(),
                    triggerType = trigger,
                    actionType = action,
                    intervalMinutes = intervalMinutes.coerceAtLeast(15),
                    isEnabled = true,
                    lastStatus = "Scheduled via JobScheduler"
                )
            )
            val scheduled = AgentAutomationJobService.schedulePeriodicAutomation(appContext, intervalMinutes)
            _bannerStatus.value = if (scheduled) {
                "Task '$title' scheduled (every ${intervalMinutes.coerceAtLeast(15)}m)."
            } else {
                "Task saved. JobScheduler could not schedule immediately."
            }
        }
    }

    fun toggleTask(task: AutomationTaskEntity) {
        viewModelScope.launch {
            val updated = task.copy(isEnabled = !task.isEnabled)
            dao.updateTask(updated)
            val anyEnabled = dao.getEnabledTasks().isNotEmpty()
            if (anyEnabled) {
                AgentAutomationJobService.schedulePeriodicAutomation(appContext, updated.intervalMinutes)
            } else {
                AgentAutomationJobService.cancelScheduledAutomation(appContext)
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            dao.deleteTask(taskId)
        }
    }

    fun toggleForegroundBridge(enable: Boolean) {
        if (enable) {
            AgentBridgeForegroundService.start(appContext)
            _bannerStatus.value = "Foreground dataSync bridge started."
        } else {
            AgentBridgeForegroundService.stop(appContext)
            _bannerStatus.value = "Foreground dataSync bridge stopped."
        }
    }

    fun clearNotifications() {
        viewModelScope.launch { dao.clearNotifications() }
    }

    fun clearLogs() {
        viewModelScope.launch { dao.clearLogs() }
    }

    fun saveNetlifyConfig(url: String, token: String) {
        viewModelScope.launch {
            prefs.updateNetlifyConfig(url, token)
            _bannerStatus.value = "Netlify HTTPS bridge settings saved."
        }
    }

    fun saveSocialCredentials(waPhoneId: String, waToken: String, igId: String, igToken: String) {
        viewModelScope.launch {
            prefs.updateSocialCredentials(waPhoneId, waToken, igId, igToken)
            _bannerStatus.value = "Official Meta API credentials updated."
        }
    }

    fun syncWithNetlify() {
        viewModelScope.launch {
            val currentSettings = settings.value
            val url = currentSettings.netlifyEndpointUrl.trim()
            if (!url.startsWith("https://")) {
                _bannerStatus.value = "Secure HTTPS URL required (https://...netlify.app/.netlify/functions/agent-bridge)."
                return@launch
            }
            try {
                val notifs = dao.getRecentNotifications().map {
                    NotificationSnapshotPayload(
                        appLabel = it.appLabel,
                        title = it.title,
                        text = it.text,
                        timestamp = it.timestamp
                    )
                }
                val enabledCount = dao.getEnabledTasks().size
                val payload = AgentSyncRequest(
                    deviceModel = Build.MODEL,
                    androidVersion = Build.VERSION.RELEASE ?: "10+",
                    packageName = appContext.packageName,
                    activeTaskCount = enabledCount,
                    activeForegroundApp = accessibilitySnapshot.value.activePackage,
                    permissions = PermissionInspector.buildPayload(appContext),
                    recentNotifications = notifs
                )
                val auth = currentSettings.netlifyBridgeToken.takeIf { it.isNotBlank() }
                    ?.let { "Bearer $it" }

                val response = NetworkClientFactory.netlifyBridgeService.syncAgentState(
                    fullEndpointUrl = url,
                    bearerHeader = auth,
                    payload = payload
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    _remoteCommands.value = body?.pendingCommands.orEmpty()
                    val msg = body?.message?.ifBlank { "Synced over HTTPS" } ?: "Synced over HTTPS"
                    prefs.updateSyncStatus(msg)
                    _bannerStatus.value = "Netlify Sync: $msg"
                    dao.insertLog(AgentActivityLogEntity(source = "NETLIFY", title = "HTTPS Sync OK", detail = msg))
                } else {
                    val err = "HTTP ${response.code()} ${response.message()}"
                    prefs.updateSyncStatus(err)
                    _bannerStatus.value = "Netlify Sync failed: $err"
                    dao.insertLog(AgentActivityLogEntity(source = "NETLIFY", title = "HTTPS Sync Error", detail = err))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Netlify sync error", e)
                val err = e.localizedMessage ?: "Network error"
                prefs.updateSyncStatus(err)
                _bannerStatus.value = "Netlify Sync failed: $err"
            }
        }
    }

    fun executeRemoteCommand(command: RemoteCommandDto) {
        submitCommand(command.commandText)
        viewModelScope.launch {
            val currentSettings = settings.value
            val url = currentSettings.netlifyEndpointUrl.trim()
            if (url.startsWith("https://")) {
                runCatching {
                    val auth = currentSettings.netlifyBridgeToken.takeIf { it.isNotBlank() }
                        ?.let { "Bearer $it" }
                    NetworkClientFactory.netlifyBridgeService.acknowledgeCommand(
                        fullEndpointUrl = url,
                        bearerHeader = auth,
                        payload = CommandAckRequest(
                            commandId = command.id,
                            status = "executed",
                            detail = "Dispatched to AI Mobile Agent 2.0"
                        )
                    )
                }
            }
            _remoteCommands.value = _remoteCommands.value.filterNot { it.id == command.id }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
