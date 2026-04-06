package com.loanledger.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.theme.*
import com.loanledger.app.viewmodel.AuthViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(navController: NavController, authViewModel: AuthViewModel = viewModel()) {
    LaunchedEffect(Unit) {
        delay(2000) // 2 second delay for branding
        authViewModel.checkUserSession { role ->
            val dashboardRoute = when (role) {
                "Lender" -> "lender_dashboard"
                "Borrower" -> "borrower_dashboard"
                "Admin" -> "admin_dashboard"
                else -> "login"
            }
            navController.navigate(dashboardRoute) {
                popUpTo("splash") { inclusive = true }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = null,
                tint = PrimaryDeepNavy,
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "LoanLedger",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryDeepNavy
            )
            Text(
                text = "Manage loans with trust",
                fontSize = 18.sp,
                color = TextGrey
            )
            Spacer(modifier = Modifier.height(48.dp))
            CircularProgressIndicator(color = ActionBlue)
        }
    }
}
