package com.tnbank.mobile.data.firebase;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.tnbank.mobile.core.model.AppError;

public final class FirebaseErrorMapper {
    private FirebaseErrorMapper() {
    }

    public static AppError map(Exception exception) {
        String technical = exception == null ? "Unknown Firebase error" : exception.getClass().getSimpleName();
        if (exception instanceof FirebaseNetworkException) {
            return new AppError("NETWORK", "Không thể kết nối máy chủ. Vui lòng thử lại.", technical, true);
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_CREDENTIAL".equals(code) || "ERROR_WRONG_PASSWORD".equals(code)
                    || "ERROR_USER_NOT_FOUND".equals(code)) {
                return new AppError("INVALID_CREDENTIAL",
                        "Tài khoản không tồn tại hoặc thông tin đăng nhập không đúng.",
                        code, false);
            }
            if ("ERROR_USER_DISABLED".equals(code)) {
                return new AppError("USER_DISABLED", "Tài khoản đã bị vô hiệu hóa.", code, false);
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return new AppError("TOO_MANY_REQUESTS", "Quá nhiều lần thử. Vui lòng thử lại sau.", code, true);
            }
        }
        return new AppError("UNKNOWN", "Đã xảy ra lỗi. Vui lòng thử lại.", technical, true);
    }
}
