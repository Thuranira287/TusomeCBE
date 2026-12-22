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
import co.tusome.cbe.data.remote.PhoneOtpRequest
import co.tusome.cbe.data.remote.VerifyPhoneOtpRequest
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
    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var phoneChallengeId by remember { mutableStateOf<String?>(null) }
    var usePhoneRegistration by remember { mutableStateOf(false) }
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
                if (role == "LEARNER") {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !usePhoneRegistration,
                            onClick = { usePhoneRegistration = false; phoneChallengeId = null; otpCode = "" },
                            label = { Text("Email") }
                        )
                        FilterChip(
                            selected = usePhoneRegistration,
                            onClick = { usePhoneRegistration = true; phoneChallengeId = null; otpCode = "" },
                            label = { Text("Phone number") }
                        )
                    }
                }
                Spacer(Modifier.height(TusomeSpacing.md))
            }

            val phoneSignup = isSignupMode && role == "LEARNER" && usePhoneRegistration
            OutlinedTextField(
                value = if (phoneSignup) phoneNumber else email,
                onValueChange = { if (phoneSignup) phoneNumber = it else email = it },
                label = { Text(when {
                    phoneSignup -> "Phone Number"
                    isForgotPassword -> "Email Address"
                    isSignupMode -> "Email Address"
                    else -> "Email or Phone Number"
                }) },
                leadingIcon = { Icon(if (phoneSignup) Icons.Default.Person else Icons.Default.Mail, contentDescription = null) },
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
                if (role == "LEARNER" && usePhoneRegistration && phoneChallengeId != null) {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                        label = { Text("Six-digit verification code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(TusomeSpacing.md))
                }
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            successMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            if (isSignupMode && role == "LEARNER" && usePhoneRegistration && phoneChallengeId != null) {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        error = null
                        scope.launch {
                            try {
                                val challenge = apiClient.requestLearnerPhoneOtp(
                                    PhoneOtpRequest(phoneNumber, displayHandle, password)
                                )
                                phoneChallengeId = challenge.challengeId
                                successMessage = "A new verification code has been sent."
                            } catch (e: Exception) {
                                error = e.message ?: "Unable to resend verification code."
                            } finally {
                                isSubmitting = false
                            }
                        }
                    }
                ) {
                    Text("Resend verification code")
                }
            }

            Spacer(Modifier.height(TusomeSpacing.sm))

            TusomePrimaryButton(
                text = when {
                    isForgotPassword -> "Send Recovery Instructions"
                    isSignupMode && role == "LEARNER" && usePhoneRegistration && phoneChallengeId != null -> "Verify & Create Account"
                    isSignupMode && role == "LEARNER" && usePhoneRegistration -> "Send Verification Code"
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
                                if (!email.contains("@")) {
                                    throw IllegalArgumentException("Enter the email address associated with your account for password recovery.")
                                }
                                apiClient.forgotPassword(ForgotPasswordRequest(email))
                                successMessage = "If an account exists for that email, recovery instructions have been issued."
                            } else if (isSignupMode && role == "LEARNER" && usePhoneRegistration) {
                                if (phoneChallengeId == null) {
                                    val challenge = apiClient.requestLearnerPhoneOtp(
                                        PhoneOtpRequest(
                                            phoneNumber = phoneNumber,
                                            displayName = displayHandle,
                                            password = password
                                        )
                                    )
                                    phoneChallengeId = challenge.challengeId
                                    successMessage = "Verification code sent. Enter the six-digit code to finish creating your account."
                                } else {
                                    val resp = apiClient.verifyLearnerPhoneOtp(
                                        VerifyPhoneOtpRequest(phoneChallengeId!!, otpCode)
                                    )
                                    onAuthenticated(resp.userId, "LEARNER")
                                }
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
                            error = e.message ?: "Unable to complete the request. Check your connection and try again."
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
                if (isForgotPassword || email.contains("@")) {
                    TextButton(onClick = {
                        isForgotPassword = !isForgotPassword
                        error = null
                        successMessage = null
                    }) {
                        Text(if (isForgotPassword) "Back to Sign In" else "Forgot password?")
                    }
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
