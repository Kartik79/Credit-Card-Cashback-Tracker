package com.kartik.cashback.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CardEntity::class, TransactionEntity::class, MerchantMappingEntity::class, UnparsedSmsEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cards(): CardDao
    abstract fun transactions(): TransactionDao
    abstract fun mappings(): MappingDao
    abstract fun unparsed(): UnparsedDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "cashback.db").build()
    }
}
