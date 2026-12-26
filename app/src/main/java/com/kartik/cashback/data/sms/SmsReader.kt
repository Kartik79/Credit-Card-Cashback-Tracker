package com.kartik.cashback.data.sms

import android.content.Context
import android.net.Uri
import com.kartik.cashback.domain.parser.SenderAllowlist

data class RawSms(val id: Long, val sender: String, val body: String, val dateMillis: Long)

class SmsReader(private val context: Context) {

    /** Reads inbox messages with _id > [afterId] whose sender passes the allowlist. Oldest first. */
    fun read(afterId: Long, allowlist: SenderAllowlist, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): List<RawSms> {
        val out = ArrayList<RawSms>()
        val cursor = context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("_id", "address", "body", "date"),
            "_id > ?",
            arrayOf(afterId.toString()),
            "_id ASC",
        ) ?: return out
        cursor.use {
            val total = it.count
            val iId = it.getColumnIndexOrThrow("_id")
            val iAddr = it.getColumnIndexOrThrow("address")
            val iBody = it.getColumnIndexOrThrow("body")
            val iDate = it.getColumnIndexOrThrow("date")
            var seen = 0
            while (it.moveToNext()) {
                val sender = it.getString(iAddr).orEmpty()
                if (allowlist.matches(sender)) {
                    out += RawSms(it.getLong(iId), sender, it.getString(iBody).orEmpty(), it.getLong(iDate))
                }
                seen++
                if (seen % 200 == 0) onProgress(seen, total)
            }
            onProgress(seen, total)
        }
        return out
    }

    fun maxId(): Long {
        context.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("MAX(_id)"), null, null, null)?.use {
            if (it.moveToFirst()) return it.getLong(0)
        }
        return 0L
    }
}
