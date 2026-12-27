package com.lxzrvi.crescendo.ui.onboarding

import com.lxzrvi.crescendo.ui.Ios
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Github
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Wifi
import com.composables.icons.lucide.X
import com.lxzrvi.crescendo.ui.theme.Inter
import kotlinx.coroutines.delay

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
private val InterFontFamily get() = Inter

private const val GITHUB_URL = "https://github.com/lxzrvi/Crescendo"
// Opened via the mail app only; the address itself is never rendered on screen.
private const val CONTACT_MAIL = "mailto:thaparavi382@gmail.com?subject=Crescendo"

private enum class OnboardingRoute(val counter: String) {
    HOME("01 / 03"),
    PERMISSION("02 / 03"),
    DETAILS("03 / 03")
}

private data class DetailModalContent(
    val eyebrow: String,
    val title: String,
    val body: String,
    val items: List<String>
)

/**
 * 3-step onboarding: Home → Permission → Details. (Signing in to YouTube Music happens inside the app.)
 * [onComplete] fires when the user taps Finish on the last page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrescendoOnboardingApp(onComplete: () -> Unit = {}) {
    val context = LocalContext.current

    var currentRoute by rememberSaveable { mutableStateOf(OnboardingRoute.HOME) }
    var toastText by remember { mutableStateOf<String?>(null) }
    var activeModal by remember { mutableStateOf<DetailModalContent?>(null) }

    // Hardware back walks the flow backwards
    BackHandler(enabled = currentRoute != OnboardingRoute.HOME) {
        currentRoute = when (currentRoute) {
            OnboardingRoute.PERMISSION -> OnboardingRoute.HOME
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
                            onGetStarted = { currentRoute = OnboardingRoute.PERMISSION }
                        )

                        OnboardingRoute.PERMISSION -> PermissionPage(
                            onContinue = { currentRoute = OnboardingRoute.DETAILS },
                            onBack = { currentRoute = OnboardingRoute.HOME }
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
                                imageVector = Ios.Close,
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
private fun PermissionPage(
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

        DetailRow(Ios.Info, "About Crescendo", Lucide.ChevronRight) {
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
                    Icon(
                        imageVector = Lucide.Github,
                        contentDescription = null,
                        tint = CrescendoWhite,
                        modifier = Modifier.size(17.dp)
                    )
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
