package com.loanledger.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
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
import com.loanledger.app.viewmodel.AllLoansViewModel
import com.loanledger.app.viewmodel.AllLoanUiModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllLoansScreen(
    navController: NavController,
    viewModel: AllLoansViewModel = viewModel()
) {
    val loans by viewModel.loans.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("All Platform Loans", color = Color.White, fontWeight = FontWeight.Bold) },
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
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Search borrower or lender name...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ActionBlue
                )
            )

            // Filters
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val statuses = listOf("All", "Active", "Completed", "Overdue", "Disputed")
                items(statuses) { status ->
                    FilterChip(
                        selected = selectedStatus == status,
                        onClick = { viewModel.onStatusFilterChange(status) },
                        label = { Text(status) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ActionBlue,
                            selectedLabelColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                }
            }

            // Fixed Summary Bar Layout
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Platform Volume", fontSize = 11.sp, color = TextGrey)
                        Text(
                            AmountFormatter.formatIndianAmount(summary.totalAmount),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryDeepNavy
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Loans", fontSize = 11.sp, color = TextGrey)
                        Text(
                            summary.totalLoans.toString(),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryDeepNavy
                        )
                    }
                }
            }

            if (loans.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No loans found matching criteria", color = TextGrey)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loans) { loanModel ->
                        AdminLoanAuditCard(loanModel, dateFormat)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminLoanAuditCard(loanModel: AllLoanUiModel, dateFormat: SimpleDateFormat) {
    val loan = loanModel.loan
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = loanModel.borrowerName, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp)
                StatusBadge(status = loan.status)
            }
            Text(text = "Lender: ${loanModel.lenderName}", color = TextGrey, fontSize = 13.sp)
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Principal", fontSize = 11.sp, color = TextGrey)
                    Text(AmountFormatter.formatIndianCurrency(loan.principalAmount), fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Monthly EMI", fontSize = 11.sp, color = TextGrey)
                    // Simplified EMI calc for audit view
                    Text(AmountFormatter.formatIndianCurrency(loan.principalAmount / loan.durationMonths), fontWeight = FontWeight.Bold, color = ActionBlue)
                }
            }
            
            Spacer(Modifier.height(8.dp))
            Text(text = "Due on: ${dateFormat.format(Date(loan.dueDate))}", fontSize = 12.sp, color = TextGrey)
        }
    }
}
