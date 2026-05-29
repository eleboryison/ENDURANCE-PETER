package com.example.repository

import com.example.data.BinaryTrade
import com.example.data.TradeDao
import kotlinx.coroutines.flow.Flow

class TradeRepository(private val tradeDao: TradeDao) {
    val allTrades: Flow<List<BinaryTrade>> = tradeDao.getAllTrades()

    suspend fun insertTrade(trade: BinaryTrade) {
        tradeDao.insertTrade(trade)
    }

    suspend fun deleteTrade(trade: BinaryTrade) {
        tradeDao.deleteTrade(trade)
    }

    suspend fun clearAllTrades() {
        tradeDao.clearAllTrades()
    }
}
