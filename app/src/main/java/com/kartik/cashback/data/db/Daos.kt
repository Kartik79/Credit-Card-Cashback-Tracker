package com.kartik.cashback.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY id") fun observeAll(): Flow<List<CardEntity>>
    @Query("SELECT * FROM cards WHERE id = :id") suspend fun get(id: Long): CardEntity?
    @Query("SELECT * FROM cards WHERE bank = :bank AND last4 = :last4") suspend fun find(bank: String, last4: String): CardEntity?
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(card: CardEntity): Long
    @Update suspend fun update(card: CardEntity)
    @Query("DELETE FROM cards WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(t: TransactionEntity): Long

    @Query("SELECT * FROM transactions ORDER BY txnEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY txnEpochDay, id")
    suspend fun getAll(): List<TransactionEntity>

    @Query("UPDATE transactions SET category = :category, categorySource = 'USER' WHERE id = :id")
    suspend fun setCategory(id: Long, category: String)

    @Query("UPDATE transactions SET category = :category, categorySource = 'USER' WHERE merchantNorm = :merchantNorm")
    suspend fun setCategoryForMerchant(merchantNorm: String, category: String)

    @Query("UPDATE transactions SET excluded = :excluded WHERE id = :id")
    suspend fun setExcluded(id: Long, excluded: Boolean)

    @Query("UPDATE transactions SET cycleAnchorEpochDay = :day WHERE id = :id")
    suspend fun setAnchor(id: Long, day: Long?)

    @Query("UPDATE transactions SET cardId = :cardId WHERE cardId IS NULL AND bank = :bank AND last4 = :last4")
    suspend fun linkPending(bank: String, last4: String, cardId: Long)

    @Query("SELECT DISTINCT bank, last4 FROM transactions WHERE cardId IS NULL")
    fun observePending(): Flow<List<PendingCard>>

    @Query("UPDATE transactions SET cardId = NULL WHERE cardId = :cardId")
    suspend fun unlinkCard(cardId: Long)

    @Query("DELETE FROM transactions") suspend fun deleteAll()
}

@Dao
interface MappingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(m: MerchantMappingEntity)
    @Query("SELECT * FROM merchant_mappings") suspend fun getAll(): List<MerchantMappingEntity>
    @Query("DELETE FROM merchant_mappings") suspend fun deleteAll()
}

@Dao
interface UnparsedDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(u: UnparsedSmsEntity): Long

    @Query("SELECT * FROM unparsed_sms WHERE resolved = 0 ORDER BY receivedAt DESC")
    fun observeOpen(): Flow<List<UnparsedSmsEntity>>

    @Query("UPDATE unparsed_sms SET resolved = 1 WHERE sender = :sender AND body = :body")
    suspend fun resolve(sender: String, body: String)

    @Query("UPDATE unparsed_sms SET resolved = 1 WHERE id = :id") suspend fun resolveById(id: Long)
    @Query("DELETE FROM unparsed_sms") suspend fun deleteAll()
}
