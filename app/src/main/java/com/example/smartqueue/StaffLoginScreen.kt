package com.example.smartqueue

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun StaffLoginScreen(
    pinStore: StaffPinStore,
    onSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val savedPin by pinStore.pinFlow.collectAsStateWithLifecycle("1234")
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        Text("Staff Login", fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = input,
            onValueChange = { input = it; error = null },
            label = { Text("PIN") }
        )

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }

        Button(onClick = {
            if (input == savedPin) onSuccess()
            else error = "Wrong PIN"
        }) {
            Text("Login")
        }

        HorizontalDivider()

        Text("Change PIN", fontWeight = FontWeight.SemiBold)

        var newPin by remember { mutableStateOf("") }
        OutlinedTextField(value = newPin, onValueChange = { newPin = it })

        OutlinedButton(onClick = {
            if (newPin.length >= 4) {
                scope.launch { pinStore.setPin(newPin) }
                newPin = ""
            }
        }) {
            Text("Save")
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}
