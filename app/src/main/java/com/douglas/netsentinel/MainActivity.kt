package com.douglas.netsentinel

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.douglas.netsentinel.ui.theme.NetSentinelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NetSentinelTheme { NetSentinelApp() } }
    }
}

enum class AppSection(val title: String) { DASHBOARD("Dashboard"), DIAGNOSTICS("Diagnostics"), TIMELINE("Timeline") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetSentinelApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val controller = remember { VpnController(context.applicationContext) }
    val network by vm.network.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(AppSection.DASHBOARD) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("NetSentinel") }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(section == AppSection.DASHBOARD, { section = AppSection.DASHBOARD }, { Icon(Icons.Default.Dashboard, null) }, label = { Text("Home") })
                NavigationBarItem(section == AppSection.DIAGNOSTICS, { section = AppSection.DIAGNOSTICS }, { Icon(Icons.Default.NetworkCheck, null) }, label = { Text("Diagnostics") })
                NavigationBarItem(section == AppSection.TIMELINE, { section = AppSection.TIMELINE }, { Icon(Icons.Default.History, null) }, label = { Text("Timeline") })
            }
        }
    ) { padding ->
        when (section) {
            AppSection.DASHBOARD -> DashboardScreen(Modifier.padding(padding), network, controller)
            AppSection.DIAGNOSTICS -> DiagnosticsScreen(Modifier.padding(padding), network, controller)
            AppSection.TIMELINE -> TimelineScreen(Modifier.padding(padding))
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier, network: NetworkSnapshot, controller: VpnController) {
    val context = LocalContext.current
    val wireGuardInstalled = remember { controller.isInstalled(VpnController.WIREGUARD_PACKAGE) }
    val tailscaleInstalled = remember { controller.isInstalled(VpnController.TAILSCALE_PACKAGE) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SecuritySummary(network) }
        item {
            ServiceCard("WireGuard", wireGuardInstalled, if (network.vpnActive) "A VPN is active" else "Disconnected", "Open") {
                if (!controller.launch(VpnController.WIREGUARD_PACKAGE)) {
                    Toast.makeText(context, "WireGuard is not installed", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ServiceCard("Tailscale", tailscaleInstalled, if (network.vpnActive) "A VPN is active" else "Disconnected", if (network.vpnActive) "Down" else "Up") {
                if (!controller.setTailscaleEnabled(!network.vpnActive)) {
                    Toast.makeText(context, "Tailscale is not installed", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current network", style = MaterialTheme.typography.titleMedium)
                    StatusRow("Transport", network.transport)
                    StatusRow("Internet", if (network.internetAvailable) "Available" else "Unavailable")
                    StatusRow("VPN", if (network.vpnActive) "Active" else "Inactive")
                    StatusRow("Interface", network.interfaceName ?: "Unknown")
                    StatusRow("IP address", network.ipAddresses.firstOrNull() ?: "Unknown")
                }
            }
        }
        item {
            Text("Quick access", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = controller::openVpnSettings, modifier = Modifier.weight(1f)) { Text("VPN settings") }
                OutlinedButton(onClick = { NetSentinelWidget.updateAll(context) }, modifier = Modifier.weight(1f)) { Text("Refresh widget") }
            }
        }
        item {
            Text(
                "Add the NetSentinel widget from your launcher's widget picker. Add the WireGuard and Tailscale tiles from Android Quick Settings.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SecuritySummary(network: NetworkSnapshot) {
    val score = listOf(network.internetAvailable, network.vpnActive, network.privateDnsActive).count { it } * 30 + 10
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (network.vpnActive) Icons.Default.VerifiedUser else Icons.Default.Warning, null, modifier = Modifier.size(42.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Network security", style = MaterialTheme.typography.titleLarge)
                Text("$score/100 • ${if (network.vpnActive) "VPN protected" else "VPN not detected"}")
            }
        }
    }
}

@Composable
private fun DiagnosticsScreen(modifier: Modifier, network: NetworkSnapshot, controller: VpnController) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Connection diagnostics", style = MaterialTheme.typography.headlineSmall) }
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DiagnosticRow("Internet validation", network.internetAvailable)
                    DiagnosticRow("VPN transport", network.vpnActive)
                    DiagnosticRow("Private DNS", network.privateDnsActive)
                    StatusRow("Private DNS host", network.privateDnsServer ?: "Automatic / unavailable")
                    StatusRow("DNS servers", network.dnsServers.joinToString().ifBlank { "Unknown" })
                    StatusRow("MTU", network.mtu?.toString() ?: "Unknown")
                    StatusRow("Addresses", network.ipAddresses.joinToString().ifBlank { "Unknown" })
                }
            }
        }
        item {
            Text("Planned probes", style = MaterialTheme.typography.titleMedium)
            Text("Latency, public-IP history, route checks, DNS-leak tests, IPv6 checks, exit-node details, and LAN discovery are scaffolded for later provider/API integration.")
        }
        item { Button(onClick = controller::openVpnSettings, modifier = Modifier.fillMaxWidth()) { Text("Open VPN settings") } }
    }
}

@Composable
private fun TimelineScreen(modifier: Modifier) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(EventHistory.load(context)) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Connection timeline", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { EventHistory.clear(context); events = emptyList() }) { Text("Clear") }
            }
        }
        if (events.isEmpty()) item { Text("Network changes and VPN actions will appear here.") }
        items(events) { event ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(event.title, style = MaterialTheme.typography.titleMedium)
                    Text(event.detail)
                    Text(EventHistory.formattedTime(event.timestamp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(title: String, installed: Boolean, status: String, actionLabel: String, onAction: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.VpnKey, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(if (installed) status else "Not installed")
            }
            Button(onClick = onAction, enabled = installed) { Text(actionLabel) }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, passed: Boolean) = StatusRow(label, if (passed) "Pass" else "Check")

@Composable
private fun StatusRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, modifier = Modifier.weight(1f), maxLines = 2)
    }
}
