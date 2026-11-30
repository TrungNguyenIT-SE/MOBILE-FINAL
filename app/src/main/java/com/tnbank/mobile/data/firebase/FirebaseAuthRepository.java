package com.tnbank.mobile.data.firebase;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserSession;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.domain.repository.AuthRepository;

import java.util.Locale;
import java.util.Map;

public final class FirebaseAuthRepository implements AuthRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private volatile UserSession cachedSession = UserSession.guest();

    public FirebaseAuthRepository(FirebaseAuth auth, FirebaseFirestore firestore) {
        this.auth = auth;
        this.firestore = firestore;
    }

    @Override
    public void signIn(String email, String password, ResultCallback<UserSession> callback) {
        auth.signInWithEmailAndPassword(email.trim().toLowerCase(Locale.ROOT), password)
                .addOnSuccessListener(result -> loadAndValidate(result.getUser(), callback))
                .addOnFailureListener(error -> callback.onError(FirebaseErrorMapper.map((Exception) error)));
    }

    @Override
    public void restoreSession(ResultCallback<UserSession> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            cachedSession = UserSession.guest();
            callback.onSuccess(cachedSession);
            return;
        }
        loadAndValidate(currentUser, callback);
    }

    private void loadAndValidate(FirebaseUser user, ResultCallback<UserSession> callback) {
        if (user == null) {
            signOut();
            callback.onError(new AppError("NO_USER", "Không thể xác định người dùng.", "FirebaseUser is null", false));
            return;
        }
        user.getIdToken(true).addOnSuccessListener(tokenResult -> {
            Map<String, Object> claims = tokenResult.getClaims();
            UserRole claimRole = UserRole.fromServer(stringValue(claims.get("role")));
            firestore.collection("users").document(user.getUid()).get()
                    .addOnSuccessListener(snapshot -> validateUserDocument(user, claimRole, snapshot, callback))
                    .addOnFailureListener(error -> {
                        signOut();
                        callback.onError(FirebaseErrorMapper.map((Exception) error));
                    });
        }).addOnFailureListener(error -> {
            signOut();
            callback.onError(FirebaseErrorMapper.map((Exception) error));
        });
    }

    private void validateUserDocument(
            FirebaseUser user,
            UserRole claimRole,
            DocumentSnapshot snapshot,
            ResultCallback<UserSession> callback
    ) {
        if (!snapshot.exists()) {
            signOut();
            callback.onError(new AppError("PROFILE_MISSING", "Tài khoản chưa được cấp hồ sơ TNBANK.", "users document missing", false));
            return;
        }
        UserRole role = UserRole.fromServer(snapshot.getString("role"));
        UserStatus status = UserStatus.fromServer(snapshot.getString("status"));
        if (role == UserRole.GUEST || role != claimRole) {
            signOut();
            callback.onError(new AppError("ROLE_INVALID", "Quyền tài khoản chưa hợp lệ.", "role claim mismatch", false));
            return;
        }
        if (status != UserStatus.ACTIVE) {
            signOut();
            String message = status == UserStatus.LOCKED
                    ? "Tài khoản đang bị khóa. Vui lòng liên hệ ngân hàng."
                    : "Tài khoản đã bị vô hiệu hóa.";
            callback.onError(new AppError("USER_" + status.name(), message, status.name(), false));
            return;
        }
        cachedSession = new UserSession(user.getUid(), user.getEmail(), role, status,
                Boolean.TRUE.equals(snapshot.getBoolean("mustChangePassword")));
        callback.onSuccess(cachedSession);
    }

    @Override
    public void sendPasswordReset(String email, ResultCallback<Boolean> callback) {
        auth.setLanguageCode("vi");
        auth.sendPasswordResetEmail(email.trim().toLowerCase(Locale.ROOT))
                .addOnSuccessListener(unused -> callback.onSuccess(Boolean.TRUE))
                .addOnFailureListener(error -> callback.onError(FirebaseErrorMapper.map((Exception) error)));
    }

    @Override
    public void signOut() {
        auth.signOut();
        cachedSession = UserSession.guest();
    }

    @Override
    public UserSession getCachedSession() {
        return cachedSession;
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
