package com.catatkeuangan.app.data

import java.time.LocalDate

enum class TxType { INCOME, EXPENSE }

data class Transaction(
    val id: Long = 0,
    val type: TxType,
    val amount: Long,
    val category: String,
    val note: String,
    val date: LocalDate,
)

object Categories {
    val expense = listOf(
        "Makanan", "Transportasi", "Belanja", "Tagihan",
        "Kesehatan", "Hiburan", "Pendidikan", "Lainnya",
    )
    val income = listOf("Gaji", "Usaha", "Bonus", "Investasi", "Lainnya")

    fun of(type: TxType) = if (type == TxType.INCOME) income else expense
}
