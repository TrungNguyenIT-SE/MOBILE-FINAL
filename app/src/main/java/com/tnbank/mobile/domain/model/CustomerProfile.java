package com.tnbank.mobile.domain.model;

public final class CustomerProfile {
    private final String uid;
    private final String customerId;
    private final String fullName;
    private final String dateOfBirth;
    private final String phone;
    private final String address;
    private final String kycStatus;

    public CustomerProfile(
            String uid,
            String customerId,
            String fullName,
            String dateOfBirth,
            String phone,
            String address,
            String kycStatus
    ) {
        this.uid = safe(uid);
        this.customerId = safe(customerId);
        this.fullName = safe(fullName);
        this.dateOfBirth = safe(dateOfBirth);
        this.phone = safe(phone);
        this.address = safe(address);
        this.kycStatus = safe(kycStatus);
    }

    private static String safe(String value) { return value == null ? "" : value; }

    public String getUid() { return uid; }
    public String getCustomerId() { return customerId; }
    public String getFullName() { return fullName; }
    public String getDateOfBirth() { return dateOfBirth; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public String getKycStatus() { return kycStatus; }
}
