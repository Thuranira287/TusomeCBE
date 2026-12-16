package co.tusome.cbe.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import co.tusome.cbe.data.remote.ForgotPasswordRequest
import co.tusome.cbe.data.remote.LoginRequest
import co.tusome.cbe.data.remote.SignupRequest
import co.tusome.cbe.data.remote.TusomeApiClient
import co.tusome.cbe.ui.components.TusomeBrandHeader
import co.tusome.cbe.ui.components.TusomePrimaryButton
import co.tusome.cbe.ui.theme.TusomeSpacing
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    initialRole: String = "GUARDIAN",
    onAuthenticated: (userId: String, role: String) -> Unit,
    onBack: () -> Unit
) {
    val apiClient: TusomeApiClient = koinInject()
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var isSignupMode by remember { mutableStateOf(false) }
    var isForgotPassword by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf(initialRole) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayHandle by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(when {
                    isForgotPassword -> "Reset Password"
                    isSignupMode -> "Create $role Account"
                    else -> "$role Portal Login"
                }) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(TusomeSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TusomeBrandHeader(logoSize = 72.dp)
            Spacer(Modifier.height(TusomeSpacing.lg))

            if (!isForgotPassword && isSignupMode) {
                // Role selector
                Text("Select Account Role", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("LEARNER", "TEACHER", "GUARDIAN").forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (initialRole == "ADMIN") {
                    Spacer(Modifier.height(4.dp))
                    Text("Administrators must sign in with pre-provisioned credentials.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(TusomeSpacing.md))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                leadingIcon = { Icon(Icons.Default.Mail, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(TusomeSpacing.md))

            if (!isForgotPassword) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(TusomeSpacing.md))
            }

            if (isSignupMode && !isForgotPassword && role != "ADMIN") {
                OutlinedTextField(
                    value = displayHandle,
                    onValueChange = { displayHandle = it },
                    label = { Text("Full Name / Display Alias") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(TusomeSpacing.md))
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            successMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(TusomeSpacing.sm))

            TusomePrimaryButton(
                text = when {
                    isForgotPassword -> "Send Recovery Instructions"
                    isSignupMode -> "Create Account"
                    else -> "Sign In"
                },
                isLoading = isSubmitting,
                onClick = {
                    if (isSignupMode && role == "ADMIN") {
                        error = "Administrators cannot self-register. Please use Sign In."
                        return@TusomePrimaryButton
                    }
                    isSubmitting = true
                    error = null
                    successMessage = null
                    scope.launch {
                        try {
                            if (isForgotPassword) {
                                apiClient.forgotPassword(ForgotPasswordRequest(email))
                                successMessage = "Password reset instructions sent to $email."
                            } else if (isSignupMode) {
                                val resp = apiClient.signup(
                                    SignupRequest(
                                        email = email,
                                        password = password,
                                        role = role,
                                        displayHandle = displayHandle.ifBlank { email }
                                    )
                                )
                                resp.sessionToken.let { apiClient.sessionToken = it }
                                onAuthenticated(resp.userId, role)
                            } else {
                                val resp = apiClient.login(LoginRequest(email = email, password = password))
                                resp.sessionToken.let { apiClient.sessionToken = it }
                                onAuthenticated(resp.userId, role)
                            }
                        } catch (e: Exception) {
                            error = "Connection error: Unable to reach backend server. Please check your network or backend URL configuration (${e.message ?: "unknown error"})."
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(TusomeSpacing.md))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    isForgotPassword = !isForgotPassword
                    error = null
                    successMessage = null
                }) {
                    Text(if (isForgotPassword) "Back to Sign In" else "Forgot password?")
                }

                if (!isForgotPassword && initialRole != "ADMIN") {
                    TextButton(onClick = {
                        isSignupMode = !isSignupMode
                        error = null
                        successMessage = null
                    }) {
                        Text(if (isSignupMode) "Existing account? Sign In" else "Create Account")
                    }
                }
            }
        }
    }
}
