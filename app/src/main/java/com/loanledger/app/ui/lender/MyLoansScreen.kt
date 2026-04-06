package com.loanledger.app.ui.lender

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.MyLoansViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLoansScreen(navController: NavController, viewModel: MyLoansViewModel = viewModel()) {
    val filteredLoans by viewModel.filteredLoans.collectAsState(initial = emptyList())
    val selectedFilter by viewModel.selectedFilter.collectAsState()

    val uniqueLoans = remember(filteredLoans) {
        filteredLoans.distinctBy { it.id }
    }

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("My Loans", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BackgroundGray)
                    .padding(vertical = 8.dp)
            ) {
                FilterChipRow(selectedFilter, onFilterSelected = { viewModel.selectedFilter.value = it })
            }

            if (uniqueLoans.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No loans yet. Create your first loan.", style = MaterialTheme.typography.bodyLarge, color = TextGrey)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uniqueLoans, key = { it.id }) { loan ->
                        LoanCard(loan = loan, onClick = { navController.navigate("loan_detail/${loan.id}") })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterChipRow(selectedFilter: String, onFilterSelected: (String) -> Unit) {
    val filters = listOf("All", "Active", "Completed", "Overdue", "Disputed")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters) { filter ->
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onFilterSelected(filter) },
                label = { Text(filter) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ActionBlue,
                    selectedLabelColor = Color.White,
                    containerColor = Color.White,
                    labelColor = PrimaryDeepNavy
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedFilter == filter,
                    borderColor = if (selectedFilter == filter) Color.Transparent else ActionBlue.copy(alpha = 0.5f),
                    borderWidth = 1.dp
                ),
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

@Composable
fun LoanCard(loan: LoanEntity, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = loan.borrowerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryDeepNavy
                )
                StatusBadge(status = loan.status)
            }
            
            Text(
                text = AmountFormatter.formatIndianCurrency(loan.principalAmount),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = ActionBlue,
                modifier = Modifier.padding(top = 4.dp)
            )
            
            val emi = if (loan.durationMonths > 0) loan.principalAmount / loan.durationMonths else 0.0
            Text(
                text = "EMI: ${AmountFormatter.formatIndianCurrency(emi)} · Due: ${dateFormat.format(Date(loan.dueDate))}",
                fontSize = 13.sp,
                color = TextGrey,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
