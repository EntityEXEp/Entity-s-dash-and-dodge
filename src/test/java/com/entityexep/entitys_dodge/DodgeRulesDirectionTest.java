package com.entityexep.entitys_dodge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DodgeRulesDirectionTest {
    private static final double EPS = 1.0E-5;

    @Test
    void resolvesHorizontalCardinalDirectionsAcrossYaws() {
        // yaw 0 = południe (+Z), lewo = wschód (+X)
        assertVec(0.0, 0.0, 1.0, DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 1, 0, false));
        assertVec(0.0, 0.0, -1.0, DodgeRules.resolveDodgeDirection(0.0F, 0.0F, -1, 0, false));
        assertVec(1.0, 0.0, 0.0, DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 0, 1, false));
        assertVec(-1.0, 0.0, 0.0, DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 0, -1, false));

        // yaw 90 = zachód (-X), lewo = południe (+Z)
        assertVec(-1.0, 0.0, 0.0, DodgeRules.resolveDodgeDirection(90.0F, 0.0F, 1, 0, false));
        assertVec(0.0, 0.0, 1.0, DodgeRules.resolveDodgeDirection(90.0F, 0.0F, 0, 1, false));

        // yaw -90 = wschód (+X), yaw 180 = północ (-Z)
        assertVec(1.0, 0.0, 0.0, DodgeRules.resolveDodgeDirection(-90.0F, 0.0F, 1, 0, false));
        assertVec(0.0, 0.0, -1.0, DodgeRules.resolveDodgeDirection(180.0F, 0.0F, 1, 0, false));
    }

    @Test
    void normalizesDiagonalAndReturnsNullForZeroInput() {
        double invSqrt2 = 1.0 / Math.sqrt(2.0);
        Vec3 diag = DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 1, 1, false);
        assertNotNull(diag);
        assertEquals(1.0, diag.length(), EPS);
        assertVec(invSqrt2, 0.0, invSqrt2, diag);

        assertNull(DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 0, 0, false));
        assertNull(DodgeRules.resolveDodgeDirection(45.0F, 30.0F, 0, 0, true));
    }

    @Test
    void resolves3DSwimDirectionsIncludingDiagonals() {
        double invSqrt2 = 1.0 / Math.sqrt(2.0);
        // pitch -90 = patrzenie pionowo w górę (+Y)
        assertVec(0.0, 1.0, 0.0, DodgeRules.resolveDodgeDirection(0.0F, -90.0F, 1, 0, true));
        // pitch +90 = patrzenie pionowo w dół (-Y)
        assertVec(0.0, -1.0, 0.0, DodgeRules.resolveDodgeDirection(0.0F, 90.0F, 1, 0, true));
        // pitch -90 + ruch w przód i w lewo = (1, 1, 0) znormalizowane
        assertVec(invSqrt2, invSqrt2, 0.0, DodgeRules.resolveDodgeDirection(0.0F, -90.0F, 1, 1, true));
        // pitch 0 + ruch w przód i w lewo = (1, 0, 1) znormalizowane
        assertVec(invSqrt2, 0.0, invSqrt2, DodgeRules.resolveDodgeDirection(0.0F, 0.0F, 1, 1, true));
    }

    @Test
    void convertsSecondsToTicksWithRoundingEdges() {
        assertEquals(0, Config.secondsToTicks(-1.0));
        assertEquals(0, Config.secondsToTicks(0.0));
        assertEquals(0, Config.secondsToTicks(0.024));
        assertEquals(1, Config.secondsToTicks(0.025));
        assertEquals(1, Config.secondsToTicks(0.05));
        assertEquals(7, Config.secondsToTicks(0.35));
        assertEquals(25, Config.secondsToTicks(1.25));
        assertEquals(41, Config.secondsToTicks(2.05));
        assertEquals(47, Config.secondsToTicks(2.35));
    }

    private static void assertVec(double x, double y, double z, Vec3 actual) {
        assertNotNull(actual);
        assertEquals(x, actual.x, EPS, "x");
        assertEquals(y, actual.y, EPS, "y");
        assertEquals(z, actual.z, EPS, "z");
    }
}