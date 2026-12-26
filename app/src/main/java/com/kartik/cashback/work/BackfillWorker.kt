package com.kartik.cashback.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kartik.cashback.CashbackApp
import com.kartik.cashback.domain.parser.SenderAllowlist
import java.util.concurrent.TimeUnit

/**
 * Scans the SMS inbox. FULL ignores the saved position (used for first launch and "Re-scan").
 * Both are idempotent because transactions are deduped on smsHash.
 */
class BackfillWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = (applicationContext as CashbackApp).container
        val full = inputData.getBoolean(KEY_FULL, false)
        val after = if (full) 0L else c.prefs.lastSmsId
        return try {
            val allowlist = SenderAllowlist(c.prefs.senderPatterns)
            val messages = c.smsReader.read(after, allowlist) { done, total ->
                setProgressAsync(workDataOf(KEY_DONE to done, KEY_TOTAL to total))
            }
            c.ingestor.process(messages)
            val maxSeen = c.smsReader.maxId()
            if (maxSeen > c.prefs.lastSmsId) c.prefs.lastSmsId = maxSeen
            Result.success()
        } catch (e: SecurityException) {
            Result.failure(workDataOf(KEY_ERROR to "SMS permission not granted"))
        }
    }

    companion object {
        const val KEY_FULL = "full"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ERROR = "error"
        const val UNIQUE_NAME = "sms-scan"

        fun enqueueFull(context: Context) = enqueue(context, full = true, delaySeconds = 0)
        fun enqueueIncremental(context: Context, delaySeconds: Long = 0) = enqueue(context, false, delaySeconds)

        private fun enqueue(context: Context, full: Boolean, delaySeconds: Long) {
            val req = OneTimeWorkRequestBuilder<BackfillWorker>()
                .setInputData(workDataOf(KEY_FULL to full))
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
        }
    }
}
