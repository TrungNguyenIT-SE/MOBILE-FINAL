package com.tnbank.mobile.domain.model;

public final class AdministrativeUnit {
    private final int code;
    private final String name;

    public AdministrativeUnit(int code, String name) {
        this.code = code;
        this.name = name == null ? "" : name.trim();
    }

    public int getCode() { return code; }
    public String getName() { return name; }

    @Override public String toString() { return name; }
}
