package com.loanledger.app.ui.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.AnalyticsViewModel
import com.loanledger.app.viewmodel.StatusBreakdown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    navController: NavController,
    viewModel: AnalyticsViewModel = viewModel()
) {
    val summary by viewModel.summary.collectAsState()
    val statusBreakdown by viewModel.statusBreakdown.collectAsState()
    val monthlyActivity by viewModel.monthlyActivity.collectAsState()
    val topLenders by viewModel.topLenders.collectAsState()
    val disputeStats by viewModel.disputeStats.collectAsState()

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Platform Analytics", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Platform Summary Stats
            item {
                Text("Platform Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatStatCard("Total Users", summary.totalUsers.toString(), PrimaryDeepNavy, Modifier.weight(1f))
                        StatStatCard("Total Loans", summary.totalLoans.toString(), PrimaryDeepNavy, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatStatCard("Total Volume", AmountFormatter.formatIndianAmount(summary.platformVolume), ActionBlue, Modifier.weight(1f))
                        StatStatCard("Recovery Rate", "${summary.recoveryRate.toInt()}%", SuccessGreen, Modifier.weight(1f))
                    }
                }
            }

            // 2. Loan Status Breakdown (Horizontal Bar Chart)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Loan Status Breakdown", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                        Spacer(Modifier.height(16.dp))
                        statusBreakdown.forEach { item ->
                            AnalyticsStatusBarRow(item)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }

            // 3. Monthly Activity (Vertical Bar Chart)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Last 6 Months Activity", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                        Spacer(Modifier.height(24.dp))
                        AnalyticsActivityChart(
                            values = monthlyActivity.map { it.count.toFloat() },
                            labels = monthlyActivity.map { it.monthName }
                        )
                    }
                }
            }

            // 4. Top Lenders Leaderboard
            item {
                Text("Top Lenders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        topLenders.forEachIndexed { index, lender ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${index + 1}", fontWeight = FontWeight.Bold, color = ActionBlue, modifier = Modifier.width(30.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(lender.name, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                                    Text("${lender.loanCount} Loans", fontSize = 12.sp, color = TextGrey)
                                }
                                Text(AmountFormatter.formatIndianAmount(lender.totalLent), fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                            }
                            if (index < topLenders.size - 1) HorizontalDivider(color = BackgroundGray)
                        }
                    }
                }
            }

            // 5. Dispute Statistics
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Dispute Statistics", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DisputeStatItem("Total", disputeStats.total.toString(), PrimaryDeepNavy)
                            DisputeStatItem("Open", disputeStats.open.toString(), ErrorRed)
                            DisputeStatItem("Resolved", disputeStats.resolved.toString(), SuccessGreen)
                            DisputeStatItem("Res Rate", "${disputeStats.resolutionRate.toInt()}%", ActionBlue)
                        }
                    }
                }
            }
            
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun StatStatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, fontSize = 11.sp, color = TextGrey)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
fun AnalyticsStatusBarRow(item: StatusBreakdown) {
    val barColor = when (item.status) {
        "Active" -> ActionBlue
        "Completed" -> SuccessGreen
        "Overdue" -> ErrorRed
        "Disputed" -> WarningOrange
        else -> TextGrey
    }

    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(item.status.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextGrey)
            Text("${item.count} (${item.percentage.toInt()}%)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(BackgroundGray, RoundedCornerShape(4.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(item.percentage / 100f)
                    .fillMaxHeight()
                    .background(barColor, RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
fun AnalyticsActivityChart(values: List<Float>, labels: List<String>) {
    val maxValue = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    
    Column {
        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            val barWidth = 35.dp.toPx()
            val spacing = (canvasWidth - (barWidth * values.size)) / (values.size + 1)
            
            values.forEachIndexed { index, value ->
                val x = spacing + (index * (barWidth + spacing))
                val barHeight = (value / maxValue) * (canvasHeight - 20.dp.toPx())
                
                drawRoundRect(
                    color = PrimaryDeepNavy,
                    topLeft = Offset(x, canvasHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            labels.forEach { label ->
                Text(label, fontSize = 10.sp, color = TextGrey, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun DisputeStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = TextGrey)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
