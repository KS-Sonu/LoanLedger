package com.loanledger.app.ui.admin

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
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.AdminViewModel
import com.loanledger.app.viewmodel.AuthViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboard(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel(),
    viewModel: AdminViewModel = viewModel()
) {
    val stats by viewModel.stats.collectAsState()
    val recentDisputes by viewModel.recentDisputes.collectAsState()
    val platformActivity by viewModel.platformActivity.collectAsState()
    
    var showLogoutDialog by remember { mutableStateOf(false) }
    val dateFormat = SimpleDateFormat("EEEE, dd MMM", Locale.getDefault())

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
                        Text(text = "LoanLedger Admin", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(text = "Admin Panel", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = dateFormat.format(Date()), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                    }
                    Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp).align(Alignment.TopEnd))
                    IconButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = 36.dp)
                    ) { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = Color.White) }
                }
            }

            // 2. Summary Stats Grid (2x2) - Fixed Overlap
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-30).dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminStatCard("TOTAL USERS", stats.totalUsers.toDouble(), PrimaryDeepNavy, Modifier.weight(1f), isCount = true)
                        AdminStatCard("TOTAL LOANS", stats.totalLoans.toDouble(), PrimaryDeepNavy, Modifier.weight(1f), isCount = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminStatCard("TOTAL LENT", stats.totalLent, ActionBlue, Modifier.weight(1f))
                        // 2. Fixed Active Disputes Count (only Open)
                        AdminStatCard("ACTIVE DISPUTES", stats.activeDisputes.toDouble(), ErrorRed, Modifier.weight(1f), isCount = true)
                    }
                }
            }

            // 1. Fix: Action Buttons 2x2 Grid
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-16).dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminActionButton("MANAGE USERS", PrimaryDeepNavy, Modifier.weight(1f)) { 
                            navController.navigate("user_management") 
                        }
                        AdminActionButton("ANALYTICS", PrimaryDeepNavy, Modifier.weight(1f)) { 
                            navController.navigate("analytics") 
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdminActionButton("ALL LOANS", PrimaryDeepNavy, Modifier.weight(1f)) { 
                            navController.navigate("all_loans") 
                        }
                        AdminActionButton(
                            text = "DISPUTE CENTER", 
                            color = if (stats.activeDisputes > 0) ErrorRed else PrimaryDeepNavy,
                            modifier = Modifier.weight(1f)
                        ) { 
                            navController.navigate("dispute_center") 
                        }
                    }
                }
            }

            // 3. Fix: Recent Disputes (Last 5 with correct badges)
            item {
                Text(text = "Recent Disputes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp))
            }

            if (recentDisputes.isEmpty()) {
                item { Text(text = "No disputes recorded", color = TextGrey, modifier = Modifier.padding(horizontal = 16.dp)) }
            } else {
                items(recentDisputes) { dispute ->
                    AdminDisputeItem(dispute, viewModel)
                }
            }

            // 6. Platform Activity
            item {
                Text(text = "Platform Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(horizontal = 16.dp))
            }

            if (platformActivity.isEmpty()) {
                item { Text(text = "No platform activity", color = TextGrey, modifier = Modifier.padding(16.dp)) }
            } else {
                items(platformActivity) { loan ->
                    AdminActivityItem(loan, viewModel)
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log Out?", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy) },
            text = { Text("Are you sure you want to log out from Admin Panel?", color = TextGrey) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        authViewModel.logout { navController.navigate("login") { popUpTo(0) { inclusive = true } } }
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
fun AdminStatCard(title: String, value: Double, color: Color, modifier: Modifier = Modifier, isCount: Boolean = false) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = title, fontSize = 11.sp, color = TextGrey, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isCount) value.toInt().toString() else AmountFormatter.formatIndianAmount(value),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

@Composable
fun AdminActionButton(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Text(text = text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
fun AdminDisputeItem(dispute: DisputeEntity, viewModel: AdminViewModel) {
    var raiserName by remember { mutableStateOf("Loading...") }
    val displayDate = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(dispute.createdAt))
    
    LaunchedEffect(dispute.raisedBy) {
        raiserName = viewModel.getUserName(dispute.raisedBy)
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = raiserName, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 15.sp)
                Text(text = dispute.reason, color = TextGrey, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = "Raised on $displayDate", color = TextGrey, fontSize = 10.sp)
            }
            StatusBadge(status = dispute.status)
        }
    }
}

@Composable
fun AdminActivityItem(loan: LoanEntity, viewModel: AdminViewModel) {
    var lenderName by remember { mutableStateOf("Loading...") }
    LaunchedEffect(loan.lenderId) {
        lenderName = viewModel.getUserName(loan.lenderId)
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "$lenderName ➔ ${loan.borrowerName}", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 14.sp)
                Text(text = AmountFormatter.formatIndianCurrency(loan.principalAmount), color = ActionBlue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            StatusBadge(status = loan.status)
        }
    }
}
