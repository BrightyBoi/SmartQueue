package com.example.smartqueue

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("smartqueue_prefs")

class StaffPinStore(private val context: Context) {

    private val KEY_PIN = stringPreferencesKey("staff_pin")

    val pinFlow: Flow<String> =
        context.dataStore.data.map { it[KEY_PIN] ?: "1234" }

    suspend fun setPin(pin: String) {
        context.dataStore.edit { it[KEY_PIN] = pin }
    }
}
