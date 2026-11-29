package com.tnbank.mobile.ui.security;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.repository.SecurityRepository;

import java.util.List;

public final class KycReviewViewModel extends ViewModel {
    private final SecurityRepository repository = AppContainer.getSecurityRepository();
    private final MutableLiveData<UiState<List<KycSubmission>>> queueState = new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<byte[]>> imageState = new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<Boolean>> reviewState = new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<List<KycSubmission>>> getQueueState() { return queueState; }
    public LiveData<UiState<byte[]>> getImageState() { return imageState; }
    public LiveData<UiState<Boolean>> getReviewState() { return reviewState; }

    public void loadQueue() {
        queueState.setValue(UiState.loading());
        repository.listPendingKyc(callback(queueState));
    }

    public void loadImage(String id) {
        imageState.setValue(UiState.loading());
        repository.downloadKycImage(id, callback(imageState));
    }

    public void review(String id, String decision, String reason) {
        reviewState.setValue(UiState.loading());
        repository.reviewKyc(id, decision, reason, callback(reviewState));
    }

    private static <T> ResultCallback<T> callback(MutableLiveData<UiState<T>> state) {
        return new ResultCallback<T>() {
            @Override public void onSuccess(@NonNull T value) { state.setValue(UiState.success(value)); }
            @Override public void onError(@NonNull AppError error) { state.setValue(UiState.error(error)); }
        };
    }
}
