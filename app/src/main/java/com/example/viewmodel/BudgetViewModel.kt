package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.GeminiApiClient
import com.example.data.BudgetDatabase
import com.example.data.BudgetRepository
import com.example.data.Expense
import com.example.data.MonthlyBudget
import com.example.ui.TtsManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class BudgetViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: BudgetRepository
    private var ttsManager: TtsManager? = null

    // Cache of current selected month, format: "YYYY-MM" (e.g., "2026-06")
    private val _currentMonthKey = MutableStateFlow("2026-06")
    val currentMonthKey: StateFlow<String> = _currentMonthKey.asStateFlow()

    // Real-time dynamic UI flows
    val allExpenses: StateFlow<List<Expense>>
    val monthlyExpenses: StateFlow<List<Expense>>
    val allBudgets: StateFlow<List<MonthlyBudget>>

    // Track the custom settings budget for current month (defaults to 11000.0 INR)
    private val _currentMonthBudgetAmount = MutableStateFlow(11000.0)
    val currentMonthBudgetAmount: StateFlow<Double> = _currentMonthBudgetAmount.asStateFlow()

    // Speaking state
    private val _isAiSpeaking = MutableStateFlow(false)
    val isAiSpeaking: StateFlow<Boolean> = _isAiSpeaking.asStateFlow()

    // Loading status for AI actions
    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    // AI Expense recording status
    private val _isVoiceProcessing = MutableStateFlow(false)
    val isVoiceProcessing: StateFlow<Boolean> = _isVoiceProcessing.asStateFlow()

    // Error or status messages
    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage: StateFlow<String?> = _infoMessage.asStateFlow()

    // AI Chat History: Pair(text, isUserMessage)
    private val _chatHistory = MutableStateFlow<List<Pair<String, Boolean>>>(
        listOf(
            "Hello! I am Finly, your personal AI wealth assistant. You can ask me how to manage your ₹11,000 budget, ask if you've spent too much on food, or use the Speak button in Add Expenses to dictate daily purchases!" to false
        )
    )
    val chatHistory: StateFlow<List<Pair<String, Boolean>>> = _chatHistory.asStateFlow()

    init {
        val database = BudgetDatabase.getDatabase(application)
        repository = BudgetRepository(database.budgetDao)

        // Initialize today's correct month key from the calendar
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val systemMonth = sdf.format(Date())
        // Enforce 2026 tracking as described
        val actualMonth = if (systemMonth.startsWith("2026")) systemMonth else "2026-06"
        _currentMonthKey.value = actualMonth

        // Set up the reactive flows
        allExpenses = repository.allExpenses
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Combine month key with total expenses to reactive filter
        monthlyExpenses = combine(allExpenses, currentMonthKey) { expenses, month ->
            expenses.filter { it.date.startsWith(month) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allBudgets = repository.allBudgets
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Observe change of month or change of db budgets to set amount
        viewModelScope.launch {
            combine(allBudgets, currentMonthKey) { budgets, month ->
                budgets.find { it.monthKey == month }?.amount ?: 11000.0
            }.collect { budgetAmount ->
                _currentMonthBudgetAmount.value = budgetAmount
            }
        }

        // Avoid auto-seeding sample expenses and perform a clean-up of previously seeded items
        val prefs = application.getSharedPreferences("budget_tracker_prefs", android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean("data_seeded", true).apply()

        val isCleaned = prefs.getBoolean("fake_expenses_cleaned_v2", false)
        if (!isCleaned) {
            viewModelScope.launch {
                allExpenses.first().forEach { expense ->
                    if (expense.description in listOf(
                            "Dominos Pizza treats",
                            "New pair of running shoes",
                            "Symmetric haircut & beard styling",
                            "Investment in recurring deposit account",
                            "Consultation & medicine buys"
                        )
                    ) {
                        repository.deleteExpense(expense)
                    }
                }
                prefs.edit().putBoolean("fake_expenses_cleaned_v2", true).apply()
            }
        }
    }

    /**
     * Clear and reset all database records and start completely clean
     */
    fun resetAllData() {
        viewModelScope.launch {
            // Stop any active TTS
            stopSpeak()
            
            // Delete database values
            repository.deleteAllExpenses()
            repository.deleteAllBudgets()
            
            // Mark as seeded/completed so that next boots/changes never auto-seed
            val prefs = getApplication<Application>().getSharedPreferences("budget_tracker_prefs", android.content.Context.MODE_PRIVATE)
            prefs.edit().putBoolean("data_seeded", true).apply()
            
            // Re-set target budget to default 11000.0 INR and month key to current
            _currentMonthBudgetAmount.value = 11000.0
            
            // Flush Chat history with Finly
            _chatHistory.value = listOf(
                "Hello! I am Finly, your personal AI wealth assistant. You can ask me how to manage your ₹11,000 budget, ask if you've spent too much on food, or use the Speak button in Add Expenses to dictate daily purchases!" to false
            )
            
            _infoMessage.value = "All data reset successfully! You can start coding fresh records now."
        }
    }



    /**
     * Set a reference to the active TTS helper class
     */
    fun setTtsManager(manager: TtsManager) {
        this.ttsManager = manager
    }

    fun changeMonth(yearMonthKey: String) {
        _currentMonthKey.value = yearMonthKey
    }

    fun clearInfoMessage() {
        _infoMessage.value = null
    }

    /**
     * Standard local expense insert
     */
    fun addExpense(amount: Double, category: String, description: String, date: String) {
        viewModelScope.launch {
            val expense = Expense(
                amount = amount,
                category = category,
                description = description,
                date = date
            )
            repository.insertExpense(expense)
            _infoMessage.value = "Saved ₹$amount under '$category'!"
        }
    }

    /**
     * Delete expense
     */
    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    /**
     * Update/insert custom monthly budget
     */
    fun updateBudget(monthKey: String, amount: Double) {
        viewModelScope.launch {
            val budget = MonthlyBudget(monthKey = monthKey, amount = amount)
            repository.insertBudget(budget)
            _currentMonthBudgetAmount.value = amount
            _infoMessage.value = "Updated budget to ₹$amount for $monthKey!"
        }
    }

    /**
     * Core Speech-to-Expense parser using Gemini AI
     */
    fun parseVoiceAndSaveExpense(spokenText: String, activeDate: String) {
        if (spokenText.isBlank()) return
        
        viewModelScope.launch {
            _isVoiceProcessing.value = true
            try {
                val parsed = GeminiApiClient.parseExpense(spokenText)
                if (parsed != null && parsed.amount > 0) {
                    val expense = Expense(
                        amount = parsed.amount,
                        category = parsed.category,
                        description = parsed.description,
                        date = activeDate
                    )
                    repository.insertExpense(expense)
                    
                    val voiceConfirm = "Added ${expense.description} costing Rupees ${expense.amount} under ${expense.category} category."
                    speakOut(voiceConfirm)
                    _infoMessage.value = "Added ₹${parsed.amount} to ${parsed.category}!"
                    
                    // Push a confirmation to the chat log
                    val currentHistory = _chatHistory.value.toMutableList()
                    currentHistory.add("Recorded voice expense: \"$spokenText\" -> Saved ₹${parsed.amount} represent '${parsed.description}' inside ${parsed.category}." to false)
                    _chatHistory.value = currentHistory
                } else {
                    _infoMessage.value = "Couldn't parse a clear expense from: \"$spokenText\""
                    speakOut("Sorry, I could not extract a clear expense amount or category. Please try again or type manually.")
                }
            } catch (e: Exception) {
                Log.e("BudgetViewModel", "Error voice parsing", e)
                _infoMessage.value = "AI service connection error."
            } finally {
                _isVoiceProcessing.value = false
            }
        }
    }

    /**
     * Send standard advisor queries to AI (triggers full text and speech output)
     */
    fun sendChatMessage(messageText: String) {
        if (messageText.isBlank()) return

        // 1. Append user message to chat UI state
        val updatedHistory = _chatHistory.value.toMutableList()
        updatedHistory.add(messageText to true)
        _chatHistory.value = updatedHistory

        viewModelScope.launch {
            _isAiLoading.value = true
            try {
                // Fetch latest state variables to inject into the request
                val currentExpenses = monthlyExpenses.value
                val limit = currentMonthBudgetAmount.value
                val rawHistory = _chatHistory.value // passes context turns

                val aiResult = GeminiApiClient.chatWithAi(
                    message = messageText,
                    expensesList = currentExpenses,
                    monthlyBudget = limit,
                    chatHistory = rawHistory.dropLast(1) // exclude currently sent
                )

                if (aiResult != null) {
                    // Update model reply in UI state
                    val finalHistory = _chatHistory.value.toMutableList()
                    finalHistory.add(aiResult to false)
                    _chatHistory.value = finalHistory

                    // Verbalize response instantly!
                    speakOut(aiResult)
                } else {
                    val finalHistory = _chatHistory.value.toMutableList()
                    finalHistory.add("I'm sorry, I couldn't connect right now. Check your internet connection or API settings." to false)
                    _chatHistory.value = finalHistory
                }
            } catch (e: Exception) {
                Log.e("BudgetViewModel", "Error talking to AI", e)
                val finalHistory = _chatHistory.value.toMutableList()
                finalHistory.add("Finly is experiencing connection hiccups. Please try again shortly." to false)
                _chatHistory.value = finalHistory
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    /**
     * Trigger TTS voice audio
     */
    fun speakOut(text: String) {
        viewModelScope.launch {
            _isAiSpeaking.value = true
            ttsManager?.speak(text)
        }
    }

    /**
     * Halt TTS audio execution
     */
    fun stopSpeak() {
        ttsManager?.stop()
        _isAiSpeaking.value = false
    }

    override fun onCleared() {
        super.onCleared()
        // ViewModel cleared
    }
}
