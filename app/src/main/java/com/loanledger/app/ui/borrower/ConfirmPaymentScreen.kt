package com.loanledger.app.ui.borrower

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.BorrowerDashboardViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmPaymentScreen(
    navController: NavController,
    paymentId: String?,
    viewModel: BorrowerDashboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val pendingConfirmations by viewModel.pendingConfirmations.collectAsState(initial = emptyList())
    
    val confirmation = pendingConfirmations.find { it.payment.id == paymentId }
    val payment = confirmation?.payment
    val lenderName = confirmation?.lenderName ?: "Lender"

    if (payment == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Payment record not found or already confirmed.", color = TextGrey)
        }
        return
    }

    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Confirm Payment", color = Color.White, fontWeight = FontWeight.Bold) },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = ActionBlue,
                modifier = Modifier.size(80.dp).padding(vertical = 16.dp)
            )

            Text(
                text = "Verify Payment Details",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryDeepNavy
            )
            
            Text(
                text = "Please confirm if you have made this payment to $lenderName.",
                fontSize = 14.sp,
                color = TextGrey,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailItem("Lender", lenderName)
                    DetailItem("Amount Paid", AmountFormatter.formatIndianCurrency(payment.amount), isBold = true, color = ActionBlue)
                    DetailItem("Date", dateFormat.format(Date(payment.paymentDate)))
                    DetailItem("Mode", payment.paymentMode)
                    
                    if (!payment.referenceNumber.isNullOrEmpty()) {
                        DetailItem("Ref Number", payment.referenceNumber)
                    }
                    
                    if (!payment.notes.isNullOrEmpty()) {
                        HorizontalDivider(color = BackgroundGray, thickness = 1.dp)
                        Text("Lender Notes:", fontSize = 12.sp, color = TextGrey)
                        Text(payment.notes, fontSize = 14.sp, color = PrimaryDeepNavy)
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.confirmPayment(payment)
                        Toast.makeText(context, "Payment confirmed!", Toast.LENGTH_SHORT).show()
                        navController.popBackStack()
                    },
                    modifier = Modifier.weight(1f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("CONFIRM", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                OutlinedButton(
                    onClick = {
                        viewModel.selectedPaymentForDispute = payment
                        viewModel.showDisputeDialog = true
                    },
                    modifier = Modifier.weight(1f).height(56.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, WarningOrange),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("DISPUTE", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
fun DetailItem(label: String, value: String, isBold: Boolean = false, color: Color = PrimaryDeepNavy) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, color = TextGrey, fontSize = 14.sp)
        Text(
            text = value,
            color = color,
            fontSize = 14.sp,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
