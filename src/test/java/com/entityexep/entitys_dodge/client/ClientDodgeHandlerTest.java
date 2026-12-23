package com.entityexep.entitys_dodge.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClientDodgeHandlerTest {
    private static final float EPS = 1.0E-4F;

    @BeforeEach
    @AfterEach
    void resetState() {
        ClientStaminaData.clear();
        ClientStaminaData.updateServerRules(Config.defaultsSnapshot(), false);
        ClientDodgeHandler.resetStateForTests();
    }

    @Test
    void staleSyncGuardIgnoresOldRequestIdUntilPredictionTimesOut() {
        ClientDodgeHandler.beginPredictionForTests(10, 25);

        assertTrue(ClientDodgeHandler.shouldIgnoreStaminaSync(9));
        assertFalse(ClientDodgeHandler.shouldIgnoreStaminaSync(10));

        // Starszy sync nie może nadpisać przewidywanego cooldownu
        ClientDodgeHandler.onServerCooldownSynced(3, 9);
        assertEquals(25, ClientDodgeHandler.getClientCooldownTicksForTests());

        // Sync odpowiadający aktywnej predykcji zostaje przyjęty
        ClientDodgeHandler.onServerCooldownSynced(4, 10);
        assertEquals(4, ClientDodgeHandler.getClientCooldownTicksForTests());

        // Po 20 tickach guard nadal działa (<= PREDICTION_TIMEOUT_TICKS)
        for (int i = 0; i < 20; i++) {
            ClientDodgeHandler.onClientTickPost(null, false);
        }
        assertTrue(ClientDodgeHandler.hasActivePredictionForTests());
        assertTrue(ClientDodgeHandler.shouldIgnoreStaminaSync(9));

        // Tick 21 wygasza predykcję i zdejmuje guard
        ClientDodgeHandler.onClientTickPost(null, false);
        assertFalse(ClientDodgeHandler.hasActivePredictionForTests());
        assertFalse(ClientDodgeHandler.shouldIgnoreStaminaSync(9));
    }

    @Test
    void lateConfirmAfterTimeoutDoesNotOverwriteSyncedCooldown() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );

        ClientStaminaData.onPredictedDodge(25, false);
        ClientDodgeHandler.beginPredictionForTests(1, 25);

        tickBoth(21);
        assertFalse(ClientDodgeHandler.hasActivePredictionForTests());
        assertEquals(3, ClientStaminaData.getCharges());
        assertEquals(0, ClientDodgeHandler.getClientCooldownTicksForTests());

        // Spóźniony StaminaSyncPayload ustawia realny pozostały cooldown z serwera (np. 3 ticki)
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(2, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(3, 25),
                false,
                1
        );
        assertEquals(2, ClientStaminaData.getCharges());
        assertEquals(3, ClientDodgeHandler.getClientCooldownTicksForTests());

        ClientDodgeHandler.setPendingRequestTicksForTests(5);

        // Regresja błędu 3.1: spóźnione potwierdzenie czyści pendingRequestTicks,
        // ale NIE nadpisuje cooldownu z powrotem na pełne 25 ticków
        assertTrue(ClientDodgeHandler.handleTimedOutConfirm(1));
        assertEquals(0, ClientDodgeHandler.getPendingRequestTicksForTests());
        assertEquals(3, ClientDodgeHandler.getClientCooldownTicksForTests());

        // Ponowne wywołanie dla już skonsumowanego requestId zwraca false
        assertFalse(ClientDodgeHandler.handleTimedOutConfirm(1));
    }

    @Test
    void lateConfirmAfterTimeoutDoesNotClobberNewActivePrediction() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );

        ClientStaminaData.onPredictedDodge(25, false);
        ClientDodgeHandler.beginPredictionForTests(1, 25);
        tickBoth(21);

        // Gracz zdążył już wysłać kolejną predykcję (requestId = 2)
        ClientStaminaData.onPredictedDodge(25, false);
        ClientDodgeHandler.beginPredictionForTests(2, 25);
        ClientDodgeHandler.setPendingRequestTicksForTests(4);

        assertTrue(ClientDodgeHandler.handleTimedOutConfirm(1));
        assertTrue(ClientDodgeHandler.hasActivePredictionForTests());
        assertEquals(4, ClientDodgeHandler.getPendingRequestTicksForTests());
        assertEquals(25, ClientDodgeHandler.getClientCooldownTicksForTests());

        // Snapshot rollbacku nowej predykcji nie został wyczyszczony przez stary confirm
        ClientStaminaData.rollbackPrediction();
        assertEquals(3, ClientStaminaData.getCharges());
    }

    @Test
    void staleSyncDuringActivePredictionRefreshesRollbackSnapshot() {
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(3, 3, 0, 41, 0),
                new StaminaSyncPayload.CooldownState(0, 25),
                false,
                0
        );

        ClientStaminaData.onPredictedDodge(25, false);
        ClientDodgeHandler.beginPredictionForTests(5, 25);

        // Stary sync (requestId = 4) zostaje zatrzymany na warstwie wizualnej, ale odświeża prePrediction
        ClientStaminaData.updateFromServer(
                new StaminaSyncPayload.StaminaState(2, 3, 10, 41, 0),
                new StaminaSyncPayload.CooldownState(12, 25),
                false,
                4
        );
        assertEquals(2, ClientStaminaData.getCharges());
        assertEquals(25, ClientDodgeHandler.getClientCooldownTicksForTests());

        ClientStaminaData.rollbackPrediction();
        assertEquals(2, ClientStaminaData.getCharges());
        assertEquals(12, ClientStaminaData.getCooldownTicks());
    }

    @Test
    void evictsOldestTimedOutRequestIdAfterCapacityLimit() {
        for (int requestId = 1; requestId <= 9; requestId++) {
            ClientDodgeHandler.beginPredictionForTests(requestId, 25);
            tickBoth(21);
        }

        // Pojemność kolejki to 8 -> ID 1 zostało wyparte, ID 2..9 pozostają
        assertFalse(ClientDodgeHandler.handleTimedOutConfirm(1));
        assertTrue(ClientDodgeHandler.handleTimedOutConfirm(2));
        assertTrue(ClientDodgeHandler.handleTimedOutConfirm(9));
    }

    @Test
    void tracksBlockedStateAcrossCooldownPendingAndPrediction() {
        assertFalse(ClientDodgeHandler.isDodgeBlocked());

        ClientDodgeHandler.onServerCooldownSynced(1, 0);
        assertTrue(ClientDodgeHandler.isDodgeBlocked());
        ClientDodgeHandler.onClientTickPost(null, false);
        assertFalse(ClientDodgeHandler.isDodgeBlocked());

        ClientDodgeHandler.setPendingRequestTicksForTests(1);
        assertTrue(ClientDodgeHandler.isDodgeBlocked());
        ClientDodgeHandler.onClientTickPost(null, false);
        assertFalse(ClientDodgeHandler.isDodgeBlocked());

        ClientDodgeHandler.beginPredictionForTests(3, 0);
        assertTrue(ClientDodgeHandler.isDodgeBlocked());
    }

    @Test
    void computesDolphinLeapPitchFromVectorWithClamping() {
        assertEquals(0.0F, ClientDodgeHandler.computePitchFromVector(0.0, 0.0, 0.0), EPS);
        assertEquals(0.0F, ClientDodgeHandler.computePitchFromVector(1.0, 0.0, 0.0), EPS);
        assertEquals(45.0F, ClientDodgeHandler.computePitchFromVector(1.0, 1.0, 0.0), EPS);
        assertEquals(-45.0F, ClientDodgeHandler.computePitchFromVector(1.0, -1.0, 0.0), EPS);
        assertEquals(45.0F, ClientDodgeHandler.computePitchFromVector(0.0, 0.20, 0.0), EPS);
        assertEquals(65.0F, ClientDodgeHandler.computePitchFromVector(0.0, 10.0, 0.0), EPS);
        assertEquals(-65.0F, ClientDodgeHandler.computePitchFromVector(0.0, -10.0, 0.0), EPS);
    }

    private static void tickBoth(int ticks) {
        for (int i = 0; i < ticks; i++) {
            ClientStaminaData.tick();
            ClientDodgeHandler.onClientTickPost(null, false);
        }
    }
}