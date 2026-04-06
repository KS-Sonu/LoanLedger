package com.loanledger.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.loanledger.app.ui.theme.*
import com.loanledger.app.viewmodel.AuthViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(navController: NavController, authViewModel: AuthViewModel = viewModel()) {
    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var isConfirmPasswordVisible by remember { mutableStateOf(false) }

    // Touched state trackers
    var nameTouched by remember { mutableStateOf(false) }
    var phoneTouched by remember { mutableStateOf(false) }
    var emailTouched by remember { mutableStateOf(false) }
    var passTouched by remember { mutableStateOf(false) }
    var confirmPassTouched by remember { mutableStateOf(false) }

    val roles = listOf("Borrower", "Lender")
    var expanded by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf(roles[0]) }

    val isLoading by authViewModel.isLoading
    val errorMsg by authViewModel.error

    // Validation Logic
    val nameError = when {
        fullName.isEmpty() -> "Please enter your full name"
        fullName.trim().length < 2 -> "Name must be at least 2 characters"
        else -> null
    }

    val phoneError = when {
        phoneNumber.isEmpty() -> "Please enter your 10-digit mobile number"
        phoneNumber.length < 10 -> "Mobile number must be exactly 10 digits"
        phoneNumber.startsWith("0") || phoneNumber.startsWith("1") -> "Enter a valid Indian mobile number"
        else -> null
    }

    val emailError = when {
        email.isEmpty() -> "Please enter your email address"
        !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() || !email.contains(".com") -> "Enter a valid email like name@gmail.com"
        else -> null
    }

    val passwordError = when {
        password.isEmpty() -> "Please create a password"
        password.length < 8 -> "Password must be at least 8 characters"
        !password.any { !it.isLetterOrDigit() } -> "Add a special character like @, #, $, or !"
        !password.any { it.isUpperCase() } -> "Add at least one uppercase letter"
        else -> null
    }

    val confirmError = if (confirmPassword.isNotEmpty() && password != confirmPassword) "Passwords do not match — please retype" else null

    val isFormValid = nameError == null && phoneError == null && emailError == null && passwordError == null && confirmError == null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Handshake, null, tint = PrimaryDeepNavy, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("LoanLedger", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy)
                }
                
                Text("Create Account", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PrimaryDeepNavy, modifier = Modifier.padding(top = 8.dp))
                Text("Join us to manage your finances", fontSize = 15.sp, color = TextGrey, modifier = Modifier.padding(bottom = 24.dp))

                // Fields
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // 1. Full Name
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && fullName.isNotEmpty()) nameTouched = true },
                        isError = nameTouched && nameError != null,
                        supportingText = { if (nameTouched && nameError != null) Text(nameError, color = ErrorRed, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    // 2. Phone Number
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { if (it.length <= 10 && it.all { c -> c.isDigit() }) phoneNumber = it },
                        label = { Text("Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, null) },
                        prefix = { Text("+91 ") },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && phoneNumber.isNotEmpty()) phoneTouched = true },
                        isError = phoneTouched && phoneError != null,
                        supportingText = { if (phoneTouched && phoneError != null) Text(phoneError, color = ErrorRed, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    // 3. Email
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.lowercase().trim() },
                        label = { Text("Email Address") },
                        placeholder = { Text("Enter your email address") },
                        leadingIcon = { Icon(Icons.Default.Email, null) },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && email.isNotEmpty()) emailTouched = true },
                        isError = emailTouched && emailError != null,
                        supportingText = { if (emailTouched && emailError != null) Text(emailError, color = ErrorRed, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    // 4. Create Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Create Password") },
                        placeholder = { Text("Create a strong password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
                            }
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && password.isNotEmpty()) passTouched = true },
                        isError = passTouched && passwordError != null,
                        supportingText = { if (passTouched && passwordError != null) Text(passwordError, color = ErrorRed, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    // 5. Confirm Password
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        trailingIcon = {
                            IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                Icon(if (isConfirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
                            }
                        },
                        visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && confirmPassword.isNotEmpty()) confirmPassTouched = true },
                        isError = confirmPassTouched && confirmError != null,
                        supportingText = { if (confirmPassTouched && confirmError != null) Text(confirmError, color = ErrorRed, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                    )

                    // Role Dropdown
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedRole,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Role") },
                            leadingIcon = { Icon(Icons.Default.Group, null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = ActionBlue)
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            roles.forEach { role ->
                                DropdownMenuItem(text = { Text(role) }, onClick = { selectedRole = role; expanded = false })
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = ErrorRed, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp))
                }

                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = BackgroundGray, thickness = 1.dp)
                Spacer(Modifier.height(24.dp))

                // Register Button
                Button(
                    onClick = {
                        if (isFormValid) {
                            authViewModel.register(
                                name = fullName.trim(),
                                phone = "+91$phoneNumber",
                                email = email,
                                password = password,
                                role = selectedRole,
                                onSuccess = { role ->
                                    val route = when (role) {
                                        "Lender" -> "lender_dashboard"
                                        "Borrower" -> "borrower_dashboard"
                                        "Admin" -> "admin_dashboard"
                                        else -> "login"
                                    }
                                    navController.navigate(route) { popUpTo("register") { inclusive = true } }
                                }
                            )
                        } else {
                            // Mark all as touched to show errors if they try to submit invalid form
                            nameTouched = true; phoneTouched = true; emailTouched = true; passTouched = true; confirmPassTouched = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    enabled = !isLoading,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            brush = Brush.verticalGradient(
                                colors = if (isFormValid) listOf(ActionBlue, ActionBlueVariant) else listOf(DisabledGrey, DisabledGrey)
                            )
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        else Text("REGISTER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    Text("Already have an account? ", fontSize = 15.sp)
                    Text(
                        "Login",
                        color = ActionBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.clickable { navController.navigate("login") { popUpTo("login") { inclusive = true } } }
                    )
                }
            }
        }
    }
}
