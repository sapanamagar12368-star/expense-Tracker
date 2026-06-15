package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val category: String,
    val description: String,
    val date: String, // format: "YYYY-MM-DD" e.g. "2026-06-14"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "monthly_budgets")
data class MonthlyBudget(
    @PrimaryKey val monthKey: String, // format: "YYYY-MM" e.g. "2026-06"
    val amount: Double
)
