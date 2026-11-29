package com.tnbank.mobile.data.firebase;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.repository.CustomerRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FirebaseCustomerRepository implements CustomerRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    public FirebaseCustomerRepository(FirebaseAuth auth, FirebaseFirestore firestore) {
        this.auth = auth;
        this.firestore = firestore;
    }

    @Override
    public void loadProfile(ResultCallback<CustomerProfile> callback) {
        String uid = currentUid(callback);
        if (uid == null) return;
        firestore.collection("customerProfiles").document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError(new AppError("PROFILE_MISSING", "Không tìm thấy hồ sơ.", "customer profile missing", false));
                        return;
                    }
                    callback.onSuccess(toProfile(snapshot));
                })
                .addOnFailureListener(error -> callback.onError(FirebaseErrorMapper.map((Exception) error)));
    }

    @Override
    public void updateOwnProfile(
            String phone,
            String address,
            ResultCallback<CustomerProfile> callback
    ) {
        String uid = currentUid(callback);
        if (uid == null) return;
        Map<String, Object> changes = new HashMap<>();
        changes.put("phone", phone.trim());
        changes.put("address", address.trim());
        changes.put("updatedAt", FieldValue.serverTimestamp());
        firestore.collection("customerProfiles").document(uid).update(changes)
                .addOnSuccessListener(unused -> loadProfile(callback))
                .addOnFailureListener(error -> callback.onError(FirebaseErrorMapper.map((Exception) error)));
    }

    @Override
    public void loadAccounts(ResultCallback<List<BankAccount>> callback) {
        String uid = currentUid(callback);
        if (uid == null) return;
        firestore.collection("bankAccounts").whereEqualTo("ownerId", uid).get()
                .addOnSuccessListener(snapshot -> {
                    List<BankAccount> accounts = new ArrayList<>();
                    snapshot.getDocuments().forEach(document -> accounts.add(toAccount(document)));
                    callback.onSuccess(accounts);
                })
                .addOnFailureListener(error -> callback.onError(FirebaseErrorMapper.map((Exception) error)));
    }

    private <T> String currentUid(ResultCallback<T> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onError(new AppError("AUTH_REQUIRED", "Phiên đăng nhập đã hết hạn.", "No Firebase user", false));
            return null;
        }
        return auth.getCurrentUser().getUid();
    }

    private static CustomerProfile toProfile(DocumentSnapshot snapshot) {
        return new CustomerProfile(
                snapshot.getId(), snapshot.getString("customerId"), snapshot.getString("fullName"),
                snapshot.getString("dateOfBirth"), snapshot.getString("phone"),
                snapshot.getString("address"), snapshot.getString("kycStatus")
        );
    }

    private static BankAccount toAccount(DocumentSnapshot snapshot) {
        Long balance = snapshot.getLong("balanceMinor");
        return new BankAccount(
                snapshot.getId(), snapshot.getString("accountNumber"), snapshot.getString("type"),
                snapshot.getString("currency"), snapshot.getString("status"), balance == null ? 0L : balance
        );
    }
}
