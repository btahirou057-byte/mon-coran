package com.zolchat.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class LocalFileInfo(val name: String, val size: Long, val mimeType: String)

object StorageRepository {

    fun fileInfo(context: Context, uri: Uri): LocalFileInfo {
        var name = "fichier"
        var size = 0L
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val s = c.getColumnIndex(OpenableColumns.SIZE)
                    if (n >= 0) name = c.getString(n) ?: name
                    if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                }
            }
        } else {
            uri.path?.let { p ->
                val f = java.io.File(p)
                name = f.name
                size = f.length()
            }
        }
        val mime = context.contentResolver.getType(uri) ?: guessMime(name)
        return LocalFileInfo(name, size, mime)
    }

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "m4a", "aac" -> "audio/mp4"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "mp4" -> "video/mp4"
        "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }

    /**
     * Envoie un fichier dans Firebase Storage et renvoie (chemin, URL de téléchargement).
     * [folder] doit correspondre aux règles de sécurité (ex. "chats/{chatId}").
     */
    suspend fun upload(
        context: Context,
        uri: Uri,
        folder: String,
        onProgress: (Float) -> Unit = {},
    ): Pair<String, String> {
        val info = fileInfo(context, uri)
        val ext = info.name.substringAfterLast('.', "").take(8)
        val fileName = UUID.randomUUID().toString() + if (ext.isNotBlank()) ".$ext" else ""
        val path = "$folder/$fileName"
        val ref = Fb.storage.reference.child(path)
        val metadata = StorageMetadata.Builder().setContentType(info.mimeType).build()
        val task = ref.putFile(uri, metadata)
        task.addOnProgressListener { snap ->
            if (snap.totalByteCount > 0) onProgress(snap.bytesTransferred.toFloat() / snap.totalByteCount)
        }
        task.await()
        val url = ref.downloadUrl.await().toString()
        return path to url
    }

    suspend fun delete(path: String) {
        if (path.isBlank()) return
        try {
            Fb.storage.reference.child(path).delete().await()
        } catch (_: Exception) {
            // Le fichier peut déjà avoir été supprimé.
        }
    }
}
