package com.cryptotracker

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cryptotracker.data.CoinPrice
import com.cryptotracker.data.db.PriceAlertEntity
import com.cryptotracker.ui.MainViewModel
import com.cryptotracker.ui.MainViewModelFactory
import com.cryptotracker.ui.theme.CryptoTrackerTheme
import java.text.NumberFormat
import java.util.Locale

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
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    val coins by vm.coins.collectAsState()
    val alerts by vm.alerts.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()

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
                    label = { Text("Prices") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text("Alerts (${alerts.count { it.isActive }})") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> PricesTab(coins, loading, error, vm)
                1 -> AlertsTab(alerts, vm)
            }
        }
    }

    if (showAddDialog) {
        AddAlertDialog(coins, onDismiss = { showAddDialog = false }, onConfirm = { coin, threshold, above ->
            vm.addAlert(coin, threshold, above)
            showAddDialog = false
        })
    }
}

@Composable
fun PricesTab(coins: List<CoinPrice>, loading: Boolean, error: String?, vm: MainViewModel) {
    when {
        loading && coins.isEmpty() -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        error != null && coins.isEmpty() -> {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("⚠️ $error", textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { vm.refresh() }) { Text("Retry") }
            }
        }
        else -> {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(coins, key = { it.id }) { coin ->
                    CoinRow(coin)
                }
            }
        }
    }
}

@Composable
fun CoinRow(coin: CoinPrice) {
    val change = coin.change24h ?: 0.0
    val changeColor = if (change >= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
    val formatted = NumberFormat.getCurrencyInstance(Locale.US).format(coin.currentPrice)

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).background(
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
                Text(coin.name, fontWeight = FontWeight.SemiBold)
                Text(coin.symbol, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatted, fontWeight = FontWeight.Bold)
                Text(
                    String.format("%+.2f%%", change),
                    color = changeColor,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun AlertsTab(alerts: List<PriceAlertEntity>, vm: MainViewModel) {
    if (alerts.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("No alerts yet.\nTap + to add one.", textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF44336))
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
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (coins.isEmpty()) {
                    Text("Loading coins…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    ExposedDropdownMenuBox(expanded = false, onExpandedChange = {}) {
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
                    }

                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Price threshold (USD)") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isAbove,
                            onClick = { isAbove = true },
                            label = { Text("Price rises above") }
                        )
                        FilterChip(
                            selected = !isAbove,
                            onClick = { isAbove = false },
                            label = { Text("Price falls below") }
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
