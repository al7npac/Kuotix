package com.kuotix.app.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.kuotix.app.data.repository.RatesRepository
import com.kuotix.app.data.repository.TransactionsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transactionsRepository: TransactionsRepository,
    private val ratesRepository: RatesRepository
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val txResult = transactionsRepository.syncPending()
        // Best-effort rates refresh; do not fail sync if rates fail.
        runCatching { ratesRepository.refreshRates() }
        return if (txResult.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val NAME_PERIODIC = "kuotix-sync-periodic"
        const val NAME_NOW = "kuotix-sync-now"
    }
}