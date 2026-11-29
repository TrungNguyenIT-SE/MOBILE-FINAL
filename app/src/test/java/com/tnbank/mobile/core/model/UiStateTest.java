package com.tnbank.mobile.core.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class UiStateTest {
    @Test
    public void loading_isNotTerminalAndHasNoPayload() {
        UiState<String> state = UiState.loading();

        assertEquals(UiState.Status.LOADING, state.getStatus());
        assertNull(state.getData());
        assertNull(state.getError());
        assertFalse(state.isTerminal());
    }

    @Test
    public void success_containsDataAndIsTerminal() {
        UiState<String> state = UiState.success("ready");

        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals("ready", state.getData());
        assertNull(state.getError());
        assertTrue(state.isTerminal());
    }

    @Test
    public void error_containsAppErrorAndIsTerminal() {
        AppError error = new AppError(
                "NETWORK_UNAVAILABLE",
                "Không có kết nối mạng.",
                "Validated network capability is absent",
                true
        );

        UiState<String> state = UiState.error(error);

        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(error, state.getError());
        assertNull(state.getData());
        assertTrue(state.isTerminal());
    }
}
