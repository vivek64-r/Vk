package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.AdminCredential
import com.example.data.model.AppSettings
import com.example.data.model.PrivateCredential
import com.example.data.model.UserProfile
import com.example.data.repository.AuthHelper
import com.example.data.repository.PasswordCryptoHelper
import com.example.ui.components.SectionCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LuxuryGold = Color(0xFFF5C451)
private val LuxuryNavyDark = Color(0xFF081226)
private val LuxuryNavyMid = Color(0xFF0B1936)
private val LuxuryRoyal = Color(0xFF0D47A1)

@Composable
fun YteemSplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
        }
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600)
            )
        }
        delay(450L)
        taglineAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650)
        )
        delay(1250L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(LuxuryNavyDark, LuxuryNavyMid, LuxuryRoyal, LuxuryNavyDark)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .safeDrawingPadding()
            .testTag("yteem_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .size(164.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                shape = RoundedCornerShape(36.dp),
                border = BorderStroke(2.dp, LuxuryGold.copy(alpha = 0.85f)),
                shadowElevation = 16.dp,
                color = LuxuryNavyMid
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_yteem_splash_logo_1796438757701),
                    contentDescription = "yteem logo",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(36.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "yteem",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp
                ),
                color = Color.White,
                modifier = Modifier.alpha(logoAlpha.value)
            )

            Spacer(Modifier.height(10.dp))

            Surface(
                modifier = Modifier.alpha(taglineAlpha.value),
                shape = RoundedCornerShape(99.dp),
                color = LuxuryGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, LuxuryGold.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "yteem · build luxury life",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp
                    ),
                    color = LuxuryGold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
                )
            }
        }
    }
}

data class PendingRegistrationDraft(
    val fullName: String = "",
    val phoneNumber: String = "",
    val password: String = ""
)

data class PendingLoginDraft(
    val phoneNumber: String = "",
    val password: String = ""
)

