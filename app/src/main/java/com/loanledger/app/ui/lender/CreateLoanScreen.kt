package com.loanledger.app.ui.lender

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.CreateLoanViewModel
import com.loanledger.app.viewmodel.LenderViewModel
import com.loanledger.app.viewmodel.LoanCreationState
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateLoanScreen(
    navController: NavController, 
    viewModel: CreateLoanViewModel = viewModel(),
    lenderViewModel: LenderViewModel = viewModel()
) {
    val context = LocalContext.current
    val accountStatus by lenderViewModel.accountStatus.collectAsState()
    val calc by viewModel.liveCalculation.collectAsState()

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("Create New Loan", color = PrimaryDeepNavy, fontWeight = FontWeight.Bold, fontSize = 22.sp) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = ActionBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardSurface)
            )
        }
    ) { paddingValues ->
        if (accountStatus == "suspended") {
            Box(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(80.dp))
                    Spacer(Modifier.height(24.dp))
                    Text(text = "Account Suspended", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "You cannot create new loans while your account is suspended. Please contact Admin for further assistance.",
                        color = TextGrey,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(32.dp))
                    Button(
                        onClick = { navController.popBackStack() },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryDeepNavy),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("BACK TO DASHBOARD", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Borrower Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                        
                        OutlinedTextField(
                            value = viewModel.borrowerPhone,
                            onValueChange = {
                                if (it.length <= 10 && it.all { char -> char.isDigit() }) {
                                    viewModel.borrowerPhone = it
                                }
                            },
                            label = { Text("Borrower Phone Number") },
                            placeholder = { Text("Enter 10-digit number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            supportingText = {
                                Text(
                                    text = "${viewModel.borrowerPhone.length}/10 digits",
                                    fontSize = 12.sp,
                                    color = TextGrey
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                        )
                        
                        Button(
                            onClick = { viewModel.findBorrower() },
                            enabled = viewModel.borrowerPhone.length == 10 && viewModel.creationState !is LoanCreationState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                        ) {
                            Text("FIND BORROWER", fontWeight = FontWeight.Bold)
                        }
                        
                        if (viewModel.foundBorrower != null) {
                            Text("Found: ${viewModel.foundBorrower?.name}", color = SuccessGreen, fontWeight = FontWeight.Bold)
                        } else if (viewModel.searchMessage.isNotEmpty()) {
                            Text(
                                text = "No user found with this number. Ask them to register on LoanLedger first.",
                                color = ErrorRed,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Loan Terms", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = viewModel.amount,
                                onValueChange = { viewModel.amount = it },
                                label = { Text("Amount") },
                                prefix = { Text("₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                            )
                            OutlinedTextField(
                                value = viewModel.interestRate,
                                onValueChange = { viewModel.interestRate = it },
                                label = { Text("Rate %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                            )
                        }

                        Column {
                            Text("Interest Type", style = MaterialTheme.typography.bodySmall, color = TextGrey)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = viewModel.interestType == "Simple", onClick = { viewModel.interestType = "Simple" }, colors = RadioButtonDefaults.colors(selectedColor = ActionBlue))
                                Text("Simple", fontSize = 15.sp)
                                Spacer(modifier = Modifier.width(16.dp))
                                RadioButton(selected = viewModel.interestType == "Compound", onClick = { viewModel.interestType = "Compound" }, colors = RadioButtonDefaults.colors(selectedColor = ActionBlue))
                                Text("Compound", fontSize = 15.sp)
                            }
                        }

                        OutlinedTextField(
                            value = viewModel.durationMonths,
                            onValueChange = { viewModel.durationMonths = it },
                            label = { Text("Duration (Months)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                        )

                        OutlinedTextField(
                            value = viewModel.notes,
                            onValueChange = { viewModel.notes = it },
                            label = { Text("Notes (Optional)") },
                            modifier = Modifier.fillMaxWidth().height(100.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                        )
                    }
                }

                CalculationPreview(viewModel)

                Button(
                    onClick = { 
                        Toast.makeText(context, "Saving loan please wait...", Toast.LENGTH_SHORT).show()
                        viewModel.createLoan() 
                    },
                    enabled = viewModel.foundBorrower != null && 
                              viewModel.amount.isNotEmpty() && 
                              viewModel.durationMonths.isNotEmpty() &&
                              viewModel.creationState !is LoanCreationState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(vertical = 4.dp),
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
                                    colors = if (viewModel.foundBorrower != null) listOf(ActionBlue, ActionBlueVariant) else listOf(DisabledGrey, DisabledGrey)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (viewModel.creationState is LoanCreationState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("CREATE LOAN", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Centered Dialogs
    when (val state = viewModel.creationState) {
        is LoanCreationState.Success -> {
            DesignSuccessDialog(
                amount = state.amount.toString(),
                emi = String.format("%.2f", state.emi),
                onDone = {
                    viewModel.resetState()
                    navController.popBackStack()
                }
            )
        }
        is LoanCreationState.AlreadyExists -> {
            DesignDuplicateDialog(onDismiss = { viewModel.resetState() })
        }
        is LoanCreationState.Error -> {
            LaunchedEffect(state) {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetState()
            }
        }
        else -> {}
    }
}

@Composable
fun DesignSuccessDialog(amount: String, emi: String, onDone: () -> Unit) {
    var animationPlayed by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = tween(durationMillis = 1000, easing = LinearOutSlowInEasing),
        label = "circleProgress"
    )

    LaunchedEffect(Unit) { animationPlayed = true }

    Dialog(onDismissRequest = {}) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = SuccessGreen,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = progress > 0.9f,
                        enter = scaleIn(animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(48.dp))
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(text = "Loan Created Successfully!", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = PrimaryDeepNavy)
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Amount: ₹$amount", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                Text(text = "EMI: ₹$emi/month", fontSize = 14.sp, color = TextGrey)
                
                Spacer(modifier = Modifier.height(32.dp))
                
                Button(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)
                ) {
                    Text("DONE", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DesignDuplicateDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = "Loan Already Exists!", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = PrimaryDeepNavy)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "A similar loan was recently created.", fontSize = 14.sp, color = TextGrey)
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ActionBlue)) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CalculationPreview(viewModel: CreateLoanViewModel) {
    val calc by viewModel.liveCalculation.collectAsState()
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Loan Summary Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
            Spacer(modifier = Modifier.height(12.dp))
            SummaryRow("Monthly EMI", AmountFormatter.formatIndianCurrency(calc.emi))
            SummaryRow("Total Interest", AmountFormatter.formatIndianCurrency(calc.totalInterest))
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BackgroundGray)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Repayable", fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                Text(AmountFormatter.formatIndianCurrency(calc.totalRepayable), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = ActionBlue)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "*Last EMI may vary slightly to cover rounding",
                fontSize = 11.sp,
                color = TextGrey,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

@Composable
fun SummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, color = TextGrey, fontSize = 15.sp)
        Text(text = value, fontWeight = FontWeight.SemiBold, color = PrimaryDeepNavy, fontSize = 15.sp)
    }
}
