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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.TaskAlt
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.PasswordCryptoHelper
import com.example.data.repository.SupabaseSession
import com.example.data.repository.extractFirestoreMessage
import com.example.ui.components.SectionCard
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
        delay(1100L)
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

private enum class AuthStage { WELCOME, REGISTER, LOGIN }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onRegister: suspend (fullName: String, phoneNumber: String, password: String) -> Result<SupabaseSession>,
    onLogin: suspend (identifier: String, password: String) -> Result<SupabaseSession>
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var stage by remember { mutableStateOf(AuthStage.WELCOME) }

    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reEnterPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showRePassword by remember { mutableStateOf(false) }

    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    BackHandler(enabled = stage != AuthStage.WELCOME) {
        errorMsg = null
        stage = AuthStage.WELCOME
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
                modifier = Modifier.size(if (stage == AuthStage.WELCOME) 116.dp else 82.dp)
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
                AuthStage.WELCOME -> {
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
                                text = "Apna Naam, Mobile Number aur Password dalkar seedha account banayein ya login karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))

                            Button(
                                onClick = {
                                    errorMsg = null
                                    stage = AuthStage.REGISTER
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("continue_to_yteem_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = "Create New Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = {
                                    errorMsg = null
                                    stage = AuthStage.LOGIN
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_login_stage_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Already Registered? Login")
                            }
                        }
                    }
                }

                AuthStage.REGISTER -> {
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
                            text = "Naam, Mobile Number aur Password fill karein — turant account chalu ho jayega.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; errorMsg = null },
                            label = { Text("Full Name * (आपका नाम)") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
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
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (!formValid) {
                                    errorMsg = "Please enter Full Name, valid Mobile Number, and matching 6+ character passwords."
                                    return@Button
                                }
                                errorMsg = null
                                isLoading = true
                                scope.launch {
                                    val res = onRegister(fullName.trim(), normalizedPhone, password)
                                    isLoading = false
                                    res.onFailure {
                                        errorMsg = extractFirestoreMessage(it, "Registration failed. Please try again.")
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("complete_registration_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Register Account")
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

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = AuthStage.LOGIN },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f)
                            ) { Text("Login") }
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = AuthStage.WELCOME },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f)
                            ) { Text("Back") }
                        }
                    }
                }

                AuthStage.LOGIN -> {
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
                            value = loginIdentifier,
                            onValueChange = { input ->
                                loginIdentifier = input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                                errorMsg = null
                            },
                            label = { Text("Username or Mobile Number *") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("login_identifier_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it; errorMsg = null },
                            label = { Text("Password *") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                        )
                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val cleanId = loginIdentifier.trim()
                                if (cleanId.length < 3 || loginPassword.isEmpty()) {
                                    errorMsg = "Please enter your username/mobile number and password."
                                    return@Button
                                }
                                errorMsg = null
                                isLoading = true
                                scope.launch {
                                    val res = onLogin(cleanId, loginPassword)
                                    isLoading = false
                                    res.onFailure {
                                        errorMsg = extractFirestoreMessage(it, "Invalid username/mobile number or password.")
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_submit_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Login to yteem")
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

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = AuthStage.REGISTER },
                                enabled = !isLoading,
                                modifier = Modifier.weight(1f)
                            ) { Text("Register") }
                            OutlinedButton(
                                onClick = { errorMsg = null; stage = AuthStage.WELCOME },
                                enabled = !isLoading,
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
fun StatusLockScreen(
    title: String,
    message: String,
    isBlocked: Boolean = false,
    isMaintenance: Boolean = false,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        SectionCard(modifier = Modifier.widthIn(max = 460.dp).padding(24.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = when {
                        isMaintenance -> Icons.Filled.Build
                        isBlocked -> Icons.Filled.Block
                        else -> Icons.Filled.HourglassTop
                    },
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("lock_screen_sign_out_button")
                ) {
                    Text("Sign Out")
                }
            }
        }
    }
}
