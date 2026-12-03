package com.tnbank.mobile.domain.repository;

import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.MovieSeat;
import com.tnbank.mobile.domain.model.MovieSeatHold;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.VnPayPayment;
import java.util.List;

public interface UtilityRepository {
    void loadCatalog(ResultCallback<List<UtilityItem>> callback);
    void lookupBill(String providerId,String customerCode,ResultCallback<UtilityOrder> callback);
    default void prepare(String requestId,String sourceAccountId,String category,String itemId,
                         String targetReference,long amountMinor,ResultCallback<UtilityOrder> callback){
        prepare(requestId,sourceAccountId,category,itemId,targetReference,amountMinor,"TNBANK_ACCOUNT",callback);
    }
    void prepare(String requestId,String sourceAccountId,String category,String itemId,
                 String targetReference,long amountMinor,String paymentMethod,ResultCallback<UtilityOrder> callback);
    void createOtp(String orderId,ResultCallback<OtpChallenge> callback);
    void commit(String orderId,String challengeId,String code,ResultCallback<UtilityOrder> callback);
    void verifyHighValueOtp(String orderId,String challengeId,String code,ResultCallback<String> callback);
    void verifyHighValueFace(String orderId,String otpProofId,float[] embedding,ResultCallback<String> callback);
    void commitAuthorized(String orderId,String otpProofId,String faceProofId,ResultCallback<UtilityOrder> callback);
    void loadMovieSeats(String showId,ResultCallback<List<MovieSeat>> callback);
    void holdMovieSeats(String requestId,String showId,List<String> seats,
                        ResultCallback<MovieSeatHold> callback);
    void startVnPay(String orderId,String challengeId,String code,ResultCallback<VnPayPayment> callback);
    void startVnPayAuthorized(String orderId,String otpProofId,String faceProofId,
                              ResultCallback<VnPayPayment> callback);
    void getOrder(String orderId,ResultCallback<UtilityOrder> callback);
    void reconcileVnPay(String orderId,ResultCallback<UtilityOrder> callback);
    void cancel(String orderId,ResultCallback<UtilityOrder> callback);
    void history(ResultCallback<List<UtilityOrder>> callback);
}
