package com.example.smartqueue

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

@Composable
fun CustomerScreen(
    vm: QueueViewModel,
    onBack: () -> Unit
) {
    val waiting = vm.waiting.collectAsStateWithLifecycle().value
    val lastCalledTicket = vm.lastCalledTicket.collectAsStateWithLifecycle().value
    val myTicket = vm.myTicket.collectAsStateWithLifecycle().value
    val myEntry = vm.myEntry.collectAsStateWithLifecycle().value
    val myStatus = vm.myStatus.collectAsStateWithLifecycle().value
    val error = vm.errorMessage.collectAsStateWithLifecycle().value

    val ctx = LocalContext.current
    val notifier = remember { Notifier(ctx) }

    // Notify ONLY when my status becomes CALLED (once per call)
    var notifiedCalled by remember { mutableStateOf(false) }
    LaunchedEffect(myStatus, myTicket) {
        if (!myTicket.isNullOrEmpty() && myStatus == QueueStatus.CALLED && !notifiedCalled) {
            notifier.showNowServing(myTicket)
            notifiedCalled = true
        }
        if (myStatus != QueueStatus.CALLED) notifiedCalled = false
    }

    // Live "now" clock for waited time; stops when SERVED (better UX)
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(myEntry?.createdAtMillis, myStatus) {
        // If no ticket entry, no timer
        val created = myEntry?.createdAtMillis ?: return@LaunchedEffect

        // Always update once immediately
        nowMillis = System.currentTimeMillis()

        // If already served, stop
        if (myStatus == QueueStatus.SERVED) return@LaunchedEffect

        while (true) {
            delay(1_000)
            nowMillis = System.currentTimeMillis()
            if (myStatus == QueueStatus.SERVED) break
            // If entry disappeared (e.g., reset), stop
            if (myEntry?.createdAtMillis != created) break
        }
    }

    // Format waited time nicely
    fun formatWaited(ms: Long): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "${h}h ${m}m ${s}s" else "${m}m ${s}s"
    }

    var name by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Customer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("Back") }
        }

        Spacer(Modifier.height(12.dp))

        Card {
            Column(Modifier.padding(12.dp)) {

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (error != null) vm.clearError()
                    },
                    label = { Text("Your name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = {
                        vm.join(name)
                        name = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = name.trim().isNotEmpty()
                ) { Text("Join Queue") }

                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = error, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { vm.clearError() }) { Text("Dismiss") }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Last called ticket: ${lastCalledTicket ?: "—"}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // My Status (accurate) + waited time
        if (!myTicket.isNullOrEmpty()) {
            Spacer(Modifier.height(12.dp))
            Card {
                Column(Modifier.padding(12.dp)) {
                    Text("My Ticket", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))

                    Text("Ticket: $myTicket", fontWeight = FontWeight.Medium)

                    val statusText = when (myStatus) {
                        QueueStatus.WAITING -> "WAITING"
                        QueueStatus.CALLED -> "CALLED (Please go to counter)"
                        QueueStatus.SERVED -> "SERVED"
                        else -> "—"
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Status: $statusText")

                    if (myEntry != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("Position: ${myEntry.position}")
                        Text("ETA: ${vm.etaMinutes(myEntry.position)} mins")

                        val waitedMs = nowMillis - myEntry.createdAtMillis
                        Spacer(Modifier.height(6.dp))
                        Text("Waited time: ${formatWaited(waitedMs)}")

                        if (myStatus == QueueStatus.CALLED) {
                            Spacer(Modifier.height(6.dp))
                            Text("You are being called now.", color = MaterialTheme.colorScheme.primary)
                        }

                        if (myStatus == QueueStatus.SERVED) {
                            Spacer(Modifier.height(6.dp))
                            Text("Service completed. Thank you!", color = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "If you reset, re-join to get a new ticket.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text("Waiting Queue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))

        if (waiting.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("No one is waiting.")
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(waiting) { entry ->
                    Card {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                "${entry.ticketId}  #${entry.position}  ${entry.customerName}",
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Estimated wait: ${vm.etaMinutes(entry.position)} mins",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
