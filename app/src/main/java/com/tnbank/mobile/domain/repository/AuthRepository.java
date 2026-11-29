package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.UserSession;

public interface AuthRepository {
    void signIn(String email, String password, ResultCallback<UserSession> callback);
    void restoreSession(ResultCallback<UserSession> callback);
    void sendPasswordReset(String email, ResultCallback<Boolean> callback);
    void signOut();
    UserSession getCachedSession();
}
