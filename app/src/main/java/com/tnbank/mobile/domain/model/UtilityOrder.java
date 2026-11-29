package com.tnbank.mobile.domain.model;

public final class UtilityOrder {
    private final String orderId, transactionId, status, category, itemName, providerName,
            targetReference, completedAt;
    private final long amountMinor;
    public UtilityOrder(String orderId,String transactionId,String status,String category,String itemName,
                        String providerName,String targetReference,long amountMinor,String completedAt){
        this.orderId=orderId;this.transactionId=transactionId;this.status=status;this.category=category;
        this.itemName=itemName;this.providerName=providerName;this.targetReference=targetReference;
        this.amountMinor=amountMinor;this.completedAt=completedAt;
    }
    public String getOrderId(){return orderId;} public String getTransactionId(){return transactionId;}
    public String getStatus(){return status;} public String getCategory(){return category;}
    public String getItemName(){return itemName;} public String getProviderName(){return providerName;}
    public String getTargetReference(){return targetReference;} public long getAmountMinor(){return amountMinor;}
    public String getCompletedAt(){return completedAt;}
}
