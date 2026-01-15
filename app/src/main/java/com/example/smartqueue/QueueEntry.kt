package com.example.smartqueue

data class QueueEntry(
    val id: Long,
    val ticketId: String,
    val customerName: String,
    val position: Int
)
