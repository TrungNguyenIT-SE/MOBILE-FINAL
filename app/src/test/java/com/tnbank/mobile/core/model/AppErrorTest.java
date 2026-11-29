package com.tnbank.mobile.core.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class AppErrorTest {
    @Test
    public void exposesSafeAndTechnicalMessagesSeparately() {
        AppError error = new AppError(
                "TIMEOUT",
                "Yêu cầu mất quá nhiều thời gian.",
                "Socket timeout after configured deadline",
                true
        );

        assertEquals("TIMEOUT", error.getCode());
        assertEquals("Yêu cầu mất quá nhiều thời gian.", error.getUserMessage());
        assertEquals("Socket timeout after configured deadline", error.getTechnicalMessage());
        assertTrue(error.isRetryable());
    }
}
