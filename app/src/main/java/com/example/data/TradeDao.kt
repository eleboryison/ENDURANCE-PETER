package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TradeDao {
    @Query("SELECT * FROM binary_trades ORDER BY timestamp DESC")
    fun getAllTrades(): Flow<List<BinaryTrade>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrade(trade: BinaryTrade)

    @Delete
    suspend fun deleteTrade(trade: BinaryTrade)

    @Query("DELETE FROM binary_trades")
    suspend fun clearAllTrades()
}
