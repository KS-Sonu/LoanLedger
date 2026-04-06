package com.loanledger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.loanledger.app.ui.admin.AdminDashboard
import com.loanledger.app.ui.admin.AllLoansScreen
import com.loanledger.app.ui.admin.AnalyticsScreen
import com.loanledger.app.ui.admin.DisputeCenterScreen
import com.loanledger.app.ui.admin.DisputeDetailScreen
import com.loanledger.app.ui.admin.UserManagementScreen
import com.loanledger.app.ui.auth.LoginScreen
import com.loanledger.app.ui.auth.RegisterScreen
import com.loanledger.app.ui.auth.SplashScreen
import com.loanledger.app.ui.borrower.BorrowerDashboard
import com.loanledger.app.ui.borrower.ConfirmPaymentScreen
import com.loanledger.app.ui.borrower.DebtDetailScreen
import com.loanledger.app.ui.borrower.MyDebtsScreen
import com.loanledger.app.ui.borrower.UpcomingPaymentsScreen
import com.loanledger.app.ui.lender.CreateLoanScreen
import com.loanledger.app.ui.lender.LenderDashboard
import com.loanledger.app.ui.lender.LoanDetailScreen
import com.loanledger.app.ui.lender.MyLoansScreen
import com.loanledger.app.ui.lender.RecordPaymentScreen
import com.loanledger.app.ui.theme.LoanLedgerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LoanLedgerTheme {
                val navController = rememberNavController()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Surface(modifier = Modifier.padding(innerPadding)) {
                        AppNavGraph(navController = navController)
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") { SplashScreen(navController) }
        composable("login") { LoginScreen(navController) }
        composable("register") { RegisterScreen(navController) }
        composable("lender_dashboard") { LenderDashboard(navController) }
        composable("borrower_dashboard") { BorrowerDashboard(navController) }
        composable("admin_dashboard") { AdminDashboard(navController) }
        composable("create_loan") { CreateLoanScreen(navController) }
        composable("my_loans") { MyLoansScreen(navController) }
        composable("my_debts") { MyDebtsScreen(navController) }
        composable("upcoming_payments") { UpcomingPaymentsScreen(navController) }
        composable("user_management") { UserManagementScreen(navController) }
        composable("all_loans") { AllLoansScreen(navController) }
        composable("dispute_center") { DisputeCenterScreen(navController) }
        composable("analytics") { AnalyticsScreen(navController) }
        
        composable(
            route = "dispute_detail/{disputeId}",
            arguments = listOf(navArgument("disputeId") { type = NavType.StringType })
        ) { backStackEntry ->
            DisputeDetailScreen(
                navController = navController,
                disputeId = backStackEntry.arguments?.getString("disputeId")
            )
        }
        
        composable(
            route = "loan_detail/{loanId}",
            arguments = listOf(navArgument("loanId") { type = NavType.StringType })
        ) { backStackEntry ->
            LoanDetailScreen(
                navController = navController,
                loanId = backStackEntry.arguments?.getString("loanId")
            )
        }
        
        composable(
            route = "debt_detail/{loanId}",
            arguments = listOf(navArgument("loanId") { type = NavType.StringType })
        ) { backStackEntry ->
            DebtDetailScreen(
                navController = navController,
                loanId = backStackEntry.arguments?.getString("loanId")
            )
        }

        composable(
            route = "record_payment/{loanId}",
            arguments = listOf(navArgument("loanId") { type = NavType.StringType })
        ) { backStackEntry ->
            RecordPaymentScreen(
                navController = navController,
                loanId = backStackEntry.arguments?.getString("loanId")
            )
        }

        composable(
            route = "confirm_payment/{paymentId}",
            arguments = listOf(navArgument("paymentId") { type = NavType.StringType })
        ) { backStackEntry ->
            ConfirmPaymentScreen(
                navController = navController,
                paymentId = backStackEntry.arguments?.getString("paymentId")
            )
        }
    }
}
