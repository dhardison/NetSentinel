package com.douglas.netsentinel

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.douglas.netsentinel.ui.theme.NetSentinelTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.NavigationBarItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NetSentinelTheme { NetSentinelApp() } }
    }
}

enum class AppSection(val title: String) {
    DASHBOARD("Dashboard"),
    SECURITY("Security Center"),
    DIAGNOSTICS("Diagnostics"),
    TIMELINE("Timeline"),
    PROFILES("Profiles"),
    MORE("More")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetSentinelApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val controller = remember { VpnController(context.applicationContext) }
    val network by vm.network.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(AppSection.DASHBOARD) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section.title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (section == AppSection.SECURITY) {
                        IconButton(onClick = { section = AppSection.DASHBOARD }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        NetSentinelWidget.updateAll(context)
                        QuickTileUpdater.request(context)
                        Toast.makeText(context, "Status refreshed", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh status")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                BottomDestination(AppSection.DASHBOARD, section, Icons.Default.Home) { section = it }
                BottomDestination(AppSection.DIAGNOSTICS, section, Icons.Default.NetworkCheck) { section = it }
                BottomDestination(AppSection.TIMELINE, section, Icons.Default.History) { section = it }
                BottomDestination(AppSection.PROFILES, section, Icons.Default.Shield) { section = it }
                BottomDestination(AppSection.MORE, section, Icons.Default.MoreHoriz) { section = it }
            }
        }
    ) { padding ->
        when (section) {
            AppSection.DASHBOARD -> DashboardScreen(Modifier.padding(padding), network, controller) {
                section = AppSection.SECURITY
            }
            AppSection.SECURITY -> SecurityCenterScreen(Modifier.padding(padding), network)
            AppSection.DIAGNOSTICS -> DiagnosticsScreen(Modifier.padding(padding), network, controller)
            AppSection.TIMELINE -> TimelineScreen(Modifier.padding(padding))
            AppSection.PROFILES -> ProfilesScreen(Modifier.padding(padding), network)
            AppSection.MORE -> MoreScreen(Modifier.padding(padding), controller)
        }
    }
}

@Composable
private fun RowScope.BottomDestination(
    destination: AppSection,
    current: AppSection,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onSelected: (AppSection) -> Unit
) {
    NavigationBarItem(
        selected = current == destination ||
            (current == AppSection.SECURITY && destination == AppSection.DASHBOARD),
        onClick = { onSelected(destination) },
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = destination.title
            )
        },
        label = {
            Text(
                if (destination == AppSection.DASHBOARD) {
                    "Home"
                } else {
                    destination.title
                }
            )
        }
    )
}

