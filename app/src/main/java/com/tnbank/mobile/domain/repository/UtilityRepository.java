package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import java.util.List;

public interface UtilityRepository {
    void loadCatalog(ResultCallback<List<UtilityItem>> callback);
    void lookupBill(String providerId,String customerCode,ResultCallback<UtilityOrder> callback);
    void prepare(String requestId,String sourceAccountId,String category,String itemId,
                 String targetReference,long amountMinor,ResultCallback<UtilityOrder> callback);
    void createOtp(String orderId,ResultCallback<OtpChallenge> callback);
    void commit(String orderId,String challengeId,String code,ResultCallback<UtilityOrder> callback);
    void history(ResultCallback<List<UtilityOrder>> callback);
}
