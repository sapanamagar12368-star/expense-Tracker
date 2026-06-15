package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Expense
import com.example.viewmodel.BudgetViewModel
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigator(viewModel: BudgetViewModel) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val infoMessage by viewModel.infoMessage.collectAsState()

    // Setup TTS playback
    val ttsManager = remember { TtsManager(context) }
    LaunchedEffect(Unit) {
        viewModel.setTtsManager(ttsManager)
    }

    // Capture lifecycle shutdown of TTS
    DisposableEffect(Unit) {
        onDispose {
            ttsManager.shutdown()
        }
    }

    // Error or Toast updates
    LaunchedEffect(infoMessage) {
        infoMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearInfoMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = "Finly Assistant Mascot",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Expense Tracker",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            modifier = Modifier.testTag("app_title")
                        )
                    }
                },
                actions = {
                    val isSpeaking by viewModel.isAiSpeaking.collectAsState()
                    if (isSpeaking) {
                        IconButton(onClick = { viewModel.stopSpeak() }) {
                            Icon(
                                imageVector = Icons.Default.Refresh, // can stop
                                contentDescription = "Stop voice",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.testTag("bottom_nav")) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Add Expense") },
                    label = { Text("Add") },
                    modifier = Modifier.testTag("nav_add")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Info, contentDescription = "Budget Split") },
                    label = { Text("Budget") },
                    modifier = Modifier.testTag("nav_budget")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Face, contentDescription = "Finly AI Chat") },
                    label = { Text("AI Guide") },
                    modifier = Modifier.testTag("nav_ai")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(viewModel = viewModel)
                1 -> AddExpenseScreen(viewModel = viewModel)
                2 -> BudgetScreen(viewModel = viewModel)
                3 -> AiScreen(viewModel = viewModel)
            }
        }
    }
}

// Format double to ₹ double list formatting
fun formatInr(value: Double): String {
    val formatter = DecimalFormat("#,##,##0.00")
    return "₹" + formatter.format(value)
}

// Modern design category colors
val FoodColor = Color(0xFF00BFA5)          // Teal
val MaterialsColor = Color(0xFF5C6BC0)     // Violet / Blue
val PersonalColor = Color(0xFFEC407A)      // Warm Pink
val SavingsColor = Color(0xFF26A69A)       // Muted Green
val EmergencyColor = Color(0xFFEF5350)     // Soft Red/Coral
val OthersColor = Color(0xFFFFB300)        // Amber/Orange

fun getCategoryColor(category: String): Color {
    return when (category) {
        "Food" -> FoodColor
        "Shopping & Materials" -> MaterialsColor
        "Personal Needs" -> PersonalColor
        "Savings & Investments" -> SavingsColor
        "Emergency" -> EmergencyColor
        else -> OthersColor
    }
}

@Composable
fun CircularBudgetGauge(
    totalSpent: Double,
    budgetAmount: Double,
    remainingBudget: Double,
    modifier: Modifier = Modifier
) {
    val progress = if (budgetAmount > 0) (totalSpent / budgetAmount).toFloat().coerceIn(0f, 1f) else 0f
    val sweepAngle = progress * 360f
    val isOverspent = remainingBudget < 0
    val progressPercent = (progress * 100).toInt()

    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val indicatorColor = if (isOverspent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)

    Box(
        modifier = modifier
            .size(170.dp)
            .testTag("circular_budget_gauge_box"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            // Track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Dynamic spent progress arc
            drawArc(
                color = indicatorColor,
                startAngle = -90f,
                sweepAngle = if (progress > 0.001f) sweepAngle else 1f, // draw thin line if tiny
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Dynamic target lines (Personal 20% mark, Savings 90% cumulative mark)
            val center = Offset(size.width / 2, size.height / 2)
            val tickRadius = size.width / 2 - strokeWidth
            val tickAngles = listOf(-90f + 0.20f * 360f, -90f + 0.90f * 360f)
            tickAngles.forEach { angle ->
                val angleRad = Math.toRadians(angle.toDouble())
                val startX = center.x + (tickRadius - 5.dp.toPx()) * Math.cos(angleRad).toFloat()
                val startY = center.y + (tickRadius - 5.dp.toPx()) * Math.sin(angleRad).toFloat()
                val endX = center.x + (tickRadius + 5.dp.toPx()) * Math.cos(angleRad).toFloat()
                val endY = center.y + (tickRadius + 5.dp.toPx()) * Math.sin(angleRad).toFloat()
                drawLine(
                    color = tickColor,
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Concentric central numeric metrics
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$progressPercent%",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (isOverspent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Spent Used",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isOverspent) "Over Limit" else "Left",
                fontSize = 10.sp,
                color = if (isOverspent) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = formatInr(Math.abs(remainingBudget)),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isOverspent) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
            )
        }
    }
}

