package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "binary_trades")
data class BinaryTrade(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val asset: String,
    val investment: Double,
    val payoutPercentage: Double, // e.g. 85.0 for 85% payouts
    val isCall: Boolean, // true for CALL, false for PUT
    val durationSeconds: Int, // e.g. 60, 300, etc.
    val isWin: Boolean, // true = win, false = loss
    val profitAmount: Double, // positive if win, negative (investment value) if loss
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "",
    val entryPrice: Double = 0.0,
    val isCompleted: Boolean = true,
    val expiryTimestamp: Long = 0L
)
