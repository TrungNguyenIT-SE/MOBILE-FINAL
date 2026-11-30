package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.UserStatus;

import java.util.Map;

public interface OfficerRepository {
    void createCustomer(Map<String, Object> input, ResultCallback<Map<String, Object>> callback);
    void searchCustomer(String query, ResultCallback<CustomerOverview> callback);
    void updateCustomer(String uid, Map<String, Object> patch, ResultCallback<Boolean> callback);
    void setCustomerStatus(String uid, UserStatus status, ResultCallback<Boolean> callback);
    void deleteCustomer(String uid, ResultCallback<Boolean> callback);
}
