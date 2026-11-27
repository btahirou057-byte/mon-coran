package com.zolchat.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.storage.FirebaseStorage
import com.zolchat.app.BuildConfig
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Accès centralisé aux services Firebase. */
object Fb {
    private var configured: Boolean? = null

    /** Vrai si google-services.json était présent à la compilation et que Firebase a démarré. */
    fun isConfigured(context: Context): Boolean {
        configured?.let { return it }
        val ok = BuildConfig.FIREBASE_CONFIGURED && try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (e: Exception) {
            false
        }
        configured = ok
        return ok
    }

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    val storage: FirebaseStorage get() = FirebaseStorage.getInstance()

    val uid: String? get() = auth.currentUser?.uid
    fun requireUid(): String = uid ?: throw IllegalStateException("Vous n'êtes pas connecté.")

    fun users() = db.collection("users")
    fun user(uid: String) = users().document(uid)
    fun chats() = db.collection("chats")
    fun messages(chatId: String) = chats().document(chatId).collection("messages")
    fun statuses() = db.collection("statuses")
    fun calls() = db.collection("calls")
    fun reports() = db.collection("reports")
}

private const val TAG = "ZolChatFirestore"

/** Transforme une requête Firestore en flux mis à jour en temps réel. */
fun Query.asFlow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener { snap, error ->
        if (error != null) {
            Log.w(TAG, "Écoute interrompue : ${error.message}")
            close()
            return@addSnapshotListener
        }
        if (snap != null) trySend(snap)
    }
    awaitClose { registration.remove() }
}

fun DocumentReference.asFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener { snap, error ->
        if (error != null) {
            Log.w(TAG, "Écoute interrompue : ${error.message}")
            close()
            return@addSnapshotListener
        }
        if (snap != null) trySend(snap)
    }
    awaitClose { registration.remove() }
}
