package com.lxzrvi.crescendo.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.ui.Ios

/** The colour and picture of a list kept by the app itself. */
data class LibraryLook(val icon: ImageVector, val accent: Color)

fun libraryLook(id: String): LibraryLook? = when (id) {
    LocalStore.LIKED -> LibraryLook(Ios.Heart, Color(0xFFE0527A))
    LocalStore.HISTORY -> LibraryLook(Ios.History, Color(0xFF7A6BE0))
    LocalStore.DOWNLOADS -> LibraryLook(Ios.Download, Color(0xFF2E9E6B))
    else -> null
}

val NewPlaylistLook by lazy { LibraryLook(Ios.Plus, Color(0xFFD9822B)) }

/** A square card in its own colour; the same one heads the list's page. */
@Composable
fun LibraryCard(look: LibraryLook, name: String, detail: String, modifier: Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(lerp(look.accent, Color.White, .22f), look.accent, lerp(look.accent, Color.Black, .5f))))
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
    ) {
        Icon(look.icon, null, tint = Color.White.copy(.13f), modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).fillMaxSize(.55f))
        Icon(look.icon, null, tint = Color.White, modifier = Modifier.padding(18.dp).size(30.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = Color.White.copy(.82f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
