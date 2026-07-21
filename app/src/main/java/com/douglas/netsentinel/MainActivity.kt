package com.douglas.netsentinel

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.douglas.netsentinel.ui.theme.AlertRed
import com.douglas.netsentinel.ui.theme.DataFont
import com.douglas.netsentinel.ui.theme.LinkBlue
import com.douglas.netsentinel.ui.theme.NetSentinelTheme
import com.douglas.netsentinel.ui.theme.SignalGreen
import com.douglas.netsentinel.ui.theme.TextSecondary
import com.douglas.netsentinel.ui.theme.WarnAmber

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
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val scoreTrend by vm.scoreTrend.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf(AppSection.DASHBOARD) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text(section.title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (section == AppSection.SECURITY) {
                        IconButton(onClick = { section = AppSection.DASHBOARD }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                BottomDestination(AppSection.DASHBOARD, section, Icons.Default.Home) { section = it }
                BottomDestination(AppSection.DIAGNOSTICS, section, Icons.Default.NetworkCheck) { section = it }
                BottomDestination(AppSection.TIMELINE, section, Icons.Default.History) { section = it }
                BottomDestination(AppSection.PROFILES, section, Icons.Default.Shield) { section = it }
                BottomDestination(AppSection.MORE, section, Icons.Default.MoreHoriz) { section = it }
            }
        }
    ) { padding ->
        when (section) {
            AppSection.DASHBOARD -> DashboardScreen(Modifier.padding(padding), network, diagnostics, scoreTrend, controller) {
                section = AppSection.SECURITY
            }
            AppSection.SECURITY -> SecurityCenterScreen(Modifier.padding(padding), network, diagnostics)
            AppSection.DIAGNOSTICS -> DiagnosticsScreen(Modifier.padding(padding), network, diagnostics, vm, controller)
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
    icon: ImageVector,
    onSelected: (AppSection) -> Unit
) {
    NavigationBarItem(
        selected = current == destination ||
            (current == AppSection.SECURITY && destination == AppSection.DASHBOARD),
        onClick = { onSelected(destination) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = LinkBlue,
            selectedTextColor = LinkBlue,
            indicatorColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        icon = { Icon(icon, contentDescription = destination.title) },
        label = {
            Text(
                if (destination == AppSection.DASHBOARD) "Home" else destination.title,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false
            )
        }
    )
}

// ---------------------------------------------------------------------------
// Dashboard
// ---------------------------------------------------------------------------

@Composable
private fun DashboardScreen(
    modifier: Modifier,
    network: NetworkSnapshot,
    diagnostics: DiagnosticsResults,
    scoreTrend: List<Int>,
    controller: VpnController,
    openSecurityCenter: () -> Unit
) {
    val context = LocalContext.current
    val wireGuardInstalled = remember { controller.isInstalled(VpnController.WIREGUARD_PACKAGE) }
    val tailscaleInstalled = remember { controller.isInstalled(VpnController.TAILSCALE_PACKAGE) }
    val factors = SecurityModel.factors(network, diagnostics)
    val score = SecurityModel.score(factors)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { OperationalBanner(network) }
        item {
            ProviderCard(
                title = "WireGuard",
                installed = wireGuardInstalled,
                active = network.wireGuardLikely,
                statusLine = when {
                    !wireGuardInstalled -> "Not installed"
                    network.wireGuardLikely -> "Connected"
                    network.tailscaleActive -> "Disconnected (Tailscale owns the tunnel)"
                    else -> "Disconnected"
                },
                iconTint = AlertRed
            ) {
                if (!controller.launch(VpnController.WIREGUARD_PACKAGE)) {
                    Toast.makeText(context, "WireGuard is not installed", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Toggle the tunnel in WireGuard", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item {
            ProviderCard(
                title = "Tailscale",
                installed = tailscaleInstalled,
                active = network.tailscaleActive,
                statusLine = when {
                    !tailscaleInstalled -> "Not installed"
                    network.tailscaleActive -> "Connected  ${network.vpnAddresses.firstOrNull { it.startsWith("100.") }.orEmpty()}"
                    else -> "Disconnected"
                },
                iconTint = LinkBlue
            ) {
                if (!controller.setTailscaleEnabled(!network.tailscaleActive)) {
                    Toast.makeText(context, "Tailscale is not installed", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Tailscale action requested", Toast.LENGTH_SHORT).show()
                }
            }
        }
        item { SecurityScoreCard(score, scoreTrend, openSecurityCenter) }
        item { CurrentNetworkCard(network) }
        item {
            NoticeCard(
                "Status confidence",
                "Android confirms whether a VPN transport is active, but may not identify which provider owns it. Toggles hand off to the provider app when direct control is not permitted."
            )
        }
    }
}

@Composable
private fun OperationalBanner(network: NetworkSnapshot) {
    val healthy = network.internetAvailable
    val tint = if (healthy) SignalGreen else WarnAmber
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = tint.copy(alpha = 0.18f)) {
                Icon(
                    if (healthy) Icons.Default.VerifiedUser else Icons.Default.Warning,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.padding(8.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (healthy) "All Systems Operational" else "Connectivity Needs Attention",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
                Text(
                    if (healthy) "Internet is reachable and secure" else "The active network is not validated",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ProviderCard(
    title: String,
    installed: Boolean,
    active: Boolean,
    statusLine: String,
    iconTint: Color,
    onToggle: () -> Unit
) {
    PanelCard {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = iconTint.copy(alpha = 0.15f)) {
                Icon(Icons.Default.VpnKey, null, tint = iconTint, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active && installed) SignalGreen else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = installed && active,
                onCheckedChange = { onToggle() },
                enabled = installed,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = SignalGreen
                )
            )
        }
    }
}

@Composable
private fun SecurityScoreCard(score: Int, trend: List<Int>, onClick: () -> Unit) {
    PanelCard(onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Security Score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$score",
                            style = MaterialTheme.typography.displayMedium,
                            fontFamily = DataFont,
                            fontWeight = FontWeight.Bold,
                            color = scoreColor(score)
                        )
                        Text(
                            "/100",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                        )
                    }
                    Text(SecurityModel.label(score), color = scoreColor(score), fontWeight = FontWeight.SemiBold)
                    Text(
                        SecurityModel.summary(score),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Sparkline(
                    trend.map { it.toFloat() },
                    modifier = Modifier.width(110.dp).height(44.dp)
                )
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Float>, modifier: Modifier = Modifier) {
    val points = if (values.size < 2) listOf(50f, 50f) else values
    Canvas(modifier) {
        val min = (points.min() - 5f).coerceAtLeast(0f)
        val max = (points.max() + 5f).coerceAtMost(105f)
        val range = (max - min).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - ((value - min) / range) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, SignalGreen, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun CurrentNetworkCard(network: NetworkSnapshot) {
    PanelCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(transportIcon(network.transport), null, tint = LinkBlue)
                Spacer(Modifier.width(10.dp))
                Text("Current Network", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(network.transport, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            StatusRow("IP (IPv4)", network.ipv4Address ?: "Unknown")
            StatusRow("IP (IPv6)", network.ipv6Address ?: "Not detected")
            StatusRow("Gateway", network.gateway ?: "Unknown")
            StatusRow("DNS", network.dnsServers.joinToString().ifBlank { "Unknown" })
            StatusRow(
                "Private DNS",
                if (network.privateDnsActive) network.privateDnsServer?.let { "$it (Encrypted)" } ?: "Active (Encrypted)"
                else "Off",
                valueColor = if (network.privateDnsActive) SignalGreen else TextSecondary
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Security Center
// ---------------------------------------------------------------------------

@Composable
private fun SecurityCenterScreen(modifier: Modifier, network: NetworkSnapshot, diagnostics: DiagnosticsResults) {
    val factors = SecurityModel.factors(network, diagnostics)
    val score = SecurityModel.score(factors)

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PanelCard {
                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScoreRing(score, Modifier.size(132.dp))
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text(
                            SecurityModel.label(score),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = scoreColor(score)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            SecurityModel.summary(score),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
        item {
            Text("Score Breakdown", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        items(factors) { factor -> ScoreFactorCard(factor) }
        item {
            NoticeCard(
                "How scoring works",
                "The score summarizes observable device and network settings. It is not a guarantee of security and does not replace provider-specific tunnel verification."
            )
        }
    }
}

@Composable
private fun ScoreRing(score: Int, modifier: Modifier = Modifier) {
    val ringColor = scoreColor(score)
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(
                color = track,
                startAngle = 120f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = 120f,
                sweepAngle = 300f * score / 100f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", style = MaterialTheme.typography.displaySmall, fontFamily = DataFont, fontWeight = FontWeight.Bold)
            Text("/100", style = MaterialTheme.typography.bodySmall, fontFamily = DataFont, color = TextSecondary)
        }
    }
}

@Composable
private fun ScoreFactorCard(factor: ScoreFactor) {
    val positive = factor.points >= 0
    val achieved = factor.earned
    val accent = when {
        !achieved -> TextSecondary
        positive -> SignalGreen
        else -> WarnAmber
    }
    PanelCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    !achieved -> Icons.Default.RadioButtonUnchecked
                    positive -> Icons.Default.CheckCircle
                    else -> Icons.Default.Warning
                },
                contentDescription = null,
                tint = accent
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(factor.title, fontWeight = FontWeight.SemiBold)
                Text(factor.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(
                if (achieved) (if (positive) "+${factor.points}" else "${factor.points}") else "+0",
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Diagnostics
// ---------------------------------------------------------------------------

@Composable
private fun DiagnosticsScreen(
    modifier: Modifier,
    network: NetworkSnapshot,
    diagnostics: DiagnosticsResults,
    vm: MainViewModel,
    controller: VpnController
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Tests", "Tools")
    Column(modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = LinkBlue,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(positions[tab]),
                    color = LinkBlue
                )
            }
        ) {
            tabs.forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
            }
        }
        when (tab) {
            0 -> DiagnosticsOverview(Modifier.weight(1f), network, diagnostics, vm)
            1 -> DiagnosticsTests(Modifier.weight(1f), diagnostics, vm)
            else -> DiagnosticsTools(Modifier.weight(1f), controller)
        }
    }
}

@Composable
private fun DiagnosticsOverview(
    modifier: Modifier,
    network: NetworkSnapshot,
    diagnostics: DiagnosticsResults,
    vm: MainViewModel
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            DiagRow(
                Icons.Default.Public, "Internet",
                if (network.internetAvailable) "Reachable" else "Unreachable",
                if (network.internetAvailable) SignalGreen else AlertRed
            )
        }
        item {
            DiagRow(
                Icons.Default.Dns, "DNS",
                listOfNotNull(network.dnsServers.firstOrNull(), diagnostics.dns?.value).joinToString("  ").ifBlank { "Unknown" },
                diagnostics.dns.tintOr(TextSecondary)
            )
        }
        item {
            DiagRow(
                Icons.Default.Https, "HTTPS",
                diagnostics.https?.value ?: "Not tested",
                diagnostics.https.tintOr(TextSecondary)
            )
        }
        item {
            DiagRow(
                Icons.Default.Speed, "Latency",
                diagnostics.latency?.value ?: "Not tested",
                diagnostics.latency.tintOr(TextSecondary)
            )
        }
        item {
            DiagRow(
                Icons.Default.Language, "Public IP",
                diagnostics.publicIp?.value ?: "Not tested",
                diagnostics.publicIp.tintOr(TextSecondary),
                trailing = {
                    val ip = diagnostics.publicIp?.value
                    if (ip != null && diagnostics.publicIp?.state == TestState.PASS) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(ip))
                            Toast.makeText(context, "Public IP copied", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ContentCopy, "Copy public IP", tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            )
        }
        item {
            DiagRow(
                Icons.Default.SettingsEthernet, "IPv6",
                diagnostics.ipv6?.value ?: if (network.ipv6Address != null) "Address detected" else "Not detected",
                diagnostics.ipv6.tintOr(TextSecondary)
            )
        }
        item { DiagRow(Icons.Default.SwapVert, "MTU", network.mtu?.toString() ?: "Unknown", TextSecondary) }
        item {
            DiagRow(
                Icons.Default.Cable, "Interface",
                network.interfaceName?.let { "$it (${network.transport})" } ?: "Unknown",
                TextSecondary
            )
        }
        item { DiagRow(Icons.Default.VpnLock, "VPN MTU", network.vpnMtu?.toString() ?: "No tunnel", TextSecondary) }
        item {
            DiagRow(
                Icons.Default.Shield, "Private DNS",
                if (network.privateDnsActive) network.privateDnsServer ?: "Active" else "Off",
                if (network.privateDnsActive) SignalGreen else TextSecondary
            )
        }
        item {
            DiagRow(
                Icons.Default.Security, "DNS Leak Test",
                diagnostics.dnsLeak?.value ?: "Not tested",
                diagnostics.dnsLeak.tintOr(TextSecondary)
            )
        }
        item {
            Button(
                onClick = vm::runAllTests,
                enabled = !diagnostics.running,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LinkBlue, contentColor = Color.White)
            ) {
                if (diagnostics.running) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Running…")
                } else {
                    Text("Run All Tests")
                }
            }
        }
    }
}

private fun TestResult?.tintOr(fallback: Color): Color = when (this?.state) {
    TestState.PASS -> SignalGreen
    TestState.WARN -> WarnAmber
    TestState.FAIL -> AlertRed
    null -> fallback
}

@Composable
private fun DiagRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    trailing: @Composable () -> Unit = {}
) {
    PanelCard {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = LinkBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(
                value,
                color = valueColor,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = DataFont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.4f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
            trailing()
        }
    }
}

@Composable
private fun DiagnosticsTests(modifier: Modifier, diagnostics: DiagnosticsResults, vm: MainViewModel) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TestCard("DNS response timing", "Resolve a hostname and time the lookup", diagnostics.dns, diagnostics.running, vm::runDnsTest)
        }
        item {
            TestCard("HTTPS reachability", "Fetch an HTTPS endpoint over the active network", diagnostics.https, diagnostics.running, vm::runHttpsTest)
        }
        item {
            TestCard("Connection latency", "TCP round-trip to 8.8.8.8:53", diagnostics.latency, diagnostics.running, vm::runLatencyTest)
        }
        item {
            TestCard("Public IP lookup", "Discover the address the internet sees", diagnostics.publicIp, diagnostics.running, vm::runPublicIpTest)
        }
        item {
            TestCard("IPv6 availability", "Check for working IPv6 connectivity", diagnostics.ipv6, diagnostics.running, vm::runIpv6Test)
        }
        item {
            TestCard("DNS leak check", "Verify resolution flows through the tunnel or encrypted DNS", diagnostics.dnsLeak, diagnostics.running, vm::runLeakTest)
        }
        item {
            NoticeCard("About these tests", "Probes contact cloudflare.com, 8.8.8.8, and ipify.org directly from this device. No results leave the device.")
        }
    }
}

@Composable
private fun TestCard(title: String, detail: String, result: TestResult?, running: Boolean, onRun: () -> Unit) {
    PanelCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Science, null, tint = LinkBlue)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                if (result != null) {
                    Text(result.value, style = MaterialTheme.typography.bodySmall, fontFamily = DataFont, color = result.tintOr(TextSecondary), fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onRun, enabled = !running) { Text("Run") }
        }
    }
}

@Composable
private fun DiagnosticsTools(modifier: Modifier, controller: VpnController) {
    val context = LocalContext.current
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { FilledTonalButton(onClick = controller::openVpnSettings, modifier = Modifier.fillMaxWidth()) { Text("Open Android VPN settings") } }
        item { OutlinedButton(onClick = { NetSentinelWidget.updateAll(context) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh home-screen widget") } }
        item { OutlinedButton(onClick = { QuickTileUpdater.request(context) }, modifier = Modifier.fillMaxWidth()) { Text("Refresh Quick Settings tiles") } }
        item { NoticeCard("Export reports", "A privacy-reviewed JSON diagnostic export is planned for a future release.") }
    }
}

// ---------------------------------------------------------------------------
// Timeline
// ---------------------------------------------------------------------------

private enum class EventFilter(val label: String) {
    ALL("All Events"), VPN("VPN"), NETWORK("Network"), INTERNET("Internet")
}

@Composable
private fun TimelineScreen(modifier: Modifier) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(EventHistory.load(context)) }
    var filter by rememberSaveable { mutableStateOf(EventFilter.ALL) }
    var filterMenu by remember { mutableStateOf(false) }

    val visible = events.filter { event ->
        when (filter) {
            EventFilter.ALL -> true
            EventFilter.VPN -> event.title.contains("VPN", true) ||
                event.title.contains("WireGuard", true) || event.title.contains("Tailscale", true)
            EventFilter.INTERNET -> event.title.contains("Internet", true)
            EventFilter.NETWORK -> !event.title.contains("VPN", true) &&
                !event.title.contains("Internet", true) &&
                !event.title.contains("WireGuard", true) && !event.title.contains("Tailscale", true)
        }
    }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Today", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        FilledTonalButton(onClick = { filterMenu = true }) {
                            Text(filter.label)
                            Icon(Icons.Default.ArrowDropDown, null)
                        }
                        DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                            EventFilter.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = { filter = option; filterMenu = false }
                                )
                            }
                        }
                    }
                    TextButton(onClick = { EventHistory.clear(context); events = emptyList() }) { Text("Clear") }
                }
            }
        }
        if (visible.isEmpty()) {
            item { NoticeCard("No events yet", "Network changes and VPN actions will appear here as they occur.") }
        }
        items(visible) { event -> TimelineEventCard(event) }
    }
}

