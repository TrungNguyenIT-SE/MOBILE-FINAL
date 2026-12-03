package com.tnbank.mobile.domain.model;

import java.util.List;

public final class MovieSeatHold {
    private final String holdId;
    private final List<String> seats;
    private final String expiresAt;

    public MovieSeatHold(String holdId,List<String> seats,String expiresAt){
        this.holdId=holdId;this.seats=seats;this.expiresAt=expiresAt;
    }
    public String getHoldId(){return holdId;}
    public List<String> getSeats(){return seats;}
    public String getExpiresAt(){return expiresAt;}
}
