package com.zolchat.app.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

/*
 * Structure Firestore de ZolChat :
 *
 * users/{uid}                         profil public (nom, photo, description, téléphone…)
 * users/{uid}/private/settings        réglages privés (notifications, confirmations de lecture)
 * users/{uid}/private/tokens          jetons FCM de l'utilisateur (privés)
 * users/{uid}/contacts/{otherUid}     contacts ajoutés
 * users/{uid}/blocked/{otherUid}      utilisateurs bloqués
 * chats/{chatId}                      discussion privée (type "direct") ou groupe (type "group")
 * chats/{chatId}/messages/{messageId} messages de la discussion
 * statuses/{statusId}                 statuts (expirent après 24 h)
 * calls/{callId}                      appels + signalisation WebRTC
 * calls/{callId}/callerCandidates     candidats ICE de l'appelant
 * calls/{callId}/calleeCandidates     candidats ICE de l'appelé
 * reports/{reportId}                  signalements
 *
 * Les groupes sont des documents "chats" avec type = "group" : un groupe EST une discussion,
 * ce qui permet de réutiliser exactement le même code d'envoi et les mêmes règles de sécurité.
 */

data class User(
    val uid: String = "",
    val displayName: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val about: String = "",
    val photoUrl: String = "",
    val online: Boolean = false,
    val lastSeen: Timestamp? = null,
    val showLastSeen: Boolean = true,
) {
    val nameOrPhone: String
        get() = displayName.ifBlank { phoneNumber.ifBlank { email.ifBlank { "Utilisateur ZolChat" } } }

    companion object {
        fun from(doc: DocumentSnapshot): User? {
            if (!doc.exists()) return null
            return User(
                uid = doc.id,
                displayName = doc.getString("displayName") ?: "",
                phoneNumber = doc.getString("phoneNumber") ?: "",
                email = doc.getString("email") ?: "",
                about = doc.getString("about") ?: "",
                photoUrl = doc.getString("photoUrl") ?: "",
                online = doc.getBoolean("online") ?: false,
                lastSeen = doc.getTimestamp("lastSeen"),
                showLastSeen = doc.getBoolean("showLastSeen") ?: true,
            )
        }
    }
}

data class LastMessage(
    val id: String = "",
    val text: String = "",
    val type: String = MessageType.TEXT,
    val senderId: String = "",
    val createdAt: Timestamp? = null,
)

data class Chat(
    val id: String = "",
    val type: String = ChatType.DIRECT,
    val members: List<String> = emptyList(),
    val admins: List<String> = emptyList(),
    val name: String = "",
    val photoUrl: String = "",
    val description: String = "",
    val createdBy: String = "",
    val lastMessage: LastMessage? = null,
    val updatedAt: Timestamp? = null,
    val typing: Map<String, Timestamp> = emptyMap(),
    val archivedBy: List<String> = emptyList(),
    val hiddenFor: List<String> = emptyList(),
    val clearedAt: Map<String, Timestamp> = emptyMap(),
    val lastRead: Map<String, Timestamp> = emptyMap(),
) {
    val isGroup: Boolean get() = type == ChatType.GROUP

    fun otherMember(myUid: String): String = members.firstOrNull { it != myUid } ?: myUid

    fun isUnreadFor(myUid: String): Boolean {
        val last = lastMessage ?: return false
        if (last.senderId == myUid || last.createdAt == null) return false
        val read = lastRead[myUid] ?: return true
        return last.createdAt > read
    }

    /** Membres en train d'écrire (signal de moins de 6 secondes). */
    fun typingUsers(myUid: String): List<String> {
        val now = System.currentTimeMillis()
        return typing.filter { (uid, ts) -> uid != myUid && now - ts.toDate().time < 6_000 }.keys.toList()
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun from(doc: DocumentSnapshot): Chat? {
            if (!doc.exists()) return null
            val lm = doc.get("lastMessage") as? Map<String, Any?>
            return Chat(
                id = doc.id,
                type = doc.getString("type") ?: ChatType.DIRECT,
                members = (doc.get("members") as? List<String>) ?: emptyList(),
                admins = (doc.get("admins") as? List<String>) ?: emptyList(),
                name = doc.getString("name") ?: "",
                photoUrl = doc.getString("photoUrl") ?: "",
                description = doc.getString("description") ?: "",
                createdBy = doc.getString("createdBy") ?: "",
                lastMessage = lm?.let {
                    LastMessage(
                        id = it["id"] as? String ?: "",
                        text = it["text"] as? String ?: "",
                        type = it["type"] as? String ?: MessageType.TEXT,
                        senderId = it["senderId"] as? String ?: "",
                        createdAt = it["createdAt"] as? Timestamp,
                    )
                },
                updatedAt = doc.getTimestamp("updatedAt"),
                typing = timestampMap(doc.get("typing")),
                archivedBy = (doc.get("archivedBy") as? List<String>) ?: emptyList(),
                hiddenFor = (doc.get("hiddenFor") as? List<String>) ?: emptyList(),
                clearedAt = timestampMap(doc.get("clearedAt")),
                lastRead = timestampMap(doc.get("lastRead")),
            )
        }

        private fun timestampMap(value: Any?): Map<String, Timestamp> {
            val map = value as? Map<*, *> ?: return emptyMap()
            return map.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val ts = v as? Timestamp ?: return@mapNotNull null
                key to ts
            }.toMap()
        }
    }
}

object ChatType {
    const val DIRECT = "direct"
    const val GROUP = "group"
}

