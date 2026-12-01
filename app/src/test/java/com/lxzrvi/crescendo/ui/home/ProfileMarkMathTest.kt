package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileMarkMathTest {
    @Test fun closedLobesStartAtTheAvatarAndOpenIntoTheLauncherSquare() {
        for (lobe in ProfileLobe.entries) {
            val closed = profileLobeOffset(0f, lobe, false)
            assertEquals(0f, closed.x, 0.001f)
            assertEquals(0f, closed.y, 0.001f)
        }
        val edit = profileLobeOffset(1f, ProfileLobe.Edit, false)
        val settings = profileLobeOffset(1f, ProfileLobe.Settings, false)
        val feedback = profileLobeOffset(1f, ProfileLobe.Feedback, false)
        assertEquals(-78.567f, edit.x, 0.01f)
        assertEquals(0f, edit.y, 0.01f)
        assertEquals(-78.567f, settings.x, 0.01f)
        assertEquals(78.567f, settings.y, 0.01f)
        assertEquals(0f, feedback.x, 0.01f)
        assertEquals(78.567f, feedback.y, 0.01f)
    }

    @Test fun fluidStretchDisappearsAtBothEndpoints() {
        assertEquals(1f, profileMarkMotion(0f).stretchX, 0.0001f)
        assertEquals(1f, profileMarkMotion(1f).stretchX, 0.0001f)
        assertEquals(1f, profileMarkMotion(0f).stretchY, 0.0001f)
        assertEquals(1f, profileMarkMotion(1f).stretchY, 0.0001f)
        assertTrue(profileMarkMotion(0.5f).stretchX > 1f)
        assertTrue(profileMarkMotion(0.5f).stretchY < 1f)
    }

    @Test fun rotationAndOvershootStayAnchoredAndMirrorInRtl() {
        assertTrue(profileMarkMotion(0f).sine < profileMarkMotion(1f).sine)
        for (progress in listOf(0.25f, 0.6f, 1f, 1.08f)) for (lobe in ProfileLobe.entries) {
            val leftToRight = profileLobeOffset(progress, lobe, false)
            val rightToLeft = profileLobeOffset(progress, lobe, true)
            assertEquals(-leftToRight.x, rightToLeft.x, 0.001f)
            assertEquals(leftToRight.y, rightToLeft.y, 0.001f)
        }
        assertTrue(profileLobeOffset(1.08f, ProfileLobe.Settings, false).y >
            profileLobeOffset(1f, ProfileLobe.Settings, false).y)
    }
}
