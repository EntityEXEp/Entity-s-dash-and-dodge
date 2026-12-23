package com.entityexep.entitys_dodge.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClientConfigTest {
    @Test
    void validatesHexStrings() {
        assertTrue(ClientConfig.isValidHex("#38BDF8"));
        assertTrue(ClientConfig.isValidHex("#abcdef"));
        assertTrue(ClientConfig.isValidHex("#000000"));
        assertTrue(ClientConfig.isValidHex("#FFFFFF"));
        // Obecne zachowanie: akceptuje również 6 znaków hex bez prefiksu '#'
        assertTrue(ClientConfig.isValidHex("38BDF8"));

        assertFalse(ClientConfig.isValidHex(null));
        assertFalse(ClientConfig.isValidHex(123456));
        assertFalse(ClientConfig.isValidHex(""));
        assertFalse(ClientConfig.isValidHex("#"));
        assertFalse(ClientConfig.isValidHex("#12345"));
        assertFalse(ClientConfig.isValidHex("#1234567"));
        assertFalse(ClientConfig.isValidHex("#GGGGGG"));
        assertFalse(ClientConfig.isValidHex("#38BDF8 "));
    }

    @Test
    void parsesHexOrFallsBack() {
        assertEquals(0x000000, ClientConfig.parseHexOrDefault("#000000", 0xFFFFFF));
        assertEquals(0xFFFFFF, ClientConfig.parseHexOrDefault("#FFFFFF", 0x000000));
        assertEquals(0x38BDF8, ClientConfig.parseHexOrDefault("#38BDF8", 0xFFFFFF));
        assertEquals(0x00FFAA, ClientConfig.parseHexOrDefault("00ffaa", 0xFFFFFF));
        assertEquals(0x123456, ClientConfig.parseHexOrDefault("invalid", 0x123456));
        assertEquals(0x123456, ClientConfig.parseHexOrDefault(null, 0x123456));
    }
}