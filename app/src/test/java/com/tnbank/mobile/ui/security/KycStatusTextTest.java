package com.tnbank.mobile.ui.security;

import static org.junit.Assert.assertEquals;

import com.tnbank.mobile.R;

import org.junit.Test;

public final class KycStatusTextTest {
    @Test
    public void mapsBackendCodesToUserFacingLabels() {
        assertEquals(R.string.ekyc_not_submitted, KycStatusText.resourceFor("NOT_SUBMITTED"));
        assertEquals(R.string.ekyc_submitted, KycStatusText.resourceFor(" submitted "));
        assertEquals(R.string.ekyc_approved, KycStatusText.resourceFor("APPROVED"));
        assertEquals(R.string.ekyc_rejected, KycStatusText.resourceFor("REJECTED"));
        assertEquals(R.string.ekyc_resubmission_required,
                KycStatusText.resourceFor("RESUBMISSION_REQUIRED"));
    }

    @Test
    public void unknownOrMissingStatusUsesSafeLabel() {
        assertEquals(R.string.ekyc_status_unknown, KycStatusText.resourceFor(null));
        assertEquals(R.string.ekyc_status_unknown, KycStatusText.resourceFor("unexpected"));
    }
}
