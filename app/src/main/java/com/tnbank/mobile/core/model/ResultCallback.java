package com.tnbank.mobile.core.model;

import androidx.annotation.NonNull;

public interface ResultCallback<T> {
    void onSuccess(@NonNull T value);

    void onError(@NonNull AppError error);
}
