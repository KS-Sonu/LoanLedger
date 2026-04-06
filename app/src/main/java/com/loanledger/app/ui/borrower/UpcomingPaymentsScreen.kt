package com.loanledger.app.ui.borrower

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.UpcomingPaymentUiModel
import com.loanledger.app.viewmodel.UpcomingPaymentsViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpcomingPaymentsScreen(
    navController: NavController,
    viewModel: UpcomingPaymentsViewModel = viewModel()
) {
    val groupedPayments by viewModel.upcomingPayments.collectAsState()
    val summary by viewModel.summary.collectAsState()

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Upcoming Payments", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            // Summary Banner
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Total Outstanding", fontSize = 12.sp, color = TextGrey)
                        Text(
                            text = AmountFormatter.formatIndianCurrency(summary.totalOutstanding),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = ErrorRed
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        summary.nextDueDays?.let { days ->
                            Text("Next Due In", fontSize = 12.sp, color = TextGrey)
                            Text(
                                text = if (days < 0) "Overdue" else "$days days",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (days < 0) ErrorRed else if (days <= 7) WarningOrange else ActionBlue
                            )
                        }
                    }
                }
            }

            if (groupedPayments.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No upcoming payments — all clear! 🎉", color = SuccessGreen, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    groupedPayments.forEach { (month, payments) ->
                        item {
                            Text(
                                text = month,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextGrey,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                        items(payments) { payment ->
                            UpcomingPaymentRow(payment) {
                                navController.navigate("debt_detail/${payment.schedule.loanId}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpcomingPaymentRow(item: UpcomingPaymentUiModel, onClick: () -> Unit) {
    val today = Calendar.getInstance().apply { 
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    
    val diff = item.schedule.dueDate - today
    val days = diff / (24 * 60 * 60 * 1000)
    
    val backgroundColor = when {
        days < 0 -> ErrorRedLight
        days == 0L -> Color(0xFFFFF1F0) // Slight red tint for today
        days <= 7 -> WarningOrangeLight
        else -> CardSurface
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Lender: ${item.lenderName}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDeepNavy)
                Text(text = "Loan Principal: ${AmountFormatter.formatIndianAmount(item.principal)}", fontSize = 11.sp, color = TextGrey)
            }
            
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                val dayFormat = SimpleDateFormat("dd", Locale.getDefault())
                val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
                Text(text = dayFormat.format(Date(item.schedule.dueDate)), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = PrimaryDeepNavy)
                Text(text = monthFormat.format(Date(item.schedule.dueDate)).uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextGrey)
            }

            Column(horizontalAlignment = Alignment.End) {
                val amount = if (item.schedule.status.lowercase() == "partial") item.schedule.amountRemaining else item.schedule.amountDue
                Text(text = AmountFormatter.formatIndianCurrency(amount), fontWeight = FontWeight.Bold, color = ActionBlue, fontSize = 16.sp)
                
                when {
                    days < 0 -> Badge(containerColor = ErrorRed) { Text("OVERDUE", color = Color.White, fontSize = 9.sp) }
                    days == 0L -> Badge(containerColor = ErrorRed) { Text("DUE TODAY", color = Color.White, fontSize = 9.sp) }
                    days <= 7 -> Badge(containerColor = WarningOrange) { Text("DUE SOON", color = Color.White, fontSize = 9.sp) }
                    else -> StatusBadge(status = item.schedule.status)
                }
            }
        }
    }
}
