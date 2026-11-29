package com.tnbank.mobile.ui.customer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentCustomerDashboardBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.CustomerHomeData;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;

import java.text.NumberFormat;
import java.util.Locale;

public final class CustomerDashboardFragment extends Fragment {
    private FragmentCustomerDashboardBinding binding;
    private CustomerDashboardViewModel viewModel;
    private CustomerHomeData lastData;
    private boolean sensitiveVisible;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentCustomerDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(CustomerDashboardViewModel.class);
        binding.retryButton.setOnClickListener(ignored -> viewModel.load());
        binding.profileButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_customerProfileFragment));
        binding.securityButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_securityFragment));
        binding.transferButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_transferFragment));
        binding.utilitiesButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_utilitiesFragment));
        binding.branchMapButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_branchMapFragment));
        binding.chatButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_customerDashboardFragment_to_chatFragment));
        binding.sensitiveToggleButton.setOnClickListener(ignored -> {
            sensitiveVisible = !sensitiveVisible;
            binding.sensitiveToggleButton.setText(sensitiveVisible
                    ? R.string.hide_sensitive_information : R.string.show_sensitive_information);
            if (lastData != null) renderAccounts(lastData);
        });
        binding.logoutButton.setOnClickListener(ignored -> {
            AppContainer.getAuthRepository().signOut();
            RootNavigator.navigateRoot(this, R.id.loginFragment);
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void render(UiState<CustomerHomeData> state) {
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.errorText.setVisibility(View.GONE);
        binding.retryButton.setVisibility(View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.contentGroup.setVisibility(View.GONE);
            binding.errorText.setText(getString(R.string.error_message_format,
                    state.getError().getUserMessage()));
            binding.errorText.setVisibility(View.VISIBLE);
            binding.retryButton.setVisibility(state.getError().isRetryable() ? View.VISIBLE : View.GONE);
        } else if (state.getStatus() == UiState.Status.SUCCESS) {
            CustomerHomeData data = state.getData();
            lastData = data;
            binding.contentGroup.setVisibility(View.VISIBLE);
            binding.welcomeText.setText(data.getProfile().getFullName());
            binding.customerIdText.setText(getString(R.string.customer_id_label, data.getProfile().getCustomerId()));
            binding.kycStatusText.setText(getString(R.string.kyc_status_label, data.getProfile().getKycStatus()));
            renderAccounts(data);
        }
    }

    private void renderAccounts(CustomerHomeData data) {
        binding.accountsContainer.removeAllViews();
        binding.emptyText.setVisibility(data.getAccounts().isEmpty() ? View.VISIBLE : View.GONE);
        NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
        for (BankAccount account : data.getAccounts()) {
            MaterialButton item = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            item.setPadding(16, 16, 16, 16);
            String amount = sensitiveVisible
                    ? currency.format(account.getBalanceMinor()) : getString(R.string.masked_balance);
            String accountNumber = sensitiveVisible
                    ? account.getAccountNumber() : AccountDisplayRules.maskAccountNumber(account.getAccountNumber());
            item.setText(getString(R.string.account_summary, account.getType(), account.getStatus(),
                    accountNumber, amount));
            item.setContentDescription(getString(R.string.account_accessibility_summary,
                    account.getType(), account.getStatus(), accountNumber, amount));
            item.setOnClickListener(ignored -> {
                Bundle arguments = new Bundle();
                arguments.putString("accountId", account.getId());
                NavHostFragment.findNavController(this).navigate(
                        R.id.action_customerDashboardFragment_to_accountDetailFragment, arguments);
            });
            binding.accountsContainer.addView(item);
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
