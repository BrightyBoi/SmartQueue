package com.example.smartqueue

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun StaffScreen(vm: QueueViewModel, onBack: () -> Unit) {
    val waiting = vm.waiting.collectAsStateWithLifecycle().value
    val lastCalled = vm.lastCalledTicket.collectAsStateWithLifecycle().value

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Staff")
            TextButton(onClick = onBack) { Text("Home") }
        }

        Spacer(Modifier.height(8.dp))
        Text("Last called: ${lastCalled ?: "—"}")

        Spacer(Modifier.height(8.dp))
        Row {
            Button(onClick = { vm.callNext() }) { Text("Call Next") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { vm.reset() }) { Text("Reset") }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn {
            items(waiting) {
                Row(Modifier.fillMaxWidth().padding(8.dp)) {
                    Text("${it.ticketId}  ${it.customerName}", Modifier.weight(1f))
                    OutlinedButton(onClick = { vm.served(it.position) }) {
                        Text("Served")
                    }
                }
            }
        }
    }
}
