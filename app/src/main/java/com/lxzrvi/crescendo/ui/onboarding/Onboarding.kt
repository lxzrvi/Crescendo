package com.lxzrvi.crescendo.ui.onboarding

import androidx.compose.ui.unit.IntOffset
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
import com.composables.icons.lucide.Github
import com.composables.icons.lucide.Lucide
import com.lxzrvi.crescendo.ui.theme.Inter
import kotlinx.coroutines.delay

// Design Tokens matching the HTML version
private val CrescendoRed = Color(0xFF3B82F6)   // the app's blue
private val CrescendoBlack = Color(0xFF000000)
private val CrescendoWhite = Color(0xFFFFFFFF)
private val CrescendoGray = Color(0xFF888888)
private val CrescendoLine = Color(0xFF252525)
private val InputBg = Color(0xFF0B0B0B)
private val InputBorder = Color(0xFF292929)
private val ErrorText = Color(0xFFFF6B74)
private val SuccessText = Color(0xFF6EE7B7)

// Inter, bundled in res/font (see ui/theme/Theme.kt)
private val InterFontFamily get() = com.lxzrvi.crescendo.ui.theme.AppFont.POPPINS.family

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
                        /* a straight push: the new page comes from the right, back comes from the left */
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        val move = tween<IntOffset>(360, easing = FastOutSlowInEasing)
                        (slideInHorizontally(move) { dir * it } togetherWith slideOutHorizontally(move) { -dir * it })
                            .using(null)
                    },
                    contentAlignment = Alignment.TopStart,
                    modifier = Modifier.fillMaxSize(),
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
                        imageVector = Ios.CircleCheck,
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
        HeadlineText(prefix = "Feel every\n", highlight = "frequency.")
        Spacer(modifier = Modifier.height(16.dp))
        DescriptionText(
            "Music designed around you."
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
        HeadlineText(prefix = "Your music.\n", highlight = "Your choice.")
        Spacer(modifier = Modifier.height(12.dp))
        DescriptionText("Choose the access you need.")
        Spacer(modifier = Modifier.height(16.dp))

        PermissionRow(Ios.Folder, "Files & Media", "Select music files from your device for offline use.")
        PermissionRow(Ios.Wifi, "Internet Access", "Use online features when connected.")
        PermissionRow(Ios.Lock, "Privacy & Security", "Your permissions remain under your control.")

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
            imageVector = Ios.ArrowLeft,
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
            "Signing in to YouTube Music is optional.",
            "Guest mode lets you explore without storing profile data."
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        HeadlineText(prefix = "More than\n", highlight = "just music.")
        Spacer(modifier = Modifier.height(12.dp))
        DescriptionText("Simplicity, freedom and sound.")

        Text(
            text = "DISCOVER",
            fontFamily = InterFontFamily,
            fontSize = 9.sp,
            letterSpacing = 2.sp,
            color = Color(0xFF777777),
            modifier = Modifier.padding(top = 17.dp, bottom = 4.dp)
        )

        DetailRow(Ios.Info, "About Crescendo", Ios.ChevronRight) {
            onOpenModal(aboutModal)
        }
        DetailRow(Ios.Sparkles, "Our Features", Ios.ChevronRight) {
            onOpenModal(featuresModal)
        }
        DetailRow(Ios.Shield, "Privacy Policy", Ios.ChevronRight) {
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
                        tint = CrescendoRed,
                        modifier = Modifier.size(17.dp)
                    )
                    Text("Star on GitHub", fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CrescendoWhite)
                }
                Icon(
                    imageVector = Ios.ExternalLink,
                    contentDescription = null,
                    tint = Color(0xFF666666),
                    modifier = Modifier.size(14.dp)
                )
            }
            HorizontalDivider(thickness = 1.dp, color = CrescendoLine)
        }

        DetailRow(Ios.Mail, "Contact Us", Ios.ExternalLink, onClick = onContact)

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
            com.lxzrvi.crescendo.ui.SpinningLoader(CrescendoWhite, Modifier.size(15.dp))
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
                imageVector = Ios.ArrowRight,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// Real Crescendo logo (same path as the launcher icon / intro). SVG viewBox: 496 530.5 940 940
