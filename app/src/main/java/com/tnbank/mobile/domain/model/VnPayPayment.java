package com.tnbank.mobile.domain.model;

public final class VnPayPayment {
    private final String paymentIntentId;
    private final String orderId;
    private final String status;
    private final String paymentUrl;
    private final String expiresAt;

    public VnPayPayment(String paymentIntentId,String orderId,String status,String paymentUrl,String expiresAt){
        this.paymentIntentId=paymentIntentId;this.orderId=orderId;this.status=status;
        this.paymentUrl=paymentUrl;this.expiresAt=expiresAt;
    }
    public String getPaymentIntentId(){return paymentIntentId;}
    public String getOrderId(){return orderId;}
    public String getStatus(){return status;}
    public String getPaymentUrl(){return paymentUrl;}
    public String getExpiresAt(){return expiresAt;}
}
