package com.lxzrvi.crescendo.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Wifi
import com.composables.icons.lucide.X
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.lxzrvi.crescendo.auth.AuthManager
import com.lxzrvi.crescendo.ui.theme.Inter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Design Tokens matching the HTML version
private val CrescendoRed = Color(0xFFDF2531)
private val CrescendoBlack = Color(0xFF000000)
private val CrescendoWhite = Color(0xFFFFFFFF)
private val CrescendoGray = Color(0xFF888888)
private val CrescendoLine = Color(0xFF252525)
private val InputBg = Color(0xFF0B0B0B)
private val InputBorder = Color(0xFF292929)
private val ErrorText = Color(0xFFFF6B74)
private val SuccessText = Color(0xFF6EE7B7)

// Inter, bundled in res/font (see ui/theme/Theme.kt)
private val InterFontFamily = Inter

private const val GITHUB_URL = "https://github.com/lxzrvi/Crescendo"
// Opened via the mail app only; the address itself is never rendered on screen.
private const val CONTACT_MAIL = "mailto:thaparavi382@gmail.com?subject=Crescendo"

private enum class OnboardingRoute(val counter: String) {
    HOME("01 / 04"),
    LOGIN("02 / 04"),
    PERMISSION("03 / 04"),
    DETAILS("04 / 04")
}

private enum class AuthMessageType { ERROR, SUCCESS }

private data class AuthMessage(val text: String, val type: AuthMessageType)

private data class DetailModalContent(
    val eyebrow: String,
    val title: String,
    val body: String,
    val items: List<String>
)

