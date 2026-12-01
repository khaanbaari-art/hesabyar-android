package com.hesabyar.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface HesabyarDao {
    @Query("SELECT * FROM people WHERE isArchived = 0 ORDER BY name COLLATE NOCASE")
    fun observePeople(): Flow<List<Person>>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun getPerson(id: Long): Person?

    @Insert
    suspend fun addPerson(person: Person): Long

    @Query("UPDATE people SET isArchived = 1 WHERE id = :id")
    suspend fun archivePerson(id: Long)

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    fun observeTransactions(): Flow<List<MoneyTransaction>>

    @Query("SELECT * FROM transactions WHERE personId = :personId ORDER BY createdAt DESC")
    fun observePersonTransactions(personId: Long): Flow<List<MoneyTransaction>>

    @Insert
    suspend fun addTransaction(transaction: MoneyTransaction): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'DEBT_GIVEN' THEN amount WHEN type = 'PAYMENT_RECEIVED' THEN -amount ELSE 0 END), 0) FROM transactions WHERE personId = :personId")
    fun observePersonBalance(personId: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'DEBT_GIVEN' THEN amount WHEN type = 'PAYMENT_RECEIVED' THEN -amount ELSE 0 END), 0) FROM transactions WHERE personId IS NOT NULL")
    fun observeTotalReceivables(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = 'PAYMENT_RECEIVED' AND date(createdAt/1000, 'unixepoch', 'localtime') = date('now','localtime')")
    fun observeTodayPayments(): Flow<Long>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettings?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettings)

    @Insert
    suspend fun addProduct(product: Product): Long

    @Query("SELECT * FROM products ORDER BY name")
    fun observeProducts(): Flow<List<Product>>
}
