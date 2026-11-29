package com.tnbank.mobile.domain.model;

public final class UtilityItem {
    private final String category, id, name, provider;
    private final long priceMinor;
    public UtilityItem(String category, String id, String name, String provider, long priceMinor) {
        this.category=category; this.id=id; this.name=name; this.provider=provider; this.priceMinor=priceMinor;
    }
    public String getCategory(){return category;} public String getId(){return id;}
    public String getName(){return name;} public String getProvider(){return provider;}
    public long getPriceMinor(){return priceMinor;}
    @Override public String toString(){return name + (priceMinor>0 ? " • "+priceMinor+" VND" : "");}
}
