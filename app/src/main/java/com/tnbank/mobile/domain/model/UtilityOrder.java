package com.tnbank.mobile.domain.model;

public final class UtilityOrder {
    private final String orderId, transactionId, status, category, itemName, providerName,
            targetReference, sourceAccountId, completedAt, expiresAt, paymentMethod,
            paymentIntentId, providerTransactionNo;
    private final long amountMinor;
    private final long balanceAfterMinor;
    public UtilityOrder(String orderId,String transactionId,String status,String category,String itemName,
                        String providerName,String targetReference,String sourceAccountId,long amountMinor,
                        long balanceAfterMinor,String completedAt){
        this(orderId,transactionId,status,category,itemName,providerName,targetReference,sourceAccountId,
                amountMinor,balanceAfterMinor,completedAt,"","TNBANK_ACCOUNT","","");
    }
    public UtilityOrder(String orderId,String transactionId,String status,String category,String itemName,
                        String providerName,String targetReference,String sourceAccountId,long amountMinor,
                        long balanceAfterMinor,String completedAt,String expiresAt,String paymentMethod,
                        String paymentIntentId,String providerTransactionNo){
        this.orderId=orderId;this.transactionId=transactionId;this.status=status;this.category=category;
        this.itemName=itemName;this.providerName=providerName;this.targetReference=targetReference;
        this.sourceAccountId=sourceAccountId;this.amountMinor=amountMinor;
        this.balanceAfterMinor=balanceAfterMinor;this.completedAt=completedAt;this.expiresAt=expiresAt;
        this.paymentMethod=paymentMethod;this.paymentIntentId=paymentIntentId;
        this.providerTransactionNo=providerTransactionNo;
    }
    public String getOrderId(){return orderId;} public String getTransactionId(){return transactionId;}
    public String getStatus(){return status;} public String getCategory(){return category;}
    public String getItemName(){return itemName;} public String getProviderName(){return providerName;}
    public String getTargetReference(){return targetReference;} public String getSourceAccountId(){return sourceAccountId;}
    public long getAmountMinor(){return amountMinor;} public long getBalanceAfterMinor(){return balanceAfterMinor;}
    public String getCompletedAt(){return completedAt;}
    public String getExpiresAt(){return expiresAt;} public String getPaymentMethod(){return paymentMethod;}
    public String getPaymentIntentId(){return paymentIntentId;}
    public String getProviderTransactionNo(){return providerTransactionNo;}
}
