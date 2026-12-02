package com.tnbank.mobile.ui.common;

import android.content.Context;
import android.widget.ArrayAdapter;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.data.remote.VietnamAddressRepository;
import com.tnbank.mobile.domain.model.AdministrativeUnit;

import java.util.ArrayList;
import java.util.List;

/** Dùng chung cho form địa chỉ Customer và Officer để tránh ba cách nhập khác nhau. */
public final class AddressSelectionController {
    private static final VietnamAddressRepository REPOSITORY = new VietnamAddressRepository();
    private final Context context;
    private final TextInputLayout provinceLayout;
    private final MaterialAutoCompleteTextView provinceInput;
    private final TextInputLayout wardLayout;
    private final MaterialAutoCompleteTextView wardInput;
    private final TextInputLayout detailLayout;
    private final TextInputEditText detailInput;
    private List<AdministrativeUnit> provinces = new ArrayList<>();
    private List<AdministrativeUnit> wards = new ArrayList<>();
    private AdministrativeUnit selectedProvince;
    private AdministrativeUnit selectedWard;
    private String pendingAddress = "";
    private boolean editable = true;

    public AddressSelectionController(Context context,
                                      TextInputLayout provinceLayout,
                                      MaterialAutoCompleteTextView provinceInput,
                                      TextInputLayout wardLayout,
                                      MaterialAutoCompleteTextView wardInput,
                                      TextInputLayout detailLayout,
                                      TextInputEditText detailInput) {
        this.context = context;
        this.provinceLayout = provinceLayout;
        this.provinceInput = provinceInput;
        this.wardLayout = wardLayout;
        this.wardInput = wardInput;
        this.detailLayout = detailLayout;
        this.detailInput = detailInput;
        bind();
    }

    private void bind() {
        provinces = REPOSITORY.provinces();
        provinceInput.setAdapter(new ArrayAdapter<>(context,
                android.R.layout.simple_dropdown_item_1line, provinces));
        provinceInput.setOnItemClickListener((parent, view, position, id) -> {
            if (!editable) return;
            selectedProvince = (AdministrativeUnit) parent.getItemAtPosition(position);
            provinceLayout.setError(null);
            selectedWard = null;
            wardInput.setText("", false);
            loadWards(selectedProvince, "");
        });
        wardInput.setOnItemClickListener((parent, view, position, id) -> {
            if (!editable) return;
            selectedWard = (AdministrativeUnit) parent.getItemAtPosition(position);
            wardLayout.setError(null);
        });
        provinceInput.setOnClickListener(ignored -> {
            if (editable) provinceInput.showDropDown();
        });
        wardInput.setOnClickListener(ignored -> {
            if (!editable) return;
            if (selectedProvince == null) provinceLayout.setError(context.getString(R.string.select_province_first));
            else wardInput.showDropDown();
        });
    }

    public void setEditable(boolean value) {
        editable = value;
        provinceInput.setEnabled(value);
        wardInput.setEnabled(value);
        detailInput.setEnabled(value);
    }

    public void setAddress(String address) {
        clearErrors();
        pendingAddress = address == null ? "" : address.trim();
        selectedProvince = null;
        selectedWard = null;
        provinceInput.setText("", false);
        wardInput.setText("", false);
        detailInput.setText(pendingAddress);
        for (AdministrativeUnit province : provinces) {
            if (endsWithPart(pendingAddress, province.getName())) {
                selectedProvince = province;
                provinceInput.setText(province.getName(), false);
                loadWards(province, pendingAddress);
                return;
            }
        }
    }

    private void loadWards(AdministrativeUnit province, String addressToRestore) {
        wardInput.setEnabled(false);
        wardLayout.setHelperText(context.getString(R.string.loading_wards));
        REPOSITORY.loadWards(province.getCode(), new ResultCallback<List<AdministrativeUnit>>() {
            @Override public void onSuccess(List<AdministrativeUnit> value) {
                wards = value;
                wardInput.setAdapter(new ArrayAdapter<>(context,
                        android.R.layout.simple_dropdown_item_1line, wards));
                wardInput.setEnabled(editable);
                wardLayout.setHelperText(null);
                restoreWard(addressToRestore);
            }

            @Override public void onError(AppError error) {
                wards = new ArrayList<>();
                wardInput.setEnabled(editable);
                wardLayout.setHelperText(null);
                wardLayout.setError(error.getUserMessage());
            }
        });
    }

    private void restoreWard(String address) {
        if (address == null || address.isEmpty() || selectedProvince == null) return;
        for (AdministrativeUnit ward : wards) {
            String suffix = ward.getName() + ", " + selectedProvince.getName();
            if (endsWithPart(address, suffix)) {
                selectedWard = ward;
                wardInput.setText(ward.getName(), false);
                String detail = address.substring(0, address.length() - suffix.length()).trim();
                if (detail.endsWith(",")) detail = detail.substring(0, detail.length() - 1).trim();
                detailInput.setText(detail);
                return;
            }
        }
    }

    public String validatedAddress() {
        clearErrors();
        String detail = text(detailInput.getText());
        boolean valid = true;
        if (selectedProvince == null) {
            provinceLayout.setError(context.getString(R.string.validation_province));
            valid = false;
        }
        if (selectedWard == null) {
            wardLayout.setError(context.getString(R.string.validation_ward));
            valid = false;
        }
        if (detail.length() < 3) {
            detailLayout.setError(context.getString(R.string.validation_address_detail));
            valid = false;
        }
        if (!valid) return "";
        return detail + ", " + selectedWard.getName() + ", " + selectedProvince.getName();
    }

    public void clearErrors() {
        provinceLayout.setError(null);
        wardLayout.setError(null);
        detailLayout.setError(null);
    }

    private static boolean endsWithPart(String value, String suffix) {
        return value.equalsIgnoreCase(suffix) || value.toLowerCase().endsWith(", " + suffix.toLowerCase());
    }

    private static String text(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }
}
