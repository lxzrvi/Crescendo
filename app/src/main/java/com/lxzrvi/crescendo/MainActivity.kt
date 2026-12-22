package com.lxzrvi.crescendo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.lxzrvi.crescendo.ui.nav.CrescendoNavBar
import com.lxzrvi.crescendo.ui.nav.NavTab
import com.lxzrvi.crescendo.ui.screens.HomeScreen
import com.lxzrvi.crescendo.ui.screens.LibraryScreen
import com.lxzrvi.crescendo.ui.screens.SearchScreen
import com.lxzrvi.crescendo.ui.screens.SettingsScreen
import com.lxzrvi.crescendo.ui.theme.CrescendoTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CrescendoTheme {
                CrescendoApp()
            }
        }
    }
}

/** Which full-screen page is visible: one of the pill tabs, or Search. */
private sealed interface Page {
    data class Tab(val tab: NavTab) : Page
    data object Search : Page
}

@Composable
fun CrescendoApp() {
    val hazeState = remember { HazeState() }

    var selectedTab by rememberSaveable { mutableStateOf(NavTab.Home) }
    var searchActive by rememberSaveable { mutableStateOf(false) }

    val page: Page = if (searchActive) Page.Search else Page.Tab(selectedTab)

    // Back closes search first, then falls back to Home before exiting.
    BackHandler(enabled = searchActive || selectedTab != NavTab.Home) {
        if (searchActive) searchActive = false else selectedTab = NavTab.Home
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Everything inside here is the blur SOURCE for the nav bar.
        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "page",
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
        ) { p ->
            when (p) {
                Page.Search -> SearchScreen()
                is Page.Tab -> when (p.tab) {
                    NavTab.Home -> HomeScreen()
                    NavTab.Library -> LibraryScreen()
                    NavTab.Settings -> SettingsScreen()
                }
            }
        }

        CrescendoNavBar(
            selectedTab = selectedTab,
            onTabSelected = { tab ->
                selectedTab = tab
                searchActive = false
            },
            searchActive = searchActive,
            onSearchClick = { searchActive = !searchActive },
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
