package com.loanledger.app.ui.borrower

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.data.local.PaymentEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.AuthViewModel
import com.loanledger.app.viewmodel.BorrowerDashboardViewModel
import com.loanledger.app.viewmodel.PendingConfirmation
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BorrowerDashboard(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel(),
    viewModel: BorrowerDashboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val userName by viewModel.userName.collectAsState()
    val totalDebt by viewModel.totalDebt.collectAsState(initial = 0.0)
    val overdueAmount by viewModel.overdueAmount.collectAsState(initial = 0.0)
    val nextDue by viewModel.nextDue.collectAsState(initial = null)
    val pendingConfirmations by viewModel.pendingConfirmations.collectAsState(initial = emptyList())
    val recentActivity by viewModel.recentActivity.collectAsState(initial = emptyList())

    var showLogoutDialog by remember { mutableStateOf(false) }

    val dateFormat = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault())
    val dueDateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())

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

            // 2. Summary Cards
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-30).dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BorrowerSummaryCard("Total Debt", totalDebt, PrimaryDeepNavy, Modifier.weight(1f))
                    BorrowerSummaryCard("Next Due", nextDue?.first ?: 0.0, ActionBlue, Modifier.weight(1f), subText = nextDue?.let { dueDateFormat.format(Date(it.second)) })
                    BorrowerSummaryCard("Overdue", overdueAmount, ErrorRed, Modifier.weight(1f))
                }
            }

            // 3. Quick Actions
            item {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-16).dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DashboardActionButton("MY DEBTS", Modifier.weight(1f)) { 
                        navController.navigate("my_debts") 
                    }
                    DashboardActionButton("UPCOMING", Modifier.weight(1f)) { 
                        navController.navigate("upcoming_payments") 
                    }
                }
            }

            // 4. Pending Confirmations Section
            item {
                Text(text = "Pending Confirmations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-8).dp))
            }

            if (pendingConfirmations.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-8).dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface)
                    ) {
                        Text(text = "No pending confirmations", color = TextGrey, fontSize = 14.sp, modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(pendingConfirmations) { confirmation ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-8).dp)) {
                        PendingConfirmationCard(confirmation, viewModel) {
                            navController.navigate("confirm_payment/${confirmation.payment.id}")
                        }
                    }
                }
            }

            // 5. Recent Activity
            item {
                Text(text = "Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp))
            }

            if (recentActivity.isEmpty()) {
                item { Text(text = "No recent payments", color = TextGrey, modifier = Modifier.padding(horizontal = 16.dp)) }
            } else {
                items(recentActivity) { payment ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        ActivityCard(payment) {
                            navController.navigate("debt_detail/${payment.loanId}")
                        }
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

    // Dispute Reason Dialog
    if (viewModel.showDisputeDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showDisputeDialog = false },
            title = { Text("Raise Dispute", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Please provide a reason for disputing this payment record.")
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = viewModel.disputeReason,
                        onValueChange = { viewModel.disputeReason = it },
                        label = { Text("Dispute Reason") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { 
                        viewModel.raiseDispute()
                        Toast.makeText(context, "Dispute raised successfully", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningOrange)
                ) {
                    Text("SUBMIT DISPUTE", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.showDisputeDialog = false }) {
                    Text("CANCEL", color = TextGrey)
                }
            }
        )
    }
}

@Composable
fun BorrowerSummaryCard(title: String, amount: Double, color: Color, modifier: Modifier = Modifier, subText: String? = null) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, fontSize = 11.sp, color = TextGrey, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = AmountFormatter.formatIndianAmount(amount), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
            if (subText != null) {
                Text(text = subText, fontSize = 10.sp, color = TextGrey)
            }
        }
    }
}

@Composable
fun PendingConfirmationCard(confirmation: PendingConfirmation, viewModel: BorrowerDashboardViewModel, onClick: () -> Unit) {
    val payment = confirmation.payment
    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(payment.paymentDate))
    val context = LocalContext.current

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "From: ${confirmation.lenderName}", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp)
                Text(text = AmountFormatter.formatIndianCurrency(payment.amount), fontWeight = FontWeight.ExtraBold, color = ActionBlue, fontSize = 18.sp)
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = dateStr, fontSize = 13.sp, color = TextGrey)
                StatusBadge(status = payment.paymentMode)
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { 
                        viewModel.confirmPayment(payment)
                        Toast.makeText(context, "Payment confirmed successfully", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("CONFIRM", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Button(
                    onClick = { 
                        viewModel.selectedPaymentForDispute = payment
                        viewModel.showDisputeDialog = true 
                    },
                    modifier = Modifier.weight(1f).height(36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WarningOrange),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("DISPUTE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ActivityCard(payment: PaymentEntity, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(text = dateFormat.format(Date(payment.paymentDate)), fontSize = 12.sp, color = TextGrey)
                Text(text = "Payment Confirmed", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 14.sp)
            }
            Text(text = AmountFormatter.formatIndianCurrency(payment.amount), color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
