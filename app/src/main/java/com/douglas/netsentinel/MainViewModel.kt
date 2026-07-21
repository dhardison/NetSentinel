package com.douglas.netsentinel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val monitor = NetworkMonitor(application)

    val network: StateFlow<NetworkSnapshot> = monitor.snapshots().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        NetworkSnapshot()
    )

    private val _diagnostics = MutableStateFlow(DiagnosticsResults())
    val diagnostics: StateFlow<DiagnosticsResults> = _diagnostics.asStateFlow()

    private val _scoreTrend = MutableStateFlow<List<Int>>(emptyList())
    val scoreTrend: StateFlow<List<Int>> = _scoreTrend.asStateFlow()

    init {
        viewModelScope.launch {
            network.collect { snapshot ->
                val score = SecurityModel.score(SecurityModel.factors(snapshot, _diagnostics.value))
                _scoreTrend.update { (it + score).takeLast(24) }
            }
        }
    }

    fun runAllTests() {
        if (_diagnostics.value.running) return
        viewModelScope.launch {
            _diagnostics.update { it.copy(running = true) }
            _diagnostics.update { it.copy(dns = DiagnosticsEngine.dnsTiming()) }
            _diagnostics.update { it.copy(https = DiagnosticsEngine.httpsCheck()) }
            _diagnostics.update { it.copy(latency = DiagnosticsEngine.tcpLatency()) }
            _diagnostics.update { it.copy(publicIp = DiagnosticsEngine.publicIp()) }
            _diagnostics.update { it.copy(ipv6 = DiagnosticsEngine.ipv6Check()) }
            _diagnostics.update {
                it.copy(
                    dnsLeak = DiagnosticsEngine.dnsLeakCheck(network.value),
                    running = false,
                    lastRun = System.currentTimeMillis()
                )
            }
            EventHistory.record(getApplication(), "Diagnostics run", "All network tests completed")
            DiagnosticsCache.save(getApplication(), _diagnostics.value)
            NetSentinelWidget.updateAll(getApplication())
        }
    }

    fun runDnsTest() = runSingle { it.copy(dns = DiagnosticsEngine.dnsTiming()) }
    fun runHttpsTest() = runSingle { it.copy(https = DiagnosticsEngine.httpsCheck()) }
    fun runLatencyTest() = runSingle { it.copy(latency = DiagnosticsEngine.tcpLatency()) }
    fun runPublicIpTest() = runSingle { it.copy(publicIp = DiagnosticsEngine.publicIp()) }
    fun runIpv6Test() = runSingle { it.copy(ipv6 = DiagnosticsEngine.ipv6Check()) }
    fun runLeakTest() = runSingle { it.copy(dnsLeak = DiagnosticsEngine.dnsLeakCheck(network.value)) }

    private fun runSingle(transform: suspend (DiagnosticsResults) -> DiagnosticsResults) {
        if (_diagnostics.value.running) return
        viewModelScope.launch {
            _diagnostics.update { it.copy(running = true) }
            _diagnostics.value = transform(_diagnostics.value).copy(running = false)
        }
    }
}
