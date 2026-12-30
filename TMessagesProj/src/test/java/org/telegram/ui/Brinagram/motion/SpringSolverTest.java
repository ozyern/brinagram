package org.telegram.ui.Brinagram.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SpringSolverTest {

    @Test
    public void startsWhereItWasLeftAndComesToRest() {
        for (float ratio : new float[] {0.5f, 0.84f, 1f}) {
            assertEquals(0.4f, SpringSolver.distance(0.4f, -3f, 340f, ratio, 0f), 1e-6f);
            assertEquals(-3f, SpringSolver.velocity(0.4f, -3f, 340f, ratio, 0f), 1e-4f);
            final float rest = SpringSolver.settleTime(0.4f, -3f, 340f, ratio, 0.001f);
            for (float t = rest; t < rest + 1f; t += 0.01f) {
                assertTrue(Math.abs(SpringSolver.distance(0.4f, -3f, 340f, ratio, t)) <= 0.0012f);
            }
        }
    }

    @Test
    public void smallStepsAndOneLargeStepAgree() {
        float x = 1f, v = 2f;
        for (int i = 0; i < 24; i++) {
            final float nextX = SpringSolver.distance(x, v, 340f, 0.84f, 1f / 120f);
            v = SpringSolver.velocity(x, v, 340f, 0.84f, 1f / 120f);
            x = nextX;
        }
        assertEquals(SpringSolver.distance(1f, 2f, 340f, 0.84f, 0.2f), x, 1e-4f);
    }

    @Test
    public void reversedPageKeepsPositionAndSpeed() {
        final ParallelTransitionCoordinator page = new ParallelTransitionCoordinator();
        page.handOver(0.3f, 1.5f);
        page.begin();
        page.advance(1_000_000_000L);
        assertEquals(0.3f, page.value(), 1e-5f);
        page.advance(1_008_000_000L);
        assertTrue(page.value() > 0.3f);
        long now = 1_008_000_000L;
        int frames = 0;
        while (page.advance(now += 8_000_000L)) {
            assertTrue(++frames < 200);
        }
        assertEquals(1f, page.value(), 0f);
    }
}
