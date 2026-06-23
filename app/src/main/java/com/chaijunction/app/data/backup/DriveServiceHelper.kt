package com.chaijunction.app.data.backup

import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Spec Phase 6 / BK1-2 — thin Drive REST wrapper.
 *
 * Builds a `Drive` service from a [GoogleAccountCredential] (provided by [BackupAuthManager]) and
 * exposes the three operations BackupWorker needs:
 *
 *   - `uploadFile(file, mimeType)` → `String` (Drive fileId)
 *   - `listBackupFiles()`         → `List<DriveFile>` (id + name + createdTimeMillis)
 *   - `deleteFile(fileId)`
 *
 * All operations target the OAuth user's `appDataFolder` (a hidden, app-scoped Drive folder); we
 * never touch the user's regular Drive contents. This matches spec Section 6.1 step 5.
 *
 * Networking lives on `Dispatchers.IO`; callers may await results from any context.
 */
class DriveServiceHelper(credential: GoogleAccountCredential) {

    private val drive: Drive = Drive.Builder(
        NetHttpTransport(),
        GsonFactory.getDefaultInstance(),
        credential
    ).setApplicationName("ChaiJunction").build()

    data class DriveFile(val id: String, val name: String, val createdTimeMillis: Long)

    suspend fun uploadFile(file: File, mimeType: String = "application/octet-stream"): String =
        withContext(Dispatchers.IO) {
            val metadata = com.google.api.services.drive.model.File().apply {
                name = file.name
                parents = listOf(APP_DATA_FOLDER)
            }
            val content = FileContent(mimeType, file)
            val uploaded = drive.files().create(metadata, content)
                .setFields("id")
                .execute()
            uploaded.id
        }

    suspend fun listBackupFiles(): List<DriveFile> = withContext(Dispatchers.IO) {
        val response = drive.files().list()
            .setSpaces(APP_DATA_FOLDER)
            .setFields("files(id,name,createdTime)")
            .setOrderBy("createdTime asc")
            .execute()
        response.files.orEmpty().map {
            DriveFile(
                id = it.id,
                name = it.name ?: "",
                createdTimeMillis = it.createdTime?.value ?: 0L
            )
        }
    }

    suspend fun deleteFile(fileId: String) = withContext(Dispatchers.IO) {
        drive.files().delete(fileId).execute()
        Unit
    }

    private companion object {
        const val APP_DATA_FOLDER = "appDataFolder"
    }
}
