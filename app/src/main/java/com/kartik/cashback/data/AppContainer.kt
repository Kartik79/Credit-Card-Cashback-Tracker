package com.kartik.cashback.data

import android.content.Context
import com.kartik.cashback.data.db.AppDatabase
import com.kartik.cashback.data.repo.CashbackRepository
import com.kartik.cashback.data.repo.Ingestor
import com.kartik.cashback.data.repo.Prefs
import com.kartik.cashback.data.sms.SmsReader

/** Manual DI: small enough that Hilt would add more code than it removes. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val db: AppDatabase = AppDatabase.build(appContext)
    val prefs = Prefs(appContext)
    val repository = CashbackRepository(db)
    val ingestor = Ingestor(db, prefs)
    val smsReader = SmsReader(appContext)
}