@Composable
fun BudgetSegmentsCircle(
    personalLimit: Double,
    personalSpent: Double,
    savingsLimit: Double,
    savingsSpent: Double,
    emergencyLimit: Double,
    emergencySpent: Double,
    modifier: Modifier = Modifier
) {
    val totalLimit = personalLimit + savingsLimit + emergencyLimit
    if (totalLimit <= 0) return

    val personalPercent = ((personalLimit / totalLimit) * 100).toInt()
    val savingsPercent = ((savingsLimit / totalLimit) * 100).toInt()
    val emergencyPercent = ((emergencyLimit / totalLimit) * 100).toInt()

    Box(
        modifier = modifier
            .size(150.dp)
            .testTag("budget_segments_circle"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            
            // Personal segment (20%)
            val personalSweep = (personalLimit / totalLimit * 360f).toFloat()
            drawArc(
                color = PersonalColor,
                startAngle = -90f,
                sweepAngle = personalSweep,
                useCenter = false,
                style = Stroke(width = strokeWidth)
            )

            // Savings segment (70%)
            val savingsSweep = (savingsLimit / totalLimit * 360f).toFloat()
            drawArc(
                color = SavingsColor,
                startAngle = -90f + personalSweep,
                sweepAngle = savingsSweep,
                useCenter = false,
                style = Stroke(width = strokeWidth)
            )

            // Emergency segment (10%)
            val emergencySweep = (emergencyLimit / totalLimit * 360f).toFloat()
            drawArc(
                color = EmergencyColor,
                startAngle = -90f + personalSweep + savingsSweep,
                sweepAngle = emergencySweep,
                useCenter = false,
                style = Stroke(width = strokeWidth)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Target Splits",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "20% | 70% | 10%",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/* ==========================================
   1. HOME SCREEN - SUMMARY & CHARTS
   ========================================= */
@Composable
fun HomeScreen(viewModel: BudgetViewModel) {
    val currentMonthKeyVal by viewModel.currentMonthKey.collectAsState()
    var selectedMonth by remember(currentMonthKeyVal) { 
        mutableStateOf(if (currentMonthKeyVal.length >= 7) currentMonthKeyVal.substring(5, 7) else "06") 
    }
    var selectedDay by remember { mutableStateOf("All") }

    val monthlyExpenses by viewModel.monthlyExpenses.collectAsState()
    val budgetAmount by viewModel.currentMonthBudgetAmount.collectAsState()
    
    // Filter expenses based on selected day
    val filteredExpenses = remember(monthlyExpenses, selectedMonth, selectedDay) {
        if (selectedDay == "All") {
            monthlyExpenses
        } else {
            val targetDateStr = "2026-$selectedMonth-$selectedDay"
            monthlyExpenses.filter { it.date == targetDateStr }
        }
    }
    
    val totalSpent = filteredExpenses.sumOf { it.amount }
    val remainingBudget = budgetAmount - totalSpent

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Selection Period / Header Card
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth().testTag("date_chooser_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📅 Choose Date Filter",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(2.dp)
                        ) {
                            Text(
                                text = "Year: 2026",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Month Dropdown
                        var monthMenuExpanded by remember { mutableStateOf(false) }
                        val monthNames = mapOf(
                            "01" to "January", "02" to "February", "03" to "March", "04" to "April",
                            "05" to "May", "06" to "June", "07" to "July", "08" to "August",
                            "09" to "September", "10" to "October", "11" to "November", "12" to "December"
                        )
                        
                        Box(modifier = Modifier.weight(1.1f).testTag("month_selector_container")) {
                            OutlinedButton(
                                onClick = { monthMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth().testTag("home_month_btn"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Month: ${monthNames[selectedMonth] ?: selectedMonth}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Dropdown",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = monthMenuExpanded,
                                onDismissRequest = { monthMenuExpanded = false }
                            ) {
                                monthNames.forEach { (code, name) ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        onClick = {
                                            selectedMonth = code
                                            viewModel.changeMonth("2026-$code")
                                            monthMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("month_option_$code")
                                    )
                                }
                            }
                        }

                        // Day Dropdown
                        var dayMenuExpanded by remember { mutableStateOf(false) }
                        val daysInMonth = when (selectedMonth) {
                            "02" -> 28
                            "04", "06", "09", "11" -> 30
                            else -> 31
                        }
                        val dayOptions = listOf("All") + (1..daysInMonth).map { String.format("%02d", it) }

                        Box(modifier = Modifier.weight(0.9f).testTag("day_selector_container")) {
                            OutlinedButton(
                                onClick = { dayMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth().testTag("home_day_btn"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Day: " + if (selectedDay == "All") "All Days" else selectedDay,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Dropdown",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = dayMenuExpanded,
                                onDismissRequest = { dayMenuExpanded = false }
                            ) {
                                dayOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(if (opt == "All") "All Days" else opt) },
                                        onClick = {
                                            selectedDay = opt
                                            dayMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("day_option_$opt")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            // Total Budget Card (Showing beautiful circle gauge first)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (remainingBudget < 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "2026 Budget Circle Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    CircularBudgetGauge(
                        totalSpent = totalSpent,
                        budgetAmount = budgetAmount,
                        remainingBudget = remainingBudget
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Elegant data metrics horizontal layout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Total Spent",
                                fontSize = 11.sp,
                                color = if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                formatInr(totalSpent),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary
                            )
                        }
                        
                        Spacer(
                            modifier = Modifier
                                .height(32.dp)
                                .width(1.dp)
                                .background(if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                        )
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Budget Limit",
                                fontSize = 11.sp,
                                color = if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            Text(
                                formatInr(budgetAmount),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (remainingBudget < 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Charts Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Category Expenses Proportion",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    if (filteredExpenses.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No expenses recorded this month yet.\nAdd some to visualize charts!",
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val categorySums = filteredExpenses.groupBy { it.category }
                            .mapValues { (_, items) -> items.sumOf { it.amount } }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Donut Chart Canvas
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    var currentStartAngle = -90f
                                    categorySums.forEach { (cat, sumValue) ->
                                        val sweep = (sumValue / totalSpent * 360f).toFloat()
                                        drawArc(
                                            color = getCategoryColor(cat),
                                            startAngle = currentStartAngle,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round),
                                            size = Size(size.width, size.height)
                                        )
                                        currentStartAngle += sweep
                                    }
                                }
                                Text(
                                    text = "2026",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Legend lists
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                categorySums.forEach { (cat, sumVal) ->
                                    val percent = (sumVal / totalSpent * 100).toInt()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(getCategoryColor(cat))
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "$cat: $percent%",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Materials & Food Comparison bar graph
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Materials & Foods Bar Tracker",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val categorySums = filteredExpenses.groupBy { it.category }
                        .mapValues { (_, items) -> items.sumOf { it.amount } }

                    // We compare all key sections
                    val categories = listOf("Food", "Shopping & Materials", "Personal Needs", "Savings & Investments", "Emergency", "Others")
                    val maxVal = if (categorySums.values.isNotEmpty()) categorySums.values.maxOrNull() ?: 1.0 else 1.0

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        categories.forEach { cat ->
                            val spent = categorySums[cat] ?: 0.0
                            val fraction = (spent / maxVal).toFloat().coerceIn(0.01f, 1f)

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (spent > 0) "₹${spent.toInt()}" else "₹0",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight(0.7f * fraction)
                                        .width(18.dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(getCategoryColor(cat))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                val label = when (cat) {
                                    "Food" -> "Food"
                                    "Shopping & Materials" -> "Material"
                                    "Personal Needs" -> "Needs"
                                    "Savings & Investments" -> "Savings"
                                    "Emergency" -> "Emerg"
                                    else -> "Other"
                                }
                                Text(
                                    text = label,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent logs
        item {
            val scopeLabel = if (selectedDay == "All") {
                val monthNames = mapOf(
                    "01" to "January", "02" to "February", "03" to "March", "04" to "April",
                    "05" to "May", "06" to "June", "07" to "July", "08" to "August",
                    "09" to "September", "10" to "October", "11" to "November", "12" to "December"
                )
                "Logs for ${monthNames[selectedMonth] ?: selectedMonth}"
            } else {
                "Logs for $selectedDay-$selectedMonth"
            }
            Text(
                text = "Recent Transactions ($scopeLabel)",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (filteredExpenses.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No recorded transactions. Ready to save!", color = Color.Gray)
                    }
                }
            }
        } else {
            items(filteredExpenses.take(20)) { expense ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_item_${expense.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(getCategoryColor(expense.category).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (expense.category) {
                                        "Food" -> Icons.Default.Add
                                        "Shopping & Materials" -> Icons.Default.Star
                                        "Personal Needs" -> Icons.Default.Info
                                        "Savings & Investments" -> Icons.Default.Check
                                        "Emergency" -> Icons.Default.Warning
                                        else -> Icons.Default.Add
                                    },
                                    contentDescription = expense.category,
                                    tint = getCategoryColor(expense.category)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = expense.description,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = "${expense.date} | ${expense.category}",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatInr(expense.amount),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { viewModel.deleteExpense(expense) },
                                modifier = Modifier.testTag("delete_${expense.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete transaction",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/* ==========================================
   2. ADD EXPENSE SCREEN - MANUAL + NATIVE SPEECH
   ========================================= */
@Composable
fun AddExpenseScreen(viewModel: BudgetViewModel) {
    val context = LocalContext.current
    val isProcessingVoice by viewModel.isVoiceProcessing.collectAsState()

    var amountInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Food") }
    var activeDate by remember {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        // Enforce 2026 values
        val current = sdf.format(Date())
        mutableStateOf(if (current.startsWith("2026")) current else "2026-06-14")
    }

    var showManualTextVoiceOverlay by remember { mutableStateOf(false) }
    var typedVoiceInputText by remember { mutableStateOf("") }

    val categories = listOf("Food", "Shopping & Materials", "Personal Needs", "Savings & Investments", "Emergency", "Others")

    // Speech recognition launcher
    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (spokenText != null) {
                viewModel.parseVoiceAndSaveExpense(spokenText, activeDate)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Add Daily Expense",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Choose manual fast typing or let the voice AI parse your purchases automatically.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Voice AI Record Box
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Face, contentDescription = "AI Mascot", tint = Color.White)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "AI Voice Optimizer",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Just say: 'I spent ₹180 on sandwiches for snack'",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isProcessingVoice) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Analyzing audio with Gemini...",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what you spent (e.g., 'I spent 450 rupees on food items')")
                                        }
                                        speechRecognizerLauncher.launch(intent)
                                    } catch (e: Exception) {
                                        // Sandbox / non-supports STT fallback
                                        typedVoiceInputText = ""
                                        showManualTextVoiceOverlay = true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("record_voice_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Record icon") // Use Refresh for Voice indicator
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Speak purchase")
                            }

                            // Optional Manual Box trigger
                            OutlinedButton(
                                onClick = {
                                    typedVoiceInputText = ""
                                    showManualTextVoiceOverlay = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Type Voice Note")
                            }
                        }
                    }
                }
            }
        }

        // Manual Input Section
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "Manual Entry Form",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Amount Input
        item {
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Amount (₹ Indian Currency)") },
                placeholder = { Text("0.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input"),
                singleLine = true,
                leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) }
            )
        }

        // Description Input
        item {
            OutlinedTextField(
                value = descriptionInput,
                onValueChange = { descriptionInput = it },
                label = { Text("What did you buy? / Description") },
                placeholder = { Text("e.g. Tomato vegetables, dinner, clothing materials") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("description_input"),
                singleLine = true
            )
        }

        // Category Selection
        item {
            Text(
                "Select Category Split",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Simple visual chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Let's divide categories into two lines for screen ergonomics
                val row1 = categories.take(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row1.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("chip_$cat")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.drop(3).forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("chip_$cat")
                            )
                        }
                    }
                }
            }
        }

        // Date Picker
        item {
            OutlinedTextField(
                value = activeDate,
                onValueChange = { activeDate = it },
                label = { Text("Expense Date (YYYY-MM-DD)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("date_input"),
                singleLine = true
            )
        }

        // Save Button
        item {
            Button(
                onClick = {
                    val amount = amountInput.toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        Toast.makeText(context, "Please enter a valid amount!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (descriptionInput.isBlank()) {
                        Toast.makeText(context, "Description is required!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    viewModel.addExpense(amount, selectedCategory, descriptionInput, activeDate)
                    // Reset fields
                    amountInput = ""
                    descriptionInput = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_expense_button")
            ) {
                Text("Add Transaction", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }

    // Modal Input Text Overlay for Emulator Support
    if (showManualTextVoiceOverlay) {
        AlertDialog(
            onDismissRequest = { showManualTextVoiceOverlay = false },
            title = { Text("Type voice prompt to parse") },
            text = {
                Column {
                    Text(
                        text = "Because speech audio might not be supported in web browser streaming emulators, type what you would say out loud directly to simulate spoken audio parser:",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = typedVoiceInputText,
                        onValueChange = { typedVoiceInputText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        placeholder = { Text("e.g. Spent 700 rupees on medicines for injury") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showManualTextVoiceOverlay = false
                        viewModel.parseVoiceAndSaveExpense(typedVoiceInputText, activeDate)
                    }
                ) {
                    Text("Parse with Gemini")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualTextVoiceOverlay = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/* ==========================================
   3. BUDGET SETTING & DETAIL SCREEN
   ========================================= */
@Composable
fun BudgetScreen(viewModel: BudgetViewModel) {
    val context = LocalContext.current
    val budgetAmount by viewModel.currentMonthBudgetAmount.collectAsState()
    val monthlyExpenses by viewModel.monthlyExpenses.collectAsState()
    val currentMonthKey by viewModel.currentMonthKey.collectAsState()

    var editingBudget by remember { mutableStateOf("") }
    var isEditing by remember { mutableStateOf(false) }

    // Segment limits
    val personalLimit = budgetAmount * 0.20
    val savingsLimit = budgetAmount * 0.70
    val emergencyLimit = budgetAmount * 0.10

    // Gather actual spending grouped by category type
    val totalsByCategory = monthlyExpenses.groupBy { it.category }
        .mapValues { (_, items) -> items.sumOf { it.amount } }

    val personalSpent = totalsByCategory["Personal Needs"] ?: 0.0
    val savingsSpent = totalsByCategory["Savings & Investments"] ?: 0.0
    val emergencySpent = totalsByCategory["Emergency"] ?: 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Monthly Budget Limits",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Manage custom spending and view segmented 20% / 70% / 10% progress targets.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Budget Setting Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Configure Month (₹ Indian Currency)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (isEditing) {
                        OutlinedTextField(
                            value = editingBudget,
                            onValueChange = { editingBudget = it },
                            label = { Text("Monthly Budget (e.g. 11000)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("budget_edit_input"),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val newAmt = editingBudget.toDoubleOrNull()
                                    if (newAmt != null && newAmt > 0) {
                                        viewModel.updateBudget(currentMonthKey, newAmt)
                                        isEditing = false
                                    } else {
                                        Toast.makeText(context, "Enter valid limit!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Text("Save limit")
                            }
                            TextButton(onClick = { isEditing = false }) {
                                Text("Cancel")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Target Budget: ${formatInr(budgetAmount)}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("Month Context: $currentMonthKey", fontSize = 12.sp, color = Color.Gray)
                            }
                            Button(onClick = {
                                editingBudget = budgetAmount.toInt().toString()
                                isEditing = true
                            }) {
                                Text("Update")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Concentric Split Target Diagram",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        BudgetSegmentsCircle(
                            personalLimit = personalLimit,
                            personalSpent = personalSpent,
                            savingsLimit = savingsLimit,
                            savingsSpent = savingsSpent,
                            emergencyLimit = emergencyLimit,
                            emergencySpent = emergencySpent
                        )
                        
                        Spacer(modifier = Modifier.width(20.dp))
                        
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(PersonalColor))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Personal (20%)", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(SavingsColor))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Savings (70%)", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(EmergencyColor))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Emergency (10%)", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Segregated Target Allowances",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Segmentation Block 1 - Personal Needs
        item {
            BudgetTrackerCard(
                title = "Personal Needs (20%)",
                limit = personalLimit,
                spent = personalSpent,
                themeColor = PersonalColor,
                description = "Daily small personal treats, subscriptions, items and general needs."
            )
        }

        // Segmentation Block 2 - Savings & Investments
        item {
            BudgetTrackerCard(
                title = "Savings & Investments (70%)",
                limit = savingsLimit,
                spent = savingsSpent,
                themeColor = SavingsColor,
                description = "Funds kept back, mutual investment products, stocks, or gold standard safety."
            )
        }

        // Segmentation Block 3 - Emergency Pool
        item {
            BudgetTrackerCard(
                title = "Emergency Pool (10%)",
                limit = emergencyLimit,
                spent = emergencySpent,
                themeColor = EmergencyColor,
                description = "Reserved exclusively for medical wellness, injury diagnostics, accidents, or illness."
            )
        }

        // Reset Device/Database Records Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("config_reset_card"),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Content Icon",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Reset Database Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Wipe all expense lists, custom monthly budgets, and clear conversational AI memories to start a completely fresh budget journal.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            viewModel.resetAllData()
                            Toast.makeText(context, "Database cleared!", Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("reset_data_btn")
                    ) {
                        Text("Reset All Data & Start Fresh", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun BudgetTrackerCard(
    title: String,
    limit: Double,
    spent: Double,
    themeColor: Color,
    description: String
) {
    val overSpent = spent > limit
    val progress = (spent / limit).toFloat().coerceIn(0f, 1f)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(themeColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Text(
                    text = if (overSpent) "ALERT! Overflow" else "On Track",
                    color = if (overSpent) Color.Red else Color(0xFF2E7D32),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (overSpent) Color.Red.copy(alpha = 0.1f) else Color.Green.copy(alpha = 0.1f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(description, fontSize = 12.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Spent: ${formatInr(spent)}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("Target: ${formatInr(limit)}", fontSize = 13.sp, color = Color.DarkGray)
            }

            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (overSpent) Color.Red else themeColor,
                trackColor = Color.LightGray.copy(alpha = 0.3f)
            )
        }
    }
}

/* ==========================================
   4. TALKING ADVISOR Screen
   ========================================= */
@Composable
fun AiScreen(viewModel: BudgetViewModel) {
    val chatHistory by viewModel.chatHistory.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()
    
    var textMessageInput by remember { mutableStateOf("") }
    
    val quickQuestions = listOf(
        "Am I spending too much?",
        "Where did my money go?",
        "How is my emergency budget?",
        "Give me budget saving advice"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Voice status indicator card
        val isSpeaking by viewModel.isAiSpeaking.collectAsState()
        AnimatedVisibility(
            visible = isSpeaking,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        "Voice guidance playing out-loud...",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { viewModel.stopSpeak() },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                    ) {
                        Text("Stop Audio", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Chat logs bubble list
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                reverseLayout = false,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chatHistory) { (msg, isUser) ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            if (!isUser) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Face,
                                        contentDescription = "Finly AI Avatar",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            Card(
                                modifier = Modifier
                                    .widthIn(max = 280.dp)
                                    .testTag(if (isUser) "user_chat_bubble" else "ai_chat_bubble"),
                                shape = RoundedCornerShape(
                                    topStart = 14.dp,
                                    topEnd = 14.dp,
                                    bottomStart = if (isUser) 14.dp else 2.dp,
                                    bottomEnd = if (isUser) 2.dp else 14.dp
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUser) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = msg,
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    )
                                    if (!isUser) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "🔊 Speak this out loud",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clickable { viewModel.speakOut(msg) }
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isAiLoading) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Finly is analyzing your 2026 logs...", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }

        // Suggestions Box
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "FAQ Suggestions",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = Color.Gray
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val suggestionsToUse = quickQuestions.take(2)
            suggestionsToUse.forEach { s ->
                SuggestionChip(
                    onClick = { viewModel.sendChatMessage(s) },
                    label = { Text(s, fontSize = 11.sp) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val suggestionsToUse = quickQuestions.drop(2)
            suggestionsToUse.forEach { s ->
                SuggestionChip(
                    onClick = { viewModel.sendChatMessage(s) },
                    label = { Text(s, fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Message input bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textMessageInput,
                onValueChange = { textMessageInput = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_message_text_input"),
                placeholder = { Text("Ask about budgets/food spending...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable {
                        if (textMessageInput.isNotBlank()) {
                            viewModel.sendChatMessage(textMessageInput)
                            textMessageInput = ""
                        }
                    }
                    .testTag("send_ai_message_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send text",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
