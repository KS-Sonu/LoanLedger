package com.loanledger.app.ui.lender

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.AuthViewModel
import com.loanledger.app.viewmodel.LenderViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LenderDashboard(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel(),
    lenderViewModel: LenderViewModel = viewModel()
) {
    val userName by lenderViewModel.userName.collectAsState()
    val accountStatus by lenderViewModel.accountStatus.collectAsState()
    val totalLent by lenderViewModel.totalLent.collectAsState(initial = 0.0)
    val totalRecovered by lenderViewModel.totalRecovered.collectAsState(initial = 0.0)
    val totalPending by lenderViewModel.totalPending.collectAsState(initial = 0.0)
    val recentLoans by lenderViewModel.recentLoans.collectAsState(initial = emptyList())
    val upcomingPayments by lenderViewModel.upcomingPayments.collectAsState(initial = emptyList())
    val activeDisputes by lenderViewModel.activeDisputes.collectAsState(initial = emptyList())

    var showLogoutDialog by remember { mutableStateOf(false) }

    val dateFormat = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault())

    LaunchedEffect(Unit) {
        lenderViewModel.fetchCurrentUserName()
        lenderViewModel.startRealtimeSync()
    }

    Scaffold(
        containerColor = BackgroundGray
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(PrimaryDeepNavy)
                        .padding(24.dp)
                ) {
                    Column(modifier = Modifier.align(Alignment.TopStart)) {
                        Text(text = "LoanLedger", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(text = "Welcome back,\n$userName!", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = dateFormat.format(Date()), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                    }
                    Icon(imageVector = Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp).align(Alignment.TopEnd))
                    IconButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = 36.dp)
                    ) { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = Color.White) }
                }
            }

            // 2. Overlapping Summary Cards
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-30).dp), horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryCard("Total Lent", totalLent, PrimaryDeepNavy, Modifier.weight(1f))
                    SummaryCard("Recovered", totalRecovered, SuccessGreen, Modifier.weight(1f))
                    SummaryCard("Pending", totalPending, ErrorRed, Modifier.weight(1f))
                }
            }

            // 3. NEW: Account Suspension Banner
            if (accountStatus == "suspended") {
                item {
                    Card(
                        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().offset(y = (-20).dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                        border = BorderStroke(1.dp, ErrorRed)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, null, tint = ErrorRed, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Your account is suspended. You cannot create new loans. Contact admin for help.",
                                color = Color(0xFFC62828),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 4. Dispute Alert Banner
            if (activeDisputes.isNotEmpty()) {
                item {
                    DisputeAlertBanner(activeDisputes) {
                        navController.navigate("my_loans")
                    }
                }
            }

            // 5. Quick Actions
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = if (activeDisputes.isNotEmpty() || accountStatus == "suspended") 0.dp else (-16).dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Hide CREATE button if suspended
                    if (accountStatus != "suspended") {
                        DashboardActionButton("CREATE NEW LOAN", Modifier.weight(1f)) { 
                            navController.navigate("create_loan") 
                        }
                    }
                    DashboardActionButton("MY LOANS", if (accountStatus == "suspended") Modifier.fillMaxWidth() else Modifier.weight(1f)) { 
                        navController.navigate("my_loans") 
                    }
                }
            }

            // 6. Upcoming Payments Section
            if (upcomingPayments.isNotEmpty()) {
                item {
                    Text(text = "Upcoming Payments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp))
                }
                items(upcomingPayments) { (loan, schedule) ->
                    UpcomingPaymentCard(loan, schedule) { navController.navigate("loan_detail/${loan.id}") }
                }
            }

            // 7. Recent Activity
            item {
                Text(text = "Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp))
            }

            if (recentLoans.isEmpty()) {
                item { Text(text = "No recent activity", color = TextGrey, modifier = Modifier.padding(16.dp)) }
            } else {
                items(recentLoans) { loan ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LoanActivityItem(loan) { navController.navigate("loan_detail/${loan.id}") }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log Out?", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy) },
            text = { Text("Are you sure you want to log out?", color = TextGrey) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        authViewModel.logout {
                            navController.navigate("login") { popUpTo(0) { inclusive = true } }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("LOG OUT", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutDialog = false },
                    border = BorderStroke(1.dp, PrimaryDeepNavy),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("CANCEL", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold) }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }
}

@Composable
fun DisputeAlertBanner(disputes: List<DisputeEntity>, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().offset(y = (-20).dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.2f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.width(4.dp).height(40.dp).background(ErrorRed, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = "${disputes.size} Payment Dispute(s) Need Your Attention", color = Color(0xFFC62828), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                disputes.take(2).forEach { dispute ->
                    Text(
                        text = "• ${dispute.reason} — ${SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(dispute.createdAt))}",
                        color = TextGrey,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 26.dp, top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun UpcomingPaymentCard(loan: LoanEntity, schedule: RepaymentScheduleEntity, onClick: () -> Unit) {
    val today = System.currentTimeMillis()
    val daysDiff = TimeUnit.MILLISECONDS.toDays(schedule.dueDate - today)
    val isOverdue = schedule.dueDate < today
    val isPartial = schedule.status.lowercase() == "partial"
    
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = loan.borrowerName, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp)
                val dateText = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(schedule.dueDate))
                Text(
                    text = if (isOverdue) "Overdue" else dateText,
                    color = when {
                        isOverdue -> ErrorRed
                        daysDiff <= 7 -> WarningOrange
                        else -> TextGrey
                    },
                    fontSize = 13.sp,
                    fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPartial) {
                    Surface(color = WarningOrangeLight, shape = RoundedCornerShape(4.dp), modifier = Modifier.padding(end = 8.dp)) {
                        Text(text = "Partial", color = WarningOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
                val amount = if (isPartial) schedule.amountRemaining else schedule.amountDue
                Text(text = AmountFormatter.formatIndianCurrency(amount), color = ActionBlue, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun SummaryCard(title: String, amount: Double, amountColor: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, fontSize = 12.sp, color = TextGrey, fontWeight = FontWeight.Medium, maxLines = 1)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = AmountFormatter.formatIndianAmount(amount), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = amountColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DashboardActionButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(brush = Brush.verticalGradient(colors = listOf(ActionBlue, ActionBlueVariant))), contentAlignment = Alignment.Center) {
            Text(text = text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
fun LoanActivityItem(loan: LoanEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = loan.borrowerName, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = AmountFormatter.formatIndianCurrency(loan.principalAmount), style = MaterialTheme.typography.bodyMedium, color = TextGrey)
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(loan.status)
        }
    }
}