@Composable
private fun DashboardScreen(
    modifier: Modifier,
    network: NetworkSnapshot,
    controller: VpnController,
    openSecurityCenter: () -> Unit
) {
    val context = LocalContext.current
    val wireGuardInstalled = remember { controller.isInstalled(VpnController.WIREGUARD_PACKAGE) }
    val tailscaleInstalled = remember { controller.isInstalled(VpnController.TAILSCALE_PACKAGE) }
    val score = securityScore(network)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OperationalBanner(network)
        }
        item {
            ServiceCard(
                title = "WireGuard",
                installed = wireGuardInstalled,
                status = if (network.vpnActive) "VPN transport active" else "Status not confirmed",
                supporting = if (wireGuardInstalled) "Open WireGuard to confirm tunnel" else "WireGuard is not installed",
                actionLabel = "Open"
            ) {
                if (!controller.launch(VpnController.WIREGUARD_PACKAGE)) {
                    Toast.makeText(context, "WireGuard is not installed", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ServiceCard(
                title = "Tailscale",
                installed = tailscaleInstalled,
                status = if (network.vpnActive) "VPN transport active" else "Status not confirmed",
                supporting = if (tailscaleInstalled) "Provider action uses the installed Tailscale app" else "Tailscale is not installed",
                actionLabel = if (network.vpnActive) "Down" else "Up"
            ) {
                if (!controller.setTailscaleEnabled(!network.vpnActive)) {
                    Toast.makeText(context, "Tailscale is not installed", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Tailscale action requested", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            SecurityScoreCard(score, network, openSecurityCenter)
        }
        item {
            CurrentNetworkCard(network)
        }
        item {
            Text("Quick actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = controller::openVpnSettings, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Settings, null)
                    Spacer(Modifier.width(6.dp))
                    Text("VPN settings")
                }
                OutlinedButton(onClick = { NetSentinelWidget.updateAll(context) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Widgets, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Widget")
                }
            }
        }
        item {
            NoticeCard(
                "Status confidence",
                "Android confirms whether a VPN transport is active, but it may not identify which provider owns it. NetSentinel uses cautious wording until a provider-specific signal is available."
            )
        }
    }
}

@Composable
private fun OperationalBanner(network: NetworkSnapshot) {
    val healthy = network.internetAvailable
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (healthy) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = .55f)) {
                Icon(
                    if (healthy) Icons.Default.VerifiedUser else Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (healthy) "Internet reachable" else "Connectivity needs attention",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (healthy) "Connection validation succeeded" else "The active network is not validated",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun SecurityScoreCard(score: Int, network: NetworkSnapshot, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Security score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(scoreLabel(score), color = MaterialTheme.colorScheme.primary)
                }
                Text("$score", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text("/100", style = MaterialTheme.typography.bodySmall)
            }
            LinearProgressIndicator(progress = { score / 100f }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreChip("VPN", network.vpnActive)
                ScoreChip("Private DNS", network.privateDnsActive)
                ScoreChip("Validated", network.internetAvailable)
            }
            Text("Tap for the full score breakdown", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ScoreChip(label: String, passed: Boolean) {
    AssistChip(
        onClick = {},
        label = { Text(label) },
        leadingIcon = {
            Icon(
                if (passed) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    )
}

@Composable
private fun CurrentNetworkCard(network: NetworkSnapshot) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Wifi, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Current network", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            StatusRow("Transport", network.transport)
            StatusRow("Internet", if (network.internetAvailable) "Validated" else "Unavailable")
            StatusRow("VPN transport", if (network.vpnActive) "Active" else "Inactive")
            StatusRow("Interface", network.interfaceName ?: "Unknown")
            StatusRow("IP address", network.ipAddresses.firstOrNull() ?: "Unknown")
            StatusRow("DNS", network.dnsServers.firstOrNull() ?: "Unknown")
            StatusRow("Private DNS", if (network.privateDnsActive) network.privateDnsServer ?: "Active" else "Inactive")
        }
    }
}

@Composable
private fun SecurityCenterScreen(modifier: Modifier, network: NetworkSnapshot) {
    val score = securityScore(network)
    val checks = listOf(
        SecurityCheck("VPN active", network.vpnActive, 30, "A VPN transport is detected by Android."),
        SecurityCheck("Private DNS", network.privateDnsActive, 20, "Encrypted private DNS is active when Android exposes it."),
        SecurityCheck("Internet validated", network.internetAvailable, 20, "Android verified working Internet access."),
        SecurityCheck("DNS servers available", network.dnsServers.isNotEmpty(), 10, "At least one resolver is visible in link properties."),
        SecurityCheck("IP configuration available", network.ipAddresses.isNotEmpty(), 10, "The active link exposes an IP address."),
        SecurityCheck("Known transport", network.transport != "Offline" && network.transport != "Other", 10, "The active transport is recognized.")
    )

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("$score", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                    Text("out of 100", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { score / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(scoreLabel(score), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { Text("Score breakdown", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(checks) { check -> SecurityCheckCard(check) }
        item {
            NoticeCard(
                "How scoring works",
                "This score summarizes observable device settings. It is not a guarantee of security and does not replace a full audit or provider-specific tunnel verification."
            )
        }
    }
}

private data class SecurityCheck(val title: String, val passed: Boolean, val points: Int, val detail: String)

@Composable
private fun SecurityCheckCard(check: SecurityCheck) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (check.passed) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (check.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(check.title, fontWeight = FontWeight.SemiBold)
                Text(check.detail, style = MaterialTheme.typography.bodySmall)
            }
            Text(if (check.passed) "+${check.points}" else "+0", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DiagnosticsScreen(modifier: Modifier, network: NetworkSnapshot, controller: VpnController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Tests", "Tools")
    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
            }
        }
        when (tab) {
            0 -> DiagnosticsOverview(Modifier.weight(1f), network)
            1 -> DiagnosticsTests(Modifier.weight(1f), network)
            else -> DiagnosticsTools(Modifier.weight(1f), controller)
        }
    }
}

@Composable
private fun DiagnosticsOverview(modifier: Modifier, network: NetworkSnapshot) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { DiagnosticItem("Internet", if (network.internetAvailable) "Reachable" else "Unavailable", network.internetAvailable) }
        item { DiagnosticItem("VPN transport", if (network.vpnActive) "Active" else "Inactive", network.vpnActive) }
        item { DiagnosticItem("Private DNS", if (network.privateDnsActive) "Active" else "Inactive", network.privateDnsActive) }
        item { DiagnosticValue("DNS servers", network.dnsServers.joinToString().ifBlank { "Unknown" }) }
        item { DiagnosticValue("IP addresses", network.ipAddresses.joinToString().ifBlank { "Unknown" }) }
        item { DiagnosticValue("Interface", network.interfaceName ?: "Unknown") }
        item { DiagnosticValue("MTU", network.mtu?.toString() ?: "Unknown") }
        item { DiagnosticValue("Transport", network.transport) }
    }
}

@Composable
private fun DiagnosticsTests(modifier: Modifier, network: NetworkSnapshot) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { NoticeCard("Active tests", "Public-IP, latency, HTTPS, IPv4/IPv6, route, and DNS-leak probes are the next diagnostics milestone.") }
        item { TestPreview("HTTPS reachability", if (network.internetAvailable) "Ready" else "No validated Internet") }
        item { TestPreview("DNS response timing", if (network.dnsServers.isNotEmpty()) "Resolver available" else "Resolver unknown") }
        item { TestPreview("IPv6 availability", if (network.ipAddresses.any { it.contains(':') }) "Address detected" else "Not detected") }
        item { TestPreview("DNS leak test", "Planned") }
        item { Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Run all tests — coming soon") } }
    }
}

@Composable
private fun DiagnosticsTools(modifier: Modifier, controller: VpnController) {
    val context = LocalContext.current
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { FilledTonalButton(onClick = controller::openVpnSettings, modifier = Modifier.fillMaxWidth()) { Text("Open Android VPN settings") } }
        item { OutlinedButton(onClick = { NetSentinelWidget.updateAll(context) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh home-screen widget") } }
        item { OutlinedButton(onClick = { QuickTileUpdater.request(context) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh Quick Settings tiles") } }
        item { NoticeCard("Export reports", "A privacy-reviewed JSON/PDF diagnostic export is planned after active diagnostics are implemented.") }
    }
}

@Composable
private fun DiagnosticItem(label: String, value: String, good: Boolean) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (good) Icons.Default.CheckCircle else Icons.Default.Info, null)
            Spacer(Modifier.width(12.dp))
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(value, color = if (good) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DiagnosticValue(label: String, value: String) {
    ElevatedCard(Modifier.fillMaxWidth()) { StatusRow(label, value, Modifier.padding(16.dp)) }
}

@Composable
private fun TestPreview(title: String, status: String) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Science, null)
            Spacer(Modifier.width(12.dp))
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(status, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TimelineScreen(modifier: Modifier) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(EventHistory.load(context)) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Connection timeline", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Local history of network and VPN changes", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { EventHistory.clear(context); events = emptyList() }) { Text("Clear") }
            }
        }
        if (events.isEmpty()) {
            item { NoticeCard("No events yet", "Network changes and VPN actions will appear here as they occur.") }
        }
        items(events) { event -> TimelineEventCard(event) }
    }
}

@Composable
private fun TimelineEventCard(event: TimelineEvent) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Default.Timeline, null, modifier = Modifier.padding(8.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(event.detail, style = MaterialTheme.typography.bodyMedium)
                Text(EventHistory.formattedTime(event.timestamp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ProfilesScreen(modifier: Modifier, network: NetworkSnapshot) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Network profiles", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Prepare trusted-network rules without overstating Android automation capabilities.")
        }
        item { ProfileCard("Home", "Trusted", "Prefer VPN notification only", Icons.Default.Home) }
        item { ProfileCard("Office", "Trusted", "Use organization policy", Icons.Default.Business) }
        item { ProfileCard("Unknown networks", "Protected", "Recommend VPN when untrusted", Icons.Default.Public) }
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current classification", fontWeight = FontWeight.Bold)
                    StatusRow("Transport", network.transport)
                    StatusRow("Profile", "Not yet classified")
                    FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Create profile — coming soon") }
                }
            }
        }
        item { NoticeCard("Automation safety", "Future rules will request user consent and use provider-supported actions. NetSentinel will not silently bypass Android VPN restrictions.") }
    }
}

@Composable
private fun ProfileCard(name: String, trust: String, rule: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(rule, style = MaterialTheme.typography.bodySmall)
            }
            AssistChip(onClick = {}, label = { Text(trust) })
        }
    }
}

