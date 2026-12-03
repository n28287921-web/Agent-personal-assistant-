package com.example.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.WhatsAppCloudMessageRequest
import com.example.data.remote.WhatsAppTextBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LaunchableAppInfo(
    val label: String,
    val packageName: String
)

data class ContactEntry(
    val id: String,
    val name: String,
    val phoneNumber: String
)

object DeviceActionExecutor {

    fun queryInstalledApps(context: Context): List<LaunchableAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        return resolveList
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString().trim()
                LaunchableAppInfo(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchAppByName(context: Context, appNameQuery: String): Result<String> {
        val query = appNameQuery.trim().lowercase()
        if (query.isBlank()) {
            return Result.failure(IllegalArgumentException("App name is empty."))
        }

        val knownPackages = mapOf(
            "whatsapp" to "com.whatsapp",
            "whatsapp business" to "com.whatsapp.w4b",
            "instagram" to "com.instagram.android"
        )
        knownPackages[query]?.let { knownPkg ->
            val launch = context.packageManager.getLaunchIntentForPackage(knownPkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return Result.success("Launched $appNameQuery ($knownPkg)")
            }
        }

        val apps = queryInstalledApps(context)
        val matched = apps.firstOrNull { it.label.lowercase() == query }
            ?: apps.firstOrNull { it.label.lowercase().contains(query) }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(query) }
            ?: return Result.failure(
                IllegalStateException("App '$appNameQuery' not found among launchable apps.")
            )

        val intent = context.packageManager.getLaunchIntentForPackage(matched.packageName)
            ?: return Result.failure(IllegalStateException("Cannot resolve launch intent for ${matched.label}."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result.success("Launched ${matched.label}")
    }

    fun launchAppByPackage(context: Context, packageName: String): Result<String> {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("Package $packageName is not launchable."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return Result.success("Launched $packageName")
    }

    suspend fun searchContacts(context: Context, query: String = ""): List<ContactEntry> =
        withContext(Dispatchers.IO) {
            if (!PermissionInspector.isRuntimeGranted(context, Manifest.permission.READ_CONTACTS)) {
                return@withContext emptyList()
            }
            val results = mutableListOf<ContactEntry>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val selection = if (query.isNotBlank()) {
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
            } else null
            val selectionArgs = if (query.isNotBlank()) {
                arrayOf("%$query%", "%$query%")
            } else null

            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && results.size < 40) {
                    val id = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx).orEmpty().trim()
                    val num = cursor.getString(numIdx).orEmpty().trim()
                    if (name.isNotBlank() && num.isNotBlank()) {
                        results.add(ContactEntry(id = id, name = name, phoneNumber = num))
                    }
                }
            }
            results.distinctBy { "${it.name}|${it.phoneNumber.filter { c -> c.isDigit() }}" }
        }

    fun placeConfirmedCall(context: Context, phoneNumber: String): Result<String> {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Valid phone number is required."))
        }
        val canDirectCall = PermissionInspector.isRuntimeGranted(context, Manifest.permission.CALL_PHONE)
        val action = if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return Result.success(
            if (canDirectCall) "Calling $cleaned" else "Opened dialer for $cleaned"
        )
    }

    fun openWhatsAppOfficialIntent(
        context: Context,
        phoneOrBlank: String,
        message: String
    ): Result<String> {
        val digits = phoneOrBlank.filter { it.isDigit() }
        return if (digits.length >= 7) {
            val encodedMsg = Uri.encode(message)
            val uri = Uri.parse("https://wa.me/$digits?text=$encodedMsg")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Opened official WhatsApp chat link for +$digits")
        } else {
            val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b")
                .firstOrNull { pkg ->
                    context.packageManager.getLaunchIntentForPackage(pkg) != null
                }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                if (waPkg != null) setPackage(waPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(sendIntent, "Send via WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(if (waPkg != null) sendIntent else chooser)
            Result.success("Opened WhatsApp share sheet")
        }
    }

    suspend fun sendWhatsAppCloudMessage(
        phoneNumberId: String,
        accessToken: String,
        recipientE164: String,
        message: String
    ): Result<String> {
        if (phoneNumberId.isBlank() || accessToken.isBlank()) {
            return Result.failure(IllegalStateException("WhatsApp Cloud API credentials are not configured."))
        }
        val toDigits = recipientE164.filter { it.isDigit() }
        if (toDigits.length < 7) {
            return Result.failure(IllegalArgumentException("Enter recipient phone number in international format (e.g. 919876543210)."))
        }
        return runCatching {
            val response = NetworkClientFactory.metaGraphService.sendWhatsAppTextMessage(
                phoneNumberId = phoneNumberId.trim(),
                bearerToken = "Bearer ${accessToken.trim()}",
                body = WhatsAppCloudMessageRequest(
                    to = toDigits,
                    text = WhatsAppTextBody(body = message)
                )
            )
            if (response.isSuccessful) {
                "WhatsApp Cloud API delivered (ID: ${response.body()?.id ?: "accepted"})"
            } else {
                val errBody = response.errorBody()?.string().orEmpty()
                throw IllegalStateException("WhatsApp API HTTP ${response.code()}: $errBody")
            }
        }
    }

    fun sharePhotoToInstagramIntent(
        context: Context,
        imageUri: Uri,
        caption: String
    ): Result<String> {
        val igInstalled = context.packageManager.getLaunchIntentForPackage("com.instagram.android") != null
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (igInstalled) {
                setPackage("com.instagram.android")
            }
        }
        return runCatching {
            if (igInstalled) {
                context.startActivity(shareIntent)
                "Opened Instagram Feed/Story share composer"
            } else {
                val chooser = Intent.createChooser(shareIntent, "Share photo to Instagram").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                "Instagram app not installed; opened Android Share Sheet"
            }
        }
    }

    suspend fun publishInstagramGraphPost(
        igUserId: String,
        accessToken: String,
        publicImageUrl: String,
        caption: String
    ): Result<String> {
        if (igUserId.isBlank() || accessToken.isBlank()) {
            return Result.failure(IllegalStateException("Instagram Graph API credentials are not configured."))
        }
        if (!publicImageUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Instagram Graph API requires a public HTTPS image URL."))
        }
        return runCatching {
            val containerResp = NetworkClientFactory.metaGraphService.createInstagramMediaContainer(
                igUserId = igUserId.trim(),
                imageUrl = publicImageUrl.trim(),
                caption = caption,
                accessToken = accessToken.trim()
            )
            if (!containerResp.isSuccessful) {
                throw IllegalStateException("IG container HTTP ${containerResp.code()}: ${containerResp.errorBody()?.string().orEmpty()}")
            }
            val creationId = containerResp.body()?.id
                ?: throw IllegalStateException("Instagram Graph API did not return a creation_id.")
            val publishResp = NetworkClientFactory.metaGraphService.publishInstagramMediaContainer(
                igUserId = igUserId.trim(),
                creationId = creationId,
                accessToken = accessToken.trim()
            )
            if (!publishResp.isSuccessful) {
                throw IllegalStateException("IG publish HTTP ${publishResp.code()}: ${publishResp.errorBody()?.string().orEmpty()}")
            }
            "Published Instagram Graph post (Media ID: ${publishResp.body()?.id ?: creationId})"
        }
    }
}
