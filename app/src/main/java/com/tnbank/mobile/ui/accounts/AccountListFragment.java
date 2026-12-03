package com.tnbank.mobile.ui.accounts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentAccountListBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.CustomerHomeData;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.customer.CustomerDashboardViewModel;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AccountListFragment extends Fragment {
    private FragmentAccountListBinding binding;
    private CustomerDashboardViewModel viewModel;
    private AccountOpeningViewModel openingViewModel;
    private CustomerHomeData lastData;
    private boolean sensitiveVisible;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentAccountListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(CustomerDashboardViewModel.class);
        openingViewModel = new ViewModelProvider(this).get(AccountOpeningViewModel.class);
        binding.retryButton.setOnClickListener(ignored -> viewModel.load());
        binding.transferButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.transferFragment));
        binding.sensitiveToggleButton.setOnClickListener(ignored -> {
            sensitiveVisible = !sensitiveVisible;
            binding.sensitiveToggleButton.setText(sensitiveVisible
                    ? R.string.hide_sensitive_information : R.string.show_sensitive_information);
            if (lastData != null) renderAccounts(lastData);
        });
        binding.requestOpenAccountOtpButton.setOnClickListener(ignored -> requestOpeningOtp());
        binding.confirmOpenAccountButton.setOnClickListener(ignored -> confirmAccountOpening());
        bindAccountOption(binding.openCheckingOption, binding.openCheckingCheck);
        bindAccountOption(binding.openSavingOption, binding.openSavingCheck);
        bindAccountOption(binding.openMortgageOption, binding.openMortgageCheck);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        openingViewModel.getState().observe(getViewLifecycleOwner(), this::renderOpeningState);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) viewModel.load();
    }

    private void render(UiState<CustomerHomeData> state) {
        binding.progress.setVisibility(state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        FeedbackRenderer.hide(binding.errorText);
        binding.retryButton.setVisibility(View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.contentGroup.setVisibility(View.GONE);
            FeedbackRenderer.error(binding.errorText, state.getError().getUserMessage());
            binding.retryButton.setVisibility(state.getError().isRetryable() ? View.VISIBLE : View.GONE);
        } else if (state.getStatus() == UiState.Status.SUCCESS) {
            lastData = state.getData();
            binding.contentGroup.setVisibility(View.VISIBLE);
            renderAccounts(lastData);
        }
    }

    private void renderAccounts(CustomerHomeData data) {
        binding.accountsContainer.removeAllViews();
        binding.emptyText.setVisibility(data.getAccounts().isEmpty() ? View.VISIBLE : View.GONE);
        for (BankAccount account : data.getAccounts()) {
            String number = sensitiveVisible ? account.getAccountNumber()
                    : AccountDisplayRules.maskAccountNumber(account.getAccountNumber());
            String amount = sensitiveVisible ? AccountDisplayRules.formatVnd(account.getBalanceMinor())
                    : getString(R.string.masked_balance);
            MaterialCardView card = AccountCardFactory.create(
                    requireContext(), account, number, amount);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(12);
            card.setLayoutParams(params);
            card.setOnClickListener(ignored -> {
                Bundle arguments = new Bundle();
                arguments.putString("accountId", account.getId());
                NavHostFragment.findNavController(this).navigate(R.id.accountDetailFragment, arguments);
            });
            binding.accountsContainer.addView(card);
        }
        configureAdditionalAccountOptions(data.getAccounts());
    }

    private void configureAdditionalAccountOptions(List<BankAccount> accounts) {
        Set<String> owned = new HashSet<>();
        for (BankAccount account : accounts) owned.add(account.getType());
        configureOption(binding.openCheckingOption, binding.openCheckingCheck,
                !owned.contains("CHECKING"));
        configureOption(binding.openSavingOption, binding.openSavingCheck,
                !owned.contains("SAVING"));
        configureOption(binding.openMortgageOption, binding.openMortgageCheck,
                !owned.contains("MORTGAGE"));
        boolean hasMissingType = owned.size() < 3;
        binding.openAccountCard.setVisibility(hasMissingType ? View.VISIBLE : View.GONE);
        if (!hasMissingType) openingViewModel.reset();
    }

    private void configureOption(MaterialCardView option,
                                 com.google.android.material.checkbox.MaterialCheckBox checkBox,
                                 boolean available) {
        option.setVisibility(available ? View.VISIBLE : View.GONE);
        if (!available) checkBox.setChecked(false);
    }

    private void bindAccountOption(MaterialCardView option,
                                   com.google.android.material.checkbox.MaterialCheckBox checkBox) {
        option.setOnClickListener(ignored -> checkBox.setChecked(!checkBox.isChecked()));
        checkBox.setOnCheckedChangeListener((button, checked) -> {
            option.setStrokeWidth(dp(checked ? 2 : 1));
            option.setStrokeColor(ContextCompat.getColor(requireContext(), checked
                    ? R.color.tnbank_teal : R.color.tnbank_outline_variant));
            option.setCardBackgroundColor(ContextCompat.getColor(requireContext(), checked
                    ? R.color.tnbank_surface_container_high : R.color.tnbank_surface_container));
        });
    }

    private List<String> selectedAccountTypes() {
        List<String> selected = new ArrayList<>();
        if (binding.openCheckingCheck.isChecked()) selected.add("CHECKING");
        if (binding.openSavingCheck.isChecked()) selected.add("SAVING");
        if (binding.openMortgageCheck.isChecked()) selected.add("MORTGAGE");
        return selected;
    }

    private void requestOpeningOtp() {
        FeedbackRenderer.hide(binding.openAccountFeedback);
        List<String> selected = selectedAccountTypes();
        if (selected.isEmpty()) {
            FeedbackRenderer.error(binding.openAccountFeedback, R.string.open_account_select_required);
            return;
        }
        if (!binding.openAccountConsentCheck.isChecked()) {
            FeedbackRenderer.error(binding.openAccountFeedback, R.string.open_account_consent_required);
            return;
        }
        openingViewModel.requestOtp(selected);
    }

    private void confirmAccountOpening() {
        String code = binding.openAccountOtpInput.getText() == null ? "" :
                binding.openAccountOtpInput.getText().toString().trim();
        if (!code.matches("\\d{6}")) {
            FeedbackRenderer.error(binding.openAccountFeedback, R.string.open_account_otp_invalid);
            return;
        }
        openingViewModel.confirm(code);
    }

    private void renderOpeningState(AccountOpeningViewModel.State state) {
        if (state == null || binding == null) return;
        boolean busy = state.getStage() == AccountOpeningViewModel.Stage.SENDING_OTP ||
                state.getStage() == AccountOpeningViewModel.Stage.VERIFYING;
        binding.openAccountProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.requestOpenAccountOtpButton.setEnabled(!busy);
        binding.confirmOpenAccountButton.setEnabled(!busy);
        if (state.getStage() != AccountOpeningViewModel.Stage.ERROR &&
                state.getStage() != AccountOpeningViewModel.Stage.SUCCESS) {
            FeedbackRenderer.hide(binding.openAccountFeedback);
        }
        if (state.getStage() == AccountOpeningViewModel.Stage.OTP_READY && state.getChallenge() != null) {
            binding.openAccountOtpGroup.setVisibility(View.VISIBLE);
            String demoCode = state.getChallenge().getDemoCode();
            binding.openAccountDemoOtpText.setVisibility(demoCode.isEmpty() ? View.GONE : View.VISIBLE);
            if (!demoCode.isEmpty()) binding.openAccountDemoOtpText.setText(getString(
                    R.string.open_account_demo_otp, demoCode, state.getChallenge().getExpiresAt()));
            binding.openAccountOtpInput.requestFocus();
        } else if (state.getStage() == AccountOpeningViewModel.Stage.ERROR) {
            FeedbackRenderer.error(binding.openAccountFeedback, state.getError().getUserMessage());
            binding.openAccountOtpGroup.setVisibility(View.GONE);
        } else if (state.getStage() == AccountOpeningViewModel.Stage.SUCCESS) {
            FeedbackRenderer.success(binding.openAccountFeedback, R.string.open_account_success);
            binding.openAccountOtpGroup.setVisibility(View.GONE);
            binding.openAccountOtpInput.setText("");
            binding.openAccountConsentCheck.setChecked(false);
            viewModel.load();
        } else if (state.getStage() == AccountOpeningViewModel.Stage.IDLE) {
            binding.openAccountOtpGroup.setVisibility(View.GONE);
        }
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
