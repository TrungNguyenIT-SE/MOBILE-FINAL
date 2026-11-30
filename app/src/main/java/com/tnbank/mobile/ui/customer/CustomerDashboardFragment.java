package com.tnbank.mobile.ui.customer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.core.content.ContextCompat;

import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentCustomerDashboardBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.CustomerHomeData;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.security.KycStatusText;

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
        binding.depositShortcutButton.setOnClickListener(ignored -> openCheckingAccount());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void render(UiState<CustomerHomeData> state) {
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        FeedbackRenderer.hide(binding.errorText);
        binding.retryButton.setVisibility(View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.contentGroup.setVisibility(View.GONE);
            FeedbackRenderer.error(binding.errorText, state.getError().getUserMessage());
            binding.retryButton.setVisibility(state.getError().isRetryable() ? View.VISIBLE : View.GONE);
        } else if (state.getStatus() == UiState.Status.SUCCESS) {
            CustomerHomeData data = state.getData();
            lastData = data;
            binding.contentGroup.setVisibility(View.VISIBLE);
            binding.welcomeText.setText(getString(R.string.home_greeting, data.getProfile().getFullName()));
            binding.customerIdText.setText(data.getProfile().getCustomerId());
            binding.kycStatusText.setText(KycStatusText.resourceFor(
                    data.getProfile().getKycStatus()));
            binding.depositShortcutButton.setVisibility(findCheckingAccount(data) == null
                    ? View.GONE : View.VISIBLE);
            renderAccounts(data);
        }
    }

    private void openCheckingAccount() {
        BankAccount checking = findCheckingAccount(lastData);
        if (checking == null) return;
        Bundle arguments = new Bundle();
        arguments.putString("accountId", checking.getId());
        NavHostFragment.findNavController(this).navigate(
                R.id.action_customerDashboardFragment_to_accountDetailFragment, arguments);
    }

    @Nullable
    private static BankAccount findCheckingAccount(@Nullable CustomerHomeData data) {
        if (data == null) return null;
        for (BankAccount account : data.getAccounts()) {
            if ("CHECKING".equals(account.getType()) && "ACTIVE".equals(account.getStatus())) {
                return account;
            }
        }
        return null;
    }

    private void renderAccounts(CustomerHomeData data) {
        binding.accountsContainer.removeAllViews();
        binding.emptyText.setVisibility(data.getAccounts().isEmpty() ? View.VISIBLE : View.GONE);
        NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
        long totalBalance = 0L;
        for (BankAccount account : data.getAccounts()) {
            totalBalance += account.getBalanceMinor();
            String amount = sensitiveVisible
                    ? currency.format(account.getBalanceMinor()) : getString(R.string.masked_balance);
            String accountNumber = sensitiveVisible
                    ? account.getAccountNumber() : AccountDisplayRules.maskAccountNumber(account.getAccountNumber());

            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(12);
            card.setLayoutParams(cardParams);
            card.setRadius(dp(20));
            card.setCardElevation(dp(1));
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.tnbank_outline_variant));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.tnbank_surface_container));
            card.setClickable(true);
            card.setFocusable(true);
            card.setContentDescription(getString(R.string.account_accessibility_summary,
                    account.getType(), account.getStatus(), accountNumber, amount));

            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(20), dp(18), dp(20), dp(18));

            TextView type = new TextView(requireContext());
            type.setText(account.getType() + "  •  " + account.getStatus());
            type.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
            type.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_teal));
            type.setTypeface(type.getTypeface(), android.graphics.Typeface.BOLD);
            content.addView(type);

            TextView balance = new TextView(requireContext());
            balance.setText(amount);
            balance.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
            balance.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text));
            balance.setTypeface(balance.getTypeface(), android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams balanceParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            balanceParams.topMargin = dp(10);
            balance.setLayoutParams(balanceParams);
            content.addView(balance);

            TextView number = new TextView(requireContext());
            number.setText(accountNumber);
            number.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            number.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text_secondary));
            LinearLayout.LayoutParams numberParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            numberParams.topMargin = dp(6);
            number.setLayoutParams(numberParams);
            content.addView(number);

            if ("CHECKING".equals(account.getType())) {
                TextView hint = new TextView(requireContext());
                hint.setText(R.string.checking_account_tap_hint);
                hint.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium);
                hint.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_teal));
                LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                hintParams.topMargin = dp(12);
                hint.setLayoutParams(hintParams);
                content.addView(hint);
            }

            card.addView(content);
            card.setOnClickListener(ignored -> {
                Bundle arguments = new Bundle();
                arguments.putString("accountId", account.getId());
                NavHostFragment.findNavController(this).navigate(
                        R.id.action_customerDashboardFragment_to_accountDetailFragment, arguments);
            });
            binding.accountsContainer.addView(card);
        }
        binding.totalBalanceText.setText(sensitiveVisible
                ? currency.format(totalBalance) : getString(R.string.masked_balance));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
