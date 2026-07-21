package com.douglas.netsentinel

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import java.text.DateFormat
import java.util.Date

class NetSentinelWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> manager.updateAppWidget(id, buildViews(context, manager, id)) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildViews(context, appWidgetManager, appWidgetId))
    }

    companion object {
        const val ACTION_REFRESH = "com.douglas.netsentinel.REFRESH_WIDGET"
        const val ACTION_WIREGUARD = "com.douglas.netsentinel.WIDGET_WIREGUARD"
        const val ACTION_TAILSCALE = "com.douglas.netsentinel.WIDGET_TAILSCALE"

        private const val MODE_COMPACT = 0
        private const val MODE_MEDIUM = 1
        private const val MODE_LARGE = 2

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NetSentinelWidget::class.java)
            manager.getAppWidgetIds(component).forEach { id ->
                manager.updateAppWidget(id, buildViews(context, manager, id))
            }
        }

        private fun buildViews(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ): RemoteViews {
            val options = manager.getAppWidgetOptions(appWidgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val mode = when {
                minWidth >= 300 && minHeight >= 180 -> MODE_LARGE
                minWidth >= 220 && minHeight >= 105 -> MODE_MEDIUM
                else -> MODE_COMPACT
            }
            val layout = when (mode) {
                MODE_LARGE -> R.layout.widget_netsentinel_large
                MODE_MEDIUM -> R.layout.widget_netsentinel
                else -> R.layout.widget_netsentinel_compact
            }

            val state = NetworkStateReader.read(context)
            val controller = VpnController(context)
            val views = RemoteViews(context.packageName, layout)
            val onlineLabel = if (state.internetAvailable) "Online" else "Offline"
            val vpnLabel = if (state.vpnActive) "VPN connected" else "VPN inactive"

            views.setTextViewText(R.id.widget_vpn_status, vpnLabel)
            views.setTextViewText(R.id.widget_network_status, "${state.transport} • $onlineLabel")
            views.setOnClickPendingIntent(R.id.widget_refresh, actionIntent(context, ACTION_REFRESH, 13))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context,
                    14,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

            if (mode >= MODE_MEDIUM) {
                val wireGuardInstalled = controller.isInstalled(VpnController.WIREGUARD_PACKAGE)
                val tailscaleInstalled = controller.isInstalled(VpnController.TAILSCALE_PACKAGE)
                views.setTextViewText(
                    R.id.widget_wireguard_status,
                    if (wireGuardInstalled) "WireGuard ready" else "WireGuard missing"
                )
                views.setTextViewText(
                    R.id.widget_tailscale_status,
                    if (tailscaleInstalled) "Tailscale ready" else "Tailscale missing"
                )
                views.setOnClickPendingIntent(
                    R.id.widget_wireguard_button,
                    actionIntent(context, ACTION_WIREGUARD, 11)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_tailscale_button,
                    actionIntent(context, ACTION_TAILSCALE, 12)
                )
            }

            if (mode == MODE_LARGE) {
                views.setTextViewText(R.id.widget_security_score, "${securityScore(state)}/100")
                views.setTextViewText(R.id.widget_ip, state.ipAddresses.firstOrNull() ?: "Unknown")
                views.setTextViewText(R.id.widget_dns, state.dnsServers.firstOrNull() ?: "Unknown")
                views.setTextViewText(
                    R.id.widget_updated,
                    "Updated ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())}"
                )
            }
            return views
        }

        private fun securityScore(state: NetworkSnapshot): Int {
            var score = 0
            if (state.vpnActive) score += 30
            if (state.privateDnsActive) score += 20
            if (state.internetAvailable) score += 20
            if (state.dnsServers.isNotEmpty()) score += 10
            if (state.ipAddresses.isNotEmpty()) score += 10
            if (state.transport != "Offline" && state.transport != "Other") score += 10
            return score.coerceIn(0, 100)
        }

        private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, WidgetActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
