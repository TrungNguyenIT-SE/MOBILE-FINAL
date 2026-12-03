package com.tnbank.mobile.ui.officer;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.domain.repository.OfficerRepository;

import java.util.Map;
import java.util.List;
import java.io.File;

public final class OfficerDashboardViewModel extends ViewModel {
    private final OfficerRepository repository = AppContainer.getOfficerRepository();
    private final MutableLiveData<UiState<Map<String, Object>>> createState =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<CustomerOverview>> customerState =
            new MutableLiveData<>(UiState.idle());
    private final MutableLiveData<UiState<Boolean>> mutationState =
            new MutableLiveData<>(UiState.idle());

    public LiveData<UiState<Map<String, Object>>> getCreateState() { return createState; }
    public LiveData<UiState<CustomerOverview>> getCustomerState() { return customerState; }
    public LiveData<UiState<Boolean>> getMutationState() { return mutationState; }

    public void createCustomer(Map<String, Object> input, File cccdFront, File cccdBack,
                               List<Double> faceEmbedding) {
        createState.setValue(UiState.loading());
        repository.createCustomer(input, cccdFront, cccdBack, faceEmbedding,
                new ResultCallback<Map<String, Object>>() {
            @Override public void onSuccess(@NonNull Map<String, Object> value) {
                createState.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                createState.postValue(UiState.error(error));
            }
                });
    }

    public void search(String query) {
        customerState.setValue(UiState.loading());
        repository.searchCustomer(query, new ResultCallback<CustomerOverview>() {
            @Override public void onSuccess(@NonNull CustomerOverview value) {
                customerState.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                customerState.postValue(UiState.error(error));
            }
        });
    }

    public void update(String uid, Map<String, Object> patch) {
        mutationState.setValue(UiState.loading());
        repository.updateCustomer(uid, patch, mutationCallback());
    }

    public void openAdditionalAccounts(String uid, List<String> accountTypes) {
        mutationState.setValue(UiState.loading());
        repository.openAdditionalAccounts(uid, accountTypes, mutationCallback());
    }

    public void setStatus(String uid, UserStatus status) {
        mutationState.setValue(UiState.loading());
        repository.setCustomerStatus(uid, status, mutationCallback());
    }

    public void deleteCustomer(String uid) {
        mutationState.setValue(UiState.loading());
        repository.deleteCustomer(uid, mutationCallback());
    }

    private ResultCallback<Boolean> mutationCallback() {
        return new ResultCallback<Boolean>() {
            @Override public void onSuccess(@NonNull Boolean value) {
                mutationState.postValue(UiState.success(value));
            }

            @Override public void onError(@NonNull AppError error) {
                mutationState.postValue(UiState.error(error));
            }
        };
    }
}
