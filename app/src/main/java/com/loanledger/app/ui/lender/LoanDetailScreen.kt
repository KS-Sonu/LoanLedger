package com.loanledger.app.ui.lender

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.SubcomposeAsyncImage
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.PaymentEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.LoanCalculator
import com.loanledger.app.utils.PdfReceiptGenerator
import com.loanledger.app.viewmodel.DisputeCenterViewModel
import com.loanledger.app.viewmodel.LoanDetailViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailScreen(
    navController: NavController,
    loanId: String?,
    viewModel: LoanDetailViewModel = viewModel(),
    disputeViewModel: DisputeCenterViewModel = viewModel()
) {
    val context = LocalContext.current
    var showImageDialog by remember { mutableStateOf<String?>(null) }
    
    if (loanId.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loan not found", color = TextGrey, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    LaunchedEffect(loanId) {
        viewModel.setLoanId(loanId)
    }

    val loan by viewModel.loan.collectAsState()
    val schedule by viewModel.schedule.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val disputes by viewModel.disputes.collectAsState()
    val totalPaid by viewModel.totalPaid.collectAsState()
    val remainingBalance by viewModel.remainingBalance.collectAsState()

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text(loan?.borrowerName ?: "Loan Details", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ActionBlue)
                    }
                },
                actions = {
                    val status = loan?.status?.lowercase() ?: ""
                    if (status == "active" || status == "overdue" || status == "disputed") {
                        IconButton(onClick = { viewModel.showReminderDialog = true }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Reminder", tint = ActionBlue)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardSurface)
            )
        }
    ) { paddingValues ->
        if (loan == null) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ActionBlue)
            }
        } else {
            val l = loan!!
            val interest = if (l.interestType == "Compound") {
                LoanCalculator.calculateCompoundInterest(l.principalAmount, l.interestRate, l.durationMonths)
            } else {
                LoanCalculator.calculateSimpleInterest(l.principalAmount, l.interestRate, l.durationMonths)
            }
            val totalRepayable = l.principalAmount + interest

            LazyColumn(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    val hasOpenDispute = disputes.any { it.status.lowercase() == "open" }
                    val currentStatus = if (hasOpenDispute) "disputed" else l.status
                    
                    val awaitingItems = schedule.filter { it.status.lowercase() == "awaiting" }
                    val awaitingCount = awaitingItems.size
                    val awaitingAmount = awaitingItems.sumOf { it.amountDue }

                    LoanSummaryCard(l, currentStatus, totalRepayable, totalPaid, remainingBalance, dateFormat, awaitingCount, awaitingAmount)
                }

                item {
                    if (l.status.lowercase() == "completed") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                            border = BorderStroke(1.dp, SuccessGreen)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text("Loan Fully Settled", fontWeight = FontWeight.Bold, color = SuccessGreen, fontSize = 16.sp)
                                    Text("All payments completed", fontSize = 13.sp, color = TextGrey)
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { navController.navigate("record_payment/${l.id}") },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(brush = Brush.verticalGradient(colors = listOf(ActionBlue, ActionBlueVariant))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("RECORD PAYMENT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }
                }

                item {
                    Text("Repayment Schedule", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                    if (schedule.isEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.generateMissingSchedule() },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, ActionBlue)
                        ) {
                            Text("GENERATE SCHEDULE", color = ActionBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                items(schedule.indices.toList()) { index ->
                    val item = schedule[index]
                    val isLoanCompleted = l.status.lowercase() == "completed"
                    val displayStatus = if (isLoanCompleted) "paid" else item.status
                    
                    ScheduleRow(
                        month = index + 1, 
                        item = item.copy(status = displayStatus), 
                        dateFormat = dateFormat,
                        isLoanCompleted = isLoanCompleted
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Payment History", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                }

                if (payments.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                            Text("No payments recorded yet.", modifier = Modifier.padding(16.dp), color = TextGrey, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(payments) { payment ->
                        val dispute = disputes.find { it.paymentId == payment.id }
                        PaymentHistoryRow(payment, dispute, l, l.borrowerName, dateFormat, { url -> showImageDialog = url }, { id, resp -> disputeViewModel.submitFollowUpResponse(id, resp, "Lender") })
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showImageDialog != null) {
        FullScreenImageDialog(url = showImageDialog!!) {
            showImageDialog = null
        }
    }

    if (viewModel.showReminderDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.showReminderDialog = false },
            title = { Text("Send Reminder", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold) },
            text = { Text("Select the type of reminder to send to ${loan?.borrowerName}.") },
            confirmButton = {
                TextButton(onClick = { viewModel.sendReminder("Upcoming"); viewModel.showReminderDialog = false }) {
                    Text("UPCOMING", color = ActionBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.sendReminder("Overdue"); viewModel.showReminderDialog = false }) {
                    Text("OVERDUE", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun FullScreenImageDialog(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            val state = rememberTransformableState { zoomChange, offsetChange, _ ->
                scale *= zoomChange
                offset += offsetChange
            }

            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale.coerceIn(1f, 5f),
                        scaleY = scale.coerceIn(1f, 5f),
                        translationX = offset.x,
                        translationY = offset.y
                    )
                    .transformable(state = state),
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                },
                error = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Image could not be loaded", color = Color.White)
                    }
                }
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
fun LoanSummaryCard(
    loan: LoanEntity,
    currentStatus: String,
    totalRepayable: Double,
    totalPaid: Double,
    remaining: Double,
    dateFormat: SimpleDateFormat,
    awaitingCount: Int = 0,
    awaitingAmount: Double = 0.0
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Loan Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                StatusBadge(status = currentStatus)
            }
            Spacer(modifier = Modifier.height(12.dp))
            DetailRow("Borrower", loan.borrowerName)
            DetailRow("Principal", AmountFormatter.formatIndianCurrency(loan.principalAmount))
            DetailRow("Interest", "${loan.interestRate}% (${loan.interestType})")
            DetailRow("Start Date", dateFormat.format(Date(loan.startDate)))
            DetailRow("Due Date", dateFormat.format(Date(loan.dueDate)))
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
            DetailRow("Total Repayable", AmountFormatter.formatIndianCurrency(totalRepayable), isBold = true)
            DetailRow("Total Paid", AmountFormatter.formatIndianCurrency(totalPaid), color = SuccessGreen, isBold = true)
            
            if (awaitingCount > 0 && loan.status.lowercase() != "completed") {
                Text(
                    text = "⏳ $awaitingCount payment(s) awaiting borrower confirmation (${AmountFormatter.formatIndianCurrency(awaitingAmount)})",
                    color = WarningOrange,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            DetailRow("Remaining", AmountFormatter.formatIndianCurrency(remaining), color = ErrorRed, isBold = true)
        }
    }
}

@Composable
fun DetailRow(label: String, value: String, isBold: Boolean = false, color: Color = Color.Unspecified) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextGrey, fontSize = 15.sp)
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
            color = if (color == Color.Unspecified) PrimaryDeepNavy else color
        )
    }
}

@Composable
fun ScheduleRow(
    month: Int, 
    item: RepaymentScheduleEntity, 
    dateFormat: SimpleDateFormat,
    isLoanCompleted: Boolean = false
) {
    val isPartial = item.status.lowercase() == "partial"
    val isPaid = item.status.lowercase() in listOf("paid", "paid_early")
    val isOverdue = item.status.lowercase() == "overdue"
    val isAwaiting = item.status.lowercase() == "awaiting"

    val circleColor = when {
        isLoanCompleted -> SuccessGreen
        isPartial -> WarningOrange
        isPaid -> SuccessGreen
        isAwaiting -> AwaitingYellowDeep
        else -> PrimaryDeepNavy
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isOverdue && !isLoanCompleted) ErrorRedLight else CardSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(32.dp).background(circleColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = month.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = dateFormat.format(Date(item.dueDate)), fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                Text(text = AmountFormatter.formatIndianCurrency(item.amountDue), color = TextGrey, fontSize = 14.sp)
                
                if (isPartial && !isLoanCompleted) {
                    Text(
                        text = "✓ Paid so far: ${AmountFormatter.formatIndianCurrency(item.amountPaid)}",
                        color = SuccessGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "⏳ Still needed: ${AmountFormatter.formatIndianCurrency(item.amountRemaining)}",
                        color = WarningOrange,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            StatusBadge(status = item.status)
        }
    }
}

@Composable
fun PaymentHistoryRow(
    payment: PaymentEntity, 
    dispute: DisputeEntity?, 
    loan: LoanEntity,
    borrowerName: String,
    dateFormat: SimpleDateFormat,
    onViewProof: (String) -> Unit,
    onSubmitResponse: (String, String) -> Unit
) {
    val context = LocalContext.current
    var responseText by remember { mutableStateOf("") }
    
    val wasInvalidated = !payment.confirmedByLender && !payment.confirmedByBorrower && 
        dispute != null && dispute.status.lowercase() == "admin-resolved" && 
        dispute.adminNote?.contains("favor of borrower", ignoreCase = true) == true

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = dateFormat.format(Date(payment.paymentDate)), fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                    Text(text = "Mode: ${payment.paymentMode}", color = TextGrey, fontSize = 14.sp)
                    
                    if (wasInvalidated) {
                        Badge(containerColor = ErrorRed, modifier = Modifier.padding(top = 4.dp)) {
                            Text("Invalidated by Admin", color = Color.White, fontSize = 10.sp)
                        }
                    } else if (!payment.confirmedByBorrower) {
                        Text(text = "Awaiting confirmation", color = WarningOrange, fontSize = 12.sp, fontStyle = FontStyle.Italic)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Confirmed", color = SuccessGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val uri = PdfReceiptGenerator.generatePaymentReceipt(context, payment, loan, "Lender", borrowerName)
                                    if (uri != null) {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Receipt"))
                                    }
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Share, "Share", tint = ActionBlue, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Text(text = AmountFormatter.formatIndianCurrency(payment.amount), fontWeight = FontWeight.ExtraBold, color = if (wasInvalidated) TextGrey else ActionBlue, fontSize = 18.sp)
            }

            if (wasInvalidated) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "This payment was invalidated. Lender should re-record correct amount.",
                    color = TextGrey,
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic
                )
            } else {
                // Proof display logic
                Spacer(Modifier.height(8.dp))
                if (payment.paymentMode == "UPI" && !payment.proofImageUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onViewProof(payment.proofImageUrl!!) },
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        border = BorderStroke(1.dp, ActionBlue),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text("View Screenshot", fontSize = 11.sp, color = ActionBlue)
                    }
                }

                if (dispute != null) {
                    val isPendingInfo = dispute.status.equals("pending-info", ignoreCase = true)
                    val isOpen = dispute.status.lowercase() == "open"
                    
                    if (isPendingInfo || isOpen) {
                        Surface(
                            color = if (isPendingInfo) Color(0xFFFFF3E0) else Color(0xFFFFEBEE),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isPendingInfo) WarningOrange else ErrorRed)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (isPendingInfo) Icons.Default.Info else Icons.Default.Warning, contentDescription = null, tint = if (isPendingInfo) WarningOrange else ErrorRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isPendingInfo) "Admin requested more info" else "Borrower disputed this payment",
                                        color = if (isPendingInfo) WarningOrange else ErrorRed,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (isPendingInfo) {
                                    Text(text = dispute.adminNote ?: "", fontSize = 13.sp, color = PrimaryDeepNavy, modifier = Modifier.padding(top = 4.dp))
                                    
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = responseText,
                                        onValueChange = { responseText = it },
                                        label = { Text("Add your response...") },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = { 
                                            if (responseText.isNotBlank()) {
                                                onSubmitResponse(dispute.id, responseText)
                                                Toast.makeText(context, "Response submitted", Toast.LENGTH_SHORT).show()
                                                responseText = ""
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.End),
                                        colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                                    ) {
                                        Text("SUBMIT", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(text = "Reason: ${dispute.reason}", color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
