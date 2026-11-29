package com.tnbank.mobile.core.model;

import java.util.Objects;

public final class UiState<T> {
    public enum Status {
        IDLE,
        LOADING,
        SUCCESS,
        ERROR
    }

    private final Status status;
    private final T data;
    private final AppError error;

    private UiState(Status status, T data, AppError error) {
        this.status = Objects.requireNonNull(status, "status");
        this.data = data;
        this.error = error;
    }

    public static <T> UiState<T> idle() {
        return new UiState<>(Status.IDLE, null, null);
    }

    public static <T> UiState<T> loading() {
        return new UiState<>(Status.LOADING, null, null);
    }

    public static <T> UiState<T> success(T data) {
        return new UiState<>(Status.SUCCESS, Objects.requireNonNull(data, "data"), null);
    }

    public static <T> UiState<T> error(AppError error) {
        return new UiState<>(Status.ERROR, null, Objects.requireNonNull(error, "error"));
    }

    public Status getStatus() {
        return status;
    }

    public T getData() {
        return data;
    }

    public AppError getError() {
        return error;
    }

    public boolean isTerminal() {
        return status == Status.SUCCESS || status == Status.ERROR;
    }
}
