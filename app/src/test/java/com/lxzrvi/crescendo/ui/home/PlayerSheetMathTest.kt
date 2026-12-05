package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSheetMathTest {
    @Test fun bothDragDirectionsUseOneClampedProgress() {
        val open = sheetProgressAfterDrag(0f, 200f, 800)
        assertEquals(0.25f, open, 0.0001f)
        assertEquals(0.125f, sheetProgressAfterDrag(open, -100f, 800), 0.0001f)
        assertEquals(1f, sheetProgressAfterDrag(0.9f, 800f, 800), 0.0001f)
        assertEquals(0f, sheetProgressAfterDrag(0.1f, -800f, 800), 0.0001f)
    }

    @Test fun dockLiftsBeforeTheFullPlayerSlidesInWithoutFading() {
        assertEquals(0f, miniPlayerLiftProgress(0f), 0.0001f)
        assertEquals(1f, miniPlayerLiftProgress(0.18f), 0.0001f)
        assertEquals(0f, playerSheetRevealProgress(0.18f), 0.0001f)
        assertEquals(0.5f, playerSheetRevealProgress(0.59f), 0.0001f)
        assertEquals(1f, playerSheetRevealProgress(1f), 0.0001f)
    }

    @Test fun miniDragDiscardsOverscrollAndReversesWithoutJumping() {
        assertEquals(550, miniSheetDragRange(1000))
        assertEquals(1, miniSheetDragRange(0))
        val remaining = miniSheetDragRange(1000) * (1f - 0.2f)
        assertEquals(440f, miniSheetAppliedDelta(0f, 500f, remaining), 0.001f)
        assertEquals(0f, miniSheetAppliedDelta(500f, 480f, remaining), 0.001f)
        assertEquals(-20f, miniSheetAppliedDelta(480f, 420f, remaining), 0.001f)
        assertEquals(0f, miniSheetAppliedDelta(0f, -20f, remaining), 0.001f)
    }

    @Test fun coverAndBackdropFollowTheSamePhysicalSwipeInEitherDirection() {
        val left = playerSwipeFrame(-100f, 400, true)
        assertEquals(300f, left.incomingOffsetPx, 0.001f)
        assertEquals(0.25f, left.backdropBlend, 0.001f)
        val right = playerSwipeFrame(100f, 400, true)
        assertEquals(-300f, right.incomingOffsetPx, 0.001f)
        assertEquals(0.25f, right.backdropBlend, 0.001f)
        assertEquals(1f, playerSwipeFrame(-900f, 400, true).backdropBlend, 0.001f)
        assertEquals(0f, playerSwipeFrame(-200f, 400, false).backdropBlend, 0.001f)
    }

    @Test fun predictiveBackScalesRoundsAndOffsetsWithoutLeavingTheSheet() {
        assertEquals(1f, sheetBackScale(0f), 0.0001f)
        assertEquals(0.94f, sheetBackScale(0.5f), 0.0001f)
        assertEquals(0.88f, sheetBackScale(1f), 0.0001f)
        assertEquals(14f, sheetBackOffsetDp(0.5f), 0.0001f)
        assertEquals(40f, sheetBackCornerDp(1f), 0.0001f)
        assertEquals(1f, sheetBackScale(-1f), 0.0001f)
        assertEquals(28f, sheetBackOffsetDp(2f), 0.0001f)
    }

    @Test fun theSameControlViewportReservesDetailSpaceEvenOnShortScreens() {
        val height = 400f
        val status = 24f
        val nav = 24f
        val bottom = 8f
        val viewport = playerControlsViewportLimitDp(height, status, nav, bottom)
        assertEquals(108f, viewport, 0.001f)
        val panelBottom = height - nav - bottom - viewport - PLAYER_DETAIL_GAP_DP
        assertEquals(96f, panelBottom - (status + PLAYER_DETAIL_TOP_DP), 0.001f)
        // There is deliberately no mode argument: opening lyrics or queue cannot move controls.
        assertEquals(viewport, playerControlsViewportLimitDp(height, status, nav, bottom), 0.001f)
    }

    @Test fun homeStatusEffectFadesInWithScrollOtherPagesStayVisible() {
        assertEquals(0.92f, statusScrollStrength(true, 0, 0), 0.0001f)
        assertEquals(0.96f, statusScrollStrength(true, 0, 32), 0.0001f)
        assertEquals(1f, statusScrollStrength(true, 0, 64), 0.0001f)
        assertEquals(1f, statusScrollStrength(true, 1, 0), 0.0001f)
        assertEquals(1f, statusScrollStrength(false, 0, 0), 0.0001f)
        assertEquals(0.92f, statusScrollStrength(true, 0, -10), 0.0001f)
    }
}
