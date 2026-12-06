package com.familyhub.app.data

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val TAG = "FamilyHub"

/**
 * Live results of a query. A failed listener (for example after the user leaves
 * a family and loses read access) is logged and emits an empty list rather than
 * crashing the collector.
 */
fun <T : Any> Query.observe(mapper: (DocumentSnapshot) -> T?): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Query listener failed", error)
            trySend(emptyList())
            return@addSnapshotListener
        }
        if (snapshot != null) trySend(snapshot.documents.mapNotNull(mapper))
    }
    awaitClose { registration.remove() }
}

/** Live value of one document; null when it is missing or unreadable. */
fun <T : Any> DocumentReference.observe(mapper: (DocumentSnapshot) -> T?): Flow<T?> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Document listener failed: $path", error)
            trySend(null)
            return@addSnapshotListener
        }
        trySend(if (snapshot != null && snapshot.exists()) mapper(snapshot) else null)
    }
    awaitClose { registration.remove() }
}

internal fun DocumentSnapshot.str(field: String): String = getString(field) ?: ""
internal fun DocumentSnapshot.long(field: String): Long = getLong(field) ?: 0L
internal fun DocumentSnapshot.bool(field: String): Boolean = getBoolean(field) ?: false
