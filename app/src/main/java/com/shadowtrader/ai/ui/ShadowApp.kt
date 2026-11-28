package com.shadowtrader.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadowtrader.ai.viewmodel.MarketViewModel

private val Bg = Color(0xFF080B0F)
private val Panel = Color(0xFF151A21)
private val Green = Color(0xFF00E676)
private val Blue = Color(0xFF448AFF)
private val Red = Color(0xFFFF5252)
private val Muted = Color(0xFF9AA4B2)

@Composable
fun ShadowApp(vm: MarketViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf("Dashboard") }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF11151B)) {
                listOf("Dashboard", "Markets", "AI", "Settings").forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(when(item) {
                            "Dashboard" -> "⌂"
                            "Markets" -> "▥"
                            "AI" -> "✧"
                            else -> "⚙"
                        }, fontSize = 20.sp) },
                        label = { Text(item, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Green,
                            selectedTextColor = Green,
                            indicatorColor = Color(0xFF20372C),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Header()
            when (tab) {
                "Dashboard" -> {
                    Text("Market intelligence", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    ConnectionPanel(state.status, state.error, state.updated)
                    QuotePanel(state.symbol, state.price, state.change, state.candleCount)
                    MarketInput(state.symbol, state.loading, vm)
                    IndicatorPanel(state.indicators)
                    AiPanel(state.aiStatus, state.aiText, state.aiLoading, vm)
                }
                "Markets" -> {
                    Text("Market data", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Crypto: Binance public REST API. Forex, stocks, indices and commodities require a supported provider integration and, where applicable, a subscription.", color = Muted)
                    ConnectionPanel(state.status, state.error, state.updated)
                    MarketInput(state.symbol, state.loading, vm)
                    QuotePanel(state.symbol, state.price, state.change, state.candleCount)
                }
                "AI" -> {
                    Text("Gemini AI assistant", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    AiPanel(state.aiStatus, state.aiText, state.aiLoading, vm)
                }
                else -> SettingsPanel(vm)
            }
            Text("SHADOW TRADER AI • 1.0.0 • Educational market information only", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text("SHADOW TRADER", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text("AI MARKET INTELLIGENCE", color = Green, fontSize = 10.sp, letterSpacing = 2.sp)
        }
        Surface(color = Color(0xFF162B20), shape = RoundedCornerShape(30.dp)) {
            Text("● READY", color = Green, modifier = Modifier.padding(10.dp), fontSize = 10.sp)
        }
    }
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            HorizontalDivider(color = Color(0xFF303741))
            content()
        }
    }
}

@Composable
private fun ConnectionPanel(status: String, error: String?, updated: String) {
    Panel("Market connection") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Binance public API", color = Color.White)
            Text(status, color = if (status == "LIVE") Green else Red, fontWeight = FontWeight.Bold)
        }
        Text("Last provider timestamp: $updated", color = Muted, fontSize = 11.sp)
        if (error != null) Text("Connection error: $error", color = Red, fontSize = 12.sp)
        Text("Status is LIVE only after a successful provider response. Otherwise data is unavailable.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun QuotePanel(symbol: String, price: String, change: String, candles: Int) {
    Panel("Market quote • $symbol") {
        Text(price, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("24h change: $change", color = if (change.startsWith("-")) Red else Green)
        Text("Candles received: $candles • 1h interval", color = Muted, fontSize = 11.sp)
        Text("No quote is shown until real provider data is received.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun MarketInput(symbol: String, loading: Boolean, vm: MarketViewModel) {
    var input by remember(symbol) { mutableStateOf(symbol) }
    Panel("Load real market data") {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it.uppercase() },
            label = { Text("Crypto pair, e.g. BTCUSDT") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Green,
                focusedLabelColor = Green,
                cursorColor = Green
            )
        )
        Button(
            onClick = { vm.refresh(input) },
            enabled = !loading && input.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.Black)
        ) {
            Text(if (loading) "Connecting..." else "Refresh from Binance")
        }
    }
}

@Composable
private fun IndicatorPanel(indicators: String) {
    Panel("Technical indicators") {
        Text(indicators, color = Color.White, fontSize = 12.sp)
        Text("Calculated from received 1-hour candles. Indicators are descriptive, not predictive guarantees.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun AiPanel(status: String, text: String, loading: Boolean, vm: MarketViewModel) {
    Panel("Gemini AI analysis") {
        Text("AI status: $status", color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(text, color = Color.White, fontSize = 13.sp)
        Button(
            onClick = { vm.requestAiAnalysis() },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Blue)
        ) {
            Text(if (loading) "Analyzing..." else "Analyze connected market data")
        }
        Text("Gemini receives the latest successful snapshot only. No data means no analysis.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsPanel(vm: MarketViewModel) {
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("gemini-2.5-flash") }
    Panel("Gemini configuration") {
        Text("Enter your Gemini API key. It is kept in memory for this app session and is not saved to disk.", color = Muted, fontSize = 12.sp)
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Gemini API key") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Gemini model ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { vm.setGeminiConfig(key, model) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Blue)
        ) { Text("Apply Gemini settings") }
        Text("Model availability can change. Use a model ID enabled for your Gemini API project.", color = Muted, fontSize = 11.sp)
    }
    Panel("Provider coverage") {
        Text("Crypto: Binance public REST API implementation included.", color = Green, fontSize = 12.sp)
        Text("Forex / stocks / indices / commodities: require a provider adapter and API key or subscription. Not yet connected in this starter release.", color = Muted, fontSize = 12.sp)
    }
    Panel("Security") {
        Text("For production, route Gemini and paid market-provider requests through a secure backend. An API key entered into a mobile app can potentially be extracted from a modified or instrumented app.", color = Muted, fontSize = 12.sp)
    }
}
