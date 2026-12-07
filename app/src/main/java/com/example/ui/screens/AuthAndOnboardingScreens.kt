package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.ColorfulCircleIconBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.YteemIconGradients
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AuroraIndigo = Color(0xFF4F46E5)
private val AuroraViolet = Color(0xFF7C3AED)
private val AuroraMagenta = Color(0xFFEC4899)
private val AuroraCoral = Color(0xFFF97316)
private val AuroraGold = Color(0xFFFBBF24)
private val AuroraCyan = Color(0xFF06B6D4)
private val AuroraEmerald = Color(0xFF10B981)

@Composable
fun YteemSplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val pillAlpha = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_aura")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(520))
        }
        delay(320L)
        pillAlpha.animateTo(1f, animationSpec = tween(500))
        delay(1050L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(AuroraIndigo, AuroraViolet, AuroraMagenta, AuroraCoral),
                    start = Offset(0f, 0f),
                    end = Offset(1200f, 2200f)
                )
            )
            .drawBehind {
                // Soft luminous ambient orbs for depth without any black background
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuroraCyan.copy(alpha = 0.50f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.16f),
                        radius = size.minDimension * 0.65f
                    ),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.14f, size.height * 0.16f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuroraGold.copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.82f),
                        radius = size.minDimension * 0.68f
                    ),
                    radius = size.minDimension * 0.68f,
                    center = Offset(size.width * 0.88f, size.height * 0.82f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f,
                    center = Offset(size.width * 0.5f, size.height * 0.44f)
                )
            }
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
            Box(contentAlignment = Alignment.Center) {
                // Soft glowing outer prism halo
                Box(
                    modifier = Modifier
                        .size(176.dp)
                        .scale(haloScale)
                        .alpha(logoAlpha.value * 0.42f)
                        .clip(RoundedCornerShape(46.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.7f), AuroraGold.copy(alpha = 0.55f), AuroraCyan.copy(alpha = 0.65f))
                            )
                        )
                )

                Surface(
                    modifier = Modifier
                        .size(144.dp)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value),
                    shape = RoundedCornerShape(36.dp),
                    border = BorderStroke(
                        width = 2.5.dp,
                        brush = Brush.linearGradient(listOf(Color.White, AuroraGold, Color.White))
                    ),
                    shadowElevation = 20.dp,
                    color = Color.White
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.yteem_brand_logo),
                        contentDescription = "yteem logo",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .clip(RoundedCornerShape(26.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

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
                modifier = Modifier.alpha(pillAlpha.value),
                shape = RoundedCornerShape(99.dp),
                color = Color.White.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "build luxury life",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 7.dp)
                )
            }
        }
    }
}

private enum class AuthMode { LOGIN, REGISTER }

