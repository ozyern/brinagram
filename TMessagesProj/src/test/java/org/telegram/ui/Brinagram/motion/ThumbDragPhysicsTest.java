package org.telegram.ui.Brinagram.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ThumbDragPhysicsTest {

    private static final float FRAME = 1f / 120f;

    private static ThumbDragPhysics at(float x, float width) {
        final ThumbDragPhysics physics = new ThumbDragPhysics();
        physics.snap(x, width);
        return physics;
    }

    private static void run(ThumbDragPhysics physics, float seconds) {
        for (float t = 0; t < seconds; t += FRAME) {
            physics.step(FRAME, 1f);
        }
    }

    @Test
    public void restsFlatUntilAimed() {
        final ThumbDragPhysics physics = at(100, 80);
        run(physics, 0.2f);
        assertTrue(physics.isResting());
        assertEquals(0f, physics.lift(), 0f);
        assertEquals(100f, physics.x(), 0f);
    }

    @Test
    public void tapRisesGlidesAndSettlesExactly() {
        final ThumbDragPhysics physics = at(100, 80);
        physics.glide(400, 120);
        float highest = 0f;
        for (int i = 0; i < 240; i++) {
            physics.step(FRAME, 1f);
            highest = Math.max(highest, physics.lift());
        }
        assertTrue("rose to " + highest, highest > 0.85f);
        assertTrue(physics.isResting());
        assertEquals(400f, physics.x(), 0f);
        assertEquals(120f, physics.width(), 0f);
        assertEquals(0f, physics.lift(), 0f);
        assertEquals(0f, physics.stretch(), 0f);
    }

    @Test
    public void heldThumbStaysLiftedUntilReleased() {
        final ThumbDragPhysics physics = at(100, 80);
        physics.hold();
        run(physics, 0.6f);
        assertTrue(physics.lift() > 0.95f);
        physics.release();
        run(physics, 1.5f);
        assertTrue(physics.isResting());
    }

    @Test
    public void dragPastTheEdgeOnlyGivesALittle() {
        final ThumbDragPhysics physics = at(100, 80);
        physics.setRange(100, 500);
        physics.hold();
        physics.drag(5000, 80);
        run(physics, 0.6f);
        assertTrue(physics.x() > 500f);
        assertTrue("went to " + physics.x(), physics.x() < 500f + 80f * 0.3f);
    }

    @Test
    public void stretchesWithSpeedAndRecovers() {
        final ThumbDragPhysics physics = at(0, 80);
        physics.glide(900, 80);
        float widest = 0f;
        for (int i = 0; i < 40; i++) {
            physics.step(FRAME, 1f);
            widest = Math.max(widest, physics.stretch());
        }
        assertTrue("stretched " + widest, widest > 0.3f);
        run(physics, 2f);
        assertEquals(0f, physics.stretch(), 0f);
    }

    @Test
    public void frameRateDoesNotChangeThePath() {
        final ThumbDragPhysics fast = at(0, 80), slow = at(0, 80);
        fast.glide(300, 80);
        slow.glide(300, 80);
        for (int i = 0; i < 12; i++) {
            fast.step(1f / 120f, 1f);
            if (i % 2 == 1) {
                slow.step(1f / 60f, 1f);
            }
        }
        assertEquals(slow.x(), fast.x(), 0.5f);
    }

    @Test
    public void scrollingTheTrackKeepsTheGlideGoing() {
        final ThumbDragPhysics physics = at(100, 80);
        physics.glide(400, 80);
        run(physics, 0.05f);
        final float before = physics.x();
        physics.shift(-50);
        assertEquals(before - 50f, physics.x(), 0.001f);
        assertFalse(physics.isResting());
        run(physics, 2f);
        assertEquals(350f, physics.x(), 0f);
    }
}