@Composable
private fun MoreScreen(modifier: Modifier, controller: VpnController) {
    val context = LocalContext.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Tools and setup", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { UtilityCard("Home-screen widgets", "Add status and provider actions to your launcher.", Icons.Default.Widgets) { NetSentinelWidget.updateAll(context) } }
        item { UtilityCard("Quick Settings tiles", "Add WireGuard and Tailscale controls from Android Quick Settings.", Icons.Default.ToggleOn) { QuickTileUpdater.request(context) } }
        item { UtilityCard("Android VPN settings", "Review always-on VPN and installed provider configuration.", Icons.Default.Settings, controller::openVpnSettings) }
        item { UtilityCard("Privacy", "Network history stays local in the current implementation.", Icons.Default.PrivacyTip) {} }
        item { NoticeCard("NetSentinel prototype", "This revision implements the approved interface direction. Provider-specific status and active diagnostics remain planned work and are labeled accordingly.") }
    }
}

@Composable
private fun UtilityCard(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
    ElevatedCard(onClick = action, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
private fun ServiceCard(
    title: String,
    installed: Boolean,
    status: String,
    supporting: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(Icons.Default.VpnKey, null, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (installed) status else "Not installed", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(supporting, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onAction, enabled = installed) { Text(actionLabel) }
        }
    }
}

@Composable
private fun NoticeCard(title: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Info, null)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
    }
}

private fun securityScore(network: NetworkSnapshot): Int {
    var score = 0
    if (network.vpnActive) score += 30
    if (network.privateDnsActive) score += 20
    if (network.internetAvailable) score += 20
    if (network.dnsServers.isNotEmpty()) score += 10
    if (network.ipAddresses.isNotEmpty()) score += 10
    if (network.transport != "Offline" && network.transport != "Other") score += 10
    return score.coerceIn(0, 100)
}

private fun scoreLabel(score: Int): String = when {
    score >= 90 -> "Very good"
    score >= 70 -> "Good"
    score >= 50 -> "Needs attention"
    else -> "At risk"
}
