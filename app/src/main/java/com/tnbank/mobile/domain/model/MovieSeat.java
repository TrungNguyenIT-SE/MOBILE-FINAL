package com.tnbank.mobile.domain.model;

public final class MovieSeat {
    private final String code;
    private final String type;
    private final String status;

    public MovieSeat(String code,String type,String status){
        this.code=code;this.type=type;this.status=status;
    }
    public String getCode(){return code;}
    public String getType(){return type;}
    public String getStatus(){return status;}
    public boolean isSelectable(){return "AVAILABLE".equals(status)||"HELD_BY_YOU".equals(status);}
}
