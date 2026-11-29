package com.tnbank.mobile.domain.model;

public final class Branch {
    private final String id,name,address,openingHours; private final double latitude,longitude;
    public Branch(String id,String name,String address,double latitude,double longitude,String openingHours){
        this.id=id;this.name=name;this.address=address;this.latitude=latitude;this.longitude=longitude;this.openingHours=openingHours;}
    public String getId(){return id;}public String getName(){return name;}public String getAddress(){return address;}
    public double getLatitude(){return latitude;}public double getLongitude(){return longitude;}
    public String getOpeningHours(){return openingHours;}
}
