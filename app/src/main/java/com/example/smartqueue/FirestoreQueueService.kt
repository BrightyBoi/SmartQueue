package com.example.smartqueue

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreQueueService(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val queueId: String = "default_shop"
) {
    private fun queueDoc() = db.collection("queues").document(queueId)
    private fun entriesCol() = db.collection("queues").document(queueId).collection("entries")

    // -----------------------------
    // Waiting list
    // -----------------------------
    fun observeWaiting(): Flow<List<QueueEntry>> = callbackFlow {
        val reg = entriesCol()
            .whereEqualTo("status", QueueStatus.WAITING.name)
            .orderBy("position", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snap?.documents?.mapNotNull { d ->
                    val ticket = d.getString("ticketId") ?: return@mapNotNull null
                    val name = d.getString("customerName") ?: return@mapNotNull null
                    val pos = (d.getLong("position") ?: 0L).toInt()

                    QueueEntry(
                        id = d.id.hashCode().toLong(),
                        ticketId = ticket,
                        customerName = name,
                        position = pos
                    )
                } ?: emptyList()

                trySend(list)
            }

        awaitClose { reg.remove() }
    }

    // Last called ticket
    fun observeLastCalledTicket(): Flow<String?> = callbackFlow {
        val reg = entriesCol()
            .whereEqualTo("status", QueueStatus.CALLED.name)
            .orderBy("createdAtMillis", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.firstOrNull()?.getString("ticketId"))
            }

        awaitClose { reg.remove() }
    }

    // My ticket entry (status + position + createdAtMillis)
    fun observeTicketEntry(ticketId: String): Flow<TicketEntry?> = callbackFlow {
        val reg = entriesCol()
            .whereEqualTo("ticketId", ticketId)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }

                val d = snap?.documents?.firstOrNull()
                if (d == null) {
                    trySend(null)
                    return@addSnapshotListener
                }

                val ticket = d.getString("ticketId") ?: ticketId
                val name = d.getString("customerName") ?: ""
                val pos = (d.getLong("position") ?: 0L).toInt()
                val created = d.getLong("createdAtMillis") ?: System.currentTimeMillis()
                val statusStr = d.getString("status") ?: QueueStatus.WAITING.name
                val status = runCatching { QueueStatus.valueOf(statusStr) }
                    .getOrDefault(QueueStatus.WAITING)

                trySend(
                    TicketEntry(
                        ticketId = ticket,
                        customerName = name,
                        position = pos,
                        status = status,
                        createdAtMillis = created
                    )
                )
            }

        awaitClose { reg.remove() }
    }

    // -----------------------------
    // NEW: Observe average service time (seconds) from last N served customers
    // serviceTime = servedAtMillis - calledAtMillis
    // -----------------------------
    fun observeAvgServiceSeconds(sampleSize: Long = 20): Flow<Double?> = callbackFlow {
        val reg = entriesCol()
            .whereEqualTo("status", QueueStatus.SERVED.name)
            .orderBy("servedAtMillis", Query.Direction.DESCENDING)
            .limit(sampleSize)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }

                val durationsSec = snap?.documents?.mapNotNull { d ->
                    val called = d.getLong("calledAtMillis") ?: return@mapNotNull null
                    val served = d.getLong("servedAtMillis") ?: return@mapNotNull null
                    val diff = served - called
                    if (diff <= 0) null else diff / 1000.0
                } ?: emptyList()

                val avg = if (durationsSec.isNotEmpty()) durationsSec.average() else null
                trySend(avg)
            }

        awaitClose { reg.remove() }
    }

    // -----------------------------
    // Transactions
    // -----------------------------
    suspend fun joinQueue(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty())

        val qDoc = queueDoc()
        val entries = entriesCol()

        return db.runTransaction { tx ->
            val snap = tx.get(qDoc)
            val nextPos = (snap.getLong("nextPosition") ?: 0L) + 1
            val ticket = "A" + nextPos.toString().padStart(4, '0')

            tx.set(qDoc, mapOf("nextPosition" to nextPos), SetOptions.merge())

            tx.set(
                entries.document(),
                mapOf(
                    "ticketId" to ticket,
                    "customerName" to clean,
                    "position" to nextPos,
                    "status" to QueueStatus.WAITING.name,
                    "createdAtMillis" to System.currentTimeMillis(),
                    "calledAtMillis" to null,
                    "servedAtMillis" to null
                )
            )

            ticket
        }.await()
    }

    // When calling next, set calledAtMillis
    suspend fun callNext() {
        val candidate = entriesCol()
            .whereEqualTo("status", QueueStatus.WAITING.name)
            .orderBy("position", Query.Direction.ASCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .firstOrNull() ?: return

        val ref = entriesCol().document(candidate.id)
        val now = System.currentTimeMillis()

        db.runTransaction { tx ->
            if (tx.get(ref).getString("status") == QueueStatus.WAITING.name) {
                tx.update(
                    ref,
                    mapOf(
                        "status" to QueueStatus.CALLED.name,
                        "calledAtMillis" to now
                    )
                )
            }
        }.await()
    }

    // When served, set servedAtMillis
    suspend fun servedByPosition(position: Int) {
        val docs = entriesCol()
            .whereEqualTo("position", position)
            .get()
            .await()
            .documents

        val now = System.currentTimeMillis()

        docs.forEach { d ->
            entriesCol().document(d.id)
                .update(
                    mapOf(
                        "status" to QueueStatus.SERVED.name,
                        "servedAtMillis" to now
                    )
                )
                .await()
        }
    }

    suspend fun resetAll() {
        entriesCol().get().await().documents.forEach { d ->
            entriesCol().document(d.id).delete().await()
        }
        queueDoc().set(mapOf("nextPosition" to 0L), SetOptions.merge()).await()
    }
}

data class TicketEntry(
    val ticketId: String,
    val customerName: String,
    val position: Int,
    val status: QueueStatus,
    val createdAtMillis: Long
)