private enum class PreAuthStage { WELCOME, REGISTER, LOGIN }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onDraftUpdated: (PendingRegistrationDraft) -> Unit,
    onLoginDraftUpdated: (PendingLoginDraft) -> Unit = {},
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var stage by remember { mutableStateOf(PreAuthStage.WELCOME) }

    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reEnterPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showRePassword by remember { mutableStateOf(false) }

    var loginPhone by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    BackHandler(enabled = stage != PreAuthStage.WELCOME) {
        errorMsg = null
        stage = PreAuthStage.WELCOME
    }

    LaunchedEffect(Unit) {
        AuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { },
            scope = scope
        )
    }

    val startGoogleCloudVerification: () -> Unit = {
        errorMsg = null
        isLoading = true
        if (stage == PreAuthStage.REGISTER) {
            onLoginDraftUpdated(PendingLoginDraft())
            onDraftUpdated(
                PendingRegistrationDraft(
                    fullName = fullName.trim(),
                    phoneNumber = PasswordCryptoHelper.normalizePhone(phoneNumber),
                    password = password
                )
            )
        } else if (stage == PreAuthStage.LOGIN) {
            onDraftUpdated(PendingRegistrationDraft())
            onLoginDraftUpdated(
                PendingLoginDraft(
                    phoneNumber = PasswordCryptoHelper.normalizeIdentifier(loginPhone),
                    password = loginPassword
                )
            )
        }
        AuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMsg = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LuxuryNavyMid.copy(alpha = 0.12f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(2.dp, LuxuryGold.copy(alpha = 0.75f)),
                shadowElevation = 8.dp,
                color = LuxuryNavyMid,
                modifier = Modifier.size(if (stage == PreAuthStage.WELCOME) 116.dp else 82.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_yteem_splash_logo_1796438757701),
                    contentDescription = "yteem emblem",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "yteem",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                ),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "build luxury life",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )

            when (stage) {
                PreAuthStage.WELCOME -> {
                    Spacer(Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FeaturePill(Icons.Filled.Groups, "Social Feed & Support Desk")
                        FeaturePill(Icons.Filled.TaskAlt, "Tasks, Creators & Targets")
                        FeaturePill(Icons.Filled.AccountBalanceWallet, "Private Wallet & Payouts")
                    }
                    Spacer(Modifier.height(22.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Welcome to yteem",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Apna Naam, Mobile Number aur Password dalkar naya account register karein ya login karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))

                            Button(
                                onClick = {
                                    errorMsg = null
                                    stage = PreAuthStage.REGISTER
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("continue_to_yteem_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = "Continue to yteem",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = {
                                    errorMsg = null
                                    stage = PreAuthStage.LOGIN
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_login_stage_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Already Registered? Login")
                            }
                        }
                    }
                }

                PreAuthStage.REGISTER -> {
                    Spacer(Modifier.height(16.dp))
                    val normalizedPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
                    val passwordMismatch = reEnterPassword.isNotEmpty() && password != reEnterPassword
                    val passwordTooShort = password.isNotEmpty() && password.length < 6
                    val formValid = fullName.trim().length >= 2 &&
                        normalizedPhone.length >= 7 &&
                        password.length >= 6 &&
                        password == reEnterPassword

                    SectionCard {
                        Text(
                            text = "Register on yteem",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Naam, Mobile Number aur Password fill karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; errorMsg = null },
                            label = { Text("Full Name * (आपका नाम)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("register_fullname_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { input ->
                                phoneNumber = input.filter { it.isDigit() || it == '+' }.take(15)
                                errorMsg = null
                            },
                            label = { Text("Mobile Number *") },
                            leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("register_phone_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; errorMsg = null },
                            label = { Text("Create Password * (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            isError = passwordTooShort,
                            supportingText = if (passwordTooShort) {
                                { Text("Password must be at least 6 characters") }
                            } else null,
                            modifier = Modifier.fillMaxWidth().testTag("register_password_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = reEnterPassword,
                            onValueChange = { reEnterPassword = it; errorMsg = null },
                            label = { Text("Re-enter Password *") },
                            singleLine = true,
                            visualTransformation = if (showRePassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showRePassword = !showRePassword }) {
                                    Icon(
                                        imageVector = if (showRePassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showRePassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            isError = passwordMismatch,
                            supportingText = if (passwordMismatch) {
                                { Text("Passwords do not match") }
                            } else null,
                            modifier = Modifier.fillMaxWidth().testTag("register_repassword_input")
                        )
                        Spacer(Modifier.height(12.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Cloud Database Note: Register details save karne ke liye 'Sign in with Google' se cloud session connect karein (Phone/Email Auth Firebase Console se manually enable hota hai).",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!formValid) {
                                    errorMsg = "Please enter Full Name, valid Mobile Number, and matching 6+ character passwords."
                                } else {
                                    startGoogleCloudVerification()
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Sign in with Google & Register")
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = errorMsg ?: "",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = PreAuthStage.LOGIN },
                                modifier = Modifier.weight(1f)
                            ) { Text("Login") }
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = PreAuthStage.WELCOME },
                                modifier = Modifier.weight(1f)
                            ) { Text("Back") }
                        }
                    }
                }

                PreAuthStage.LOGIN -> {
                    Spacer(Modifier.height(16.dp))
                    SectionCard {
                        Text(
                            text = "Login to yteem",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Apna Username ya Mobile Number aur Password dalein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = loginPhone,
                            onValueChange = { input ->
                                loginPhone = input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                                errorMsg = null
                            },
                            label = { Text("Username or Mobile Number *") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("preauth_login_phone_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it; errorMsg = null },
                            label = { Text("Password *") },
                            singleLine = true,
                            visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                    Icon(
                                        imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showLoginPassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("preauth_login_password_input")
                        )
                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = { startGoogleCloudVerification() },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Sign in with Google")
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = errorMsg ?: "",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = PreAuthStage.REGISTER },
                                modifier = Modifier.weight(1f)
                            ) { Text("Register") }
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = PreAuthStage.WELCOME },
                                modifier = Modifier.weight(1f)
                            ) { Text("Back") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturePill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
fun RegisterProfileScreen(
    settings: AppSettings,
    isBusy: Boolean,
    initialDraft: PendingRegistrationDraft? = null,
    onRegister: (fullName: String, phoneNumber: String, password: String) -> Unit,
    onSignOut: () -> Unit
) {
    val firebaseUser = Firebase.auth.currentUser
    var fullName by remember(initialDraft) {
        mutableStateOf(initialDraft?.fullName?.ifBlank { null } ?: firebaseUser?.displayName.orEmpty())
    }
    var phoneNumber by remember(initialDraft) { mutableStateOf(initialDraft?.phoneNumber.orEmpty()) }
    var password by remember(initialDraft) { mutableStateOf(initialDraft?.password.orEmpty()) }
    var reEnterPassword by remember(initialDraft) { mutableStateOf(initialDraft?.password.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var showRePassword by remember { mutableStateOf(false) }

    val normalizedPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
    val passwordMismatch = reEnterPassword.isNotEmpty() && password != reEnterPassword
    val passwordTooShort = password.isNotEmpty() && password.length < 6
    val canSubmit = !isBusy &&
        fullName.trim().length >= 2 &&
        normalizedPhone.length >= 7 &&
        password.length >= 6 &&
        password == reEnterPassword

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, LuxuryGold.copy(alpha = 0.8f)),
                    color = LuxuryNavyMid,
                    modifier = Modifier.size(48.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_yteem_splash_logo_1796438757701),
                        contentDescription = "yteem logo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Register on yteem",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "build luxury life",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Apna Naam, Mobile Number aur Password banakar account register karein.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            if (!settings.allowRegistration) {
                SectionCard {
                    Text(
                        "New Registrations Paused",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "New member signups are temporarily paused. Please contact yteem Support or try again later.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = onSignOut) { Text("Sign Out") }
                }
            } else {
                SectionCard {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name * (आपका नाम)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("register_fullname_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { input -> phoneNumber = input.filter { it.isDigit() || it == '+' }.take(15) },
                        label = { Text("Mobile Number *") },
                        leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("register_phone_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Create Password * (min 6 characters)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = passwordTooShort,
                        supportingText = if (passwordTooShort) {
                            { Text("Password must be at least 6 characters") }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("register_password_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reEnterPassword,
                        onValueChange = { reEnterPassword = it },
                        label = { Text("Re-enter Password *") },
                        singleLine = true,
                        visualTransformation = if (showRePassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showRePassword = !showRePassword }) {
                                Icon(
                                    imageVector = if (showRePassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showRePassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = passwordMismatch,
                        supportingText = if (passwordMismatch) {
                            { Text("Passwords do not match") }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("register_repassword_input")
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Security Notice: yteem encrypts your password and keeps your account data strictly private.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            onRegister(
                                fullName.trim(),
                                normalizedPhone,
                                password
                            )
                        },
                        enabled = canSubmit,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("complete_registration_button")
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Register Account")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Text("Switch Cloud Account")
                    }
                }
            }
        }
    }
}

@Composable
fun PhonePasswordLoginScreen(
    profile: UserProfile,
    storedCred: PrivateCredential?,
    storedAdminCred: AdminCredential?,
    isBusy: Boolean,
    initialLoginDraft: PendingLoginDraft? = null,
    onConsumeLoginDraft: () -> Unit = {},
    onLogin: (identifier: String, password: String, onError: (String) -> Unit) -> Unit,
    onSetupCredentials: (phoneNumber: String, password: String, onError: (String) -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    val isSetupMode = storedCred == null
    var identifier by remember(profile.phoneNumber, storedCred?.phoneNumber, initialLoginDraft?.phoneNumber) {
        mutableStateOf(
            initialLoginDraft?.phoneNumber?.takeIf { it.isNotBlank() }
                ?: storedCred?.phoneNumber
                ?: profile.phoneNumber.orEmpty()
        )
    }
    var password by remember(initialLoginDraft?.password) {
        mutableStateOf(initialLoginDraft?.password.orEmpty())
    }
    var reEnterPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showRePassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialLoginDraft, storedCred?.userId, storedAdminCred?.userId) {
        val draft = initialLoginDraft ?: return@LaunchedEffect
        val normalized = PasswordCryptoHelper.normalizeIdentifier(draft.phoneNumber)
        if (normalized.length >= 3 && draft.password.isNotEmpty() && (storedCred != null || storedAdminCred != null)) {
            onConsumeLoginDraft()
            onLogin(normalized, draft.password) { err -> errorMsg = err }
        }
    }

    val normalizedPhone = PasswordCryptoHelper.normalizePhone(identifier)
    val cleanIdentifier = PasswordCryptoHelper.normalizeIdentifier(identifier)
    val passwordMismatch = isSetupMode && reEnterPassword.isNotEmpty() && password != reEnterPassword

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        LuxuryNavyMid.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, LuxuryGold.copy(alpha = 0.8f)),
                color = LuxuryNavyMid,
                modifier = Modifier.size(96.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_yteem_splash_logo_1796438757701),
                    contentDescription = "yteem logo",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "yteem",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "build luxury life",
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(18.dp))

            SectionCard {
                Text(
                    text = if (isSetupMode) "Set Your Login Credentials" else "Account Login",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isSetupMode) {
                        "${profile.fullName} · ${profile.memberCode}"
                    } else {
                        "Enter your Username or Mobile Number & Password"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = identifier,
                    onValueChange = { input ->
                        errorMsg = null
                        identifier = if (isSetupMode) {
                            input.filter { it.isDigit() || it == '+' }.take(15)
                        } else {
                            input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                        }
                    },
                    label = { Text(if (isSetupMode) "Mobile Number *" else "Username or Mobile Number *") },
                    leadingIcon = {
                        Icon(
                            if (isSetupMode) Icons.Filled.PhoneAndroid else Icons.Filled.Person,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (!isSetupMode && identifier.isNotEmpty()) {
                        {
                            IconButton(onClick = { identifier = ""; errorMsg = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isSetupMode) KeyboardType.Phone else KeyboardType.Text
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("login_phone_input")
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        errorMsg = null
                        password = it
                    },
                    label = { Text(if (isSetupMode) "Create Password * (min 6 chars)" else "Password *") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                )

                if (isSetupMode) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reEnterPassword,
                        onValueChange = {
                            errorMsg = null
                            reEnterPassword = it
                        },
                        label = { Text("Re-enter Password *") },
                        singleLine = true,
                        visualTransformation = if (showRePassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showRePassword = !showRePassword }) {
                                Icon(
                                    imageVector = if (showRePassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showRePassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        isError = passwordMismatch,
                        supportingText = if (passwordMismatch) {
                            { Text("Passwords do not match") }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("login_repassword_input")
                    )
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                val actionEnabled = if (isSetupMode) {
                    !isBusy && normalizedPhone.length >= 7 && password.length >= 6 && password == reEnterPassword
                } else {
                    !isBusy && cleanIdentifier.length >= 3 && password.isNotEmpty()
                }

                Button(
                    onClick = {
                        errorMsg = null
                        if (isSetupMode) {
                            onSetupCredentials(normalizedPhone, password) { err -> errorMsg = err }
                        } else {
                            onLogin(cleanIdentifier, password) { err -> errorMsg = err }
                        }
                    },
                    enabled = actionEnabled,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("phone_password_login_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(if (isSetupMode) "Save & Enter yteem" else "Login")
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text("Switch Cloud Account")
                }
            }
        }
    }
}

@Composable
fun AdminCredentialSetupScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onSaveAdminCredentials: (adminIdentifier: String, password: String, onError: (String) -> Unit) -> Unit,
    onContinueToUserApp: () -> Unit,
    onSignOut: () -> Unit
) {
    var adminIdentifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rePassword by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cleanId = PasswordCryptoHelper.normalizeIdentifier(adminIdentifier)
    val mismatch = rePassword.isNotEmpty() && password != rePassword

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Set Separate Admin Login", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${profile.fullName} · One-Time Admin Setup", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Apna ek alag Admin Username ya Mobile Number aur Password banayein. Aage se ye Admin details daalne par Admin App khulega, aur normal login par User App khulega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = adminIdentifier,
                    onValueChange = { input ->
                        errorMsg = null
                        adminIdentifier = input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                    },
                    label = { Text("Admin Username or Mobile Number *") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_identifier_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text("Admin Password * (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_password_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = rePassword,
                    onValueChange = { rePassword = it; errorMsg = null },
                    label = { Text("Re-enter Admin Password *") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = mismatch,
                    supportingText = if (mismatch) { { Text("Passwords do not match") } } else null,
                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_repassword_input")
                )

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        errorMsg = null
                        onSaveAdminCredentials(cleanId, password) { err -> errorMsg = err }
                    },
                    enabled = !isBusy && cleanId.length >= 3 && password.length >= 6 && password == rePassword,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_admin_credentials_button")
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Save & Open Admin Panel")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onContinueToUserApp, modifier = Modifier.fillMaxWidth()) {
                    Text("Open User App Instead")
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                    Text("Back to Login")
                }
            }
        }
    }
}

@Composable
fun StatusLockScreen(
    title: String,
    message: String,
    isBlocked: Boolean = false,
    isMaintenance: Boolean = false,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        SectionCard(modifier = Modifier.widthIn(max = 460.dp).padding(24.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = when {
                        isMaintenance -> Icons.Filled.Build
                        isBlocked -> Icons.Filled.Block
                        else -> Icons.Filled.HourglassTop
                    },
                    contentDescription = title,
                    tint = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                OutlinedButton(onClick = onSignOut) {
                    Text("Sign Out")
                }
            }
        }
    }
}
