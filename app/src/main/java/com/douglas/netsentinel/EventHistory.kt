package com.douglas.netsentinel

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date


data class TimelineEvent(val timestamp: Long, val title: String, val detail: String)

object EventHistory {
    private const val PREFS = "netsentinel_history"
    private const val KEY_EVENTS = "events"
    private const val MAX_EVENTS = 100

    fun record(context: Context, title: String, detail: String) {
        val events = load(context).toMutableList()
        events.add(0, TimelineEvent(System.currentTimeMillis(), title, detail))
        save(context, events.take(MAX_EVENTS))
    }

    fun recordNetworkChange(context: Context, old: NetworkSnapshot?, new: NetworkSnapshot) {
        if (old == null) {
            record(context, "Monitoring started", "${new.transport}; VPN ${if (new.vpnActive) "active" else "inactive"}")
            return
        }
        if (old.vpnActive != new.vpnActive) {
            record(context, if (new.vpnActive) "VPN connected" else "VPN disconnected", new.interfaceName ?: new.transport)
        }
        if (old.transport != new.transport) {
            record(context, "Network changed", "${old.transport} → ${new.transport}")
        }
        if (old.internetAvailable != new.internetAvailable) {
            record(context, if (new.internetAvailable) "Internet restored" else "Internet unavailable", new.transport)
        }
    }

    fun load(context: Context): List<TimelineEvent> = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EVENTS, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(TimelineEvent(item.getLong("time"), item.getString("title"), item.getString("detail")))
            }
        }
    }.getOrDefault(emptyList())

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_EVENTS).apply()
    }

    fun formattedTime(timestamp: Long): String = DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.SHORT
    ).format(Date(timestamp))

    fun formattedClock(timestamp: Long): String =
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(timestamp))

    private fun save(context: Context, events: List<TimelineEvent>) {
        val array = JSONArray()
        events.forEach { event ->
            array.put(JSONObject().apply {
                put("time", event.timestamp)
                put("title", event.title)
                put("detail", event.detail)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_EVENTS, array.toString()).apply()
    }
}