private const val LOGO_PATH =
    "M970.7 565.7C960.9 566.4 946.8 568.9 935.4 571.1C924.6 573.2 914.9 575.5 904 578.6C891.8 582 878.7 586.2 865.7 591.2C852 596.5 836.6 603.3 823.8 609.7C812.3 615.5 803 620.8 792.1 627.7C779.7 635.4 765.7 645 753.5 654.4C741.6 663.6 730.2 673.3 719.6 683.5C709.2 693.4 699.6 703.7 690.2 714.6C680.6 725.8 670.8 738.1 662.5 749.9C654.8 760.8 648.4 771.1 641.9 782.5C635.2 794.2 628.5 807 622.9 819.2C617.6 830.8 613.4 841.3 609 853.8C604.1 867.8 598.9 884.8 595.4 899.4C592.2 912.6 590.1 925.1 588.3 937.3C586.6 948.6 585.5 958.4 584.7 970.1C583.9 983.6 583.4 998.7 583.9 1013.7C584.4 1029.5 586.1 1047.4 588.1 1062.4C589.9 1075.3 591.9 1086.1 594.8 1098.3C597.9 1111.5 601.6 1125.4 606.2 1138.9C610.9 1152.9 616.6 1167.4 622.6 1180.7C628.3 1193.3 634.6 1205.4 641 1216.7C647 1227.2 653 1236.8 659.6 1246.4C666.3 1256.2 672.9 1265.1 680.9 1274.9C690 1286 700.7 1298.5 711.7 1309.4C722.7 1320.5 735.4 1331.5 746.8 1340.8C757 1349.1 765.9 1355.7 776.7 1363C788.7 1371 803.8 1380.2 815.9 1386.7C825.8 1392.1 833.1 1395.6 843.7 1400.1C857.1 1405.9 875.8 1413.2 890.1 1417.9C902 1421.8 911 1424.2 923.4 1426.9C938.4 1430.2 961.7 1434.7 974.2 1435.3C981.3 1435.7 986.2 1435.2 991.1 1434.3C995 1433.6 998.3 1432.7 1001.4 1431.3C1004.2 1430 1006.7 1428.6 1008.9 1426.6C1011.3 1424.5 1013.6 1421.6 1015.3 1418.5C1017.1 1415.4 1018.4 1411.8 1019.2 1408.1C1020.1 1404.3 1020.6 1400 1020.4 1396.2C1020.3 1392.4 1019.5 1388.8 1018.4 1385.2C1017.2 1381.5 1015.5 1377.6 1013.5 1374.4C1011.5 1371.4 1009.1 1368.8 1006.6 1366.7C1004.3 1364.8 1002 1363.4 999.2 1362.1C996 1360.6 993.3 1359.7 988.4 1358.4C978.6 1355.8 957.1 1353.3 943.2 1350.2C931.2 1347.5 920.4 1344.5 910 1341.1C900.3 1338 892.2 1334.9 882.7 1330.8C871.8 1326.2 859.8 1320.5 848.5 1314.2C836.7 1307.7 824.1 1299.8 813.5 1292.3C804.1 1285.7 796.5 1279.6 787.8 1272C777.9 1263.4 766.6 1252.8 757.5 1243C749.2 1234.1 741.9 1225.1 735 1215.9C728.4 1207.2 722.5 1198.7 716.7 1189.4C710.7 1179.5 705 1169.8 699.4 1158.3C692.9 1144.7 685.9 1128.5 680.7 1112.8C675.5 1096.8 671.2 1080.6 668.2 1063.4C664.9 1044.9 662.7 1022.7 662.3 1005.2C661.9 990.9 663.2 978.2 664.3 966C665.3 955.4 666.5 946.4 668.4 936.2C670.5 925.1 673.4 912.8 676.5 901.9C679.4 891.7 682.6 882.3 686.2 872.8C689.7 863.6 693.3 855.1 697.9 845.7C703.1 835 710 822.3 716.3 812.1C721.9 802.9 727.1 795.3 733.4 786.9C740.2 777.8 747.8 768.4 755.8 759.6C763.9 750.6 773.2 741.5 781.9 733.6C789.8 726.4 796.2 720.8 805.7 713.9C818.4 704.6 837.5 692.3 852.2 684.2C864.6 677.4 875.9 672.3 887.7 667.6C898.8 663 907.6 659.9 921 656.1C940.6 650.7 981.2 645.2 994.7 640.3C1000.2 638.2 1002.8 636.6 1005.8 634.4C1008.3 632.5 1010 630.9 1011.8 628.3C1014.2 625 1016.8 619.6 1018.3 615.4C1019.5 611.7 1020.2 608.3 1020.4 604.5C1020.6 600.4 1020.1 595.6 1019.1 591.6C1018.1 587.7 1016.4 583.8 1014.3 580.7C1012.4 577.7 1010.1 575.1 1007.5 573C1004.9 571 1002 569.4 999 568.2C995.7 567 992.4 566.2 988.3 565.7C983.2 565.1 977.6 565.2 970.7 565.7ZM1053 676.9C1047.7 678.1 1041.7 680.2 1037.9 683.5C1034.6 686.4 1032.2 690.3 1031 694.7C1029.7 699.8 1030.5 708.1 1031.5 712.3C1032.1 714.9 1032.9 716.4 1034.1 718.2C1035.5 720.2 1037 722 1039.4 723.9C1043.1 726.7 1048.1 729.4 1055.3 732.2C1068.6 737.5 1097.2 742.2 1114.9 748.8C1129.9 754.4 1144.2 761.8 1155.2 767.9C1163.1 772.3 1168.5 775.9 1175.1 780.6C1182.2 785.6 1189.2 791 1196.2 797.1C1203.7 803.5 1211.7 811.1 1218.5 818.4C1224.7 825.1 1229.6 830.8 1235.5 838.9C1243.1 849.4 1253 864.6 1259.5 876.6C1265 886.8 1268.6 895 1272.6 905.9C1277.2 918.9 1282 935.4 1284.8 949.5C1287.4 962.3 1288.8 973.8 1289.3 987C1290 1001.8 1289.3 1019.6 1287.7 1033.9C1286.3 1046.3 1284.1 1056.7 1281 1068.1C1277.8 1080.1 1273.2 1093.4 1268.7 1104.2C1264.9 1113.5 1260.7 1121.6 1256.4 1129.5C1252.4 1136.7 1248.5 1143.1 1244 1149.7C1239.4 1156.6 1234.4 1163.3 1229 1169.9C1223.5 1176.7 1217.5 1183.5 1211.3 1189.7C1205.2 1195.8 1199.2 1201.2 1192.2 1206.9C1184.6 1213.1 1176.8 1219.3 1167.2 1225.4C1155.4 1232.9 1138 1241.9 1126 1247.3C1117.2 1251.2 1111.7 1253.1 1102.3 1256.1C1089 1260.4 1065 1264 1053.3 1269C1046.1 1272.1 1040.6 1275.7 1036.9 1279.2C1034.5 1281.6 1033.2 1283.9 1032.1 1286.5C1031.1 1289 1030.6 1291.7 1030.4 1294.5C1030.1 1297.5 1030.2 1301 1030.8 1303.9C1031.4 1306.7 1032.3 1309.5 1033.7 1311.7C1035.1 1313.9 1037 1315.8 1039 1317.4C1041 1319 1042.8 1320.4 1045.8 1321.4C1050.7 1323 1059.2 1324.1 1066.1 1324C1073.3 1323.9 1079.8 1322.5 1088 1320.8C1099.1 1318.5 1115 1314.1 1126.3 1310.4C1135.4 1307.4 1142.1 1304.8 1150.7 1301C1160.9 1296.5 1172.6 1290.8 1183 1284.8C1193.4 1278.9 1203.4 1272.4 1213.1 1265.4C1222.9 1258.3 1231.7 1251.4 1241.2 1242.6C1252.4 1232.3 1265.7 1218 1275.3 1206.5C1283.4 1196.8 1289.9 1187.5 1295.8 1178.6C1301 1170.7 1304.8 1164.5 1309.4 1155.8C1315 1145.1 1322.1 1129.7 1326.6 1118.6C1330 1110 1332 1104.4 1334.6 1095.1C1338.4 1081.7 1343.5 1059.8 1345.7 1045.7C1347.3 1035.4 1347.7 1028.2 1348.1 1018.5C1348.6 1007.6 1348.6 994.5 1348.1 983.4C1347.7 973.4 1347.1 964.7 1345.7 955C1344.3 944.8 1342.1 933.8 1339.6 923.6C1337.2 913.7 1334.5 904.1 1331.2 894.5C1327.8 884.6 1324.4 875.7 1319.4 865.1C1313.1 851.8 1303.9 834.4 1295.5 821.3C1288 809.7 1279.5 799.1 1272.1 790.1C1266.1 782.8 1261.2 777.4 1254.9 771C1248 764 1239.7 756.5 1232.3 750.1C1225.4 744.3 1218.6 739.1 1211.9 734.2C1205.6 729.6 1200.3 725.9 1193 721.5C1183.9 715.9 1171.8 709.2 1160.9 704C1150.2 698.9 1138.9 694.4 1128.2 690.7C1118.4 687.2 1109 684.5 1099.3 682.1C1089.5 679.7 1078.3 677 1069.8 676.3C1063.4 675.8 1058.3 675.7 1053 676.9Z"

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
