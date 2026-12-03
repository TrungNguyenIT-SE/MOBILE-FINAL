package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.UserStatus;

import java.util.Map;
import java.util.List;
import java.io.File;

public interface OfficerRepository {
    void createCustomer(Map<String, Object> input, File cccdFront, File cccdBack,
                        List<Double> faceEmbedding,
                        ResultCallback<Map<String, Object>> callback);
    void searchCustomer(String query, ResultCallback<CustomerOverview> callback);
    void openAdditionalAccounts(String uid, List<String> accountTypes,
                                ResultCallback<Boolean> callback);
    void updateCustomer(String uid, Map<String, Object> patch, ResultCallback<Boolean> callback);
    void setCustomerStatus(String uid, UserStatus status, ResultCallback<Boolean> callback);
    void deleteCustomer(String uid, ResultCallback<Boolean> callback);
}
