package com.tnbank.mobile.domain.model;

public final class UtilityItem {
    private final String category, id, name, provider, detail, badge;
    private final long priceMinor;
    public UtilityItem(String category, String id, String name, String provider, long priceMinor) {
        this(category,id,name,provider,priceMinor,"","");
    }
    public UtilityItem(String category,String id,String name,String provider,long priceMinor,String detail,String badge){
        this.category=category;this.id=id;this.name=name;this.provider=provider;this.priceMinor=priceMinor;
        this.detail=detail==null?"":detail;this.badge=badge==null?"":badge;
    }
    public String getCategory(){return category;} public String getId(){return id;}
    public String getName(){return name;} public String getProvider(){return provider;}
    public long getPriceMinor(){return priceMinor;} public String getDetail(){return detail;}
    public String getBadge(){return badge;}
    @Override public String toString(){return name + (priceMinor>0 ? " • "+priceMinor+" VND" : "");}
}
