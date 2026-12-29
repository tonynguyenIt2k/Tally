package com.monii.moneycalendar.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountVnd: Long,
    val type: String,
    val category: String,
    val dateIso: String,
    val note: String?,
    val photoUri: String?,
    val isBillPayment: Boolean,
    val isSynced: Boolean
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amountVnd: Long,
    val dueDateIso: String,
    val category: String,
    val recurringMonthly: Boolean,
    val isPaid: Boolean,
    val note: String?
)