/**
 * 4-step onboarding: Home → Login → Permission → Details.
 * [onComplete] fires when the user taps Finish on the last page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrescendoOnboardingApp(onComplete: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Null until google-services.json is added (AuthManager wraps Firebase safely)
    val auth: FirebaseAuth? = remember { AuthManager.auth }

    var currentRoute by rememberSaveable { mutableStateOf(OnboardingRoute.HOME) }
    var isSignUp by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var authMessage by remember { mutableStateOf<AuthMessage?>(null) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var signedInLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var activeModal by remember { mutableStateOf<DetailModalContent?>(null) }

    val isLoading = isEmailLoading || isGoogleLoading

    // Hardware back walks the flow backwards
    BackHandler(enabled = currentRoute != OnboardingRoute.HOME) {
        currentRoute = when (currentRoute) {
            OnboardingRoute.LOGIN -> OnboardingRoute.HOME
            OnboardingRoute.PERMISSION -> OnboardingRoute.LOGIN
            OnboardingRoute.DETAILS -> OnboardingRoute.PERMISSION
            OnboardingRoute.HOME -> OnboardingRoute.HOME
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(3200)
            toastText = null
        }
    }

    fun mapFirebaseError(error: Throwable?): String {
        val code = (error as? FirebaseAuthException)?.errorCode ?: ""
        return when (code) {
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" ->
                "Incorrect email or password. Please try again."
            "ERROR_USER_NOT_FOUND" ->
                "No account found with this email. Try creating one."
            "ERROR_EMAIL_ALREADY_IN_USE" ->
                "This email is already registered. Please sign in instead."
            "ERROR_INVALID_EMAIL" ->
                "Please enter a valid email address."
            "ERROR_WEAK_PASSWORD" ->
                "Password must be at least 6 characters long."
            "ERROR_TOO_MANY_REQUESTS" ->
                "Too many failed attempts. Please wait a moment and try again."
            "ERROR_NETWORK_REQUEST_FAILED" ->
                "Network error. Please check your internet connection."
            else -> error?.message ?: "Authentication failed. Please try again."
        }
    }

    fun onAuthSuccess(label: String) {
        authMessage = null
        signedInLabel = label
        toastText = "Welcome, $label"
        currentRoute = OnboardingRoute.PERMISSION
    }

    fun validateEmailAndPassword(): Boolean {
        val trimmed = email.trim()
        val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        if (trimmed.isEmpty() || password.isEmpty()) {
            authMessage = AuthMessage("Please enter both your email address and password.", AuthMessageType.ERROR)
            return false
        }
        if (!emailRegex.matches(trimmed)) {
            authMessage = AuthMessage("Please enter a valid email address.", AuthMessageType.ERROR)
            return false
        }
        if (password.length < 6) {
            authMessage = AuthMessage("Password must be at least 6 characters long.", AuthMessageType.ERROR)
            return false
        }
        return true
    }

    fun handleEmailAuth() {
        if (isLoading) return
        authMessage = null
        if (!validateEmailAndPassword()) return

        if (auth == null) {
            authMessage = AuthMessage("Authentication service is unavailable. Please try again later.", AuthMessageType.ERROR)
            return
        }

        val trimmedEmail = email.trim()
        isEmailLoading = true
        val task = if (isSignUp) {
            auth.createUserWithEmailAndPassword(trimmedEmail, password)
        } else {
            auth.signInWithEmailAndPassword(trimmedEmail, password)
        }

        task.addOnCompleteListener { result ->
            isEmailLoading = false
            if (result.isSuccessful) {
                val user = result.result?.user
                if (user != null) scope.launch { AuthManager.saveUserProfile(user, provider = "password") }
                val userLabel = user?.email ?: trimmedEmail
                onAuthSuccess(userLabel)
            } else {
                authMessage = AuthMessage(mapFirebaseError(result.exception), AuthMessageType.ERROR)
            }
        }
    }

    fun handleGoogleLogin() {
        if (isLoading) return
        authMessage = null
        if (auth == null) {
            authMessage = AuthMessage("Authentication service is unavailable. Please try again later.", AuthMessageType.ERROR)
            return
        }
        isGoogleLoading = true
        scope.launch {
            val result = AuthManager.signInWithGoogle(context)
            isGoogleLoading = false
            when (result) {
                is AuthManager.GoogleResult.Success -> {
                    val u = result.user
                    onAuthSuccess(u.displayName?.takeIf { it.isNotBlank() } ?: u.email ?: "Google user")
                }
                AuthManager.GoogleResult.Cancelled -> Unit
                is AuthManager.GoogleResult.Error ->
                    authMessage = AuthMessage(result.message, AuthMessageType.ERROR)
            }
        }
    }

    fun handleResetPassword() {
        if (isLoading) return
        authMessage = null
        val trimmed = email.trim()
        val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        if (trimmed.isEmpty()) {
            authMessage = AuthMessage("Enter your email address above first to reset your password.", AuthMessageType.ERROR)
            return
        }
        if (!emailRegex.matches(trimmed)) {
            authMessage = AuthMessage("Please enter a valid email address.", AuthMessageType.ERROR)
            return
        }
        if (auth == null) {
            authMessage = AuthMessage("Authentication service is unavailable. Please try again later.", AuthMessageType.ERROR)
            return
        }
        isEmailLoading = true
        auth.sendPasswordResetEmail(trimmed).addOnCompleteListener { result ->
            isEmailLoading = false
            if (result.isSuccessful) {
                authMessage = AuthMessage("Password reset link sent to $trimmed.", AuthMessageType.SUCCESS)
            } else {
                authMessage = AuthMessage(mapFirebaseError(result.exception), AuthMessageType.ERROR)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CrescendoBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .widthIn(max = 440.dp)
                .padding(start = 26.dp, end = 26.dp, top = 24.dp, bottom = 18.dp)
        ) {
            // HEADER (counter aligned right, no logo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = currentRoute.counter,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    color = Color(0xFF777777)
                )
            }

            // PAGES
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        val enter = fadeIn(tween(320, delayMillis = 60, easing = LinearOutSlowInEasing)) +
                            slideInHorizontally(spring(dampingRatio = 1f, stiffness = 380f)) { dir * it / 7 } +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(320, delayMillis = 60, easing = LinearOutSlowInEasing))
                        val exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -dir * it / 9 }
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    },
                    label = "PageTransition"
                ) { route ->
                    when (route) {
                        OnboardingRoute.HOME -> HomePage(
                            onGetStarted = { currentRoute = OnboardingRoute.LOGIN }
                        )

                        OnboardingRoute.LOGIN -> LoginPage(
                            isSignUp = isSignUp,
                            email = email,
                            password = password,
                            authMessage = authMessage,
                            isEmailLoading = isEmailLoading,
                            isGoogleLoading = isGoogleLoading,
                            onEmailChange = { email = it },
                            onPasswordChange = { password = it },
                            onForgotPassword = { handleResetPassword() },
                            onSubmit = { handleEmailAuth() },
                            onToggleMode = {
                                isSignUp = !isSignUp
                                authMessage = null
                            },
                            onGoogleSignIn = { handleGoogleLogin() },
                            onGuest = {
                                authMessage = null
                                signedInLabel = null
                                currentRoute = OnboardingRoute.PERMISSION
                            },
                            onBack = { currentRoute = OnboardingRoute.HOME }
                        )

                        OnboardingRoute.PERMISSION -> PermissionPage(
                            signedInLabel = signedInLabel,
                            onContinue = { currentRoute = OnboardingRoute.DETAILS },
                            onBack = { currentRoute = OnboardingRoute.LOGIN }
                        )

                        OnboardingRoute.DETAILS -> DetailsPage(
                            onOpenModal = { activeModal = it },
                            onOpenGitHub = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
                                }
                            },
                            onContact = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(CONTACT_MAIL)))
                                }
                            },
                            onFinish = onComplete
                        )
                    }
                }
            }

            // FOOTER (only © CRESCENDO 2026)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                HorizontalDivider(thickness = 1.dp, color = Color(0xFF202020))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "© CRESCENDO 2026",
                    fontFamily = InterFontFamily,
                    fontSize = 9.sp,
                    letterSpacing = 1.sp,
                    color = Color(0xFF666666)
                )
            }
        }

        // TOAST BANNER
        if (toastText != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
                shape = CircleShape,
                color = Color(0xFF141414),
                border = BorderStroke(1.dp, Color(0xFF2C2C2C))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Lucide.CircleCheck,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = toastText.orEmpty(),
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = CrescendoWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // IN-APP DETAIL MODAL SHEET
        val modalData = activeModal
        if (modalData != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { activeModal = null },
                sheetState = sheetState,
                containerColor = Color(0xFF0D0D0D),
                contentColor = CrescendoWhite
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = modalData.eyebrow,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = CrescendoRed
                        )
                        IconButton(onClick = { activeModal = null }) {
                            Icon(
                                imageVector = Lucide.X,
                                contentDescription = "Close",
                                tint = Color(0xFFAAAAAA)
                            )
                        }
                    }
                    Text(
                        text = modalData.title,
                        fontFamily = InterFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = modalData.body,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        color = CrescendoGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    modalData.items.forEach { item ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF131313))
                                .border(1.dp, Color(0xFF222222), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = item,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = Color(0xFFD4D4D4)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    PrimaryRedButton(
                        text = "Got it",
                        onClick = { activeModal = null }
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun HomePage(onGetStarted: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        CrescendoLogoCanvas(modifier = Modifier.size(76.dp))
        Spacer(modifier = Modifier.height(28.dp))
        EyebrowText("WELCOME TO CRESCENDO")
        Spacer(modifier = Modifier.height(19.dp))
        HeadlineText(prefix = "Feel every\n", highlight = "frequency.")
        Spacer(modifier = Modifier.height(16.dp))
        DescriptionText(
            "Music is more than sound. It's a feeling.\nDiscover a different way to experience\nmusic, designed around you."
        )
        Spacer(modifier = Modifier.height(25.dp))
        PrimaryRedButton(
            text = "Get Started",
            showArrow = true,
            onClick = onGetStarted
        )
    }
}

@Composable
private fun LoginPage(
    isSignUp: Boolean,
    email: String,
    password: String,
    authMessage: AuthMessage?,
    isEmailLoading: Boolean,
    isGoogleLoading: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onGuest: () -> Unit,
    onBack: () -> Unit
) {
    val anyLoading = isEmailLoading || isGoogleLoading

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        EyebrowText(if (isSignUp) "NEW ACCOUNT" else "YOUR ACCOUNT")
        Spacer(modifier = Modifier.height(14.dp))
        HeadlineText(
            prefix = if (isSignUp) "Create\n" else "Welcome\n",
            highlight = if (isSignUp) "account." else "back."
        )
        Spacer(modifier = Modifier.height(10.dp))
        DescriptionText(
            if (isSignUp) "Sign up to start your Crescendo experience."
            else "Sign in to continue your Crescendo experience."
        )
        Spacer(modifier = Modifier.height(16.dp))

        InputLabel("EMAIL ADDRESS")
        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            singleLine = true,
            placeholder = { Text("name@example.com", color = Color(0xFF555555), fontSize = 13.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = InputBg,
                unfocusedContainerColor = InputBg,
                focusedBorderColor = CrescendoRed,
                unfocusedBorderColor = InputBorder,
                focusedTextColor = CrescendoWhite,
                unfocusedTextColor = CrescendoWhite,
                cursorColor = CrescendoRed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        InputLabel("PASSWORD")
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            singleLine = true,
            placeholder = { Text("Enter password", color = Color(0xFF555555), fontSize = 13.sp) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = InputBg,
                unfocusedContainerColor = InputBg,
                focusedBorderColor = CrescendoRed,
                unfocusedBorderColor = InputBorder,
                focusedTextColor = CrescendoWhite,
                unfocusedTextColor = CrescendoWhite,
                cursorColor = CrescendoRed
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        )

        if (!isSignUp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = "Forgot password?",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = CrescendoRed,
                    modifier = Modifier.clickable(onClick = onForgotPassword)
                )
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (authMessage != null) {
            val isError = authMessage.type == AuthMessageType.ERROR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isError) Color(0x1FDF2531) else Color(0x1F10B981))
                    .border(
                        1.dp,
                        if (isError) Color(0x73DF2531) else Color(0x6610B981),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isError) Lucide.CircleAlert else Lucide.CircleCheck,
                    contentDescription = null,
                    tint = if (isError) ErrorText else SuccessText,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = authMessage.text,
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = if (isError) ErrorText else SuccessText
                )
            }
        }

        PrimaryRedButton(
            text = when {
                isEmailLoading && isSignUp -> "Creating account..."
                isEmailLoading -> "Signing in..."
                isSignUp -> "Create Account"
                else -> "Sign In"
            },
            showArrow = !isEmailLoading,
            loading = isEmailLoading,
            enabled = !anyLoading,
            onClick = onSubmit
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isSignUp) "Already have an account? " else "Don't have an account? ",
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                color = CrescendoGray
            )
            Text(
                text = if (isSignUp) "Sign in" else "Create one",
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = CrescendoRed,
                modifier = Modifier.clickable(onClick = onToggleMode)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = InputBorder)
            Text(
                text = "OR CONTINUE WITH",
                fontFamily = InterFontFamily,
                fontSize = 9.sp,
                color = Color(0xFF666666)
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = InputBorder)
        }

        Button(
            onClick = onGoogleSignIn,
            enabled = !anyLoading,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CrescendoWhite,
                contentColor = Color(0xFF171717)
            ),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(49.dp)
        ) {
            if (isGoogleLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF171717)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Connecting...", fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            } else {
                GoogleGMark(modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Continue with Google", fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(9.dp))

        OutlinedButton(
            onClick = onGuest,
            enabled = !anyLoading,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF303030)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrescendoWhite),
            modifier = Modifier
                .fillMaxWidth()
                .height(49.dp)
        ) {
            Text("Continue as Guest", fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(15.dp))

        GoBackRow(onBack)
    }
}

@Composable
private fun PermissionPage(
    signedInLabel: String?,
    onContinue: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        EyebrowText("YOUR PRIVACY MATTERS")
        if (signedInLabel != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = CircleShape,
                color = Color(0xFF111111),
                border = BorderStroke(1.dp, CrescendoLine)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Lucide.CircleCheck,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = signedInLabel,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        color = Color(0xFFAAAAAA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        HeadlineText(prefix = "Your music.\n", highlight = "Your choice.")
        Spacer(modifier = Modifier.height(12.dp))
        DescriptionText("Choose the access you need.\nNothing is accessed automatically in this demo.")
        Spacer(modifier = Modifier.height(16.dp))

        PermissionRow(Lucide.Folder, "Files & Media", "Select music files from your device for offline use.")
        PermissionRow(Lucide.Wifi, "Internet Access", "Use online features when connected.")
        PermissionRow(Lucide.Lock, "Privacy & Security", "Your permissions remain under your control.")

        Spacer(modifier = Modifier.height(20.dp))
        PrimaryRedButton(text = "Continue", showArrow = true, onClick = onContinue)
        Spacer(modifier = Modifier.height(15.dp))

        GoBackRow(onBack)
    }
}

@Composable
private fun GoBackRow(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onBack),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Lucide.ArrowLeft,
            contentDescription = null,
            tint = CrescendoGray,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text("Go Back", fontFamily = InterFontFamily, fontSize = 11.sp, color = CrescendoGray)
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CrescendoRed,
                modifier = Modifier.size(21.dp)
            )
            Column {
                Text(title, fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CrescendoWhite)
                Spacer(modifier = Modifier.height(5.dp))
                Text(subtitle, fontFamily = InterFontFamily, fontSize = 10.sp, lineHeight = 16.sp, color = CrescendoGray)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = CrescendoLine)
    }
}

@Composable
private fun DetailsPage(
    onOpenModal: (DetailModalContent) -> Unit,
    onOpenGitHub: () -> Unit,
    onContact: () -> Unit,
    onFinish: () -> Unit
) {
    val aboutModal = DetailModalContent(
        eyebrow = "ABOUT CRESCENDO",
        title = "Built for pure sound.",
        body = "Crescendo is a minimalist audio experience designed around clarity, speed, and full listener control.",
        items = listOf(
            "Distraction-free dark interface tailored for mobile listening.",
            "Direct access to both local libraries and connected sessions."
        )
    )
    val featuresModal = DetailModalContent(
        eyebrow = "OUR FEATURES",
        title = "Everything you need.",
        body = "Designed to keep your music fast, responsive, and adaptable across environments.",
        items = listOf(
            "Offline-ready local file selection and playback support.",
            "Low-latency frequency profiles and seamless account sync."
        )
    )
    val privacyModal = DetailModalContent(
        eyebrow = "PRIVACY POLICY",
        title = "Your data stays yours.",
        body = "Permissions are opt-in and no files are read automatically without your explicit action.",
        items = listOf(
            "Authentication is handled through Firebase Auth when configured.",
            "Guest mode lets you explore without storing profile data."
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        EyebrowText("GET TO KNOW US")
        Spacer(modifier = Modifier.height(14.dp))
        HeadlineText(prefix = "More than\n", highlight = "just music.")
        Spacer(modifier = Modifier.height(12.dp))
        DescriptionText("Built around simplicity, freedom and sound.\nWelcome to the Crescendo experience.")

        Text(
            text = "DISCOVER",
            fontFamily = InterFontFamily,
            fontSize = 9.sp,
            letterSpacing = 2.sp,
            color = Color(0xFF777777),
            modifier = Modifier.padding(top = 17.dp, bottom = 4.dp)
        )

        DetailRow(Lucide.Info, "About Crescendo", Lucide.ChevronRight) {
            onOpenModal(aboutModal)
        }
        DetailRow(Lucide.Sparkles, "Our Features", Lucide.ChevronRight) {
            onOpenModal(featuresModal)
        }
        DetailRow(Lucide.Shield, "Privacy Policy", Lucide.ChevronRight) {
            onOpenModal(privacyModal)
        }

        Text(
            text = "COMMUNITY",
            fontFamily = InterFontFamily,
            fontSize = 9.sp,
            letterSpacing = 2.sp,
            color = Color(0xFF777777),
            modifier = Modifier.padding(top = 17.dp, bottom = 4.dp)
        )

        // GitHub row with white 18dp mark matching the other icons
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(43.dp)
                    .clickable(onClick = onOpenGitHub),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    GitHubMarkCanvas(modifier = Modifier.size(18.dp))
                    Text("Star on GitHub", fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CrescendoWhite)
                }
                Icon(
                    imageVector = Lucide.ExternalLink,
                    contentDescription = null,
                    tint = Color(0xFF666666),
                    modifier = Modifier.size(14.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = CrescendoLine)
        }

        DetailRow(Lucide.Mail, "Contact Us", Lucide.ExternalLink, onClick = onContact)

        Text(
            text = "CRESCENDO · VERSION 1.0.0",
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            color = Color(0xFF666666),
            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)
        )

        PrimaryRedButton(text = "Finish", showArrow = true, onClick = onFinish)
    }
}

@Composable
private fun DetailRow(
    leadingIcon: ImageVector,
    title: String,
    trailingIcon: ImageVector,
    onClick: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(43.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = CrescendoRed,
                    modifier = Modifier.size(17.dp)
                )
                Text(title, fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CrescendoWhite)
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = Color(0xFF666666),
                modifier = Modifier.size(14.dp)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = CrescendoLine)
    }
}

@Composable
private fun EyebrowText(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.5.sp,
        color = CrescendoRed
    )
}

@Composable
private fun HeadlineText(prefix: String, highlight: String) {
    Text(
        text = buildAnnotatedString {
            append(prefix)
            withStyle(SpanStyle(color = CrescendoRed)) {
                append(highlight)
            }
        },
        fontFamily = InterFontFamily,
        fontSize = 42.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 47.sp,
        letterSpacing = (-2.4).sp,
        color = CrescendoWhite
    )
}

@Composable
private fun DescriptionText(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 13.sp,
        lineHeight = 23.sp,
        color = CrescendoGray,
        modifier = Modifier.widthIn(max = 320.dp)
    )
}

@Composable
private fun InputLabel(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = Color(0xFFAAAAAA),
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun PrimaryRedButton(
    text: String,
    showArrow: Boolean = false,
    loading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = CrescendoRed,
            contentColor = CrescendoWhite,
            disabledContainerColor = CrescendoRed.copy(alpha = 0.6f),
            disabledContentColor = CrescendoWhite.copy(alpha = 0.6f)
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(49.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = CrescendoWhite
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        if (showArrow) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Lucide.ArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// Real Crescendo logo (same path as the launcher icon / intro). SVG viewBox: 496 530.5 940 940
private const val LOGO_PATH =
    "M830.5 701.5A135.5 135.5 0 1 1 966 837A163.5 163.5 0 1 0 1129.5 1000.5A135.5 135.5 0 1 1 1265 1136A163.5 163.5 0 0 0 1101.5 1299.5A135.5 135.5 0 0 1 830.5 1299.5A163.5 163.5 0 0 0 667 1136A135.5 135.5 0 0 1 667 865A163.5 163.5 0 0 0 830.5 701.5Z"

// GitHub "mark-github" octicon, 16x16 viewBox
private const val GITHUB_PATH =
    "M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0016 8c0-4.42-3.58-8-8-8z"

@Composable
private fun CrescendoLogoCanvas(modifier: Modifier = Modifier) {
    val path = remember { PathParser().parsePathString(LOGO_PATH).toPath() }
    Canvas(modifier = modifier) {
        val s = size.minDimension / 940f
        withTransform({
            scale(s, s, Offset.Zero)
            translate(-496f, -530.5f)
        }) {
            drawPath(path = path, color = CrescendoWhite)
        }
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension
        drawArc(Color(0xFF4285F4), -60f, 150f, false, style = Stroke(r * 0.2f))
        drawArc(Color(0xFF34A853), 90f, 90f, false, style = Stroke(r * 0.2f))
        drawArc(Color(0xFFFBBC05), 180f, 70f, false, style = Stroke(r * 0.2f))
        drawArc(Color(0xFFEA4335), 250f, 70f, false, style = Stroke(r * 0.2f))
    }
}

@Composable
private fun GitHubMarkCanvas(modifier: Modifier = Modifier) {
    val path = remember { PathParser().parsePathString(GITHUB_PATH).toPath() }
    Canvas(modifier = modifier) {
        val s = size.minDimension / 16f
        withTransform({ scale(s, s, Offset.Zero) }) {
            drawPath(path = path, color = CrescendoWhite)
        }
    }
}
