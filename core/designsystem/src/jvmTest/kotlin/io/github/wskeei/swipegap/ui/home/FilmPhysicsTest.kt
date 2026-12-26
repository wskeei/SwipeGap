package io.github.wskeei.swipegap.ui.home

import org.junit.Assert.*
import org.junit.Test

class FilmPhysicsTest {
    @Test fun reducedMotionSuppressesPerspectiveAndInertia() {
        val still = FilmPhysics.stickerPose(3, 20f, true, 0f, true)
        assertEquals(still, FilmPhysics.stickerPose(3, 20f, true, 2000f, true))
        assertEquals(0f, still.rotationY, 0f)
        assertEquals(0f, still.rotationZ, 0f)
    }

    @Test fun overscrollIsReversibleOnBothEdges() {
        for (position in listOf(-60f, -1f, 0f, 50f, 100f, 200f)) {
            val visible = FilmPhysics.rubberBand(position, 100f)
            assertEquals(position, FilmPhysics.inverseRubberBand(visible, 100f), 0.001f)
        }
    }
}
