package com.loanledger.app.ui.borrower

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.google.firebase.auth.FirebaseAuth
import com.loanledger.app.data.local.DisputeEntity
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.PaymentEntity
import com.loanledger.app.data.local.RepaymentScheduleEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.utils.PdfReceiptGenerator
import com.loanledger.app.viewmodel.DebtDetailViewModel
import com.loanledger.app.viewmodel.DisputeCenterViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(
    navController: NavController,
    loanId: String?,
    viewModel: DebtDetailViewModel = viewModel(),
    disputeViewModel: DisputeCenterViewModel = viewModel()
) {
    val context = LocalContext.current
    var showImageDialog by remember { mutableStateOf<String?>(null) }
    
    if (loanId.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Debt details not found", color = TextGrey)
        }
        return
    }

    LaunchedEffect(loanId) {
        viewModel.setLoanId(loanId)
    }

    val loan by viewModel.loan.collectAsState()
    val lenderName by viewModel.lenderName.collectAsState()
    val schedule by viewModel.schedule.collectAsState()
    val payments by viewModel.payments.collectAsState()
    val summary by viewModel.financialSummary.collectAsState()
    val disputes by viewModel.disputes.collectAsState()

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text(lenderName, color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        if (loan == null || summary == null) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ActionBlue)
            }
        } else {
            val (totalRepayable, totalPaid, remaining) = summary!!
            
            LazyColumn(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    val hasOpenDispute = disputes.any { it.status.lowercase() == "open" }
                    val currentStatus = if (hasOpenDispute) "disputed" else loan!!.status
                    DebtSummaryCard(
                        loan = loan!!,
                        currentStatus = currentStatus,
                        totalRepayable = totalRepayable,
                        totalPaid = totalPaid,
                        remaining = remaining,
                        dateFormat = dateFormat
                    )
                }

                item {
                    Text("Repayment Schedule", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                }

                items(schedule.indices.toList()) { index ->
                    DebtScheduleRow(index + 1, schedule[index], dateFormat)
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("My Payments", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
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
                        DebtPaymentRow(payment, dispute, viewModel, lenderName, loan!!, dateFormat, { url -> showImageDialog = url }, { id, resp -> disputeViewModel.submitFollowUpResponse(id, resp, "Borrower") })
                    }
                }
                
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showImageDialog != null) {
        DebtImageDialog(url = showImageDialog!!) {
            showImageDialog = null
        }
    }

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
fun DebtImageDialog(url: String, onDismiss: () -> Unit) {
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
fun DebtSummaryCard(
    loan: LoanEntity,
    currentStatus: String,
    totalRepayable: Double,
    totalPaid: Double,
    remaining: Double,
    dateFormat: SimpleDateFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Loan Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 18.sp)
                StatusBadge(status = currentStatus)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
            DebtDetailRow("Principal", AmountFormatter.formatIndianCurrency(loan.principalAmount))
            DebtDetailRow("Interest", "${loan.interestRate}% (${loan.interestType})")
            DebtDetailRow("Period", "${dateFormat.format(Date(loan.startDate))} - ${dateFormat.format(Date(loan.dueDate))}")
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
            DebtDetailRow("Total Repayable", AmountFormatter.formatIndianCurrency(totalRepayable), isBold = true)
            DebtDetailRow("Total Paid", AmountFormatter.formatIndianCurrency(totalPaid), color = SuccessGreen, isBold = true)
            DebtDetailRow("Remaining Balance", AmountFormatter.formatIndianCurrency(remaining), color = ErrorRed, isBold = true)
        }
    }
}

@Composable
fun DebtDetailRow(label: String, value: String, isBold: Boolean = false, color: Color = Color.Unspecified) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, color = TextGrey, fontSize = 14.sp)
        Text(text = value, color = if (color == Color.Unspecified) PrimaryDeepNavy else color, fontSize = 14.sp, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun DebtScheduleRow(month: Int, item: RepaymentScheduleEntity, dateFormat: SimpleDateFormat) {
    val isPartial = item.status.lowercase() == "partial"
    val isPaid = item.status.lowercase() in listOf("paid", "paid_early")
    val isOverdue = item.status.lowercase() == "overdue"
    val isAwaiting = item.status.lowercase() == "awaiting"

    val circleColor = when {
        isPartial -> WarningOrange
        isPaid -> SuccessGreen
        isAwaiting -> AwaitingYellowDeep
        else -> PrimaryDeepNavy
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (isOverdue) ErrorRedLight else CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(32.dp).background(circleColor, CircleShape), contentAlignment = Alignment.Center) {
                Text(text = month.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = dateFormat.format(Date(item.dueDate)), fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                if (isPartial) {
                    Text(text = "Paid: ${AmountFormatter.formatIndianCurrency(item.amountPaid)}", color = SuccessGreen, fontSize = 12.sp)
                    Text(text = "Remaining: ${AmountFormatter.formatIndianCurrency(item.amountRemaining)}", color = WarningOrange, fontSize = 12.sp)
                } else {
                    Text(text = AmountFormatter.formatIndianCurrency(item.amountDue), color = TextGrey, fontSize = 14.sp)
                }
            }
            StatusBadge(status = item.status)
        }
    }
}

@Composable
fun DebtPaymentRow(
    payment: PaymentEntity, 
    dispute: DisputeEntity?, 
    viewModel: DebtDetailViewModel, 
    lenderName: String,
    loan: LoanEntity,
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
                    Text(text = "Mode: ${payment.paymentMode}", color = TextGrey, fontSize = 13.sp)
                    
                    if (wasInvalidated) {
                        Badge(containerColor = ErrorRed, modifier = Modifier.padding(top = 4.dp)) {
                            Text("Invalidated by Admin", color = Color.White, fontSize = 10.sp)
                        }
                    } else if (!payment.confirmedByBorrower && dispute == null) {
                        Text(text = "Awaiting your confirmation", color = WarningOrange, fontSize = 12.sp, fontStyle = FontStyle.Italic)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { 
                                    viewModel.confirmPayment(payment)
                                    Toast.makeText(context, "Payment confirmed!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("CONFIRM", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { 
                                    viewModel.selectedPaymentForDispute = payment
                                    viewModel.showDisputeDialog = true 
                                },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                border = BorderStroke(1.dp, WarningOrange),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("DISPUTE", fontSize = 11.sp, color = WarningOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else if (payment.confirmedByBorrower) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Confirmed ✓", color = SuccessGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val uri = PdfReceiptGenerator.generatePaymentReceipt(
                                        context, payment, loan, lenderName, loan.borrowerName
                                    )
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
                if (!payment.proofImageUrl.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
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
                            color = if (isPendingInfo) Color(0xFFFFF3E0) else ErrorRedLight,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isPendingInfo) WarningOrange else ErrorRed)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (isPendingInfo) Icons.Default.Info else Icons.Default.Warning, null, tint = if (isPendingInfo) WarningOrange else ErrorRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isPendingInfo) "Admin requested more info" else "You disputed this payment",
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
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Reason: ${dispute.reason}",
                                        color = ErrorRed,
                                        fontSize = 13.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Disputed on ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(dispute.createdAt))}",
                                        color = TextGrey,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
