package com.lxzrvi.crescendo.ui.onboarding

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.components.CrescendoMark
import com.lxzrvi.crescendo.ui.components.DesignStyleSelector
import com.lxzrvi.crescendo.ui.theme.UiStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

@Composable
internal fun SetupIdentityScreen(
    style: UiStyle,
    onStyleChange: (UiStyle) -> Unit,
    input: HazeInput.Sources,
    liveBlur: Boolean,
    markVisible: Boolean,
    onMarkPositioned: (Offset) -> Unit,
    onContinue: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val initial = remember(context) { context.getSharedPreferences("profile", Context.MODE_PRIVATE).getString("name", "").orEmpty() }
    var name by rememberSaveable { mutableStateOf(initial.take(28)) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f,
        spring(dampingRatio = 0.78f, stiffness = 420f), label = "setupButtonPress")
    val glass = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(22.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center) {
        // The setup's real mark is the start of the existing loader transition.
        CrescendoMark(Modifier.size(WELCOME_MARK_SIZE_DP.dp).onGloballyPositioned { coordinates ->
            val origin = coordinates.positionInRoot()
            onMarkPositioned(origin + Offset(coordinates.size.width / 2f, coordinates.size.height / 2f))
        }.graphicsLayer { alpha = if (markVisible) 1f else 0f }, tint = colors.onBackground)
        Spacer(Modifier.height(12.dp))
        Text("MAKE IT YOURS", color = colors.primary, fontSize = 11.sp,
            letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("Your music.\nYour Crescendo.", color = colors.onBackground,
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
        Spacer(Modifier.height(10.dp))
        Text("Let's make this space feel like you. You can change everything later in Settings.",
            color = colors.onBackground.copy(alpha = 0.68f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(value = name, onValueChange = { name = it.take(28) },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("What should we call you?") }, placeholder = { Text("Your name") },
            shape = MaterialTheme.shapes.large)
        Spacer(Modifier.height(24.dp))
        Text("Choose your style", color = colors.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(5.dp))
        Text("Preview it live. All screens and controls follow your choice.",
            color = colors.onBackground.copy(alpha = 0.62f), fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        DesignStyleSelector(style, onStyleChange, input = input, liveBlur = liveBlur)
        Spacer(Modifier.height(28.dp))
        val ready = name.trim().isNotEmpty()
        Box(Modifier.fillMaxWidth().height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (ready) 1f else 0.45f }
            .clip(RoundedCornerShape(22.dp))
            .then(if (liveBlur) Modifier.hazeBlur(input = input, style = glass,
                performanceMode = HazePerformanceMode.Balanced) else Modifier)
            .background(colors.primary.copy(alpha = if (liveBlur) 0.78f else 1f))
            .border(0.8.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(22.dp))
            .clickable(enabled = ready, interactionSource = interaction, indication = null, role = Role.Button) {
                onContinue(name.trim())
            }, contentAlignment = Alignment.Center) {
            Text("Continue", color = colors.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}
