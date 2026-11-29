package com.tnbank.mobile.ui.officer;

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
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentOfficerDashboardBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.ui.navigation.RootNavigator;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class OfficerDashboardFragment extends Fragment {
    private FragmentOfficerDashboardBinding binding;
    private OfficerDashboardViewModel viewModel;
    private CustomerOverview selectedCustomer;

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
        bindActions();
        observeState();
    }

    private void bindActions() {
        binding.createButton.setOnClickListener(ignored -> createCustomer());
        binding.searchButton.setOnClickListener(ignored -> searchCustomer());
        binding.updateButton.setOnClickListener(ignored -> updateCustomer());
        binding.activateButton.setOnClickListener(ignored -> setStatus(UserStatus.ACTIVE));
        binding.lockButton.setOnClickListener(ignored -> setStatus(UserStatus.LOCKED));
        binding.disableButton.setOnClickListener(ignored -> setStatus(UserStatus.DISABLED));
        binding.kycReviewButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_kycReviewFragment));
        binding.savingsPolicyButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_savingsPolicyFragment));
        binding.logoutButton.setOnClickListener(ignored -> {
            AppContainer.getAuthRepository().signOut();
            RootNavigator.navigateRoot(this, R.id.loginFragment);
        });
    }

    private void observeState() {
        viewModel.getCreateState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.createProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.createButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.createStatusText.setText(getString(R.string.error_message_format,
                        state.getError().getUserMessage()));
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                String customerId = String.valueOf(state.getData().get("customerId"));
                binding.createStatusText.setText(getString(R.string.success_message_format,
                        getString(R.string.customer_created, customerId)));
                binding.createPasswordInput.setText("");
            }
        });
        viewModel.getCustomerState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.searchProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.searchButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.customerResultGroup.setVisibility(View.GONE);
                binding.searchStatusText.setText(getString(R.string.error_message_format,
                        state.getError().getUserMessage()));
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                binding.searchStatusText.setText("");
                showCustomer(state.getData());
            }
        });
        viewModel.getMutationState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.mutationProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            setMutationButtonsEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                Snackbar.make(binding.getRoot(), state.getError().getUserMessage(), Snackbar.LENGTH_LONG).show();
            } else if (state.getStatus() == UiState.Status.SUCCESS && selectedCustomer != null) {
                Snackbar.make(binding.getRoot(), R.string.customer_updated, Snackbar.LENGTH_LONG).show();
                viewModel.search(selectedCustomer.getProfile().getCustomerId());
            }
        });
    }

    private void createCustomer() {
        String email = textOf(binding.createEmailInput.getText());
        String password = textOf(binding.createPasswordInput.getText());
        String fullName = textOf(binding.createFullNameInput.getText());
        String dob = textOf(binding.createDobInput.getText());
        String phone = textOf(binding.createPhoneInput.getText());
        String address = textOf(binding.createAddressInput.getText());
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches() || fullName.length() < 2
                || !dob.matches("^\\d{4}-\\d{2}-\\d{2}$") || address.length() < 5) {
            binding.createStatusText.setText(R.string.validation_required);
            return;
        }
        if (!phone.matches("^\\+[1-9]\\d{7,14}$")) {
            binding.createStatusText.setText(R.string.validation_phone);
            return;
        }
        if (password.length() < 12 || !password.matches(".*[a-z].*")
                || !password.matches(".*[A-Z].*") || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            binding.createStatusText.setText(R.string.validation_password_policy);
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
        viewModel.createCustomer(input);
    }

    private void searchCustomer() {
        String query = textOf(binding.searchInput.getText());
        if (query.length() < 5) {
            binding.searchStatusText.setText(R.string.validation_required);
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
            accounts.append(account.getType()).append(" • ")
                    .append(AccountDisplayRules.maskAccountNumber(account.getAccountNumber()));
        }
        binding.customerAccountsText.setText(accounts.toString());
        binding.editFullNameInput.setText(profile.getFullName());
        binding.editDobInput.setText(profile.getDateOfBirth());
        binding.editPhoneInput.setText(profile.getPhone());
        binding.editAddressInput.setText(profile.getAddress());
    }

    private void updateCustomer() {
        if (selectedCustomer == null) return;
        String fullName = textOf(binding.editFullNameInput.getText());
        String dob = textOf(binding.editDobInput.getText());
        String phone = textOf(binding.editPhoneInput.getText());
        String address = textOf(binding.editAddressInput.getText());
        if (fullName.length() < 2 || !dob.matches("^\\d{4}-\\d{2}-\\d{2}$")
                || !phone.matches("^\\+[1-9]\\d{7,14}$") || address.length() < 5) {
            Snackbar.make(binding.getRoot(), R.string.validation_required, Snackbar.LENGTH_LONG).show();
            return;
        }
        Map<String, Object> patch = new HashMap<>();
        patch.put("fullName", fullName);
        patch.put("dateOfBirth", dob);
        patch.put("phone", phone);
        patch.put("address", address);
        viewModel.update(selectedCustomer.getProfile().getUid(), patch);
    }

    private void setStatus(UserStatus status) {
        if (selectedCustomer != null) {
            viewModel.setStatus(selectedCustomer.getProfile().getUid(), status);
        }
    }

    private void setMutationButtonsEnabled(boolean enabled) {
        binding.updateButton.setEnabled(enabled);
        binding.activateButton.setEnabled(enabled);
        binding.lockButton.setEnabled(enabled);
        binding.disableButton.setEnabled(enabled);
    }

    private static String textOf(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
