package com.kartik.cashback.data.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.kartik.cashback.work.BackfillWorker

/**
 * Does no parsing. It only schedules an incremental inbox scan a few seconds later, after the
 * default SMS app has written the message. Reading it back from the inbox gives a stable SMS _id
 * and date, so live capture and backfill produce the same dedupe hash.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        BackfillWorker.enqueueIncremental(context, delaySeconds = 3)
    }
}
