package com.cryptotracker

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cryptotracker.data.Candle
import com.cryptotracker.data.CoinPrice
import com.cryptotracker.data.TrendingCoin
import com.cryptotracker.data.db.PriceAlertEntity
import com.cryptotracker.ui.CoinDetailUiState
import com.cryptotracker.ui.MainViewModel
import com.cryptotracker.ui.MainViewModelFactory
import com.cryptotracker.ui.theme.CryptoTrackerTheme
import java.text.NumberFormat
import java.util.Locale

private val GREEN = Color(0xFF26A69A)
private val RED = Color(0xFFEF5350)

fun formatPrice(v: Double): String =
    if (v >= 1) NumberFormat.getCurrencyInstance(Locale.US).format(v)
    else String.format("$%.6f", v)

fun formatBig(v: Double?): String {
    if (v == null) return "—"
    return when {
        v >= 1_000_000_000 -> String.format("$%.2fB", v / 1_000_000_000)
        v >= 1_000_000 -> String.format("$%.2fM", v / 1_000_000)
        v >= 1_000 -> String.format("$%.2fK", v / 1_000)
        else -> String.format("$%.2f", v)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CryptoTrackerTheme {
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val app = context.applicationContext as CryptoApplication
                val vm: MainViewModel = viewModel(factory = MainViewModelFactory(app.container.repository))
                CryptoTrackerApp(vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CryptoTrackerApp(vm: MainViewModel) {
    val detail by vm.detail.collectAsState()
    val showDetail = detail.loading || detail.coin != null

    if (showDetail) {
        BackHandler { vm.closeDetail() }
        DetailScreen(
            state = detail,
            onBack = { vm.closeDetail() },
            onDays = { vm.changeDays(it) },
            isFavorite = detail.coin?.id?.let { vm.favoriteIds.value.contains(it) } ?: false,
            onToggleFavorite = {
                detail.coin?.let { c ->
                    vm.toggleFavorite(
                        CoinPrice(c.id, c.name, c.symbol, c.currentPrice, c.change24h)
                    )
                }
            }
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    val coins by vm.coins.collectAsState()
    val trending by vm.trending.collectAsState()
    val favCoins by vm.favoriteCoins.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val alerts by vm.alerts.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val results by vm.searchResults.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Crypto Tracker", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { vm.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add alert")
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.ShowChart, contentDescription = null) },
                    label = { Text("Top") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                    label = { Text("Favs") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.TrendingUp, contentDescription = null) },
                    label = { Text("Trending") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text("Alerts (${alerts.count { it.isActive }})") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> TopTab(
                    coins = coins, results = results, query = query, loading = loading, error = error,
                    favIds = favIds,
                    onQueryChange = { vm.onSearchQueryChange(it) },
                    onClear = { vm.clearSearch() },
                    onOpen = { vm.openCoin(it) },
                    onFav = { vm.toggleFavorite(it) },
                    onRetry = { vm.refresh() }
                )
                1 -> FavoritesTab(favCoins, favIds, onOpen = { vm.openCoin(it) }, onFav = { vm.toggleFavorite(it) })
                2 -> TrendingTab(trending, onOpen = { vm.openCoin(it) })
                3 -> AlertsTab(alerts, vm)
            }
        }
    }

    if (showAddDialog) {
        AddAlertDialog(coins, onDismiss = { showAddDialog = false }, onConfirm = { coin, threshold, above ->
            vm.addAlert(coin.id, coin.name, threshold, above)
            showAddDialog = false
        })
    }
}

@Composable
fun TopTab(
    coins: List<CoinPrice>,
    results: List<CoinPrice>,
    query: String,
    loading: Boolean,
    error: String?,
    favIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onOpen: (String) -> Unit,
    onFav: (CoinPrice) -> Unit,
    onRetry: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search coin (e.g. bitcoin)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )

        val list = if (query.isBlank()) coins else results

        when {
            query.isBlank() && loading && coins.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            query.isBlank() && error != null && coins.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("⚠️ $error", textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }
            query.isNotBlank() && list.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No coins found for \"$query\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(list, key = { it.id }) { coin ->
                        CoinRow(
                            coin = coin,
                            isFavorite = favIds.contains(coin.id),
                            showRank = true,
                            onClick = { onOpen(coin.id) },
                            onToggleFavorite = { onFav(coin) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesTab(
    coins: List<CoinPrice>,
    favIds: Set<String>,
    onOpen: (String) -> Unit,
    onFav: (CoinPrice) -> Unit
) {
    if (coins.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "No favorites yet.\nTap the ⭐ on any coin to add it here.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(coins, key = { it.id }) { coin ->
            CoinRow(
                coin = coin,
                isFavorite = favIds.contains(coin.id),
                showRank = false,
                onClick = { onOpen(coin.id) },
                onToggleFavorite = { onFav(coin) }
            )
        }
    }
}

@Composable
fun TrendingTab(trending: List<TrendingCoin>, onOpen: (String) -> Unit) {
    if (trending.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Loading trending…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(trending, key = { it.id }) { t ->
            val change = t.change24h ?: 0.0
            Card(
                Modifier.fillMaxWidth().clickable { onOpen(t.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Whatshot,
                        contentDescription = null,
                        tint = Color(0xFFFF7043),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            t.symbol + (t.rank?.let { " · #$it" } ?: ""),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            t.price?.let { formatPrice(it) } ?: "—",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            String.format("%+.2f%%", change),
                            color = if (change >= 0) GREEN else RED,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CoinRow(
    coin: CoinPrice,
    isFavorite: Boolean,
    showRank: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val change = coin.change24h ?: 0.0
    val changeColor = if (change >= 0) GREEN else RED

    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showRank && coin.rank != null) {
                Text(
                    "${coin.rank}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.width(26.dp)
                )
            }
            Box(
                Modifier.size(40.dp).background(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    coin.symbol.take(1),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(coin.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(coin.symbol, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            if (coin.sparkline.size > 1) {
                Sparkline(coin.sparkline, change >= 0, Modifier.size(width = 54.dp, height = 28.dp))
                Spacer(Modifier.width(8.dp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatPrice(coin.currentPrice), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(String.format("%+.2f%%", change), color = changeColor, fontSize = 13.sp)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun Sparkline(values: List<Double>, positive: Boolean, modifier: Modifier = Modifier) {
    val color = if (positive) GREEN else RED
    Canvas(modifier) {
        val min = values.min()
        val max = values.max()
        val range = (max - min).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range * size.height).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.5f))
    }
}

@Composable
fun LineChart(values: List<Double>, positive: Boolean, modifier: Modifier = Modifier) {
    if (values.size < 2) return
    val color = if (positive) GREEN else RED
    Canvas(modifier) {
        val min = values.min()
        val max = values.max()
        val range = (max - min).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range * size.height).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val fillPath = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(
            fillPath,
            Brush.verticalGradient(
                listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f))
            )
        )
        drawPath(path, color, style = Stroke(width = 3f))
    }
}

@Composable
fun CandleChart(candles: List<Candle>, modifier: Modifier = Modifier) {
    if (candles.isEmpty()) return
    Canvas(modifier) {
        val min = candles.minOf { it.low }
        val max = candles.maxOf { it.high }
        val range = (max - min).takeIf { it > 0 } ?: 1.0
        val cw = size.width / candles.size
        candles.forEachIndexed { i, c ->
            val x = i * cw + cw / 2
            fun y(v: Double) = size.height - ((v - min) / range * size.height).toFloat()
            val color = if (c.close >= c.open) GREEN else RED
            drawLine(color, Offset(x, y(c.high)), Offset(x, y(c.low)), strokeWidth = 2f)
            val top = y(maxOf(c.open, c.close))
            val bottom = y(minOf(c.open, c.close))
            drawRect(
                color = color,
                topLeft = Offset(x - cw * 0.3f, top),
                size = Size(cw * 0.6f, maxOf(bottom - top, 1f))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: CoinDetailUiState,
    onBack: () -> Unit,
    onDays: (Int) -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit
) {
    var chartMode by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.coin?.name ?: "Loading…", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFFC107) else LocalContentColor.current
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            if (state.loading && state.coin == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Box
            }
            val coin = state.coin
            if (coin == null) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("⚠️ ${state.error ?: "Could not load coin"}", textAlign = TextAlign.Center)
                }
                return@Box
            }

            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(coin.name + " · " + coin.symbol, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatPrice(coin.currentPrice),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold
                )
                val change = coin.change24h ?: 0.0
                Text(
                    String.format("%+.2f%% (24h)", change),
                    color = if (change >= 0) GREEN else RED,
                    fontWeight = FontWeight.SemiBold
                )

                // Range chips
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1 to "1D", 7 to "7D", 30 to "30D", 90 to "90D").forEach { (d, label) ->
                        FilterChip(
                            selected = state.days == d,
                            onClick = { onDays(d) },
                            label = { Text(label) }
                        )
                    }
                }

                // Chart mode toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = chartMode == 0,
                        onClick = { chartMode = 0 },
                        label = { Text("Line") }
                    )
                    FilterChip(
                        selected = chartMode == 1,
                        onClick = { chartMode = 1 },
                        label = { Text("Candles") }
                    )
                }

                Card(
                    Modifier.fillMaxWidth().height(240.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(Modifier.fillMaxSize().padding(8.dp)) {
                        if (state.loading) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                        } else if (chartMode == 0) {
                            LineChart(state.prices, change >= 0, Modifier.fillMaxSize())
                        } else {
                            CandleChart(state.candles, Modifier.fillMaxSize())
                        }
                    }
                }

                // Stats
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatRow("24h High", coin.high24h?.let { formatPrice(it) } ?: "—")
                        StatRow("24h Low", coin.low24h?.let { formatPrice(it) } ?: "—")
                        StatRow("7d Change", coin.change7d?.let { String.format("%+.2f%%", it) } ?: "—")
                        StatRow("30d Change", coin.change30d?.let { String.format("%+.2f%%", it) } ?: "—")
                        StatRow("Market Cap", formatBig(coin.marketCap))
                        StatRow("Volume 24h", formatBig(coin.volume24h))
                        StatRow("Circulating Supply", coin.circulatingSupply?.let { String.format("%,.0f", it) } ?: "—")
                        StatRow("All-Time High", coin.ath?.let { formatPrice(it) } ?: "—")
                    }
                }

                if (!coin.description.isNullOrBlank()) {
                    Text("About ${coin.name}", fontWeight = FontWeight.Bold)
                    Text(
                        coin.description.take(600) + if (coin.description.length > 600) "…" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun AlertsTab(alerts: List<PriceAlertEntity>, vm: MainViewModel) {
    if (alerts.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "No alerts yet.\nTap + to add one.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(alerts, key = { it.id }) { alert ->
            AlertRow(alert, onDelete = { vm.removeAlert(alert) })
        }
    }
}

@Composable
fun AlertRow(alert: PriceAlertEntity, onDelete: () -> Unit) {
    val direction = if (alert.isAbove) "≥" else "≤"
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(alert.coinName, fontWeight = FontWeight.SemiBold)
                Text(
                    "$direction $${String.format("%.2f", alert.threshold)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            if (!alert.isActive) {
                Text("Triggered", color = Color(0xFF9E9E9E), fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RED)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAlertDialog(
    coins: List<CoinPrice>,
    onDismiss: () -> Unit,
    onConfirm: (CoinPrice, Double, Boolean) -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var thresholdText by remember { mutableStateOf("") }
    var isAbove by remember { mutableStateOf(true) }

    val selectedCoin = coins.getOrNull(selectedIndex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Price Alert") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (coins.isEmpty()) {
                    Text("Loading coins…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedCoin?.let { "${it.name} (${it.symbol})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Coin") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            coins.forEachIndexed { index, coin ->
                                DropdownMenuItem(
                                    text = { Text("${coin.name} (${coin.symbol})") },
                                    onClick = {
                                        selectedIndex = index
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Price threshold (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isAbove,
                            onClick = { isAbove = true },
                            label = { Text("Rises above") }
                        )
                        FilterChip(
                            selected = !isAbove,
                            onClick = { isAbove = false },
                            label = { Text("Falls below") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedCoin != null && thresholdText.toDoubleOrNull() != null,
                onClick = {
                    selectedCoin?.let { onConfirm(it, thresholdText.toDouble(), isAbove) }
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
