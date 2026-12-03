package com.tnbank.mobile.ui.accounts;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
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
import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentAccountDetailBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.common.DateInputRules;
import com.tnbank.mobile.domain.model.AccountDetail;
import com.tnbank.mobile.domain.model.AccountTransaction;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.TransactionPage;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import java.util.Locale;
import java.time.LocalDate;
import java.time.ZoneOffset;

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
        binding.fromInput.setOnClickListener(ignored -> showHistoryDatePicker(true));
        binding.fromLayout.setEndIconOnClickListener(ignored -> showHistoryDatePicker(true));
        binding.toInput.setOnClickListener(ignored -> showHistoryDatePicker(false));
        binding.toLayout.setEndIconOnClickListener(ignored -> showHistoryDatePicker(false));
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
        String fromDisplay = textOf(binding.fromInput.getText());
        String toDisplay = textOf(binding.toInput.getText());
        String from;
        String to;
        if (type.isEmpty()) type = "ALL";
        if (status.isEmpty()) status = "ALL";
        try {
            from = fromDisplay.isEmpty() ? "" : DateInputRules.toBackend(fromDisplay);
            to = toDisplay.isEmpty() ? "" : DateInputRules.toBackend(toDisplay);
            if (!from.isEmpty() && !to.isEmpty() &&
                    DateInputRules.parse(from).isAfter(DateInputRules.parse(to))) {
                throw new IllegalArgumentException("Invalid date range");
            }
            binding.fromLayout.setError(null);
            binding.toLayout.setError(null);
        } catch (IllegalArgumentException error) {
            binding.fromLayout.setError(getString(R.string.invalid_history_date));
            binding.toLayout.setError(getString(R.string.invalid_history_date));
            FeedbackRenderer.error(binding.historyStatusText, R.string.invalid_history_date);
            return;
        }
        FeedbackRenderer.hide(binding.historyStatusText);
        viewModel.loadHistory(accountId, type, status, from, to, cursor);
    }

    private void showHistoryDatePicker(boolean fromDate) {
        String current = textOf(fromDate
                ? binding.fromInput.getText() : binding.toInput.getText());
        LocalDate initial;
        try {
            initial = DateInputRules.parse(current);
        } catch (IllegalArgumentException error) {
            initial = LocalDate.now();
        }
        DatePickerDialog dialog = new DatePickerDialog(requireContext(),
                (picker, year, month, day) -> {
                    String display = DateInputRules.formatDisplay(
                            LocalDate.of(year, month + 1, day));
                    if (fromDate) {
                        binding.fromInput.setText(display);
                        binding.fromLayout.setError(null);
                    } else {
                        binding.toInput.setText(display);
                        binding.toLayout.setError(null);
                    }
                }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dialog.getDatePicker().setMinDate(LocalDate.of(2000, 1, 1)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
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
            boolean credit = "CREDIT".equals(transaction.getDirection())
                    || "INCOMING".equals(transaction.getDirection())
                    || "DEPOSIT".equals(transaction.getType())
                    || "REVERSAL".equals(transaction.getType());
            MaterialCardView card = new MaterialCardView(requireContext());
            card.setRadius(dp(18));
            card.setCardElevation(dp(1));
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.tnbank_outline_variant));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.tnbank_surface_container));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(10);
            card.setLayoutParams(params);
            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(16), dp(14), dp(16), dp(14));
            LinearLayout header = new LinearLayout(requireContext());
            header.setGravity(Gravity.TOP);
            String titleValue = credit && "INTERNAL_TRANSFER".equals(transaction.getType())
                    ? getString(R.string.incoming_transfer) : AccountDisplayRules.transactionTypeLabel(transaction.getType());
            TextView title = historyText(titleValue, 15, R.color.tnbank_text, true);
            header.addView(title, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView amount = historyText((credit ? "+" : "−")
                            + AccountDisplayRules.formatVnd(transaction.getAmountMinor()),
                    15, credit ? R.color.tnbank_success : R.color.tnbank_error, true);
            header.addView(amount);
            content.addView(header);
            String counterparty = transaction.getCounterpartyName();
            if (!transaction.getCounterpartyAccountMasked().isEmpty()) {
                counterparty += (counterparty.isEmpty() ? "" : "  •  ")
                        + transaction.getCounterpartyAccountMasked();
            }
            if (!counterparty.isEmpty()) {
                TextView party = historyText(counterparty, 13, R.color.tnbank_text_secondary, false);
                LinearLayout.LayoutParams partyParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                partyParams.topMargin = dp(5);
                party.setLayoutParams(partyParams);
                content.addView(party);
            }
            if (!transaction.getNote().isEmpty()) {
                TextView note = historyText(getString(R.string.transaction_note,
                        transaction.getNote()), 13, R.color.tnbank_text, false);
                LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                noteParams.topMargin = dp(6);
                note.setLayoutParams(noteParams);
                content.addView(note);
            }
            LinearLayout footer = new LinearLayout(requireContext());
            footer.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            footerParams.topMargin = dp(10);
            footer.setLayoutParams(footerParams);
            TextView status = historyText(AccountDisplayRules.transactionStatusLabel(transaction.getStatus()),
                    12, "COMPLETED".equals(transaction.getStatus())
                            ? R.color.tnbank_success : R.color.tnbank_text_secondary, true);
            footer.addView(status, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            footer.addView(historyText(AccountDisplayRules.formatTimestamp(transaction.getCreatedAt()),
                    12, R.color.tnbank_text_secondary, false));
            content.addView(footer);
            TextView balance = historyText(getString(R.string.balance_after_transaction,
                    AccountDisplayRules.formatVnd(transaction.getBalanceAfterMinor())),
                    11, R.color.tnbank_text_secondary, false);
            LinearLayout.LayoutParams balanceParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            balanceParams.topMargin = dp(4);
            balance.setLayoutParams(balanceParams);
            content.addView(balance);
            card.addView(content);
            binding.historyContainer.addView(card);
        }
        nextCursor = page.getNextCursor();
        binding.nextPageButton.setVisibility(nextCursor.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private TextView historyText(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(requireContext());
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(ContextCompat.getColor(requireContext(), color));
        if (bold) view.setTypeface(view.getTypeface(), Typeface.BOLD);
        return view;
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
