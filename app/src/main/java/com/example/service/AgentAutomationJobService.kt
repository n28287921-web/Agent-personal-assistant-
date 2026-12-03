package com.example.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.data.local.AgentActivityLogEntity
import com.example.data.local.AgentDatabase
import com.example.data.local.BridgePreferences
import com.example.data.remote.AgentSyncRequest
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.NotificationSnapshotPayload
import com.example.device.PermissionInspector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AgentAutomationJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        jobScope.launch {
            try {
                val db = AgentDatabase.getInstance(applicationContext)
                val dao = db.agentDao()
                val enabledTasks = dao.getEnabledTasks()
                val now = System.currentTimeMillis()

                enabledTasks.forEach { task ->
                    dao.updateTask(
                        task.copy(
                            lastRunAt = now,
                            lastStatus = "Executed via JobScheduler"
                        )
                    )
                }

                val prefs = BridgePreferences(applicationContext)
                val settings = prefs.settingsFlow.first()
                if (settings.netlifyEndpointUrl.startsWith("https://") &&
                    !settings.netlifyEndpointUrl.contains("your-ai-mobile-agent")
                ) {
                    val notifs = dao.getRecentNotifications().map {
                        NotificationSnapshotPayload(
                            appLabel = it.appLabel,
                            title = it.title,
                            text = it.text,
                            timestamp = it.timestamp
                        )
                    }
                    val req = AgentSyncRequest(
                        deviceModel = android.os.Build.MODEL,
                        androidVersion = android.os.Build.VERSION.RELEASE ?: "10+",
                        packageName = applicationContext.packageName,
                        activeTaskCount = enabledTasks.size,
                        activeForegroundApp = AgentAccessibilityService.snapshot.value.activePackage,
                        permissions = PermissionInspector.buildPayload(applicationContext),
                        recentNotifications = notifs
                    )
                    val auth = settings.netlifyBridgeToken.takeIf { it.isNotBlank() }?.let { "Bearer $it" }
                    val resp = NetworkClientFactory.netlifyBridgeService.syncAgentState(
                        fullEndpointUrl = settings.netlifyEndpointUrl,
                        bearerHeader = auth,
                        payload = req
                    )
                    if (resp.isSuccessful) {
                        prefs.updateSyncStatus("Background Job Sync OK", now)
                    }
                }

                dao.insertLog(
                    AgentActivityLogEntity(
                        source = "AUTOMATION",
                        title = "Background Automation Cycle",
                        detail = "Processed ${enabledTasks.size} enabled task(s) respecting Doze/JobScheduler limits."
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Background job failed", e)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        jobScope.cancel()
        return true
    }

    companion object {
        private const val TAG = "AgentAutoJobService"
        private const val JOB_ID = 2042

        fun schedulePeriodicAutomation(context: Context, intervalMinutes: Int): Boolean {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return false
            val periodMs = (intervalMinutes.coerceAtLeast(15) * 60_000L)
            val component = ComponentName(context, AgentAutomationJobService::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(periodMs)
                .setPersisted(false)
                .build()
            return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
        }

        fun cancelScheduledAutomation(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            scheduler?.cancel(JOB_ID)
        }
    }
}
