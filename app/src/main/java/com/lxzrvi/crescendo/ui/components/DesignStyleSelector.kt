package com.lxzrvi.crescendo.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.theme.UiStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** A shared style chooser: selection applies live to the entire current theme. */
@Composable
internal fun DesignStyleSelector(
    current: UiStyle,
    onSelect: (UiStyle) -> Unit,
    modifier: Modifier = Modifier,
    input: HazeInput.Sources? = null,
    liveBlur: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val glass = remember { HazeBlurStyle {
        blurEnabled(true); blurRadius(18.dp); backgroundColor(Color.Transparent); noiseFactor(0f)
        colorEffects(emptyList()); fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
    } }
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        UiStyle.entries.forEach { style ->
            val selected = current == style
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.97f else 1f,
                spring(dampingRatio = 0.8f, stiffness = 450f), label = "stylePress")
            val fill by animateColorAsState(colors.onSurface.copy(alpha = if (selected) 0.11f else 0.045f),
                label = "styleFill")
            val borderColor by animateColorAsState(if (selected) colors.primary else colors.onSurface.copy(alpha = 0.12f),
                label = "styleBorder")
            val accent = when (style) {
                UiStyle.Crescendo -> Color(0xFFF45B68)
                UiStyle.MaterialYou -> Color(0xFFB19BEE)
                UiStyle.Ios -> Color(0xFF4DA2FF)
            }
            val shape = RoundedCornerShape(if (style == UiStyle.MaterialYou) 20.dp else 14.dp)
            Column(Modifier.weight(1f).graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
                .then(if (input != null && liveBlur) Modifier.hazeBlur(input = input, style = glass,
                    performanceMode = HazePerformanceMode.Balanced) else Modifier)
                .background(fill)
                .border(if (selected) 1.5.dp else 0.6.dp, borderColor, shape)
                .selectable(selected = selected, interactionSource = interaction, indication = null,
                    role = Role.RadioButton, onClick = { onSelect(style) })
                .semantics { contentDescription = "${style.label}, ${style.description}" }
                .padding(horizontal = 9.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(17.dp).clip(if (style == UiStyle.Ios) CircleShape else RoundedCornerShape(5.dp))
                        .background(accent))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.65f)))
                        Box(Modifier.fillMaxWidth(0.52f).height(3.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.25f)))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(style.label, color = colors.onSurface, fontSize = 11.sp, lineHeight = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
