package com.tnbank.mobile.ui.accounts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentAccountDetailBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.AccountDetail;
import com.tnbank.mobile.domain.model.AccountTransaction;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.TransactionPage;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import java.util.Locale;

public final class AccountDetailFragment extends Fragment {
    private FragmentAccountDetailBinding binding;
    private AccountDetailViewModel viewModel;
    private String accountId;
    private String nextCursor = "";
    private AccountDetail lastDetail;
    private boolean sensitiveVisible;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentAccountDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        accountId = requireArguments().getString("accountId", "");
        if (accountId.isEmpty()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel = new ViewModelProvider(this).get(AccountDetailViewModel.class);
        bindActions();
        observeState();
        refreshAll();
    }

    private void bindActions() {
        binding.retryButton.setOnClickListener(ignored -> refreshAll());
        binding.backButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this).popBackStack());
        binding.depositButton.setOnClickListener(ignored -> performMoneyOperation(true));
        binding.withdrawButton.setOnClickListener(ignored -> performMoneyOperation(false));
        binding.filterButton.setOnClickListener(ignored -> {
            nextCursor = "";
            loadHistory("");
        });
        binding.nextPageButton.setOnClickListener(ignored -> loadHistory(nextCursor));
        binding.sensitiveToggleButton.setOnClickListener(ignored -> {
            sensitiveVisible = !sensitiveVisible;
            binding.sensitiveToggleButton.setText(sensitiveVisible
                    ? R.string.hide_sensitive_information : R.string.show_sensitive_information);
            if (lastDetail != null) renderAccount(lastDetail);
        });
    }

    private void refreshAll() {
        viewModel.loadAccount(accountId);
        nextCursor = "";
        loadHistory("");
    }

    private void loadHistory(String cursor) {
        String type = textOf(binding.typeFilterInput.getText()).toUpperCase(Locale.ROOT);
        String status = textOf(binding.statusFilterInput.getText()).toUpperCase(Locale.ROOT);
        String from = textOf(binding.fromInput.getText());
        String to = textOf(binding.toInput.getText());
        if (type.isEmpty()) type = "ALL";
        if (status.isEmpty()) status = "ALL";
        if ((!from.isEmpty() && !from.matches("^\\d{4}-\\d{2}-\\d{2}$")) ||
                (!to.isEmpty() && !to.matches("^\\d{4}-\\d{2}-\\d{2}$"))) {
            FeedbackRenderer.error(binding.historyStatusText, R.string.invalid_history_date);
            return;
        }
        FeedbackRenderer.hide(binding.historyStatusText);
        viewModel.loadHistory(accountId, type, status, from, to, cursor);
    }

    private void performMoneyOperation(boolean deposit) {
        long amount;
        try {
            amount = Long.parseLong(textOf(binding.amountInput.getText()));
        } catch (NumberFormatException error) {
            binding.amountInput.setError(getString(R.string.invalid_amount));
            FeedbackRenderer.error(binding.errorText, R.string.invalid_amount);
            return;
        }
        long maximum = deposit ? 100_000_000L : 20_000_000L;
        if (amount <= 0 || amount > maximum) {
            binding.amountInput.setError(getString(R.string.invalid_amount));
            FeedbackRenderer.error(binding.errorText, R.string.invalid_amount);
            return;
        }
        binding.amountInput.setError(null);
        FeedbackRenderer.hide(binding.errorText);
        if (deposit) viewModel.deposit(accountId, amount);
        else viewModel.withdraw(accountId, amount);
    }

    private void observeState() {
        viewModel.getDetailState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.contentGroup.setVisibility(View.GONE);
                FeedbackRenderer.error(binding.errorText, state.getError().getUserMessage());
                binding.retryButton.setVisibility(state.getError().isRetryable() ? View.VISIBLE : View.GONE);
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.hide(binding.errorText);
                binding.retryButton.setVisibility(View.GONE);
                binding.contentGroup.setVisibility(View.VISIBLE);
                renderAccount(state.getData());
            }
        });
        viewModel.getHistoryState().observe(getViewLifecycleOwner(), state -> {
            binding.historyProgress.setVisibility(
                    state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.historyStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                renderHistory(state.getData());
            }
        });
        viewModel.getMutationState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.depositButton.setEnabled(!loading);
            binding.withdrawButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.errorText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                Snackbar.make(binding.getRoot(), R.string.money_operation_completed, Snackbar.LENGTH_LONG).show();
                binding.amountInput.setText("");
                refreshAll();
            }
        });
    }

    private void renderAccount(AccountDetail detail) {
        lastDetail = detail;
        BankAccount account = detail.getAccount();
        String accountNumber = sensitiveVisible ? account.getAccountNumber()
                : AccountDisplayRules.maskAccountNumber(account.getAccountNumber());
        long displayedAmount = "MORTGAGE".equals(account.getType())
                ? detail.getOutstandingPrincipalMinor() : account.getBalanceMinor();
        String balance = sensitiveVisible ? AccountDisplayRules.formatVnd(displayedAmount)
                : getString(R.string.masked_balance);
        int summaryTemplate = "MORTGAGE".equals(account.getType())
                ? R.string.mortgage_common_detail : R.string.account_common_detail;
        binding.commonText.setBackgroundResource(AccountCardFactory.backgroundFor(account.getType()));
        binding.commonText.setText(getString(summaryTemplate, AccountDisplayRules.typeLabel(account.getType()),
                AccountDisplayRules.statusLabel(account.getStatus()), accountNumber, balance));
        binding.checkingGroup.setVisibility("CHECKING".equals(account.getType()) ? View.VISIBLE : View.GONE);
        binding.savingGroup.setVisibility("SAVING".equals(account.getType()) ? View.VISIBLE : View.GONE);
        binding.mortgageGroup.setVisibility("MORTGAGE".equals(account.getType()) ? View.VISIBLE : View.GONE);
        if ("SAVING".equals(account.getType())) {
            binding.savingsRateText.setText(getString(R.string.savings_rate,
                    detail.getAnnualInterestBps() / 100.0, detail.getInterestEffectiveFrom()));
            binding.savingsProfitText.setText(getString(R.string.savings_monthly_profit,
                    AccountDisplayRules.formatVnd(detail.getEstimatedMonthlyProfitMinor())));
        }
        if ("MORTGAGE".equals(account.getType())) {
            int payments = 12;
            try { payments = AccountDisplayRules.paymentsPerYear(detail.getPaymentFrequency()); }
            catch (IllegalArgumentException ignored) { }
            binding.mortgageText.setText(getString(R.string.mortgage_detail,
                    AccountDisplayRules.formatVnd(detail.getOutstandingPrincipalMinor()),
                    AccountDisplayRules.formatVnd(detail.getScheduledPaymentMinor()),
                    AccountDisplayRules.paymentFrequencyLabel(detail.getPaymentFrequency()), payments,
                    detail.getNextDueDate().isEmpty() ? "—" : detail.getNextDueDate()));
        }
    }

    private void renderHistory(TransactionPage page) {
        binding.historyContainer.removeAllViews();
        if (page.getItems().isEmpty()) FeedbackRenderer.info(binding.historyStatusText, R.string.transaction_empty);
        else FeedbackRenderer.hide(binding.historyStatusText);
        for (AccountTransaction transaction : page.getItems()) {
            TextView row = new TextView(requireContext());
            row.setPadding(dp(18), dp(16), dp(18), dp(16));
            row.setBackground(ContextCompat.getDrawable(requireContext(), R.drawable.bg_section_card));
            row.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(10);
            row.setLayoutParams(params);
            row.setText(getString(R.string.transaction_item,
                    AccountDisplayRules.transactionTypeLabel(transaction.getType()),
                    AccountDisplayRules.transactionStatusLabel(transaction.getStatus()),
                    AccountDisplayRules.formatTimestamp(transaction.getCreatedAt()),
                    AccountDisplayRules.formatVnd(transaction.getAmountMinor()),
                    AccountDisplayRules.formatVnd(transaction.getBalanceAfterMinor())));
            binding.historyContainer.addView(row);
        }
        nextCursor = page.getNextCursor();
        binding.nextPageButton.setVisibility(nextCursor.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static String textOf(CharSequence value) {
        return value == null ? "" : value.toString().trim();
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
