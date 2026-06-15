package com.example.api

import android.util.Log
import com.example.BuildConfig
import com.example.data.Expense
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiApiClient {
    private const val TAG = "GeminiApiClient"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Data structure for parsed result
    data class ParsedExpenseResponse(
        val amount: Double,
        val category: String, // One of 'Food', 'Shopping & Materials', 'Personal Needs', 'Savings & Investments', 'Emergency', 'Others'
        val description: String
    )

    /**
     * Call Gemini API to parse expense details from natural language voice or text.
     */
    suspend fun parseExpense(input: String): ParsedExpenseResponse? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is blank or placeholder!")
            return@withContext null
        }

        val systemInstructionText = """
            You are a system that processes raw spoken or written text representing cash or bank transactions, and extracts structural expense entries.
            Parse the transaction input into three fields:
            1. amount: a numeric Double value (in Indian Rupees, ₹. If user says 'rupees', 'buck', 'rs' or similar, extract the number. If no amount is clear, default to 0.0)
            2. category: must be EXACTLY one of: "Food", "Shopping & Materials", "Personal Needs", "Savings & Investments", "Emergency", "Others"
            3. description: a short text summary identifying the item (e.g. "Pizza from Domino's", "Uber ride", "Monthly rent").
            
            Return ONLY a raw JSON object string with keys "amount", "category", and "description". Do NOT wrap it in any markdown blocks, backticks, or write explanations. Example output:
            {"amount": 150.0, "category": "Food", "description": "Chicken Biryani"}
        """.trimIndent()

        try {
            // Build raw JSON request body rather than importing too many serialization models
            val requestBodyJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", input)
                            })
                        })
                    })
                })
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", systemInstructionText)
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val requestBody = requestBodyJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Request failed: ${response.code} / ${response.message}")
                    return@withContext null
                }
                val bodyString = response.body?.string() ?: return@withContext null
                Log.d(TAG, "Raw response: $bodyString")

                // Extract first text candidate from the response
                val responseJson = JSONObject(bodyString)
                val textResponse = responseJson
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                Log.d(TAG, "Parsed text from response: $textResponse")

                // Parse standard json returned by the model
                val parsedJson = JSONObject(textResponse.trim())
                val amount = parsedJson.optDouble("amount", 0.0)
                val category = parsedJson.optString("category", "Others")
                val description = parsedJson.optString("description", "Daily spending")

                ParsedExpenseResponse(amount = amount, category = category, description = description)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing expense text", e)
            null
        }
    }

    /**
     * Multi-turn chat context support with full expense history passed in as system metadata
     */
    suspend fun chatWithAi(
        message: String,
        expensesList: List<Expense>,
        monthlyBudget: Double,
        chatHistory: List<Pair<String, Boolean>> // List of Pair(MessageContent, isUser)
    ): String? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API Key is missing! Please configure GEMINI_API_KEY in the AI Studio Secrets menu."
        }

        // Format expense history summary for the AI
        val formattedExpenses = if (expensesList.isEmpty()) {
            "No recorded expenses yet."
        } else {
            expensesList.joinToString("\n") { expense ->
                "- ${expense.date}: ₹${expense.amount} under [${expense.category}] for '${expense.description}'"
            }
        }

        // Break down current spent
        val overallSpent = expensesList.sumOf { it.amount }
        val categoryTotals = expensesList.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }

        val personalSpent = categoryTotals["Personal Needs"] ?: 0.0
        val savingsSpent = categoryTotals["Savings & Investments"] ?: 0.0
        val emergencySpent = categoryTotals["Emergency"] ?: 0.0
        val foodSpent = categoryTotals["Food"] ?: 0.0
        val shippingSpent = categoryTotals["Shopping & Materials"] ?: 0.0
        val othersSpent = categoryTotals["Others"] ?: 0.0

        // Sub allocations
        val personalLimit = monthlyBudget * 0.20
        val savingsLimit = monthlyBudget * 0.70
        val emergencyLimit = monthlyBudget * 0.10

        val systemContext = """
            You are 'Finly', an advanced real-time Indian Voice Budget Adviser for 2026.
            Your role is to guide the user, answer their expense doubts, analyze trends, and alert them of budget issues in a friendly, conversational manner.
            
            Current User Setup (INR Rupees ₹):
            - Monthly Total Budget Limit: ₹$monthlyBudget
            - Target Segment Splits:
               * 20% Personal Needs: Max ₹$personalLimit (Spent: ₹$personalSpent)
               * 70% Savings & Investments: Target ₹$savingsLimit (Committed: ₹$savingsSpent)
               * 10% Emergency: Target ₹$emergencyLimit (Reserved: ₹$emergencySpent)
            
            Real-Time Tracked Stats:
            - Combined Outgoings: ₹$overallSpent
            - Remaining Total Balance: ₹${monthlyBudget - overallSpent}
            - Spent on Food & Dining: ₹$foodSpent
            - Spent on Shopping & Materials: ₹$shippingSpent
            - Spent on Others: ₹$othersSpent
            
            Historical Expenses Recorded so far in 2026:
            $formattedExpenses
            
            GUIDELINES:
            1. Be concise, direct and warm. User prefers standard 2-3 spoken sentences. Avoid walls of text.
            2. If the user is close to or has exceeded their monthly budget or sub-allocations, warn them clearly. Highlight useless spending if you detect it (like heavy food/dining or repetitive casual shopping).
            3. Since your text will be read aloud using Android Text-to-Speech (TTS), DO NOT write markdown bold/italic decorators (like '**' or '*'), markdown symbols, or list dashes, as the speech synth sounds very unnatural reading them. Write in smooth, easy to speak plain English with Indian context (e.g. Rupees, Lakhs, Crores, Paisa). Avoid any emojis inside response text.
        """.trimIndent()

        try {
            val contentsArray = JSONArray()

            // Map chat history preserving state (excluding system instruction)
            for (chat in chatHistory) {
                contentsArray.put(JSONObject().apply {
                    put("role", if (chat.second) "user" else "model")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", chat.first)
                        })
                    })
                })
            }

            // Append the new message
            contentsArray.put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put("text", message)
                    })
                })
            })

            val requestBodyJson = JSONObject().apply {
                put("contents", contentsArray)
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", systemContext)
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                })
            }

            val requestBody = requestBodyJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext "Error: API call failed with code ${response.code}."
                }
                val bodyString = response.body?.string() ?: return@withContext "Could not read reply."
                val responseJson = JSONObject(bodyString)
                responseJson
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in AI conversation", e)
            "Sorry, I had trouble talking. Let's try again in a moment."
        }
    }
}