object MessageType {
    const val TEXT = "text"
    const val IMAGE = "image"
    const val VIDEO = "video"
    const val DOCUMENT = "document"
    const val AUDIO = "audio"
    const val SYSTEM = "system"
}

data class ReplyInfo(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val type: String = MessageType.TEXT,
)

data class Message(
    val id: String = "",
    val senderId: String = "",
    val type: String = MessageType.TEXT,
    val text: String = "",
    val mediaUrl: String = "",
    val mediaPath: String = "",
    val fileName: String = "",
    val fileSize: Long = 0,
    val mimeType: String = "",
    val durationMs: Long = 0,
    val replyTo: ReplyInfo? = null,
    val createdAt: Timestamp? = null,
    val editedAt: Timestamp? = null,
    val deleted: Boolean = false,
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val pending: Boolean = false,
) {
    companion object {
        @Suppress("UNCHECKED_CAST")
        fun from(doc: DocumentSnapshot): Message {
            val reply = doc.get("replyTo") as? Map<String, Any?>
            return Message(
                id = doc.id,
                senderId = doc.getString("senderId") ?: "",
                type = doc.getString("type") ?: MessageType.TEXT,
                text = doc.getString("text") ?: "",
                mediaUrl = doc.getString("mediaUrl") ?: "",
                mediaPath = doc.getString("mediaPath") ?: "",
                fileName = doc.getString("fileName") ?: "",
                fileSize = doc.getLong("fileSize") ?: 0,
                mimeType = doc.getString("mimeType") ?: "",
                durationMs = doc.getLong("durationMs") ?: 0,
                replyTo = reply?.let {
                    ReplyInfo(
                        id = it["id"] as? String ?: "",
                        senderId = it["senderId"] as? String ?: "",
                        text = it["text"] as? String ?: "",
                        type = it["type"] as? String ?: MessageType.TEXT,
                    )
                },
                createdAt = doc.getTimestamp("createdAt"),
                editedAt = doc.getTimestamp("editedAt"),
                deleted = doc.getBoolean("deleted") ?: false,
                deliveredTo = (doc.get("deliveredTo") as? List<String>) ?: emptyList(),
                readBy = (doc.get("readBy") as? List<String>) ?: emptyList(),
                pending = doc.metadata.hasPendingWrites(),
            )
        }
    }
}

/** Texte court utilisé dans la liste des discussions et les réponses. */
fun previewText(type: String, text: String): String = when (type) {
    MessageType.IMAGE -> if (text.isNotBlank()) "📷 $text" else "📷 Photo"
    MessageType.VIDEO -> if (text.isNotBlank()) "🎥 $text" else "🎥 Vidéo"
    MessageType.DOCUMENT -> "📄 " + text.ifBlank { "Document" }
    MessageType.AUDIO -> "🎤 Message vocal"
    else -> text
}

data class Status(
    val id: String = "",
    val ownerId: String = "",
    val type: String = StatusType.TEXT,
    val mediaUrl: String = "",
    val mediaPath: String = "",
    val caption: String = "",
    val backgroundColor: Long = 0xFF075B46,
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val viewers: List<String> = emptyList(),
) {
    companion object {
        @Suppress("UNCHECKED_CAST")
        fun from(doc: DocumentSnapshot): Status = Status(
            id = doc.id,
            ownerId = doc.getString("ownerId") ?: "",
            type = doc.getString("type") ?: StatusType.TEXT,
            mediaUrl = doc.getString("mediaUrl") ?: "",
            mediaPath = doc.getString("mediaPath") ?: "",
            caption = doc.getString("caption") ?: "",
            backgroundColor = doc.getLong("backgroundColor") ?: 0xFF075B46,
            createdAt = doc.getTimestamp("createdAt"),
            expiresAt = doc.getTimestamp("expiresAt"),
            viewers = (doc.get("viewers") as? List<String>) ?: emptyList(),
        )
    }
}

object StatusType {
    const val TEXT = "text"
    const val IMAGE = "image"
    const val VIDEO = "video"
}

data class Call(
    val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val callerName: String = "",
    val calleeName: String = "",
    val video: Boolean = false,
    val status: String = CallStatus.RINGING,
    val createdAt: Timestamp? = null,
    val answeredAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    val offerSdp: String = "",
    val answerSdp: String = "",
) {
    fun otherParty(myUid: String) = if (callerId == myUid) calleeId else callerId

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun from(doc: DocumentSnapshot): Call? {
            if (!doc.exists()) return null
            val offer = doc.get("offer") as? Map<String, Any?>
            val answer = doc.get("answer") as? Map<String, Any?>
            return Call(
                id = doc.id,
                callerId = doc.getString("callerId") ?: "",
                calleeId = doc.getString("calleeId") ?: "",
                callerName = doc.getString("callerName") ?: "",
                calleeName = doc.getString("calleeName") ?: "",
                video = doc.getBoolean("video") ?: false,
                status = doc.getString("status") ?: CallStatus.RINGING,
                createdAt = doc.getTimestamp("createdAt"),
                answeredAt = doc.getTimestamp("answeredAt"),
                endedAt = doc.getTimestamp("endedAt"),
                offerSdp = offer?.get("sdp") as? String ?: "",
                answerSdp = answer?.get("sdp") as? String ?: "",
            )
        }
    }
}

object CallStatus {
    const val RINGING = "ringing"
    const val ACCEPTED = "accepted"
    const val REJECTED = "rejected"
    const val ENDED = "ended"
    const val MISSED = "missed"
    const val BUSY = "busy"
}
