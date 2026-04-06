package com.loanledger.app.ui.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.data.local.UserEntity
import com.loanledger.app.ui.shared.StatusBadge
import com.loanledger.app.ui.theme.*
import com.loanledger.app.utils.AmountFormatter
import com.loanledger.app.viewmodel.UserManagementViewModel
import com.loanledger.app.viewmodel.UserUiModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManagementScreen(
    navController: NavController,
    viewModel: UserManagementViewModel = viewModel()
) {
    val users by viewModel.users.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedRole by viewModel.selectedRole.collectAsState()
    var selectedUserForDetail by remember { mutableStateOf<UserUiModel?>(null) }

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            TopAppBar(
                title = { Text("User Management", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("Search by name or phone...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = ActionBlue
                )
            )

            // Role Filters
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val roles = listOf("All", "Lenders", "Borrowers")
                items(roles) { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { viewModel.onRoleFilterChange(role) },
                        label = { Text(role) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ActionBlue,
                            selectedLabelColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                }
            }

            if (users.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No users found matching search", color = TextGrey)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(users) { userModel ->
                        UserListItem(userModel) {
                            selectedUserForDetail = userModel
                        }
                    }
                }
            }
        }
    }

    if (selectedUserForDetail != null) {
        UserDetailDialog(
            userModel = selectedUserForDetail!!,
            viewModel = viewModel,
            onDismiss = { selectedUserForDetail = null }
        )
    }
}

@Composable
fun UserListItem(userModel: UserUiModel, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(48.dp).background(PrimaryDeepNavy, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = userModel.user.name.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = userModel.user.name, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, fontSize = 16.sp)
                    if (userModel.user.accountStatus == "suspended") {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = ErrorRed,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "SUSPENDED",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(text = userModel.user.phone, color = TextGrey, fontSize = 13.sp)
            }
            StatusBadge(status = userModel.user.role)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDetailDialog(
    userModel: UserUiModel,
    viewModel: UserManagementViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val user = userModel.user
    val isLender = user.role.equals("Lender", ignoreCase = true)
    val isSuspended = user.accountStatus == "suspended"

    var showConfirmToggle by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("User Details", color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, null, tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryDeepNavy)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier.padding(padding).fillMaxSize().background(BackgroundGray).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(80.dp).background(PrimaryDeepNavy, CircleShape), contentAlignment = Alignment.Center) {
                    Text(user.name.take(1).uppercase(), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
                Text(user.name, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = PrimaryDeepNavy)
                StatusBadge(status = user.role)
                
                Spacer(Modifier.height(24.dp))
                
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DetailItemRow("Email", user.email)
                        DetailItemRow("Phone", user.phone)
                        DetailItemRow("Status", user.accountStatus.uppercase())
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                
                Text("Platform Statistics", fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start), color = TextGrey, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (isLender) {
                            DetailItemRow("Total Loans Created", userModel.totalLoans.toString())
                            DetailItemRow("Total Amount Lent", AmountFormatter.formatIndianCurrency(userModel.totalAmount))
                            DetailItemRow("Total Recovered", AmountFormatter.formatIndianCurrency(userModel.totalRecoveredOrPaid))
                        } else {
                            DetailItemRow("Total Loans Taken", userModel.totalLoans.toString())
                            DetailItemRow("Total Debt", AmountFormatter.formatIndianCurrency(userModel.totalAmount))
                            DetailItemRow("Total Paid", AmountFormatter.formatIndianCurrency(userModel.totalRecoveredOrPaid))
                        }
                    }
                }
                
                Spacer(Modifier.weight(1f))
                
                val buttonText = if (isSuspended) "UNSUSPEND USER" else "SUSPEND USER ACCOUNT"
                val buttonColor = if (isSuspended) SuccessGreen else ErrorRed
                val buttonIcon = if (isSuspended) Icons.Default.LockOpen else Icons.Default.Lock

                Button(
                    onClick = { showConfirmToggle = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(buttonIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(buttonText, fontWeight = FontWeight.Bold)
                }
                
                Spacer(Modifier.height(12.dp))
                
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionBlue),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("CLOSE PROFILE", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showConfirmToggle) {
        val title = if (isSuspended) "Unsuspend ${user.name}?" else "Suspend ${user.name}?"
        val message = if (isSuspended) "They will regain full access to the platform." else "They will be restricted from performing key actions."

        AlertDialog(
            onDismissRequest = { showConfirmToggle = false },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.toggleUserSuspension(user)
                        val toastMsg = if (isSuspended) "User unsuspended successfully" else "User suspended successfully"
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                        showConfirmToggle = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryDeepNavy)
                ) {
                    Text("CONFIRM")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmToggle = false }) {
                    Text("CANCEL", color = TextGrey)
                }
            }
        )
    }
}

@Composable
fun DetailItemRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextGrey, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDeepNavy)
    }
}
