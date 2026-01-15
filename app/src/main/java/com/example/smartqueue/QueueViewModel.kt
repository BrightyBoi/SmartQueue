package com.example.smartqueue

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.ceil

class QueueViewModel(app: Application) : AndroidViewModel(app) {

    private val service = FirestoreQueueService()

    val waiting: StateFlow<List<QueueEntry>> =
        service.observeWaiting()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lastCalledTicket: StateFlow<String?> =
        service.observeLastCalledTicket()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // NEW: rolling average service time (seconds)
    val avgServiceSeconds: StateFlow<Double?> =
        service.observeAvgServiceSeconds(sampleSize = 20)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _myTicket = MutableStateFlow<String?>(null)
    val myTicket: StateFlow<String?> = _myTicket.asStateFlow()

    private val _myEntry = MutableStateFlow<TicketEntry?>(null)
    val myEntry: StateFlow<TicketEntry?> = _myEntry.asStateFlow()

    val myStatus: StateFlow<QueueStatus?> =
        _myEntry.map { it?.status }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var myEntryJob: Job? = null

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearError() { _errorMessage.value = null }

    /**
     * Dynamic ETA:
     * - If we have real avg service time, use it
     * - Else fallback to 3 mins per customer
     */
    fun etaMinutes(position: Int): Int {
        val peopleAhead = (position - 1).coerceAtLeast(0)

        val avgSec = avgServiceSeconds.value
        val avgMin = if (avgSec != null && avgSec > 5) avgSec / 60.0 else 3.0

        return ceil(peopleAhead * avgMin).toInt()
    }

    fun join(name: String) {
        val clean = name.trim().replace("\n", " ").replace("\r", " ").take(30)
        if (clean.isEmpty()) {
            _errorMessage.value = "Name cannot be empty"
            return
        }

        viewModelScope.launch {
            try {
                val ticket = service.joinQueue(clean)
                _myTicket.value = ticket
                startMyEntryListener(ticket)
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: e.toString()
            }
        }
    }

    private fun startMyEntryListener(ticketId: String) {
        myEntryJob?.cancel()
        myEntryJob = service.observeTicketEntry(ticketId)
            .onEach { _myEntry.value = it }
            .catch { _myEntry.value = null }
            .launchIn(viewModelScope)
    }

    fun callNext() {
        viewModelScope.launch {
            try { service.callNext() }
            catch (e: Exception) { _errorMessage.value = e.message ?: e.toString() }
        }
    }

    fun served(position: Int) {
        viewModelScope.launch {
            try { service.servedByPosition(position) }
            catch (e: Exception) { _errorMessage.value = e.message ?: e.toString() }
        }
    }

    fun reset() {
        viewModelScope.launch {
            try {
                service.resetAll()
                _myTicket.value = null
                _myEntry.value = null
                myEntryJob?.cancel()
                myEntryJob = null
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: e.toString()
            }
        }
    }
}