@Composable
fun AuthScreen(
    onRegister: suspend (fullName: String, phoneNumber: String, password: String) -> Result<SupabaseSession>,
    onLogin: suspend (identifier: String, password: String) -> Result<SupabaseSession>
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    var fullName by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var reEnterPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showRePassword by remember { mutableStateOf(false) }

    val heroGradient = remember(mode) {
        if (mode == AuthMode.LOGIN) {
            listOf(AuroraIndigo, AuroraViolet, AuroraMagenta, AuroraCoral)
        } else {
            listOf(AuroraCyan, AuroraIndigo, AuroraViolet, AuroraMagenta)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Luminous Colorful Curved Top Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp)
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(Brush.linearGradient(heroGradient))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = size.width * 0.34f,
                            center = Offset(size.width * 0.90f, size.height * 0.18f)
                        )
                        drawCircle(
                            color = AuroraGold.copy(alpha = 0.24f),
                            radius = size.width * 0.26f,
                            center = Offset(size.width * 0.08f, size.height * 0.85f)
                        )
                    }
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 26.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                        shadowElevation = 14.dp,
                        modifier = Modifier.size(78.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.yteem_brand_logo),
                            contentDescription = "yteem logo",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(7.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "yteem",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.5.sp
                        ),
                        color = Color.White
                    )
                }
            }

            // Elevated Floating Auth Card Overlapping the Colorful Hero
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            AuroraViolet.copy(alpha = 0.28f),
                            AuroraMagenta.copy(alpha = 0.22f),
                            AuroraGold.copy(alpha = 0.28f)
                        )
                    )
                ),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .offset(y = (-42).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Sleek Animated Login / Register Pill Switcher
                    AuthModePillSwitcher(
                        selected = mode,
                        enabled = !isLoading,
                        onSelect = { next ->
                            mode = next
                            errorMsg = null
                        }
                    )

                    Spacer(Modifier.height(20.dp))

                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            if (targetState == AuthMode.REGISTER) {
                                (slideInHorizontally { it / 4 } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally { -it / 4 } + fadeOut(tween(180)))
                            } else {
                                (slideInHorizontally { -it / 4 } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally { it / 4 } + fadeOut(tween(180)))
                            }
                        },
                        label = "auth_mode_form"
                    ) { activeMode ->
                        if (activeMode == AuthMode.LOGIN) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PremiumAuthField(
                                    value = loginIdentifier,
                                    onValueChange = { input ->
                                        loginIdentifier = input.filter { it.isLetterOrDigit() || it in "._-+" }.take(60)
                                        errorMsg = null
                                    },
                                    label = "Username / Mobile",
                                    icon = Icons.Filled.Person,
                                    iconGradient = YteemIconGradients.TasksVioletGold,
                                    keyboardType = KeyboardType.Text,
                                    testTag = "login_identifier_input"
                                )

                                PremiumAuthField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it; errorMsg = null },
                                    label = "Password",
                                    icon = Icons.Filled.Lock,
                                    iconGradient = YteemIconGradients.FeedMagentaSunset,
                                    keyboardType = KeyboardType.Password,
                                    isPassword = true,
                                    passwordVisible = showLoginPassword,
                                    onTogglePassword = { showLoginPassword = !showLoginPassword },
                                    testTag = "login_password_input"
                                )

                                Spacer(Modifier.height(4.dp))

                                GradientAuthButton(
                                    label = "Login",
                                    gradientColors = listOf(AuroraIndigo, AuroraViolet, AuroraMagenta),
                                    isLoading = isLoading,
                                    testTag = "login_submit_button",
                                    onClick = {
                                        val cleanId = loginIdentifier.trim()
                                        if (cleanId.length < 3 || loginPassword.isEmpty()) {
                                            errorMsg = "Enter username/mobile and password."
                                            return@GradientAuthButton
                                        }
                                        errorMsg = null
                                        isLoading = true
                                        scope.launch {
                                            val res = onLogin(cleanId, loginPassword)
                                            isLoading = false
                                            res.onFailure {
                                                errorMsg = extractFirestoreMessage(it, "Invalid login credentials.")
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            val normalizedPhone = PasswordCryptoHelper.normalizePhone(phoneNumber)
                            val passwordMismatch = reEnterPassword.isNotEmpty() && password != reEnterPassword
                            val passwordTooShort = password.isNotEmpty() && password.length < 6
                            val formValid = fullName.trim().length >= 2 &&
                                normalizedPhone.length >= 7 &&
                                password.length >= 6 &&
                                password == reEnterPassword

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PremiumAuthField(
                                    value = fullName,
                                    onValueChange = { fullName = it; errorMsg = null },
                                    label = "Full Name",
                                    icon = Icons.Filled.Person,
                                    iconGradient = YteemIconGradients.TasksVioletGold,
                                    keyboardType = KeyboardType.Text,
                                    testTag = "register_fullname_input"
                                )

                                PremiumAuthField(
                                    value = phoneNumber,
                                    onValueChange = { input ->
                                        phoneNumber = input.filter { it.isDigit() || it == '+' }.take(15)
                                        errorMsg = null
                                    },
                                    label = "Mobile Number",
                                    icon = Icons.Filled.PhoneAndroid,
                                    iconGradient = YteemIconGradients.ChatCyanBlue,
                                    keyboardType = KeyboardType.Phone,
                                    testTag = "register_phone_input"
                                )

                                PremiumAuthField(
                                    value = password,
                                    onValueChange = { password = it; errorMsg = null },
                                    label = "Password (6+ chars)",
                                    icon = Icons.Filled.Lock,
                                    iconGradient = YteemIconGradients.FeedMagentaSunset,
                                    keyboardType = KeyboardType.Password,
                                    isPassword = true,
                                    passwordVisible = showPassword,
                                    onTogglePassword = { showPassword = !showPassword },
                                    isError = passwordTooShort,
                                    errorHint = if (passwordTooShort) "Min 6 characters" else null,
                                    testTag = "register_password_input"
                                )

                                PremiumAuthField(
                                    value = reEnterPassword,
                                    onValueChange = { reEnterPassword = it; errorMsg = null },
                                    label = "Confirm Password",
                                    icon = Icons.Filled.Lock,
                                    iconGradient = YteemIconGradients.WalletEmeraldGold,
                                    keyboardType = KeyboardType.Password,
                                    isPassword = true,
                                    passwordVisible = showRePassword,
                                    onTogglePassword = { showRePassword = !showRePassword },
                                    isError = passwordMismatch,
                                    errorHint = if (passwordMismatch) "Passwords don't match" else null,
                                    testTag = "register_repassword_input"
                                )

                                Spacer(Modifier.height(4.dp))

                                GradientAuthButton(
                                    label = "Create Account",
                                    gradientColors = listOf(AuroraEmerald, AuroraCyan, AuroraIndigo),
                                    isLoading = isLoading,
                                    testTag = "complete_registration_button",
                                    onClick = {
                                        if (!formValid) {
                                            errorMsg = "Fill all fields with matching 6+ char password."
                                            return@GradientAuthButton
                                        }
                                        errorMsg = null
                                        isLoading = true
                                        scope.launch {
                                            val res = onRegister(fullName.trim(), normalizedPhone, password)
                                            isLoading = false
                                            res.onFailure {
                                                errorMsg = extractFirestoreMessage(it, "Registration failed.")
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isLoading) {
                                errorMsg = null
                                mode = if (mode == AuthMode.LOGIN) AuthMode.REGISTER else AuthMode.LOGIN
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag(if (mode == AuthMode.LOGIN) "continue_to_yteem_button" else "open_login_stage_button")
                    ) {
                        Text(
                            text = if (mode == AuthMode.LOGIN) "New here? " else "Already joined? ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (mode == AuthMode.LOGIN) "Register" else "Login",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = AuroraViolet
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthModePillSwitcher(
    selected: AuthMode,
    enabled: Boolean,
    onSelect: (AuthMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(AuthMode.LOGIN to "Login", AuthMode.REGISTER to "Register").forEach { (tabMode, label) ->
                val isSelected = selected == tabMode
                val activeBrush = if (tabMode == AuthMode.LOGIN) {
                    Brush.horizontalGradient(listOf(AuroraIndigo, AuroraMagenta))
                } else {
                    Brush.horizontalGradient(listOf(AuroraEmerald, AuroraCyan))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .then(
                            if (isSelected) Modifier.background(activeBrush)
                            else Modifier
                        )
                        .clickable(enabled = enabled) { onSelect(tabMode) }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 11.dp)
                        .testTag("auth_tab_${tabMode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PremiumAuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    iconGradient: List<Color>,
    keyboardType: KeyboardType,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    isError: Boolean = false,
    errorHint: String? = null,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = {
            ColorfulCircleIconBadge(
                icon = icon,
                contentDescription = null,
                gradientColors = iconGradient,
                containerSize = 32.dp,
                iconSize = 16.dp
            )
        },
        trailingIcon = if (isPassword && onTogglePassword != null) {
            {
                IconButton(onClick = onTogglePassword) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = AuroraViolet
                    )
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        isError = isError,
        supportingText = if (!errorHint.isNullOrBlank()) {
            { Text(errorHint) }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AuroraViolet,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = AuroraViolet
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun GradientAuthButton(
    label: String,
    gradientColors: List<Color>,
    isLoading: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(gradientColors))
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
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
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        AuroraIndigo.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.background,
                        AuroraMagenta.copy(alpha = 0.10f)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        SectionCard(modifier = Modifier.widthIn(max = 460.dp).padding(24.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ColorfulCircleIconBadge(
                    icon = when {
                        isMaintenance -> Icons.Filled.Build
                        isBlocked -> Icons.Filled.Block
                        else -> Icons.Filled.HourglassTop
                    },
                    contentDescription = null,
                    gradientColors = when {
                        isBlocked -> YteemIconGradients.CrimsonRed
                        isMaintenance -> YteemIconGradients.GoldAmber
                        else -> YteemIconGradients.TasksVioletGold
                    },
                    containerSize = 64.dp,
                    iconSize = 32.dp
                )
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("lock_screen_sign_out_button")
                ) {
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
