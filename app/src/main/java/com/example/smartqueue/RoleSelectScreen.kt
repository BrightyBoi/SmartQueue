package com.example.smartqueue

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun RoleSelectScreen(
    onCustomer: () -> Unit,
    onStaff: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("SmartQueue", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onCustomer, modifier = Modifier.fillMaxWidth()) {
            Text("Customer")
        }
        OutlinedButton(onClick = onStaff, modifier = Modifier.fillMaxWidth()) {
            Text("Staff")
        }
    }
}
