package com.loanledger.app.ui.borrower

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.DebtUiModel
import com.loanledger.app.viewmodel.MyDebtsViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyDebtsScreen(navController: NavController, viewModel: MyDebtsViewModel = viewModel()) {
    val debts by viewModel.filteredDebts.collectAsState(initial = emptyList())
    val selectedFilter by viewModel.selectedFilter.collectAsState()

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("My Debts", color = Color.White, fontWeight = FontWeight.Bold) },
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
            // Filter Chips
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                DebtFilterChips(selectedFilter) { viewModel.selectedFilter.value = it }
            }

            if (debts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No debts found", color = TextGrey, style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(debts) { debt ->
                        DebtCard(debt) {
                            navController.navigate("debt_detail/${debt.loan.id}")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtFilterChips(selectedFilter: String, onFilterSelected: (String) -> Unit) {
    val filters = listOf("All", "Active", "Completed", "Overdue", "Disputed")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                shape = RoundedCornerShape(20.dp),
                border = FilterChipDefaults.filterChipBorder(
                    borderColor = if (selectedFilter == filter) Color.Transparent else PrimaryDeepNavy.copy(alpha = 0.3f),
                    enabled = true,
                    selected = selectedFilter == filter
                )
            )
        }
    }
}

@Composable
fun DebtCard(debt: DebtUiModel, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    val isCompleted = debt.loan.status.lowercase() == "completed"
    
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "From ${debt.lenderName}", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp)
                // 3. Rename status badge for borrower side
                StatusBadge(status = if (isCompleted) "Fully Paid ✓" else debt.loan.status)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = AmountFormatter.formatIndianCurrency(debt.loan.principalAmount),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = PrimaryDeepNavy
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            val dueDateText = debt.nextDueDate?.let { dateFormat.format(Date(it)) } ?: "--"
            Text(
                text = if (isCompleted) "Repayment completed on ${dateFormat.format(Date(debt.loan.dueDate))}" 
                       else "EMI: ${AmountFormatter.formatIndianCurrency(debt.monthlyEmi)} · Due: $dueDateText",
                color = TextGrey,
                fontSize = 13.sp
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // 1 & 2. Fix progress calculation and display for completed loans
            val progress = if (isCompleted) 1f else if (debt.totalRepayable > 0) (debt.totalPaid / debt.totalRepayable).toFloat() else 0f
            
            Column {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = if (isCompleted) SuccessGreen else ActionBlue,
                    trackColor = BackgroundGray,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (isCompleted) "Fully Paid ✓" else "Paid: ${AmountFormatter.formatIndianAmount(debt.totalPaid)}", 
                        fontSize = 11.sp, 
                        color = if (isCompleted) SuccessGreen else TextGrey,
                        fontWeight = if (isCompleted) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(
                        text = if (isCompleted) "100%" else "${(progress * 100).toInt()}%", 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold, 
                        color = if (isCompleted) SuccessGreen else ActionBlue
                    )
                }
            }
        }
    }
}
