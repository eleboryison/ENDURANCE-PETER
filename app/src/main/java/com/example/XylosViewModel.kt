package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BinaryTrade
import com.example.network.MarketApiService
import com.example.repository.TradeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

data class VolatilityAlert(
    val asset: String,
    val beforePrice: Double,
    val currentPrice: Double,
    val percentChange: Double,
    val isSpike: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val timestamp: Long
)

data class IndicatorAlert(
    val id: String = UUID.randomUUID().toString(),
    val asset: String,
    val text: String,
    val direction: String, // "UP" or "DOWN"
    val type: String, // "RSI", "BB", "EMA"
    val valueText: String,
    val timestamp: Long = System.currentTimeMillis(),
    var isDismissed: Boolean = false
)

data class BollingerBandsState(
    val upper: Double,
    val middle: Double,
    val lower: Double
)

class XylosViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = TradeRepository(database.tradeDao())
    private val marketApiService = MarketApiService.create()

    // All persisted trades
    val allTrades: StateFlow<List<BinaryTrade>> = repository.allTrades
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // User settings
    val dailyProfitGoal = MutableStateFlow(250.0)
    val dailyRiskLimit = MutableStateFlow(150.0)

    // Interactive asset prices
    val assetPrices = MutableStateFlow(
        mapOf(
            "EUR/USD" to 1.0852,
            "BTC/USD" to 68420.0,
            "ETH/USD" to 3762.50,
            "XAU/USD" to 2345.80,
            "GBP/JPY" to 198.45,
            "EUR/USD (OTC)" to 1.0864,
            "GBP/USD (OTC)" to 1.2742,
            "USD/JPY (OTC)" to 156.85,
            "AUD/CAD (OTC)" to 0.9125
        )
    )

    val assetChanges = MutableStateFlow(
        mapOf(
            "EUR/USD" to 0.05,
            "BTC/USD" to -0.12,
            "ETH/USD" to 0.45,
            "XAU/USD" to -0.08,
            "GBP/JPY" to 0.15,
            "EUR/USD (OTC)" to 0.12,
            "GBP/USD (OTC)" to -0.09,
            "USD/JPY (OTC)" to 0.22,
            "AUD/CAD (OTC)" to -0.04
        )
    )

    // Candlesticks map for each market asset
    private val _marketCandles = MutableStateFlow<Map<String, List<Candle>>>(emptyMap())
    val marketCandles: StateFlow<Map<String, List<Candle>>> = _marketCandles.asStateFlow()

    // Technical indicators signal alerts
    private val _indicatorAlerts = MutableStateFlow<List<IndicatorAlert>>(emptyList())
    val indicatorAlerts: StateFlow<List<IndicatorAlert>> = _indicatorAlerts.asStateFlow()

    // Volatility Alerts log
    private val _volatilityAlerts = MutableStateFlow<List<VolatilityAlert>>(emptyList())
    val volatilityAlerts: StateFlow<List<VolatilityAlert>> = _volatilityAlerts.asStateFlow()

    // Flow for completed/resolved trade toast dialog occurrences
    private val _tradeResolutionEvent = MutableSharedFlow<BinaryTrade>()
    val tradeResolutionEvent = _tradeResolutionEvent.asSharedFlow()

    // Notification channel ID
    private val channelId = "xylos_vol_alerts"

    // Background loops jobs
    private var simulationJob: Job? = null
    private var apiPollingJob: Job? = null
    private var activeTradesJob: Job? = null

    // Authentication States
    private val _isUserAuthenticated = MutableStateFlow(false)
    val isUserAuthenticated: StateFlow<Boolean> = _isUserAuthenticated.asStateFlow()

    private val _biometricsEnabled = MutableStateFlow(true) // Configurable biometric preference
    val biometricsEnabled: StateFlow<Boolean> = _biometricsEnabled.asStateFlow()

    init {
        // Pre-generate historical high-fidelity candlesticks
        initializeHistoricalCandles()

        // Start live loops
        startMarketSimulation()
        startFinancialApiPolling()
        startActiveTradesTicker()
        createNotificationChannel()
    }

    fun setAuthenticated(auth: Boolean) {
        _isUserAuthenticated.value = auth
    }

    fun toggleBiometrics(enabled: Boolean) {
        _biometricsEnabled.value = enabled
    }

    private fun initializeHistoricalCandles() {
        val initialMap = mutableMapOf<String, List<Candle>>()
        assetPrices.value.forEach { (asset, price) ->
            initialMap[asset] = generateMockCandles(price, 40)
        }
        _marketCandles.value = initialMap
    }

    private fun generateMockCandles(basePrice: Double, count: Int): List<Candle> {
        val list = mutableListOf<Candle>()
        var currentClose = basePrice
        var time = System.currentTimeMillis() - (count * 6000) // 6 seconds step back
        repeat(count) {
            val percentChange = Random.nextDouble(-0.18, 0.18)
            val open = currentClose * (1.0 - (percentChange / 100.0))
            val high = maxOf(open, currentClose) * (1.0 + Random.nextDouble(0.0, 0.05) / 100.0)
            val low = minOf(open, currentClose) * (1.0 - Random.nextDouble(0.0, 0.05) / 100.0)
            list.add(
                Candle(
                    open = Math.round(open * 10000.0) / 10000.0,
                    high = Math.round(high * 10000.0) / 10000.0,
                    low = Math.round(low * 10000.0) / 10000.0,
                    close = Math.round(currentClose * 10000.0) / 10000.0,
                    timestamp = time
                )
            )
            currentClose = open
            time += 6000
        }
        return list.sortedBy { it.timestamp }
    }

    private fun startFinancialApiPolling() {
        apiPollingJob?.cancel()
        apiPollingJob = viewModelScope.launch {
            while (true) {
                delay(12000) // Poll real financial rates every 12 seconds
                try {
                    // Try to fetch live currencies from open.er-api.com
                    val forexRates = marketApiService.getForexRates()
                    if (forexRates.result == "success") {
                        val rates = forexRates.rates
                        val eurRate = rates["EUR"]
                        val jpyRate = rates["JPY"]
                        val gbpRate = rates["GBP"]

                        val currentPrices = assetPrices.value.toMutableMap()
                        if (eurRate != null && eurRate > 0.0) {
                            val eurUsd = 1.0 / eurRate
                            currentPrices["EUR/USD"] = Math.round(eurUsd * 10000.0) / 10000.0
                        }
                        if (jpyRate != null && jpyRate > 0.0 && gbpRate != null && gbpRate > 0.0) {
                            val gbpJpy = jpyRate / gbpRate
                            currentPrices["GBP/JPY"] = Math.round(gbpJpy * 100.0) / 100.0
                        }
                        assetPrices.value = currentPrices
                    }
                } catch (e: Exception) {
                    // Fall back silently to preserve offline integrity
                }

                try {
                    // Try to fetch live cryptocurrencies from Binance
                    val btcResult = marketApiService.getCryptoPrice("https://api.binance.com/api/v3/ticker/price?symbol=BTCUSDT")
                    val ethResult = marketApiService.getCryptoPrice("https://api.binance.com/api/v3/ticker/price?symbol=ETHUSDT")

                    val btcVal = btcResult.price.toDoubleOrNull()
                    val ethVal = ethResult.price.toDoubleOrNull()

                    val currentPrices = assetPrices.value.toMutableMap()
                    if (btcVal != null) {
                        currentPrices["BTC/USD"] = Math.round(btcVal * 100.0) / 100.0
                    }
                    if (ethVal != null) {
                        currentPrices["ETH/USD"] = Math.round(ethVal * 100.0) / 100.0
                    }
                    assetPrices.value = currentPrices
                } catch (e: Exception) {
                    // Keep offline simulator operating
                }
            }
        }
    }

    private fun startMarketSimulation() {
        simulationJob?.cancel()
        simulationJob = viewModelScope.launch {
            while (true) {
                delay(6000) // Tickers emit a new fluctuation every 6 seconds
                val currentPrices = assetPrices.value.toMutableMap()
                val currentChanges = assetChanges.value.toMutableMap()
                val currentCandles = _marketCandles.value.toMutableMap()

                // Pick an asset to fluctuate
                val assetToChange = currentPrices.keys.toList().random()
                val oldPrice = currentPrices[assetToChange] ?: 1.0

                // Volatile move up to 0.4% per 6s tick for standard assets, slightly more for OTC
                val isOtc = assetToChange.contains("OTC")
                val deviationRange = if (isOtc) 0.65 else 0.35
                val percentMove = Random.nextDouble(-deviationRange, deviationRange)
                val factor = 1.0 + (percentMove / 100.0)
                val newPriceUnrounded = oldPrice * factor
                val roundFactor = if (assetToChange.contains("JPY") || assetToChange.contains("USD") && !assetToChange.contains("EUR") && !assetToChange.contains("/USD") || assetToChange.contains("BTC") || assetToChange.contains("ETH") || assetToChange.contains("XAU")) 100.0 else 10000.0
                val newPrice = Math.round(newPriceUnrounded * roundFactor) / roundFactor

                currentPrices[assetToChange] = newPrice
                currentChanges[assetToChange] = Math.round(percentMove * 100.0) / 100.0

                assetPrices.value = currentPrices
                assetChanges.value = currentChanges

                // Update Candlesticks matching this asset
                val candleHistory = (currentCandles[assetToChange] ?: generateMockCandles(oldPrice, 40)).toMutableList()
                val lastCandle = candleHistory.lastOrNull()

                // Push new candle or update latest
                val newCandle = if (lastCandle != null) {
                    val highVal = maxOf(lastCandle.high, newPrice)
                    val lowVal = minOf(lastCandle.low, newPrice)
                    Candle(
                        open = lastCandle.open,
                        high = highVal,
                        low = lowVal,
                        close = newPrice,
                        timestamp = System.currentTimeMillis()
                    )
                } else {
                    Candle(open = oldPrice, high = maxOf(oldPrice, newPrice), low = minOf(oldPrice, newPrice), close = newPrice, timestamp = System.currentTimeMillis())
                }

                if (candleHistory.isNotEmpty()) {
                    candleHistory[candleHistory.size - 1] = newCandle
                } else {
                    candleHistory.add(newCandle)
                }

                // Append new periodic candle every 3 ticks to keep layout scrolling
                if (Random.nextInt(3) == 0) {
                    val finalCandle = Candle(
                        open = newPrice,
                        high = newPrice,
                        low = newPrice,
                        close = newPrice,
                        timestamp = System.currentTimeMillis()
                    )
                    candleHistory.add(finalCandle)
                }

                currentCandles[assetToChange] = candleHistory.takeLast(50)
                _marketCandles.value = currentCandles

                // Evaluate technical indicator crossover conditions for alert warning
                evaluateSignals(assetToChange, currentCandles[assetToChange] ?: emptyList())

                // Volatility trigger alerts (percent change above 0.35%)
                if (Math.abs(percentMove) >= 0.30) {
                    val volAlert = VolatilityAlert(
                        asset = assetToChange,
                        beforePrice = Math.round(oldPrice * roundFactor) / roundFactor,
                        currentPrice = newPrice,
                        percentChange = Math.abs(percentMove),
                        isSpike = percentMove > 0
                    )
                    _volatilityAlerts.value = (listOf(volAlert) + _volatilityAlerts.value).take(20)
                    triggerSystemNotification(volAlert)
                }
            }
        }
    }

    private fun evaluateSignals(asset: String, candles: List<Candle>) {
        if (candles.size < 20) return

        val recentClose = candles.last().close
        val rsiVal = calculateRSI(candles, 14)
        val bb = calculateBollingerBands(candles, 20, 2.0)

        val threshold = 0.0001
        
        // Checklist indicators triggers
        if (rsiVal < 30.5) {
            val alertMsg = "RSI oversold on $asset (${String.format("%.1f", rsiVal)}). Bullish Reversal incoming!"
            addIndicatorAlert(asset, alertMsg, "UP", "RSI", String.format("%.1f", rsiVal))
        } else if (rsiVal > 69.5) {
            val alertMsg = "RSI overbought on $asset (${String.format("%.1f", rsiVal)}). Bearish Correction incoming!"
            addIndicatorAlert(asset, alertMsg, "DOWN", "RSI", String.format("%.1f", rsiVal))
        }

        if (recentClose <= bb.lower + (recentClose * 0.001)) {
            val alertMsg = "Price broke below Bollinger Lower Band on $asset. Strong buy rebound expected!"
            addIndicatorAlert(asset, alertMsg, "UP", "BB", "Lower Band")
        } else if (recentClose >= bb.upper - (recentClose * 0.001)) {
            val alertMsg = "Price pierced Bollinger Upper Band on $asset. Potential profit-taking decline!"
            addIndicatorAlert(asset, alertMsg, "DOWN", "BB", "Upper Band")
        }
    }

    private fun addIndicatorAlert(asset: String, msg: String, direction: String, type: String, valueText: String) {
        // Prevent flood: only add if recent alert type does not exist for this asset in last 15s
        val match = _indicatorAlerts.value.firstOrNull { it.asset == asset && it.type == type && (System.currentTimeMillis() - it.timestamp) < 25000 }
        if (match == null) {
            val alert = IndicatorAlert(asset = asset, text = msg, direction = direction, type = type, valueText = valueText)
            _indicatorAlerts.value = (listOf(alert) + _indicatorAlerts.value).take(15)
        }
    }

    fun dismissIndicatorAlert(id: String) {
        _indicatorAlerts.value = _indicatorAlerts.value.filter { it.id != id }
    }

    private fun startActiveTradesTicker() {
        activeTradesJob?.cancel()
        activeTradesJob = viewModelScope.launch {
            while (true) {
                delay(1000) // Ticks down every second
                val currentTimestamp = System.currentTimeMillis()
                val currentList = allTrades.value
                val activeContracts = currentList.filter { !it.isCompleted }

                for (trade in activeContracts) {
                    val currentPrice = assetPrices.value[trade.asset] ?: trade.entryPrice
                    
                    // Expiry timer check
                    if (currentTimestamp >= trade.expiryTimestamp) {
                        // Compute standard win conditions: CALL must be higher than entry value, PUT must be lower
                        val isWin = if (trade.isCall) {
                            currentPrice > trade.entryPrice
                        } else {
                            currentPrice < trade.entryPrice
                        }

                        val finalProfit = if (isWin) {
                            trade.investment * (trade.payoutPercentage / 100.0)
                        } else {
                            -trade.investment
                        }

                        val resolvedTrade = trade.copy(
                            isCompleted = true,
                            isWin = isWin,
                            profitAmount = finalProfit,
                            notes = "Closed at $currentPrice (Entered at ${trade.entryPrice})"
                        )

                        // Update in database repository
                        repository.insertTrade(resolvedTrade)

                        // Issue visual completion event
                        _tradeResolutionEvent.emit(resolvedTrade)
                    }
                }
            }
        }
    }

    // Insert trade record (supports both live real-time countdown contracts and retro-completed manual contracts)
    fun enterTrade(
        asset: String,
        investment: Double,
        payoutPercentage: Double,
        isCall: Boolean,
        durationSeconds: Int,
        isWin: Boolean
    ) {
        viewModelScope.launch {
            val entryVal = assetPrices.value[asset] ?: 1.0850
            val profit = if (isWin) {
                investment * (payoutPercentage / 100.0)
            } else {
                -investment
            }
            
            // By default, let's treat this sheet entry as a completed contract to support backward-compatibility
            val trade = BinaryTrade(
                asset = asset,
                investment = investment,
                payoutPercentage = payoutPercentage,
                isCall = isCall,
                durationSeconds = durationSeconds,
                isWin = isWin,
                profitAmount = profit,
                entryPrice = entryVal,
                isCompleted = true,
                expiryTimestamp = System.currentTimeMillis()
            )
            repository.insertTrade(trade)
        }
    }

    // Open a live real-time options contract trade that counts down in real-time
    fun enterLiveOptionsTrade(
        asset: String,
        investment: Double,
        payoutPercentage: Double,
        isCall: Boolean,
        durationSeconds: Int
    ) {
        viewModelScope.launch {
            val entryVal = assetPrices.value[asset] ?: 1.0
            val expTime = System.currentTimeMillis() + (durationSeconds * 1000L)
            val trade = BinaryTrade(
                asset = asset,
                investment = investment,
                payoutPercentage = payoutPercentage,
                isCall = isCall,
                durationSeconds = durationSeconds,
                isWin = false,
                profitAmount = 0.0,
                entryPrice = entryVal,
                isCompleted = false,
                expiryTimestamp = expTime,
                notes = "Live Contract pending..."
            )
            repository.insertTrade(trade)
        }
    }

    fun forceSimulateVolatilityAlert(selectedAsset: String? = null) {
        viewModelScope.launch {
            val asset = selectedAsset ?: assetPrices.value.keys.toList().random()
            val price = assetPrices.value[asset] ?: 1.0
            val percentMove = Random.nextDouble(1.8, 3.8) * (if (Random.nextBoolean()) 1 else -1)
            val newPrice = price * (1.0 + (percentMove / 100.0))

            val updatedPrices = assetPrices.value.toMutableMap()
            updatedPrices[asset] = Math.round(newPrice * 10000.0) / 10000.0
            assetPrices.value = updatedPrices

            val updatedChanges = assetChanges.value.toMutableMap()
            updatedChanges[asset] = Math.round(percentMove * 100.0) / 100.0
            assetChanges.value = updatedChanges

            val alert = VolatilityAlert(
                asset = asset,
                beforePrice = Math.round(price * 10000.0) / 10000.0,
                currentPrice = updatedPrices[asset]!!,
                percentChange = Math.abs(percentMove),
                isSpike = percentMove > 0
            )

            _volatilityAlerts.value = (listOf(alert) + _volatilityAlerts.value).take(20)
            triggerSystemNotification(alert)
        }
    }

    fun removeTrade(trade: BinaryTrade) {
        viewModelScope.launch {
            repository.deleteTrade(trade)
        }
    }

    fun clearAllTradingData() {
        viewModelScope.launch {
            repository.clearAllTrades()
        }
    }

    // --- Mathematical Technical Indicator Helper Routines ---

    fun calculateSMA(candles: List<Candle>, period: Int): Double {
        if (candles.size < period) return candles.lastOrNull()?.close ?: 0.0
        val sum = candles.takeLast(period).sumOf { it.close }
        return sum / period
    }

    fun calculateRSI(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size < period + 1) return 50.0
        val relevant = candles.takeLast(period + 1)
        var gains = 0.0
        var losses = 0.0
        for (i in 1 until relevant.size) {
            val diff = relevant[i].close - relevant[i - 1].close
            if (diff > 0) gains += diff else losses += -diff
        }
        if (losses == 0.0) return 100.0
        val rs = gains / losses
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun calculateBollingerBands(candles: List<Candle>, period: Int = 20, multiplier: Double = 2.0): BollingerBandsState {
        val middle = calculateSMA(candles, period)
        if (candles.size < period) return BollingerBandsState(middle, middle, middle)
        val list = candles.takeLast(period)
        val sumSqDiff = list.sumOf { Math.pow(it.close - middle, 2.0) }
        val stdDev = Math.sqrt(sumSqDiff / period)
        return BollingerBandsState(
            upper = middle + (multiplier * stdDev),
            middle = middle,
            lower = middle - (multiplier * stdDev)
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Xylos Volatility Safeguard"
            val desc = "Notifies when binary trading items spike or plunge significantly"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = desc
            }
            val notificationManager = getApplication<Application>()
                .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun triggerSystemNotification(alert: VolatilityAlert) {
        val context = getApplication<Application>()
        val alertIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val direction = if (alert.isSpike) "SPIKE UP 📈" else "PLUNGE 📉"
        val title = "Xylos Volatility Alert: ${alert.asset}"
        val message = "${alert.asset} shifted by ${String.format("%.2f%%", alert.percentChange)} to ${alert.currentPrice}! High Risk Option Opportunity."

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            notificationManager.notify(Random.nextInt(1001, 9999), builder.build())
        } catch (e: Exception) {
            // Permission boundary safeguards
        }
    }

    override fun onCleared() {
        super.onCleared()
        simulationJob?.cancel()
        apiPollingJob?.cancel()
        activeTradesJob?.cancel()
    }
}

