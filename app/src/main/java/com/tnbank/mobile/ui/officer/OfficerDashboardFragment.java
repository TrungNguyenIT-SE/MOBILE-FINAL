package com.tnbank.mobile.ui.officer;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentOfficerDashboardBinding;
import com.tnbank.mobile.domain.customer.CustomerInputRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.AddressSelectionController;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class OfficerDashboardFragment extends Fragment {
    private static final String STATE_ACTIVE_SECTION = "officer_active_section";
    private static final String SECTION_NONE = "NONE";
    private static final String SECTION_CREATE = "CREATE";
    private static final String SECTION_SEARCH = "SEARCH";
    private FragmentOfficerDashboardBinding binding;
    private OfficerDashboardViewModel viewModel;
    private CustomerOverview selectedCustomer;
    private AddressSelectionController createAddressController;
    private AddressSelectionController editAddressController;
    private String activeSection = SECTION_NONE;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentOfficerDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.OFFICER)) return;
        viewModel = new ViewModelProvider(this).get(OfficerDashboardViewModel.class);
        createAddressController = new AddressSelectionController(requireContext(),
                binding.createAddressProvinceLayout, binding.createAddressProvinceInput,
                binding.createAddressWardLayout, binding.createAddressWardInput,
                binding.createAddressDetailLayout, binding.createAddressDetailInput);
        editAddressController = new AddressSelectionController(requireContext(),
                binding.editAddressProvinceLayout, binding.editAddressProvinceInput,
                binding.editAddressWardLayout, binding.editAddressWardInput,
                binding.editAddressDetailLayout, binding.editAddressDetailInput);
        if (state != null) {
            activeSection = state.getString(STATE_ACTIVE_SECTION, SECTION_NONE);
        }
        bindActions();
        applyActiveSection(false);
        observeState();
    }

    private void bindActions() {
        binding.createCustomerMenuButton.setOnClickListener(
                ignored -> showSection(SECTION_CREATE));
        binding.searchCustomerMenuButton.setOnClickListener(
                ignored -> showSection(SECTION_SEARCH));
        binding.closeCreateFormButton.setOnClickListener(ignored -> showSection(SECTION_NONE));
        binding.closeSearchFormButton.setOnClickListener(ignored -> showSection(SECTION_NONE));
        binding.createButton.setOnClickListener(ignored -> createCustomer());
        binding.createCheckingAccountCheck.setOnCheckedChangeListener((button, checked) -> {
            binding.createInitialDepositLayout.setEnabled(checked);
            if (!checked) binding.createInitialDepositInput.setText("");
        });
        binding.createDobInput.setOnClickListener(ignored -> showDatePicker(true));
        binding.createDobLayout.setEndIconOnClickListener(ignored -> showDatePicker(true));
        binding.editDobInput.setOnClickListener(ignored -> showDatePicker(false));
        binding.editDobLayout.setEndIconOnClickListener(ignored -> showDatePicker(false));
        binding.searchButton.setOnClickListener(ignored -> searchCustomer());
        binding.updateButton.setOnClickListener(ignored -> updateCustomer());
        binding.activateButton.setOnClickListener(ignored -> setStatus(UserStatus.ACTIVE));
        binding.disableButton.setOnClickListener(ignored -> setStatus(UserStatus.LOCKED));
        binding.deleteButton.setOnClickListener(ignored -> confirmDeleteCustomer());
        binding.kycReviewButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_kycReviewFragment));
        binding.savingsPolicyButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_savingsPolicyFragment));
        binding.logoutButton.setOnClickListener(ignored -> {
            AppContainer.getAuthRepository().signOut();
            RootNavigator.navigateRoot(this, R.id.loginFragment);
        });
    }

    private void showSection(String section) {
        activeSection = section;
        applyActiveSection(true);
    }

    private void applyActiveSection(boolean moveFocus) {
        if (binding == null) return;
        boolean createVisible = SECTION_CREATE.equals(activeSection);
        boolean searchVisible = SECTION_SEARCH.equals(activeSection);
        binding.createFormGroup.setVisibility(createVisible ? View.VISIBLE : View.GONE);
        binding.searchFormGroup.setVisibility(searchVisible ? View.VISIBLE : View.GONE);
        View target = createVisible ? binding.createFormGroup
                : searchVisible ? binding.searchFormGroup : null;
        if (target != null && moveFocus) {
            target.setFocusable(true);
            target.post(() -> {
                target.requestFocus();
                binding.getRoot().smoothScrollTo(0, Math.max(0, target.getTop() - dp(12)));
            });
        } else if (target == null && moveFocus) {
            binding.createCustomerMenuButton.requestFocus();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void observeState() {
        viewModel.getCreateState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.createProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.createButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.createStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                String customerId = String.valueOf(state.getData().get("customerId"));
                FeedbackRenderer.success(binding.createStatusText,
                        getString(R.string.customer_created, customerId));
                binding.createPasswordInput.setText("");
                binding.createInitialDepositInput.setText("");
            }
        });
        viewModel.getCustomerState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.searchProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.searchButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.customerResultGroup.setVisibility(View.GONE);
                FeedbackRenderer.error(binding.searchStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.hide(binding.searchStatusText);
                showCustomer(state.getData());
            }
        });
        viewModel.getMutationState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.mutationProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            setMutationButtonsEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.searchStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS && selectedCustomer != null) {
                Snackbar.make(binding.getRoot(), R.string.customer_updated, Snackbar.LENGTH_LONG).show();
                viewModel.search(selectedCustomer.getProfile().getCustomerId());
            }
        });
    }

    private void createCustomer() {
        clearCreateErrors();
        String email = textOf(binding.createEmailInput.getText());
        String password = textOf(binding.createPasswordInput.getText());
        String fullName = textOf(binding.createFullNameInput.getText());
        String dob = textOf(binding.createDobInput.getText());
        String phone = CustomerInputRules.normalizeVietnamPhone(
                textOf(binding.createPhoneInput.getText()));
        String address = createAddressController.validatedAddress();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.createEmailLayout.setError(getString(R.string.error_email_invalid));
            FeedbackRenderer.warning(binding.createStatusText, R.string.error_email_invalid);
            return;
        }
        if (password.length() < 12 || !password.matches(".*[a-z].*")
                || !password.matches(".*[A-Z].*") || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            binding.createPasswordLayout.setError(getString(R.string.validation_password_policy));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_password_policy);
            return;
        }
        if (fullName.length() < 2) {
            binding.createFullNameLayout.setError(getString(R.string.validation_full_name));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_full_name);
            return;
        }
        try {
            dob = CustomerInputRules.toBackendDate(dob);
        } catch (IllegalArgumentException error) {
            binding.createDobLayout.setError(getString(R.string.validation_birth_date));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_birth_date);
            return;
        }
        if (!CustomerInputRules.isE164Phone(phone)) {
            binding.createPhoneLayout.setError(getString(R.string.validation_phone_vietnam));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_phone_vietnam);
            return;
        }
        binding.createPhoneInput.setText(phone);
        if (address.isEmpty()) {
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_address_selection);
            return;
        }
        List<String> accountTypes = new ArrayList<>();
        if (binding.createCheckingAccountCheck.isChecked()) accountTypes.add("CHECKING");
        if (binding.createSavingAccountCheck.isChecked()) accountTypes.add("SAVING");
        if (binding.createMortgageAccountCheck.isChecked()) accountTypes.add("MORTGAGE");
        if (accountTypes.isEmpty()) {
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_account_type_required);
            return;
        }
        long initialDepositMinor = 0L;
        String initialDepositText = textOf(binding.createInitialDepositInput.getText());
        if (!initialDepositText.isEmpty()) {
            try {
                initialDepositMinor = Long.parseLong(initialDepositText);
            } catch (NumberFormatException error) {
                binding.createInitialDepositLayout.setError(getString(R.string.validation_initial_deposit));
                FeedbackRenderer.warning(binding.createStatusText, R.string.validation_initial_deposit);
                return;
            }
        }
        if (initialDepositMinor < 0 || initialDepositMinor > 100_000_000L ||
                (initialDepositMinor > 0 && !accountTypes.contains("CHECKING"))) {
            binding.createInitialDepositLayout.setError(getString(R.string.validation_initial_deposit));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_initial_deposit);
            return;
        }
        Map<String, Object> input = new HashMap<>();
        input.put("requestId", UUID.randomUUID().toString());
        input.put("email", email);
        input.put("temporaryPassword", password);
        input.put("fullName", fullName);
        input.put("dateOfBirth", dob);
        input.put("phone", phone);
        input.put("address", address);
        input.put("accountTypes", accountTypes);
        input.put("initialDepositMinor", initialDepositMinor);
        viewModel.createCustomer(input);
    }

    private void searchCustomer() {
        String query = textOf(binding.searchInput.getText());
        if (query.length() < 5) {
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_required);
            return;
        }
        viewModel.search(query);
    }

    private void showCustomer(CustomerOverview overview) {
        selectedCustomer = overview;
        CustomerProfile profile = overview.getProfile();
        binding.customerResultGroup.setVisibility(View.VISIBLE);
        binding.customerResultHeader.setText(getString(
                R.string.officer_customer_header,
                profile.getCustomerId(),
                overview.getEmail(),
                overview.getStatus().name()
        ));
        StringBuilder accounts = new StringBuilder();
        for (BankAccount account : overview.getAccounts()) {
            if (accounts.length() > 0) accounts.append('\n');
            accounts.append(AccountDisplayRules.typeLabel(account.getType())).append(" • ")
                    .append(AccountDisplayRules.maskAccountNumber(account.getAccountNumber()));
        }
        binding.customerAccountsText.setText(accounts.toString());
        binding.editFullNameInput.setText(profile.getFullName());
        binding.editDobInput.setText(CustomerInputRules.toDisplayDate(profile.getDateOfBirth()));
        binding.editPhoneInput.setText(profile.getPhone());
        editAddressController.setAddress(profile.getAddress());
        setMutationButtonsEnabled(true);
    }

    private void updateCustomer() {
        if (selectedCustomer == null) return;
        clearEditErrors();
        String fullName = textOf(binding.editFullNameInput.getText());
        String dob = textOf(binding.editDobInput.getText());
        String phone = CustomerInputRules.normalizeVietnamPhone(textOf(binding.editPhoneInput.getText()));
        String address = editAddressController.validatedAddress();
        if (fullName.length() < 2) {
            binding.editFullNameLayout.setError(getString(R.string.validation_full_name));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_full_name);
            return;
        }
        try {
            dob = CustomerInputRules.toBackendDate(dob);
        } catch (IllegalArgumentException error) {
            binding.editDobLayout.setError(getString(R.string.validation_birth_date));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_birth_date);
            return;
        }
        if (!CustomerInputRules.isE164Phone(phone)) {
            binding.editPhoneLayout.setError(getString(R.string.validation_phone_vietnam));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_phone_vietnam);
            return;
        }
        binding.editPhoneInput.setText(phone);
        if (address.isEmpty()) {
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_address_selection);
            return;
        }
        Map<String, Object> patch = new HashMap<>();
        patch.put("fullName", fullName);
        patch.put("dateOfBirth", dob);
        patch.put("phone", phone);
        patch.put("address", address);
        viewModel.update(selectedCustomer.getProfile().getUid(), patch);
    }


    private void showDatePicker(boolean createMode) {
        String currentText = textOf(createMode
                ? binding.createDobInput.getText() : binding.editDobInput.getText());
        LocalDate initialDate;
        try {
            initialDate = CustomerInputRules.parseBirthDate(currentText);
        } catch (IllegalArgumentException error) {
            initialDate = LocalDate.now().minusYears(18);
        }
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (picker, year, month, day) -> {
                    String displayDate = CustomerInputRules.formatDisplayDate(
                            LocalDate.of(year, month + 1, day));
                    if (createMode) {
                        binding.createDobInput.setText(displayDate);
                        binding.createDobLayout.setError(null);
                    } else {
                        binding.editDobInput.setText(displayDate);
                        binding.editDobLayout.setError(null);
                    }
                },
                initialDate.getYear(),
                initialDate.getMonthValue() - 1,
                initialDate.getDayOfMonth()
        );
        dialog.getDatePicker().setMinDate(LocalDate.of(1900, 1, 1)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void clearCreateErrors() {
        FeedbackRenderer.hide(binding.createStatusText);
        binding.createEmailLayout.setError(null);
        binding.createPasswordLayout.setError(null);
        binding.createFullNameLayout.setError(null);
        binding.createDobLayout.setError(null);
        binding.createPhoneLayout.setError(null);
        createAddressController.clearErrors();
        binding.createInitialDepositLayout.setError(null);
    }

    private void clearEditErrors() {
        binding.editFullNameLayout.setError(null);
        binding.editDobLayout.setError(null);
        binding.editPhoneLayout.setError(null);
        editAddressController.clearErrors();
    }

    private void setStatus(UserStatus status) {
        if (selectedCustomer != null) {
            viewModel.setStatus(selectedCustomer.getProfile().getUid(), status);
        }
    }

    private void confirmDeleteCustomer() {
        if (selectedCustomer == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_customer_title)
                .setMessage(R.string.delete_customer_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_customer, (dialog, which) ->
                        viewModel.deleteCustomer(selectedCustomer.getProfile().getUid()))
                .show();
    }

    private void setMutationButtonsEnabled(boolean enabled) {
        UserStatus status = selectedCustomer == null ? UserStatus.UNKNOWN : selectedCustomer.getStatus();
        binding.updateButton.setEnabled(enabled && status != UserStatus.DELETED);
        binding.activateButton.setEnabled(enabled && status == UserStatus.LOCKED);
        binding.disableButton.setEnabled(enabled && status == UserStatus.ACTIVE);
        binding.deleteButton.setEnabled(enabled &&
                (status == UserStatus.ACTIVE || status == UserStatus.LOCKED ||
                        status == UserStatus.DELETED));
    }

    private static String textOf(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }


    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACTIVE_SECTION, activeSection);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
