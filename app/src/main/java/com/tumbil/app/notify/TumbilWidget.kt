package com.tumbil.app.notify

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tumbil.app.MainActivity
import com.tumbil.app.R
import com.tumbil.app.TumbilApplication
import com.tumbil.core.model.DeliveryStatus

/**
 * Home-screen widget: the workshop at a glance.
 *
 * Shows active jobs and deals, the next handover, and approvals waiting.
 * Tapping opens the app. It refreshes on the system's update period and
 * whenever the launcher asks.
 */
class TumbilWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val container = (context.applicationContext as TumbilApplication).container
        val kpis = container.dashboard.kpis()
        val nextDelivery = container.repositories.data.value.deliveries
            .filter { it.status == DeliveryStatus.SCHEDULED }
            .mapNotNull { delivery -> delivery.scheduledAt?.let { at -> at to delivery } }
            .minByOrNull { it.first }
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_tumbil)
            views.setTextViewText(
                R.id.widget_line1,
                "${kpis.activeJobs} jobs \u00b7 ${kpis.openDeals} deals \u00b7 ${kpis.unreadInbox} unread",
            )
            views.setTextViewText(
                R.id.widget_line2,
                nextDelivery?.let { (at, delivery) ->
                    "${delivery.method.label} ${at.toString().take(16).replace('T', ' ')}"
                } ?: "Nothing booked",
            )
            views.setTextViewText(
                R.id.widget_line3,
                if (kpis.pendingProposals > 0) {
                    "${kpis.pendingProposals} agent action${if (kpis.pendingProposals == 1) "" else "s"} waiting"
                } else {
                    "No approvals waiting"
                },
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
