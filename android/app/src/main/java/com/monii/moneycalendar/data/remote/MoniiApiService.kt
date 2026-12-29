package com.monii.moneycalendar.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class TransactionDto(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val type: String,
    val category: String,
    val dateIso: String,
    val note: String? = null,
    val photoUri: String? = null,
    val isBillPayment: Boolean = false
)

interface MoniiApiService {
    @GET("transactions")
    suspend fun fetchTransactions(
        @Query("month") month: String
    ): List<TransactionDto>

    @POST("transactions/batch")
    suspend fun uploadTransactions(
        @Body items: List<TransactionDto>
    ): List<TransactionDto>

    @DELETE("transactions/{id}")
    suspend fun deleteTransaction(
        @Path("id") id: String
    )
}
