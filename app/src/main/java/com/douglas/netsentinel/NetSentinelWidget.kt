package com.douglas.netsentinel

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class NetSentinelWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { manager.updateAppWidget(it, buildViews(context)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) updateAll(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.douglas.netsentinel.REFRESH_WIDGET"
        const val ACTION_WIREGUARD = "com.douglas.netsentinel.WIDGET_WIREGUARD"
        const val ACTION_TAILSCALE = "com.douglas.netsentinel.WIDGET_TAILSCALE"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NetSentinelWidget::class.java)
            manager.updateAppWidget(component, buildViews(context))
        }

        private fun buildViews(context: Context): RemoteViews {
            val state = NetworkStateReader.read(context)
            val controller = VpnController(context)
            return RemoteViews(context.packageName, R.layout.widget_netsentinel).apply {
                val vpnLabel = when {
                    state.tailscaleActive -> "Tailscale active"
                    state.wireGuardLikely -> "VPN active"
                    else -> "VPN inactive"
                }
                setTextViewText(R.id.widget_vpn_status, vpnLabel)
                setTextColor(R.id.widget_vpn_status, if (state.vpnActive) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt())
                setTextViewText(R.id.widget_network_status, "${state.transport} • ${if (state.internetAvailable) "Online" else "Offline"}")
                setTextViewText(
                    R.id.widget_wireguard_status,
                    if (controller.isInstalled(VpnController.WIREGUARD_PACKAGE)) {
                        if (state.wireGuardLikely) "WireGuard • on" else "WireGuard • off"
                    } else "WG missing"
                )
                setTextViewText(
                    R.id.widget_tailscale_status,
                    if (controller.isInstalled(VpnController.TAILSCALE_PACKAGE)) {
                        if (state.tailscaleActive) "Tailscale • on" else "Tailscale • off"
                    } else "TS missing"
                )
                setOnClickPendingIntent(R.id.widget_wireguard_button, actionIntent(context, ACTION_WIREGUARD, 11))
                setOnClickPendingIntent(R.id.widget_tailscale_button, actionIntent(context, ACTION_TAILSCALE, 12))
                setOnClickPendingIntent(R.id.widget_refresh, actionIntent(context, ACTION_REFRESH, 13))
                setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                    context, 14,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                ))
            }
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