@Composable
private fun TimelineEventCard(event: TimelineEvent) {
    val (icon, tint) = eventVisual(event.title)
    PanelCard {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
            Text(
                EventHistory.formattedClock(event.timestamp),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = DataFont,
                color = TextSecondary,
                modifier = Modifier.width(64.dp).padding(top = 8.dp)
            )
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.15f)) {
                Icon(icon, null, tint = tint, modifier = Modifier.padding(7.dp).size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(event.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

private fun eventVisual(title: String): Pair<ImageVector, Color> = when {
    title.contains("connected", true) || title.contains("restored", true) || title.contains("started", true) ->
        Icons.Default.CheckCircle to SignalGreen
    title.contains("disconnected", true) || title.contains("lost", true) || title.contains("unavailable", true) ->
        Icons.Default.Error to AlertRed
    title.contains("changed", true) -> Icons.Default.SwapHoriz to WarnAmber
    else -> Icons.Default.Info to LinkBlue
}

// ---------------------------------------------------------------------------
// Profiles + More
// ---------------------------------------------------------------------------

@Composable
private fun ProfilesScreen(modifier: Modifier, network: NetworkSnapshot) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Network Profiles", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Smart rules for trusted networks", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        item { ProfileCard("Home", "Trusted", "Prefer VPN notification only", Icons.Default.Home) }
        item { ProfileCard("Office", "Trusted", "Use organization policy", Icons.Default.Business) }
        item { ProfileCard("Unknown networks", "Protected", "Recommend VPN when untrusted", Icons.Default.Public) }
        item {
            PanelCard {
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
private fun ProfileCard(name: String, trust: String, rule: String, icon: ImageVector) {
    PanelCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = LinkBlue)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(rule, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            val chipTint = if (trust == "Trusted") SignalGreen else LinkBlue
            AssistChip(
                onClick = {},
                label = { Text(trust) },
                colors = AssistChipDefaults.assistChipColors(labelColor = chipTint),
                border = BorderStroke(1.dp, chipTint.copy(alpha = 0.4f))
            )
        }
    }
}

@Composable
private fun MoreScreen(modifier: Modifier, controller: VpnController) {
    val context = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Default.PrivacyTip, null, tint = SignalGreen) },
            title = { Text("Privacy") },
            text = {
                Text(
                    "100% local processing — status, scores, and the timeline are computed on this device and stored only in app-private storage.\n\n" +
                        "No analytics or tracking of any kind.\n\n" +
                        "Diagnostics tests are the only network activity NetSentinel initiates: probes to cloudflare.com, 8.8.8.8, and ipify.org, run only when you tap a test button. Results stay on the device."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Close") } }
        )
    }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Tools and Setup", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            UtilityCard("Add home-screen widget", "Pin the NetSentinel status widget to your launcher.", Icons.Default.Widgets) {
                val manager = android.appwidget.AppWidgetManager.getInstance(context)
                val pinned = manager.isRequestPinAppWidgetSupported &&
                    manager.requestPinAppWidget(
                        android.content.ComponentName(context, NetSentinelWidget::class.java),
                        null,
                        null
                    )
                if (!pinned) {
                    Toast.makeText(context, "Long-press your home screen → Widgets → NetSentinel", Toast.LENGTH_LONG).show()
                }
            }
        }
        item {
            UtilityCard("Add Quick Settings tiles", "Add WireGuard and Tailscale controls to the notification shade.", Icons.Default.ToggleOn) {
                if (!QuickTileUpdater.requestAddTiles(context)) {
                    Toast.makeText(context, "Open Quick Settings, tap edit (✎), and drag in the NetSentinel tiles", Toast.LENGTH_LONG).show()
                }
            }
        }
        item { UtilityCard("Android VPN settings", "Review always-on VPN and installed provider configuration.", Icons.Default.Settings, controller::openVpnSettings) }
        item { UtilityCard("Privacy", "100% local processing. No analytics or tracking. Your data never leaves this device.", Icons.Default.PrivacyTip) { showPrivacy = true } }
        item { NoticeCard("NetSentinel", "Know your network. Protect your privacy. Open source and privacy-first.") }
    }
}

@Composable
private fun UtilityCard(title: String, detail: String, icon: ImageVector, action: () -> Unit) {
    PanelCard(onClick = action) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = LinkBlue)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Default.ChevronRight, null, tint = TextSecondary)
        }
    }
}

// ---------------------------------------------------------------------------
// Shared components
// ---------------------------------------------------------------------------

@Composable
private fun PanelCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    if (onClick != null) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) { content() }
    } else {
        Card(modifier = Modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) { content() }
    }
}

@Composable
private fun NoticeCard(title: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Info, null, tint = TextSecondary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            color = valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontFamily = DataFont,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

private fun transportIcon(transport: String): ImageVector = when (transport) {
    "Wi-Fi" -> Icons.Default.Wifi
    "Cellular" -> Icons.Default.SignalCellularAlt
    "Ethernet" -> Icons.Default.Cable
    "VPN" -> Icons.Default.VpnLock
    else -> Icons.Default.SignalWifiOff
}

private fun scoreColor(score: Int): Color = when {
    score >= 70 -> SignalGreen
    score >= 50 -> WarnAmber
    else -> AlertRed
}
