package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object LowStockNotifier {
    const val CHANNEL_ID = "low_stock_alerts"
    const val NOTIFICATION_ID = 4001
    const val EXTRA_OPEN_LOW_STOCK = "extra_open_low_stock"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.low_stock_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.low_stock_channel_description)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun postLowStockNotification(
        context: Context,
        alerts: List<LowStockItemAlert>
    ): Boolean {
        if (alerts.isEmpty()) {
            cancelLowStockNotification(context)
            return false
        }
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_LOW_STOCK, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (alerts.size == 1) {
            val item = alerts.first()
            if (item.level == StockAlertLevel.OUT_OF_STOCK) {
                "Out of Stock: ${item.product.name}"
            } else {
                "Low Stock: ${item.product.name}"
            }
        } else {
            "Low-Stock Alert (${alerts.size} items)"
        }

        val summary = buildLowStockSummaryLine(alerts)
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .setSummaryText("Tap to view & restock")

        alerts.take(5).forEach { alert ->
            val p = alert.product
            val tag = if (alert.level == StockAlertLevel.OUT_OF_STOCK) "OUT" else "LOW"
            inboxStyle.addLine(
                "[$tag] ${p.name}: ${formatQty(p.stockQty)} ${p.unit} left (Min ${formatQty(alert.threshold)})"
            )
        }
        if (alerts.size > 5) {
            inboxStyle.addLine("+${alerts.size - 5} more items below threshold")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_low_stock_alert)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelLowStockNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
