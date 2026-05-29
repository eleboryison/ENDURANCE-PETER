package com.example

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BinaryTrade
import com.example.components.LiveIndicatorChart
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(
    viewModel: XylosViewModel,
    onAuthenticateRequest: () -> Unit
) {
    val isAuth by viewModel.isUserAuthenticated.collectAsState()
    val biometricsPrefer by viewModel.biometricsEnabled.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XylosBackground)
    ) {
        if (!isAuth) {
            // High-fidelity security lock screen with biometric launch and numeric keypad
            XylosLockScreen(
                biometricsActive = biometricsPrefer,
                onBiometricClick = onAuthenticateRequest,
                onUnlockSuccess = { viewModel.setAuthenticated(true) }
            )
        } else {
            // Main application hub with dynamic tabs
            var currentTab by remember { mutableStateOf("terminal") } // tabs: terminal, trends, vigils
            val trades by viewModel.allTrades.collectAsState()
            val alerts by viewModel.volatilityAlerts.collectAsState()
            val assets by viewModel.assetPrices.collectAsState()
            val changes by viewModel.assetChanges.collectAsState()

            Scaffold(
                bottomBar = {
                    Column {
                        HorizontalDivider(color = DividerColor, thickness = 1.dp)
                        NavigationBar(
                            containerColor = Color(0xFF0F1115),
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .testTag("xylos_bottom_nav_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentTab == "terminal",
                                onClick = { currentTab = "terminal" },
                                icon = { Icon(Icons.Filled.DisplaySettings, contentDescription = "Terminal") },
                                label = { Text("Terminal") },
                                modifier = Modifier.testTag("nav_item_terminal"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = XylosPrimary,
                                    unselectedIconColor = TextSecondary,
                                    selectedTextColor = XylosPrimary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = XylosSurfaceVariant
                                )
                            )
                            NavigationBarItem(
                                selected = currentTab == "trends",
                                onClick = { currentTab = "trends" },
                                icon = { Icon(Icons.Filled.ShowChart, contentDescription = "Trends") },
                                label = { Text("Trends") },
                                modifier = Modifier.testTag("nav_item_trends"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = XylosPrimary,
                                    unselectedIconColor = TextSecondary,
                                    selectedTextColor = XylosPrimary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = XylosSurfaceVariant
                                )
                            )
                            NavigationBarItem(
                                selected = currentTab == "vigils",
                                onClick = { currentTab = "vigils" },
                                icon = { 
                                    BadgedBox(badge = {
                                        if (alerts.isNotEmpty()) {
                                            Badge(containerColor = XylosLossRed) { 
                                                Text(alerts.size.toString(), color = Color.White) 
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Safestream")
                                    }
                                },
                                label = { Text("SafeShield") },
                                modifier = Modifier.testTag("nav_item_vigils"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = XylosPrimary,
                                    unselectedIconColor = TextSecondary,
                                    selectedTextColor = XylosPrimary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = XylosSurfaceVariant
                                )
                            )
                        }
                    }
                },
                contentWindowInsets = WindowInsets.statusBars
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(XylosBackground)
                ) {
                    // Modern Terminal Header
                    TerminalHeader(
                        onLockOut = { viewModel.setAuthenticated(false) }
                    )

                    AnimatedContent(
                        targetState = currentTab,
                        transitionSpec = {
                            fadeIn(animationSpec = spring()) with fadeOut(animationSpec = spring())
                        },
                        modifier = Modifier.weight(1f)
                    ) { tab ->
                        when (tab) {
                            "terminal" -> TerminalDashboard(
                                viewModel = viewModel,
                                trades = trades,
                                assets = assets,
                                changes = changes
                            )
                            "trends" -> TrendsReportScreen(
                                viewModel = viewModel,
                                trades = trades
                            )
                            "vigils" -> VolatilityVigilScreen(
                                viewModel = viewModel,
                                alerts = alerts,
                                assets = assets,
                                changes = changes
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TerminalHeader(onLockOut: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(XylosBackground),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(XylosPrimary.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = XylosPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "XYLOS TERMINAL",
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = 1.2.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(XylosProfitGreen, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "LIVE FEED ACTIVE - 54ms",
                        color = XylosProfitGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        IconButton(
            onClick = onLockOut,
            modifier = Modifier
                .background(XylosSurfaceVariant, RoundedCornerShape(10.dp))
                .size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LockOpen,
                contentDescription = "Lock Terminal Session",
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
    HorizontalDivider(color = DividerColor, thickness = 1.dp)
}

@Composable
fun XylosLockScreen(
    biometricsActive: Boolean,
    onBiometricClick: () -> Unit,
    onUnlockSuccess: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    // Automatic trigger biometric verification if enabled
    LaunchedEffect(Unit) {
        if (biometricsActive) {
            onBiometricClick()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(40.dp))

        // Cyber lock icon with digital pulse ring and glow
        Box(
            modifier = Modifier
                .size(110.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(XylosPrimary.copy(alpha = 0.25f), Color.Transparent)
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(Color(0xFF0F172A), CircleShape)
                    .border(1.5.dp, XylosPrimary, CircleShape)
                    .testTag("biometric_scan_trigger"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "Secure Lock",
                    tint = XylosPrimary,
                    modifier = Modifier.size(42.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "XYLOS AUTHSYSTEM",
            color = TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )

        Text(
            text = "Encrypted Trading Vault Access",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(30.dp))

        // Bullet dots for Pin entered
        Row(
            modifier = Modifier.height(40.dp).testTag("pin_indicator_row"),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 1..4) {
                val filled = enteredPin.length >= i
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            if (filled) XylosPrimary else XylosSurfaceVariant,
                            CircleShape
                        )
                        .border(
                            1.5.dp,
                            if (filled) XylosPrimary else TextSecondary.copy(alpha = 0.3f),
                            CircleShape
                        )
                )
            }
        }

        if (errorMessage.isNotEmpty()) {
            Text(
                text = errorMessage,
                color = XylosLossRed,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp).testTag("pin_error_msg")
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Dynamic passcode layout pad
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.2.dp, DividerColor),
            modifier = Modifier.widthIn(max = 320.dp).testTag("pin_keypad_card")
        ) {
            Box(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                    .padding(16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val buttons = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("BIO", "0", "CLR")
                    )

                    buttons.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            row.forEach { char ->
                                Box(
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E293B))
                                        .border(1.dp, DividerColor.copy(alpha = 0.4f), CircleShape)
                                        .testTag("pin_btn_$char")
                                        .clickable {
                                            when (char) {
                                                "CLR" -> {
                                                    if (enteredPin.isNotEmpty()) {
                                                        enteredPin = enteredPin.dropLast(1)
                                                    }
                                                    errorMessage = ""
                                                }
                                                "BIO" -> {
                                                    onBiometricClick()
                                                }
                                                else -> {
                                                    if (enteredPin.length < 4) {
                                                        enteredPin += char
                                                    }
                                                    if (enteredPin.length == 4) {
                                                        // Sandbox PIN check - '1234' passcode or standard test sequence
                                                        if (enteredPin == "1234" || enteredPin == "0000") {
                                                            onUnlockSuccess()
                                                        } else {
                                                            errorMessage = "Access Denied: Invalid PIN code"
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (char == "BIO") {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = "Scan Biometrics",
                                            tint = XylosPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else if (char == "CLR") {
                                        Icon(
                                            imageVector = Icons.Default.Backspace,
                                            contentDescription = "Clear",
                                            tint = XylosLossRed.copy(alpha = 0.82f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = char,
                                            color = TextPrimary,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Demo PIN default passcode: 1234 / 0000",
            color = TextSecondary.copy(alpha = 0.8f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun TerminalDashboard(
    viewModel: XylosViewModel,
    trades: List<BinaryTrade>,
    assets: Map<String, Double>,
    changes: Map<String, Double>
) {
    var isTradeSheetOpen by remember { mutableStateOf(false) }

    // Collect indicator triggers and candlestick data streams in real time
    val indicatorAlerts by viewModel.indicatorAlerts.collectAsState()
    val marketCandles by viewModel.marketCandles.collectAsState()

    // Dashboard navigation states
    var selectedAsset by remember { mutableStateOf(assets.keys.firstOrNull() ?: "EUR/USD") }
    var showSMA by remember { mutableStateOf(true) }
    var showEMA by remember { mutableStateOf(true) }
    var showBB by remember { mutableStateOf(true) }
    var showRSI by remember { mutableStateOf(true) }

    // Aggregate statistics
    val totalTrades = trades.size
    val winsCount = trades.count { it.isWin }
    val lossesCount = totalTrades - winsCount
    val totalNetProfit = trades.sumOf { it.profitAmount }
    val winRate = if (totalTrades > 0) (winsCount.toDouble() / totalTrades.toDouble() * 100.0) else 0.0

    // Goals settings
    val profitGoal by viewModel.dailyProfitGoal.collectAsState()
    val riskLimit by viewModel.dailyRiskLimit.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(modifier = Modifier.height(8.dp)) }

        // --- 1. LIVE INDICATOR ALERTS & SYSTEM TRIGGER BLOCK ---
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE SYSTEM ALERTS & RADAR TRIGGERS",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .background(
                                if (indicatorAlerts.isNotEmpty()) XylosProfitGreen.copy(alpha = 0.15f) else DividerColor.copy(alpha = 0.15f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (indicatorAlerts.isNotEmpty()) "${indicatorAlerts.size} MOVEMENTS" else "STABLE PIPELINE",
                            color = if (indicatorAlerts.isNotEmpty()) XylosProfitGreen else TextSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (indicatorAlerts.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = XylosSurface),
                        border = BorderStroke(1.dp, DividerColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = XylosPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "No volatility triggers active",
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "RSI & Bollinger Bands scans running. High fluctuations alert you with 3m/5m contract buy buttons.",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        indicatorAlerts.forEach { alert ->
                            val isUp = alert.direction == "UP"
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = XylosSurface),
                                border = BorderStroke(1.2.dp, if (isUp) XylosProfitGreen.copy(alpha = 0.4f) else XylosLossRed.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .background(
                                                        if (isUp) XylosProfitGreen.copy(alpha = 0.12f) else XylosLossRed.copy(alpha = 0.12f),
                                                        CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isUp) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                    contentDescription = null,
                                                    tint = if (isUp) XylosProfitGreen else XylosLossRed,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                alert.asset,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        if (isUp) XylosProfitGreen.copy(alpha = 0.15f) else XylosLossRed.copy(alpha = 0.15f),
                                                        RoundedCornerShape(4.dp)
                                                    )
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = alert.type,
                                                    color = if (isUp) XylosProfitGreen else XylosLossRed,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { viewModel.dismissIndicatorAlert(alert.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Dismiss",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = alert.text,
                                        color = TextPrimary,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Quick Order Trade Initiation buttons (3-minute or 5-minute expiry contracts)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.enterLiveOptionsTrade(
                                                    asset = alert.asset,
                                                    investment = 100.0,
                                                    payoutPercentage = 82.0,
                                                    isCall = isUp,
                                                    durationSeconds = 180
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isUp) XylosProfitGreen.copy(alpha = 0.15f) else XylosLossRed.copy(alpha = 0.15f)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    1.dp,
                                                    if (isUp) XylosProfitGreen else XylosLossRed,
                                                    RoundedCornerShape(8.dp)
                                                )
                                        ) {
                                            Text(
                                                text = if (isUp) "ENTER 3m CALL" else "ENTER 3m PUT",
                                                color = if (isUp) XylosProfitGreen else XylosLossRed,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                viewModel.enterLiveOptionsTrade(
                                                    asset = alert.asset,
                                                    investment = 100.0,
                                                    payoutPercentage = 82.0,
                                                    isCall = isUp,
                                                    durationSeconds = 300
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isUp) XylosProfitGreen.copy(alpha = 0.15f) else XylosLossRed.copy(alpha = 0.15f)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    1.dp,
                                                    if (isUp) XylosProfitGreen else XylosLossRed,
                                                    RoundedCornerShape(8.dp)
                                                )
                                        ) {
                                            Text(
                                                text = if (isUp) "ENTER 5m CALL" else "ENTER 5m PUT",
                                                color = if (isUp) XylosProfitGreen else XylosLossRed,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2. CORE FINANCIAL STATS & COMPLIANCE BAR ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Return card
                Card(
                    modifier = Modifier.weight(1f).testTag("pnl_card"),
                    shape = RoundedCornerShape(32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.2.dp, DividerColor)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (totalNetProfit >= 0) Icons.Default.AccountBalanceWallet else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (totalNetProfit >= 0) XylosProfitGreen else XylosLossRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("NET PROFIT MARGIN", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (totalNetProfit >= 0) "+$${String.format("%.2f", totalNetProfit)}" else "-$${String.format("%.2f", Math.abs(totalNetProfit))}",
                                color = if (totalNetProfit >= 0) XylosProfitGreen else XylosLossRed,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("$totalTrades trades registered", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }

                // Win rate card
                Card(
                    modifier = Modifier.weight(1f).testTag("win_rate_card"),
                    shape = RoundedCornerShape(32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.2.dp, DividerColor)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.1f)) {
                                Text("RUNNING RATING", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("${String.format("%.1f", winRate)}%", color = XylosPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("$winsCount Wins - $lossesCount Losses", color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                            }

                            // Little Canvas gauge arc
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .weight(0.9f),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawArc(
                                        color = XylosSurfaceVariant,
                                        startAngle = 135f,
                                        sweepAngle = 270f,
                                        useCenter = false,
                                        style = Stroke(width = 8f, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = XylosPrimary,
                                        startAngle = 135f,
                                        sweepAngle = (270f * (winRate / 100f)).toFloat(),
                                        useCenter = false,
                                        style = Stroke(width = 8f, cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "W/R",
                                    color = TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Tracker Safeguards
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("safeguard_card"),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.2.dp, DividerColor)
            ) {
                Box(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "RISK & TARGET MONITOR",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Goal progress
                        val currentProfitsPositive = totalNetProfit.coerceAtLeast(0.0)
                        val goalFraction = if (profitGoal > 0) (currentProfitsPositive / profitGoal).coerceAtMost(1.0).toFloat() else 0f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily Payout Achieved", color = TextSecondary, fontSize = 11.sp)
                            Text(
                                "$${String.format("%.1f", currentProfitsPositive)} of $${String.format("%.1f", profitGoal)}",
                                color = XylosPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = goalFraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = XylosPrimary,
                            trackColor = XylosSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Risk progress
                        val totalLossesAmount = Math.abs(trades.filter { !it.isCompleted && !it.isWin }.sumOf { it.profitAmount } + trades.filter { it.isCompleted && !it.isWin }.sumOf { it.profitAmount })
                        val riskFraction = if (riskLimit > 0) (totalLossesAmount / riskLimit).coerceAtMost(1.0).toFloat() else 0f
                        val warningActive = totalLossesAmount >= (riskLimit * 0.8)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily Maximum Capital At Risk", color = TextSecondary, fontSize = 11.sp)
                            Text(
                                "$${String.format("%.1f", totalLossesAmount)} of $${String.format("%.1f", riskLimit)}",
                                color = if (warningActive) XylosLossRed else XylosAlertAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = riskFraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (warningActive) XylosLossRed else XylosAlertAmber,
                            trackColor = XylosSurfaceVariant
                        )

                        if (warningActive) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(XylosLossRed.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = XylosLossRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "CRITICAL RISK STATUS: Over 80% of daily loss limits used. Consider stopping.",
                                    color = XylosLossRed,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 3. THE ANALYTIC CANDLESTICK DASHBOARD PANEL ---
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE CANDLE STICK TERMINAL",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .background(XylosPrimary.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "REAL-TIME FLOW",
                            color = XylosPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Asset target selector bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    assets.keys.forEach { asset ->
                        val active = selectedAsset == asset
                        Box(
                            modifier = Modifier
                                .background(
                                    if (active) XylosPrimary.copy(alpha = 0.15f) else XylosSurface,
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    1.dp,
                                    if (active) XylosPrimary else DividerColor,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selectedAsset = asset }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = asset,
                                color = if (active) XylosPrimary else TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Analytic Indicators Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Bollinger bands toggle option filter
                    Box(
                        modifier = Modifier
                            .background(
                                if (showBB) Color(0x3300B0FF) else XylosSurface,
                                RoundedCornerShape(20.dp)
                            )
                            .border(1.dp, if (showBB) Color(0xFF00B0FF) else DividerColor, RoundedCornerShape(20.dp))
                            .clickable { showBB = !showBB }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("BB (20,2)", color = if (showBB) Color(0xFF00B0FF) else TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    // SMA toggle filter
                    Box(
                        modifier = Modifier
                            .background(
                                if (showSMA) Color(0x33FF9100) else XylosSurface,
                                RoundedCornerShape(20.dp)
                            )
                            .border(1.dp, if (showSMA) Color(0xFFFF9100) else DividerColor, RoundedCornerShape(20.dp))
                            .clickable { showSMA = !showSMA }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("SMA (14)", color = if (showSMA) Color(0xFFFF9100) else TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    // EMA toggle filter
                    Box(
                        modifier = Modifier
                            .background(
                                if (showEMA) Color(0x337C4DFF) else XylosSurface,
                                RoundedCornerShape(20.dp)
                            )
                            .border(1.dp, if (showEMA) Color(0xFF7C4DFF) else DividerColor, RoundedCornerShape(20.dp))
                            .clickable { showEMA = !showEMA }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("EMA (9)", color = if (showEMA) Color(0xFF7C4DFF) else TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    // RSI toggle filter
                    Box(
                        modifier = Modifier
                            .background(
                                if (showRSI) Color(0x33FF007F) else XylosSurface,
                                RoundedCornerShape(20.dp)
                            )
                            .border(1.dp, if (showRSI) Color(0xFFFF007F) else DividerColor, RoundedCornerShape(20.dp))
                            .clickable { showRSI = !showRSI }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("RSI (14)", color = if (showRSI) Color(0xFFFF007F) else TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Render high-fidelity chart
                LiveIndicatorChart(
                    asset = selectedAsset,
                    candles = marketCandles[selectedAsset] ?: emptyList(),
                    currentPrice = assets[selectedAsset] ?: 1.0850,
                    showSMA = showSMA,
                    showEMA = showEMA,
                    showBB = showBB,
                    showRSI = showRSI,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                )
            }
        }

        // --- 4. REAL-TIME MULTI-CONTRACT COUNTDOWNS ---
        val activeContracts = trades.filter { !it.isCompleted }
        if (activeContracts.isNotEmpty()) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ACTIVE CONTRACTS EXPIRY QUEUE",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Box(
                            modifier = Modifier
                                .background(XylosPrimary.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${activeContracts.size} ACTIVE",
                                color = XylosPrimary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    activeContracts.forEach { trade ->
                        val currentPrice = assets[trade.asset] ?: trade.entryPrice
                        val isWinNow = if (trade.isCall) currentPrice > trade.entryPrice else currentPrice < trade.entryPrice
                        val profitAmount = if (isWinNow) trade.investment * (trade.payoutPercentage / 100.0) else -trade.investment
                        val timeLeftS = ((trade.expiryTimestamp - System.currentTimeMillis()) / 1000).coerceAtLeast(0)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = XylosSurface),
                            border = BorderStroke(1.2.dp, if (isWinNow) XylosProfitGreen.copy(alpha = 0.5f) else XylosLossRed.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(
                                                    if (trade.isCall) XylosProfitGreen.copy(alpha = 0.12f) else XylosLossRed.copy(alpha = 0.12f),
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (trade.isCall) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                                contentDescription = null,
                                                tint = if (trade.isCall) XylosProfitGreen else XylosLossRed,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            trade.asset,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(XylosSurfaceVariant, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (trade.isCall) "CALL" else "PUT",
                                                color = if (trade.isCall) XylosProfitGreen else XylosLossRed,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Entry: ${trade.entryPrice} | Now: " + if (currentPrice < 10.0) String.format("%.4f", currentPrice) else String.format("%.2f", currentPrice),
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Stake: $${trade.investment} | Target payout: ${trade.payoutPercentage}%",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (timeLeftS > 0) "${timeLeftS / 60}m ${timeLeftS % 60}s" else "RESOLVING...",
                                        color = XylosPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isWinNow) "+$${String.format("%.2f", profitAmount)}" else "-$${String.format("%.2f", Math.abs(profitAmount))}",
                                        color = if (isWinNow) XylosProfitGreen else XylosLossRed,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 5. ACTIVE TERMINAL RATES INDEX ---
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE TERMINAL RATES",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "AUTO UPDATES",
                        color = XylosPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth().testTag("rates_card"),
                    shape = RoundedCornerShape(32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.2.dp, DividerColor)
                ) {
                    Box(
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                            .padding(12.dp)
                    ) {
                        Column {
                            assets.forEach { (asset, currentPrice) ->
                                val change = changes[asset] ?: 0.0
                                val isUp = change >= 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 12.dp)
                                        .clickable { selectedAsset = asset },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .background(
                                                    if (isUp) XylosProfitGreen.copy(alpha = 0.1f) else XylosLossRed.copy(alpha = 0.1f),
                                                    RoundedCornerShape(6.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isUp) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                                contentDescription = null,
                                                tint = if (isUp) XylosProfitGreen else XylosLossRed,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = asset,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (currentPrice < 10.0) String.format("%.4f", currentPrice) else String.format("%.2f", currentPrice),
                                            color = TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(62.dp)
                                                .background(
                                                    if (isUp) XylosProfitGreen.copy(alpha = 0.15f) else XylosLossRed.copy(alpha = 0.15f),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (isUp) "+${String.format("%.2f", change)}%" else "${String.format("%.2f", change)}%",
                                                color = if (isUp) XylosProfitGreen else XylosLossRed,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 6. OPTION CALCULATOR MODULE ---
        item {
            OptionCalculatorModule()
        }

        // --- 7. ADD MANUAL TRANSACTION RECORD ---
        item {
            Button(
                onClick = { isTradeSheetOpen = true },
                colors = ButtonDefaults.buttonColors(containerColor = XylosPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("LOG COMPLETED CONTRACT RECORD", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (isTradeSheetOpen) {
        OptionTradeSheet(
            assets = assets.keys.toList(),
            onDismiss = { isTradeSheetOpen = false },
            onSave = { asset, investment, payoutPct, isCall, secs, win ->
                viewModel.enterTrade(asset, investment, payoutPct, isCall, secs, win)
                isTradeSheetOpen = false
            }
        )
    }
}

@Composable
fun OptionCalculatorModule() {
    var calcInvestment by remember { mutableStateOf("100") }
    var calcPayoutPct by remember { mutableStateOf("85") }
    var calcSampleTrades by remember { mutableStateOf("5") }
    var calcSampleWinRate by remember { mutableStateOf("60") }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("calculator_card"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.2.dp, DividerColor)
    ) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(Slate900, Slate950)))
                .padding(16.dp)
        ) {
            Column {
                Text(
                    text = "HYPOTHETICAL PAYOUT CALCULATOR",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = calcInvestment,
                        onValueChange = { calcInvestment = it },
                        label = { Text("Investment ($)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = calcPayoutPct,
                        onValueChange = { calcPayoutPct = it },
                        label = { Text("Payout (%)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = calcSampleTrades,
                        onValueChange = { calcSampleTrades = it },
                        label = { Text("Sample Contracts", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = calcSampleWinRate,
                        onValueChange = { calcSampleWinRate = it },
                        label = { Text("Target W/R %", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                val invest = calcInvestment.toDoubleOrNull() ?: 0.0
                val payout = calcPayoutPct.toDoubleOrNull() ?: 0.0
                val contracts = calcSampleTrades.toIntOrNull() ?: 0
                val wrLimit = (calcSampleWinRate.toDoubleOrNull() ?: 0.0) / 100.0

                val wins = Math.round(contracts * wrLimit).toInt()
                val losses = contracts - wins
                val totalProfit = (wins * invest * (payout / 100.0)) - (losses * invest)

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DividerColor)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Potential Payout Margin", color = TextSecondary, fontSize = 11.sp)
                        Text("$wins Wins vs $losses Losses targeted", color = TextSecondary, fontSize = 10.sp)
                    }
                    Text(
                        text = if (totalProfit >= 0) "+$${String.format("%.2f", totalProfit)}" else "-$${String.format("%.2f", Math.abs(totalProfit))}",
                        color = if (totalProfit >= 0) XylosProfitGreen else XylosLossRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionTradeSheet(
    assets: List<String>,
    onDismiss: () -> Unit,
    onSave: (asset: String, investment: Double, payoutPercentage: Double, isCall: Boolean, durationSeconds: Int, isWin: Boolean) -> Unit
) {
    var selectedAsset by remember { mutableStateOf(assets.firstOrNull() ?: "EUR/USD") }
    var investmentStr by remember { mutableStateOf("100") }
    var payoutStr by remember { mutableStateOf("82") }
    var isCall by remember { mutableStateOf(true) } // true: CALL, false: PUT
    var durationUnit by remember { mutableStateOf("60s") } // "60s", "5m", "15m"
    var isWin by remember { mutableStateOf(true) } // true: WIN, false: LOSS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "CONTRACT SPECIFICATIONS",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Asset Picker Row
                Column {
                    Text("Selected Asset Market", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assets.forEach { market ->
                            val active = selectedAsset == market
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (active) XylosPrimary.copy(alpha = 0.15f) else XylosSurface,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (active) XylosPrimary else DividerColor,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedAsset = market }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    market,
                                    color = if (active) XylosPrimary else TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Call / Put Selection Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isCall) XylosProfitGreen.copy(alpha = 0.15f) else XylosSurface,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                1.5.dp,
                                if (isCall) XylosProfitGreen else DividerColor,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { isCall = true }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = XylosProfitGreen)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("CALL (BUY)", color = XylosProfitGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (!isCall) XylosLossRed.copy(alpha = 0.15f) else XylosSurface,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                1.5.dp,
                                if (!isCall) XylosLossRed else DividerColor,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { isCall = false }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.TrendingDown, contentDescription = null, tint = XylosLossRed)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("PUT (SELL)", color = XylosLossRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                // Inputs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = investmentStr,
                        onValueChange = { investmentStr = it },
                        label = { Text("Stake ($)", fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = payoutStr,
                        onValueChange = { payoutStr = it },
                        label = { Text("Payout (%)", fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = XylosPrimary,
                            unfocusedBorderColor = DividerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Expiry Duration selection
                Column {
                    Text("Option Contract Expiry", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("60s", "5m", "15m").forEach { unit ->
                            val selected = durationUnit == unit
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (selected) XylosPrimary.copy(alpha = 0.15f) else XylosSurface,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) XylosPrimary else DividerColor,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { durationUnit = unit }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    unit,
                                    color = if (selected) XylosPrimary else TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Final Outcome Switch Panel
                Column {
                    Text("Expirational Verdict", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { isWin = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isWin) XylosProfitGreen else XylosSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (isWin) XylosProfitGreen else DividerColor, RoundedCornerShape(10.dp))
                        ) {
                            Text("ITM WIN (Profit)", color = if (isWin) Color.Black else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { isWin = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!isWin) XylosLossRed else XylosSurface
                            ),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, if (!isWin) XylosLossRed else DividerColor, RoundedCornerShape(10.dp))
                        ) {
                            Text("OTM LOSS (Loss)", color = if (!isWin) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stake = investmentStr.toDoubleOrNull() ?: 100.0
                    val payout = payoutStr.toDoubleOrNull() ?: 80.0
                    val secs = when (durationUnit) {
                        "60s" -> 60
                        "5m" -> 300
                        else -> 900
                    }
                    onSave(selectedAsset, stake, payout, isCall, secs, isWin)
                },
                colors = ButtonDefaults.buttonColors(containerColor = XylosPrimary)
            ) {
                Text("RECORD CONTRACT", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = XylosPrimary)
            }
        },
        containerColor = XylosSurface
    )
}

@Composable
fun TrendsReportScreen(viewModel: XylosViewModel, trades: List<BinaryTrade>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(modifier = Modifier.height(12.dp)) }

        item {
            Text(
                "HISTORICAL MARGIN TRENDS",
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }

        // Live balance line chart plotting
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = XylosSurface),
                border = BorderStroke(1.dp, DividerColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PnL GROWTH TRACKER",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            "LAST 12 TRADES",
                            color = XylosPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    TradeTrendLineChart(
                        trades = trades,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }
        }

        // Actionable trade history log title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRANSACTION REGISTRY",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                if (trades.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearAllTradingData() },
                        colors = ButtonDefaults.textButtonColors(contentColor = XylosLossRed)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("RESET HISTORY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Registered Trades List
        if (trades.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(XylosSurface, RoundedCornerShape(12.dp))
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "No contracts archived yet.",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Log your first binary trade using the Terminal.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        } else {
            items(trades) { trade ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = XylosSurface),
                    border = BorderStroke(1.dp, DividerColor)
                ) {
                    val dateFormat = remember { SimpleDateFormat("HH:mm - MM/dd", Locale.getDefault()) }
                    val timeStr = remember(trade.timestamp) { dateFormat.format(Date(trade.timestamp)) }
                    val isWin = trade.isWin

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        if (isWin) XylosProfitGreen.copy(alpha = 0.12f) else XylosLossRed.copy(alpha = 0.12f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (trade.isCall) Icons.Default.ArrowCircleUp else Icons.Default.ArrowCircleDown,
                                    contentDescription = null,
                                    tint = if (isWin) XylosProfitGreen else XylosLossRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = trade.asset,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(XylosSurfaceVariant, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (trade.durationSeconds >= 60) "${trade.durationSeconds / 60}m" else "${trade.durationSeconds}s",
                                            color = TextSecondary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$timeStr | Stake: $${trade.investment}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isWin) "ITM WIN" else "OTM LOSS",
                                    color = if (isWin) XylosProfitGreen else XylosLossRed,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isWin) "+$${String.format("%.2f", trade.profitAmount)}" else "-$${String.format("%.2f", Math.abs(trade.profitAmount))}",
                                    color = if (isWin) XylosProfitGreen else XylosLossRed,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            IconButton(
                                onClick = { viewModel.removeTrade(trade) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove trade record",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun VolatilityVigilScreen(
    viewModel: XylosViewModel,
    alerts: List<VolatilityAlert>,
    assets: Map<String, Double>,
    changes: Map<String, Double>
) {
    var selectedDemoAsset by remember { mutableStateOf(assets.keys.firstOrNull() ?: "EUR/USD") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Spacer(modifier = Modifier.height(12.dp)) }

        item {
            Text(
                "SAFESHIELD VOLATILITY RADAR",
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }

        // Simulated volatility alarm trigger panel
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = XylosSurface),
                border = BorderStroke(1.dp, DividerColor)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "TEST REAL-TIME NOTIFICATIONS",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Simulates a massive price swing in your chosen asset so you can witness real-time push-like system notifications instantly.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Active Asset Target", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        assets.keys.forEach { asset ->
                            val active = selectedDemoAsset == asset
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (active) XylosPrimary.copy(alpha = 0.15f) else XylosBackground,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (active) XylosPrimary else DividerColor,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedDemoAsset = asset }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    asset,
                                    color = if (active) XylosPrimary else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { viewModel.forceSimulateVolatilityAlert(selectedDemoAsset) },
                        colors = ButtonDefaults.buttonColors(containerColor = XylosPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SIMULATE SWIFT VOLATILITY FLASH", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Active notification log title
        item {
            Text(
                text = "ALERTS RECORD BOOK",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }

        if (alerts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(XylosSurface, RoundedCornerShape(12.dp))
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Markets are calm right now.",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            "Volatility alerts will automatically display when swing rate exceeds ±1.50%. Use the simulator above to test immediately.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        } else {
            items(alerts) { alert ->
                val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                val timeStr = remember(alert.timestamp) { timeFormat.format(Date(alert.timestamp)) }
                val isSpike = alert.isSpike

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = XylosSurface),
                    border = BorderStroke(1.dp, if (isSpike) XylosProfitGreen.copy(alpha = 0.3f) else XylosLossRed.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(
                                            if (isSpike) XylosProfitGreen.copy(alpha = 0.12f) else XylosLossRed.copy(alpha = 0.12f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isSpike) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                        contentDescription = null,
                                        tint = if (isSpike) XylosProfitGreen else XylosLossRed,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = alert.asset,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (isSpike) XylosProfitGreen.copy(alpha = 0.2f) else XylosLossRed.copy(alpha = 0.2f),
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isSpike) "SHARP SPIKE" else "FLASH PLUNGE",
                                        color = if (isSpike) XylosProfitGreen else XylosLossRed,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = timeStr,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Shifted by ${String.format("%.2f", alert.percentChange)}% in a single market cycle.",
                            color = TextPrimary,
                            fontSize = 12.sp
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Price shifted from ${alert.beforePrice} to ${alert.currentPrice}.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun TradeTrendLineChart(trades: List<BinaryTrade>, modifier: Modifier = Modifier) {
    // Generate cumulative profit balance history ordered from oldest (start) to newest (end)
    val points = remember(trades) {
        if (trades.isEmpty()) return@remember emptyList<Double>()
        var balance = 0.0
        val temp = mutableListOf<Double>()
        // Historical logs are sorted descending, so reversed is oldest first
        trades.reversed().forEach {
            balance += it.profitAmount
            temp.add(balance)
        }
        temp
    }

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .background(XylosSurfaceVariant, RoundedCornerShape(12.dp))
                .border(1.dp, DividerColor, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Balance trend requires data.",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(
                    "Complete simulated test transactions to map out trends.",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val padding = 34f
        val chartWidth = width - (padding * 2f)
        val chartHeight = height - (padding * 2f)

        val maxVal = points.maxOrNull() ?: 100.0
        val minVal = points.minOrNull() ?: -100.0
        val range = (maxVal - minVal).coerceAtLeast(1.0)

        val stepX = if (points.size > 1) chartWidth / (points.size - 1) else chartWidth

        val path = Path()
        val fillPath = Path()

        val pointsToDraw = mutableListOf<Offset>()

        points.forEachIndexed { idx, value ->
            val fractionY = (value - minVal) / range
            val x = padding + (idx * stepX)
            val y = padding + (chartHeight - (fractionY * chartHeight)).toFloat()

            val offset = Offset(x, y)
            pointsToDraw.add(offset)

            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, padding + chartHeight)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (idx == points.size - 1) {
                fillPath.lineTo(x, padding + chartHeight)
                fillPath.close()
            }
        }

        // Draw horizontal grid separators
        val gridLines = 3
        for (i in 0..gridLines) {
            val yOffset = padding + (chartHeight / gridLines) * i
            drawLine(
                color = DividerColor,
                start = Offset(padding, yOffset),
                end = Offset(width - padding, yOffset),
                strokeWidth = 1f
            )
        }

        // Draw dynamic linear graph path
        drawPath(
            path = path,
            color = XylosPrimary,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )

        // Draw dynamic subtle gradient fill
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    XylosPrimary.copy(alpha = 0.25f),
                    XylosPrimary.copy(alpha = 0.0f)
                ),
                startY = padding,
                endY = padding + chartHeight
            )
        )

        // Draw high-contrast coordinate points and highlight coordinates
        pointsToDraw.forEachIndexed { index, offset ->
            drawCircle(
                color = XylosBackground,
                radius = 8f,
                center = offset
            )
            drawCircle(
                color = if (points[index] >= 0) XylosProfitGreen else XylosLossRed,
                radius = 5f,
                center = offset
            )
        }
    }
}

// Colors definition for compatibility boundaries
object Colors {
    val black = Color(0xFF000000)
}
