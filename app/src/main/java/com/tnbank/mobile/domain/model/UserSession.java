package com.tnbank.mobile.domain.model;

import androidx.annotation.NonNull;

public final class UserSession {
    private final String uid;
    private final String email;
    private final UserRole role;
    private final UserStatus status;

    public UserSession(String uid, String email, UserRole role, UserStatus status) {
        this.uid = uid == null ? "" : uid;
        this.email = email == null ? "" : email;
        this.role = role == null ? UserRole.GUEST : role;
        this.status = status == null ? UserStatus.UNKNOWN : status;
    }

    public static UserSession guest() {
        return new UserSession("", "", UserRole.GUEST, UserStatus.UNKNOWN);
    }

    @NonNull public String getUid() { return uid; }
    @NonNull public String getEmail() { return email; }
    @NonNull public UserRole getRole() { return role; }
    @NonNull public UserStatus getStatus() { return status; }
    public boolean isAuthenticated() { return !uid.isEmpty() && role != UserRole.GUEST; }
    public boolean isActive() { return status == UserStatus.ACTIVE; }
}
