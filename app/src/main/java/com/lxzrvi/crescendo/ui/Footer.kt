package com.lxzrvi.crescendo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import java.util.Calendar

private val Mark = FontFamily(Font(R.font.crescendo_mark))

@Composable
private fun Dot(tone: Color) = Box(Modifier.padding(horizontal = 9.dp).size(3.5.dp).background(tone.copy(.6f), CircleShape))

/** The signature at the foot of every tab. */
@Composable
fun Footer(tone: Color) {
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    Row(
        Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Crescendo", color = tone, fontSize = 19.sp, fontFamily = Mark)
        Dot(tone)
        Text("$year", color = tone.copy(.75f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Dot(tone)
        Text("lxzrvi", color = tone.copy(.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
