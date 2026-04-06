package com.loanledger.app.ui.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.DisputeCenterViewModel
import com.loanledger.app.viewmodel.DisputeUiModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputeDetailScreen(
    navController: NavController,
    disputeId: String?,
    viewModel: DisputeCenterViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentUser = FirebaseAuth.getInstance().currentUser
    val currentUid = currentUser?.uid
    val isAdmin = currentUser?.email == "heykssonu@gmail.com"

    // Tell ViewModel which dispute we are viewing
    LaunchedEffect(disputeId) {
        viewModel.setSelectedDispute(disputeId)
    }

    // Collect the UI model reactively
    val uiModel by viewModel.selectedDispute.collectAsState()
    
    var showLenderConfirm by remember { mutableStateOf(false) }
    var showBorrowerConfirm by remember { mutableStateOf(false) }
    var showInfoRequest by remember { mutableStateOf(false) }
    var showResponseDialog by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf("") }
    var responseText by remember { mutableStateOf("") }

    if (uiModel == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ActionBlue)
        }
        return
    }

    val dispute = uiModel!!.dispute
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    // Determine User Role
    val userRole = when {
        isAdmin -> "Admin"
        uiModel!!.loan?.lenderId == currentUid -> "Lender"
        dispute.raisedBy == currentUid -> "Borrower"
        else -> "Viewer"
    }

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Dispute Details", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Lender Side Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("LENDER SIDE", color = ActionBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    val payment = uiModel!!.payment
                    if (payment != null) {
                        DetailItem("Payment Amount", AmountFormatter.formatIndianCurrency(payment.amount), isBold = true)
                        DetailItem("Payment Mode", payment.paymentMode)
                        DetailItem("Reference ID", payment.referenceNumber ?: "Not Provided")
                        DetailItem("Date Recorded", dateFormat.format(Date(payment.paymentDate)))
                        DetailItem("Lender Name", uiModel!!.lenderName)
                    } else {
                        Column {
                            Text("Payment record not available", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("The payment ID is not linked to this dispute. Admin should investigate lender logs.", fontSize = 12.sp, color = TextGrey)
                        }
                    }

                    if (dispute.lenderResponse.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
                        Text("Follow-up Response:", fontSize = 12.sp, color = TextGrey)
                        Text(dispute.lenderResponse, fontSize = 14.sp, color = PrimaryDeepNavy)
                    }
                }
            }

            // 2. Borrower Side Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("BORROWER SIDE", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(text = "Reason for Dispute:", fontSize = 12.sp, color = TextGrey)
                    Text(text = dispute.reason, fontSize = 15.sp, color = PrimaryDeepNavy, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp))
                    DetailItem("Date Raised", dateFormat.format(Date(dispute.createdAt)))
                    DetailItem("Borrower Name", uiModel!!.borrowerName)

                    if (dispute.borrowerResponse.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
                        Text("Follow-up Response:", fontSize = 12.sp, color = TextGrey)
                        Text(dispute.borrowerResponse, fontSize = 14.sp, color = PrimaryDeepNavy)
                    }
                }
            }

            // 3. Loan Context Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("LOAN CONTEXT", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    val loan = uiModel!!.loan
                    if (loan != null) {
                        DetailItem("Loan Principal", AmountFormatter.formatIndianCurrency(loan.principalAmount))
                        DetailItem("Loan Status", loan.status.uppercase(), isBold = true)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons
            if (dispute.status.equals("Open", ignoreCase = true) || dispute.status.equals("pending-info", ignoreCase = true)) {
                if (userRole == "Admin") {
                    Button(
                        onClick = { showLenderConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryDeepNavy),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("SIDE WITH LENDER", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { showBorrowerConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("SIDE WITH BORROWER", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { showInfoRequest = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, WarningOrange),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("REQUEST MORE INFO", color = WarningOrange, fontWeight = FontWeight.Bold)
                    }
                } else if (dispute.status == "pending-info") {
                    Button(
                        onClick = { showResponseDialog = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ActionBlue),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("SUBMIT FOLLOW-UP INFO", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("RESOLVED", fontWeight = FontWeight.Bold, color = SuccessGreen)
                        Text(text = dispute.adminNote ?: "", fontSize = 14.sp, color = PrimaryDeepNavy)
                    }
                }
            }
        }
    }

    // Confirmation Dialogs
    if (showLenderConfirm) {
        AlertDialog(
            onDismissRequest = { showLenderConfirm = false },
            title = { Text("Rule in favor of lender?", fontWeight = FontWeight.Bold) },
            text = { Text("The disputed payment record will remain valid in the system.") },
            confirmButton = {
                Button(onClick = { viewModel.ruleInFavorOfLender(dispute.id); showLenderConfirm = false; navController.popBackStack() }) {
                    Text("CONFIRM")
                }
            },
            dismissButton = { TextButton(onClick = { showLenderConfirm = false }) { Text("CANCEL") } }
        )
    }

    if (showBorrowerConfirm) {
        AlertDialog(
            onDismissRequest = { showBorrowerConfirm = false },
            title = { Text("Rule in favor of borrower?", fontWeight = FontWeight.Bold) },
            text = { Text("The payment record will be invalidated and loan amounts will be reverted.") },
            confirmButton = {
                Button(onClick = { viewModel.ruleInFavorOfBorrower(dispute.id); showBorrowerConfirm = false; navController.popBackStack() }) {
                    Text("CONFIRM")
                }
            },
            dismissButton = { TextButton(onClick = { showBorrowerConfirm = false }) { Text("CANCEL") } }
        )
    }

    if (showInfoRequest) {
        AlertDialog(
            onDismissRequest = { showInfoRequest = false },
            title = { Text("Request More Info", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = infoMessage,
                    onValueChange = { infoMessage = it },
                    label = { Text("Message to parties") },
                    placeholder = { Text("e.g., Please provide bank statement...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { 
                        if (infoMessage.isNotBlank()) {
                            viewModel.requestMoreInfo(dispute.id, infoMessage)
                            showInfoRequest = false
                            navController.popBackStack()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningOrange)
                ) { Text("SEND REQUEST") }
            },
            dismissButton = { TextButton(onClick = { showInfoRequest = false }) { Text("CANCEL") } }
        )
    }

    if (showResponseDialog) {
        AlertDialog(
            onDismissRequest = { showResponseDialog = false },
            title = { Text("Submit Follow-up info", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = responseText,
                    onValueChange = { responseText = it },
                    label = { Text("Your Response") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            },
            confirmButton = {
                Button(
                    onClick = { 
                        if (responseText.isNotBlank()) {
                            viewModel.submitFollowUpResponse(dispute.id, responseText, userRole)
                            showResponseDialog = false
                            Toast.makeText(context, "Response submitted successfully", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                ) { Text("SUBMIT") }
            },
            dismissButton = { TextButton(onClick = { showResponseDialog = false }) { Text("CANCEL") } }
        )
    }
}

@Composable
fun DetailItem(label: String, value: String, isBold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, color = TextGrey, fontSize = 14.sp)
        Text(text = value, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium, color = PrimaryDeepNavy, fontSize = 14.sp)
    }
}
