package com.monii.moneycalendar.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TransactionEntity::class, BillEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MoniiDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun billDao(): BillDao
}
