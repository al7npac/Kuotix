package com.kuotix.app.core.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.kuotix.app.core.network.DebtDto
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object DebtReminderScheduler {
    fun schedule(context: Context, debts: List<DebtDto>) {
        val wm = WorkManager.getInstance(context)
        val now = LocalDateTime.now()
        debts.forEach { debt ->
            debt.installments.filter { it.status != "paid" }.forEach { inst ->
                val due = runCatching { LocalDate.parse(inst.dueDate ?: return@forEach) }.getOrNull() ?: return@forEach
                scheduleOne(wm, now, debt.personName, debt.currency, inst.amount, inst.number, debt.uuid, inst.uuid, due.minusDays(3).atTime(9,0), "before")
                scheduleOne(wm, now, debt.personName, debt.currency, inst.amount, inst.number, debt.uuid, inst.uuid, due.atTime(9,0), "due")
            }
        }
    }

    private fun scheduleOne(
        wm: WorkManager,
        now: LocalDateTime,
        person: String,
        currency: String,
        amount: String,
        number: Int,
        debtUuid: String,
        installmentUuid: String,
        triggerAt: LocalDateTime,
        kind: String
    ) {
        val delayMs = Duration.between(now, triggerAt).toMillis()
        if (delayMs < -3600_000L) return // skip old reminders >1h past
        val actualDelay = if (delayMs < 0) 0L else delayMs
        val title = if (kind == "before") "Cuota por vencer" else "Cuota vence hoy"
        val text = "$person · Cuota #$number · $currency $amount" + if (kind == "before") " vence en 3 días" else ""
        val workName = "debt-reminder-$installmentUuid-$kind"
        val data = Data.Builder()
            .putString(DebtReminderWorker.KEY_TITLE, title)
            .putString(DebtReminderWorker.KEY_TEXT, text)
            .putInt(DebtReminderWorker.KEY_NOTIF_ID, (installmentUuid + kind).hashCode())
            .build()
        val req = OneTimeWorkRequestBuilder<DebtReminderWorker>()
            .setInitialDelay(actualDelay, java.util.concurrent.TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        wm.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, req)
    }
}