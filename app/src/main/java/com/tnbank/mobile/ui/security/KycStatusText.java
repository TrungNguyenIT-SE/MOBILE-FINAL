package com.tnbank.mobile.ui.security;

import androidx.annotation.StringRes;

import com.tnbank.mobile.R;

import java.util.Locale;

/** Maps backend status codes to concise, user-facing Vietnamese labels. */
public final class KycStatusText {
    private KycStatusText() {}

    @StringRes
    public static int resourceFor(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "NOT_SUBMITTED":
                return R.string.ekyc_not_submitted;
            case "SUBMITTED":
                return R.string.ekyc_submitted;
            case "APPROVED":
                return R.string.ekyc_approved;
            case "REJECTED":
                return R.string.ekyc_rejected;
            case "RESUBMISSION_REQUIRED":
                return R.string.ekyc_resubmission_required;
            default:
                return R.string.ekyc_status_unknown;
        }
    }
}
