package com.despesas.gestor.util.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.util.Money

/** Nível de alerta atingido por um gasto face a um limite. */
enum class AlertLevel(val percent: Int) { WARNING(80), EXCEEDED(100) }

/** Lógica pura (testável): que nível foi atingido por [spent] face a [limit]. */
fun alertLevel(spent: Double, limit: Double): AlertLevel? = when {
    limit <= 0.0 -> null
    spent >= limit -> AlertLevel.EXCEEDED
    spent >= limit * 0.8 -> AlertLevel.WARNING
    else -> null
}

/**
 * Mostra uma notificação quando uma categoria chega a 80% / 100% do seu
 * orçamento, ou quando o total do mês chega a 80% / 100% do rendimento.
 * Cada aviso aparece no máximo uma vez por mês (guardado localmente).
 */
class BudgetAlerts(private val context: Context) {

    private val prefs = context.getSharedPreferences("budget_alerts", Context.MODE_PRIVATE)

    fun check(
        monthKey: String,
        categoryId: String,
        categorySpent: Double,
        categoryBudget: Double,
        monthSpent: Double,
        income: Double
    ) {
        alertLevel(categorySpent, categoryBudget)?.let { level ->
            val name = ExpenseCategory.fromId(categoryId).displayName
            notifyOnce(
                key = "$monthKey|$categoryId|${level.name}",
                id = 2000 + ExpenseCategory.fromId(categoryId).ordinal,
                title = if (level == AlertLevel.EXCEEDED) "Orçamento de $name ultrapassado"
                else "Já usaste 80% do orçamento de $name",
                text = "${Money.format(categorySpent)} de ${Money.format(categoryBudget)} este mês"
            )
        }
        alertLevel(monthSpent, income)?.let { level ->
            notifyOnce(
                key = "$monthKey|month|${level.name}",
                id = 2100,
                title = if (level == AlertLevel.EXCEEDED) "Gastaste todo o rendimento do mês"
                else "Já gastaste 80% do rendimento do mês",
                text = "${Money.format(monthSpent)} de ${Money.format(income)}"
            )
        }
    }

    private fun notifyOnce(key: String, id: Int, title: String, text: String) {
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Alertas de orçamento", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        // Falha em silêncio se faltar a permissão de notificações.
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    private companion object {
        const val CHANNEL_ID = "budget_alerts"
    }
}
