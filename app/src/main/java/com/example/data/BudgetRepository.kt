package com.example.data

import kotlinx.coroutines.flow.Flow

class BudgetRepository(private val budgetDao: BudgetDao) {
    val allExpenses: Flow<List<Expense>> = budgetDao.getAllExpenses()

    fun getExpensesForDate(date: String): Flow<List<Expense>> =
        budgetDao.getExpensesForDate(date)

    fun getExpensesForMonth(monthKey: String): Flow<List<Expense>> =
        budgetDao.getExpensesForMonth(monthKey)

    suspend fun insertExpense(expense: Expense) {
        budgetDao.insertExpense(expense)
    }

    suspend fun deleteExpense(expense: Expense) {
        budgetDao.deleteExpense(expense)
    }

    fun getBudgetForMonth(monthKey: String): Flow<MonthlyBudget?> =
        budgetDao.getBudgetForMonth(monthKey)

    val allBudgets: Flow<List<MonthlyBudget>> = budgetDao.getAllBudgets()

    suspend fun insertBudget(budget: MonthlyBudget) {
        budgetDao.insertBudget(budget)
    }

    suspend fun deleteAllExpenses() {
        budgetDao.deleteAllExpenses()
    }

    suspend fun deleteAllBudgets() {
        budgetDao.deleteAllBudgets()
    }
}
