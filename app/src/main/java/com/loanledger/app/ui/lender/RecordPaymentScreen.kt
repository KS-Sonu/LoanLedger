package com.loanledger.app.ui.lender

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.PaymentUiState
import com.loanledger.app.viewmodel.RecordPaymentViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentScreen(
    navController: NavController,
    loanId: String?,
    viewModel: RecordPaymentViewModel = viewModel()
) {
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    // Validation Dialog States
    var showErrorDialog by remember { mutableStateOf(false) }
    var showWarningDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var warningMessage by remember { mutableStateOf("") }

    LaunchedEffect(loanId) {
        loanId?.let { viewModel.loadLoanDetails(it) }
    }

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Record Payment", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold, fontSize = 22.sp) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ActionBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardSurface)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Payment Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)

                    OutlinedTextField(
                        value = viewModel.amount,
                        onValueChange = { viewModel.amount = it },
                        label = { Text("Amount Received") },
                        prefix = { Text("₹ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    OutlinedTextField(
                        value = dateFormatter.format(Date(viewModel.paymentDate)),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Payment Date") },
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Default.CalendarToday, contentDescription = "Select Date", tint = ActionBlue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Payment Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Cash", "UPI", "Bank", "Cheque").forEach { mode ->
                            val isSelected = viewModel.paymentMode.startsWith(mode)
                            FilterChip(
                                selected = isSelected,
                                onClick = { 
                                    viewModel.paymentMode = if (mode == "Bank") "Bank Transfer" else mode 
                                    viewModel.referenceNumber = ""
                                    viewModel.chequeNumber = ""
                                },
                                label = { Text(mode, fontSize = 12.sp, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ActionBlue,
                                    selectedLabelColor = Color.White
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                        }
                    }

                    when (viewModel.paymentMode) {
                        "UPI" -> {
                            OutlinedTextField(
                                value = viewModel.referenceNumber,
                                onValueChange = { viewModel.referenceNumber = it },
                                label = { Text("UPI Transaction ID (Optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                            )
                            if (viewModel.referenceNumber.isBlank()) {
                                Text("Consider adding UPI reference ID for better proof", color = WarningOrange, fontSize = 11.sp)
                            }
                        }
                        "Bank Transfer" -> {
                            OutlinedTextField(
                                value = viewModel.referenceNumber,
                                onValueChange = { viewModel.referenceNumber = it },
                                label = { Text("Transaction Reference Number") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                            )
                            if (viewModel.referenceNumber.isBlank()) {
                                Text("Consider adding reference number", color = WarningOrange, fontSize = 11.sp)
                            }
                        }
                        "Cheque" -> {
                            OutlinedTextField(
                                value = viewModel.chequeNumber,
                                onValueChange = { viewModel.chequeNumber = it },
                                label = { Text("Cheque Number") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                            )
                            if (viewModel.chequeNumber.isBlank()) {
                                Text("Consider adding cheque number", color = WarningOrange, fontSize = 11.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = viewModel.notes,
                        onValueChange = { viewModel.notes = it },
                        label = { Text("Notes (Optional)") },
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = { 
                    val enteredAmount = viewModel.amount.toDoubleOrNull() ?: 0.0
                    if (enteredAmount > viewModel.remainingBalance + 1.0) {
                        errorMessage = "Payment amount ${AmountFormatter.formatIndianCurrency(enteredAmount)} exceeds remaining balance ${AmountFormatter.formatIndianCurrency(viewModel.remainingBalance)}. Please enter correct amount."
                        showErrorDialog = true
                    } else if (viewModel.monthlyEmi > 0 && enteredAmount > (viewModel.monthlyEmi * 2.1)) {
                        val emiCount = (enteredAmount / viewModel.monthlyEmi).toInt()
                        warningMessage = "You are recording ${AmountFormatter.formatIndianCurrency(enteredAmount)} which covers $emiCount EMIs. Are you sure?"
                        showWarningDialog = true
                    } else {
                        loanId?.let { id -> viewModel.savePayment(id) }
                    }
                },
                enabled = viewModel.amount.isNotEmpty() && viewModel.uiState != PaymentUiState.Loading,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = if (viewModel.amount.isNotEmpty()) listOf(ActionBlue, ActionBlueVariant) else listOf(DisabledGrey, DisabledGrey)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (viewModel.uiState is PaymentUiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("SAVE PAYMENT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // --- State-Driven Dialogs ---

    when (val uiState = viewModel.uiState) {
        is PaymentUiState.Success -> {
            DetailedPaymentSuccessDialog(
                amount = uiState.amountPaid,
                affectedSchedules = uiState.affectedSchedules,
                nextSchedule = uiState.nextSchedule,
                onDismiss = {
                    viewModel.resetState()
                    navController.popBackStack()
                }
            )
        }
        is PaymentUiState.Error -> {
            LaunchedEffect(uiState) {
                Toast.makeText(context, uiState.message, Toast.LENGTH_LONG).show()
                viewModel.resetState()
            }
        }
        else -> {}
    }

    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            icon = { Icon(Icons.Default.Error, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(48.dp)) },
            title = { Text("Invalid Amount", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage) },
            confirmButton = {
                Button(onClick = { showErrorDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)) {
                    Text("FIX AMOUNT")
                }
            }
        )
    }

    if (showWarningDialog) {
        AlertDialog(
            onDismissRequest = { showWarningDialog = false },
            icon = { Icon(Icons.Default.Info, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(48.dp)) },
            title = { Text("Large Payment Detected", fontWeight = FontWeight.Bold) },
            text = { Text(warningMessage) },
            confirmButton = {
                Button(
                    onClick = { 
                        showWarningDialog = false
                        loanId?.let { id -> viewModel.savePayment(id) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                ) {
                    Text("CONFIRM")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarningDialog = false }) {
                    Text("CANCEL", color = TextGrey)
                }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = viewModel.paymentDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.paymentDate = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                    showDatePicker = false
                }) { Text("OK", color = ActionBlue, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("CANCEL", color = TextGrey) }
            }
        ) {
            DatePicker(state = datePickerState, colors = DatePickerDefaults.colors(selectedDayContainerColor = ActionBlue, todayContentColor = ActionBlue))
        }
    }
}

@Composable
fun DetailedPaymentSuccessDialog(
    amount: Double,
    affectedSchedules: List<RepaymentScheduleEntity>,
    nextSchedule: RepaymentScheduleEntity?,
    onDismiss: () -> Unit
) {
    val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
    val currentTime = System.currentTimeMillis()
    val recentlyUpdatedSchedules = affectedSchedules.filter { 
        it.paidOn != null && (currentTime - it.paidOn) < 300000
    }
    val isFullyConfirmed = nextSchedule == null && affectedSchedules.all { 
        it.status.lowercase() == "paid" || it.status.lowercase() == "paid_early" 
    }

    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(text = "Payment Recorded!", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = PrimaryDeepNavy)
                    Text(text = "Amount: ${AmountFormatter.formatIndianCurrency(amount)}", color = ActionBlue, fontWeight = FontWeight.SemiBold)
                    
                    HorizontalDivider(Modifier.padding(vertical = 16.dp), color = BackgroundGray)
                    
                    if (recentlyUpdatedSchedules.isNotEmpty()) {
                        Text(text = "EMI UPDATES", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextGrey, modifier = Modifier.align(Alignment.Start))
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        recentlyUpdatedSchedules.forEach { schedule ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val monthName = monthFormat.format(Date(schedule.dueDate))
                                    Text(
                                        text = "EMI Month: $monthName", 
                                        fontWeight = FontWeight.Bold, 
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (schedule.status.lowercase() == "partial" || schedule.status.lowercase() == "awaiting") {
                                        Text(text = "✓ Credited: ${AmountFormatter.formatIndianCurrency(schedule.amountPaid)}", color = SuccessGreen, fontSize = 12.sp)
                                        if (schedule.amountRemaining > 0) {
                                            Text(text = "⏳ Remaining: ${AmountFormatter.formatIndianCurrency(schedule.amountRemaining)}", color = WarningOrange, fontSize = 12.sp)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusBadge(status = schedule.status)
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = BackgroundGray)
                    }
                    
                    if (isFullyConfirmed) {
                        Text(text = "Loan fully paid! 🎉", fontWeight = FontWeight.Bold, color = SuccessGreen, fontSize = 16.sp)
                    } else if (nextSchedule != null) {
                        val nextDueAmount = if (nextSchedule.status.lowercase() == "partial") nextSchedule.amountRemaining else nextSchedule.amountDue
                        val nextDate = SimpleDateFormat("dd MMM").format(Date(nextSchedule.dueDate))
                        
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(text = "Next Payment Due:", fontSize = 12.sp, color = TextGrey)
                            Text(
                                text = "${AmountFormatter.formatIndianCurrency(nextDueAmount)} on $nextDate",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = ErrorRed
                            )
                        }
                    } else {
                        Text(text = "Waiting for borrower confirmation", fontWeight = FontWeight.Bold, color = WarningOrange, fontSize = 14.sp)
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                ) {
                    Text("DONE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
