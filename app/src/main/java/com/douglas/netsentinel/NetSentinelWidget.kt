package com.douglas.netsentinel

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import java.text.DateFormat
import java.util.Date

/**
 * Size-aware widget family:
 *  - Pill (2x1): dot + active provider
 *  - Glance (2x2): score ring + VPN pill
 *  - Command (4x2): ring + provider rows + network footer
 *  - Ops (4x3): providers + network + last diagnostics metrics
 */
class NetSentinelWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> manager.updateAppWidget(id, buildSizedViews(context, manager, id)) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        manager.updateAppWidget(appWidgetId, buildSizedViews(context, manager, appWidgetId))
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
            manager.getAppWidgetIds(component).forEach { id ->
                manager.updateAppWidget(id, buildSizedViews(context, manager, id))
            }
        }

        private fun buildSizedViews(context: Context, manager: AppWidgetManager, appWidgetId: Int): RemoteViews {
            if (Build.VERSION.SDK_INT >= 31) {
                return RemoteViews(
                    mapOf(
                        SizeF(60f, 40f) to buildViews(context, R.layout.widget_pill),
                        SizeF(110f, 100f) to buildViews(context, R.layout.widget_glance),
                        SizeF(230f, 100f) to buildViews(context, R.layout.widget_command),
                        SizeF(230f, 180f) to buildViews(context, R.layout.widget_ops)
                    )
                )
            }
            val options = manager.getAppWidgetOptions(appWidgetId)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val layout = when {
                width >= 230 && height >= 180 -> R.layout.widget_ops
                width >= 230 -> R.layout.widget_command
                height >= 100 -> R.layout.widget_glance
                else -> R.layout.widget_pill
            }
            return buildViews(context, layout)
        }

        private fun buildViews(context: Context, layout: Int): RemoteViews {
            val state = NetworkStateReader.read(context)
            val controller = VpnController(context)
            val factors = SecurityModel.factors(state, DiagnosticsResults())
            val score = SecurityModel.score(factors)
            val views = RemoteViews(context.packageName, layout)

            when (layout) {
                R.layout.widget_pill -> bindPill(views, state)
                R.layout.widget_glance -> bindGlance(context, views, state, score)
                R.layout.widget_command -> bindCommand(context, views, state, controller, score)
                R.layout.widget_ops -> bindOps(context, views, state, controller, score)
            }

            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 14,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            return views
        }

        private fun bindPill(views: RemoteViews, state: NetworkSnapshot) {
            val (title, detail) = pillState(state)
            views.setTextViewText(R.id.widget_pill_title, title)
            views.setTextViewText(R.id.widget_pill_state, detail)
            views.setTextColor(
                R.id.widget_pill_state,
                if (state.vpnActive) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt()
            )
            views.setImageViewResource(
                R.id.widget_pill_dot,
                if (state.vpnActive) R.drawable.dot_on else R.drawable.dot_off
            )
        }

        private fun bindGlance(context: Context, views: RemoteViews, state: NetworkSnapshot, score: Int) {
            views.setImageViewBitmap(R.id.widget_ring, ringBitmap(context, score, 76))
            views.setTextViewText(R.id.widget_score, "$score")
            val (title, _) = pillState(state)
            views.setTextViewText(
                R.id.widget_glance_text,
                if (state.vpnActive) "VPN · $title" else "No VPN"
            )
            views.setTextColor(
                R.id.widget_glance_text,
                if (state.vpnActive) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt()
            )
            views.setImageViewResource(
                R.id.widget_glance_dot,
                if (state.vpnActive) R.drawable.dot_on else R.drawable.dot_off
            )
            views.setInt(
                R.id.widget_glance_pill, "setBackgroundResource",
                if (state.vpnActive) R.drawable.pill_ok_bg else R.drawable.pill_quiet_bg
            )
        }

        private fun bindCommand(
            context: Context,
            views: RemoteViews,
            state: NetworkSnapshot,
            controller: VpnController,
            score: Int
        ) {
            views.setImageViewBitmap(R.id.widget_ring, ringBitmap(context, score, 84))
            views.setTextViewText(R.id.widget_score, "$score")
            views.setTextViewText(R.id.widget_score_label, SecurityModel.label(score))
            bindProviders(context, views, state, controller)
            views.setTextViewText(R.id.widget_net_transport, state.transport)
            views.setTextViewText(R.id.widget_net_ip, state.ipv4Address ?: "—")
            views.setTextViewText(R.id.widget_updated, clock())
            bindActions(context, views)
        }

        private fun bindOps(
            context: Context,
            views: RemoteViews,
            state: NetworkSnapshot,
            controller: VpnController,
            score: Int
        ) {
            views.setTextViewText(R.id.widget_ops_score, "$score · ${SecurityModel.label(score)}")
            bindProviders(context, views, state, controller)
            views.setTextViewText(R.id.widget_net_transport, state.transport)
            val netDetail = listOfNotNull(state.ipv4Address, state.gateway?.let { "gw $it" }).joinToString(" · ")
            views.setTextViewText(R.id.widget_net_ip, netDetail.ifBlank { "—" })
            views.setImageViewResource(
                R.id.widget_net_dot,
                if (state.internetAvailable) R.drawable.dot_on else R.drawable.dot_off
            )
            val cached = DiagnosticsCache.load(context)
            views.setTextViewText(R.id.widget_m_dns, cached.dns ?: "—")
            views.setTextViewText(R.id.widget_m_lat, cached.latency ?: "—")
            views.setTextViewText(R.id.widget_m_ipv6, cached.ipv6 ?: if (state.ipv6Address != null) "Avail" else "—")
            views.setTextViewText(
                R.id.widget_m_pdns,
                if (state.privateDnsActive) "On" else "Off"
            )
            views.setTextColor(
                R.id.widget_m_pdns,
                if (state.privateDnsActive) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt()
            )
            views.setTextViewText(R.id.widget_updated, "updated ${clock()}")
            bindActions(context, views)
        }

        private fun bindProviders(context: Context, views: RemoteViews, state: NetworkSnapshot, controller: VpnController) {
            val wgInstalled = controller.isInstalled(VpnController.WIREGUARD_PACKAGE)
            val tsInstalled = controller.isInstalled(VpnController.TAILSCALE_PACKAGE)

            views.setTextViewText(
                R.id.widget_wg_status,
                when {
                    !wgInstalled -> "not installed"
                    state.wireGuardLikely -> "connected"
                    else -> "off"
                }
            )
            views.setTextColor(
                R.id.widget_wg_status,
                if (state.wireGuardLikely) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt()
            )
            views.setImageViewResource(
                R.id.widget_wg_dot,
                if (state.wireGuardLikely) R.drawable.dot_on else R.drawable.dot_off
            )

            views.setTextViewText(
                R.id.widget_ts_status,
                when {
                    !tsInstalled -> "not installed"
                    state.tailscaleActive -> state.vpnAddresses.firstOrNull { it.startsWith("100.") } ?: "connected"
                    else -> "off"
                }
            )
            views.setTextColor(
                R.id.widget_ts_status,
                if (state.tailscaleActive) 0xFF3DDC84.toInt() else 0xFF8CA3B8.toInt()
            )
            views.setImageViewResource(
                R.id.widget_ts_dot,
                if (state.tailscaleActive) R.drawable.dot_on else R.drawable.dot_off
            )
        }

        private fun bindActions(context: Context, views: RemoteViews) {
            views.setOnClickPendingIntent(R.id.widget_wireguard_button, actionIntent(context, ACTION_WIREGUARD, 11))
            views.setOnClickPendingIntent(R.id.widget_tailscale_button, actionIntent(context, ACTION_TAILSCALE, 12))
            views.setOnClickPendingIntent(R.id.widget_refresh, actionIntent(context, ACTION_REFRESH, 13))
        }

        private fun pillState(state: NetworkSnapshot): Pair<String, String> = when {
            state.tailscaleActive -> "Tailscale" to "connected"
            state.wireGuardLikely -> "WireGuard" to "connected"
            state.internetAvailable -> "No VPN" to "${state.transport} online"
            else -> "Offline" to "no connectivity"
        }

        private fun clock(): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())

        private fun ringBitmap(context: Context, score: Int, sizeDp: Int): Bitmap {
            val density = context.resources.displayMetrics.density
            val px = (sizeDp * density).toInt()
            val stroke = 7f * density
            val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val rect = RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
            }
            paint.color = 0xFF17293F.toInt()
            canvas.drawArc(rect, 120f, 300f, false, paint)
            paint.color = when {
                score >= 70 -> 0xFF3DDC84.toInt()
                score >= 50 -> 0xFFF5A623.toInt()
                else -> 0xFFEF5350.toInt()
            }
            canvas.drawArc(rect, 120f, 300f * score / 100f, false, paint)
            return bitmap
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
