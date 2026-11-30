package com.tnbank.mobile.ui.utilities;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentUtilitiesBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.UtilityItem;
import com.tnbank.mobile.domain.model.UtilityOrder;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UtilitiesFragment extends Fragment {
    private static final String[] CATEGORIES = {
            "BILL", "MOBILE_TOPUP", "FLIGHT", "MOVIE", "HOTEL", "ECOMMERCE"
    };
    private FragmentUtilitiesBinding binding;
    private UtilitiesViewModel viewModel;
    private List<BankAccount> accounts = new ArrayList<>();
    private List<UtilityItem> catalog = new ArrayList<>();
    private List<UtilityItem> visibleItems = new ArrayList<>();
    private String accountSignature = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentUtilitiesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(UtilitiesViewModel.class);
        binding.categorySpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, CATEGORIES));
        String requested = getArguments() == null ? "" : getArguments().getString("category", "");
        for (int index = 0; index < CATEGORIES.length; index++) {
            if (CATEGORIES[index].equals(requested)) binding.categorySpinner.setSelection(index);
        }
        binding.categorySpinner.setOnItemSelectedListener(new SimpleSelection() {
            @Override public void selected(int position) { refreshItems(); }
        });
        binding.lookupButton.setOnClickListener(ignored -> lookup());
        binding.prepareUtilityButton.setOnClickListener(ignored -> prepare());
        binding.commitUtilityButton.setOnClickListener(
                ignored -> viewModel.commit(text(binding.utilityOtpInput)));
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (viewModel != null) viewModel.load();
    }

    private void lookup() {
        UtilityItem item = selectedItem();
        if (item != null) viewModel.lookup(item.getId(), text(binding.targetInput));
    }

    private void prepare() {
        if (accounts.isEmpty() || selectedItem() == null) return;
        UtilityItem item = selectedItem();
        long amount = item.getPriceMinor();
        UtilitiesViewModel.State state = viewModel.getState().getValue();
        if ("BILL".equals(category())) {
            if (state == null || state.quote == null) {
                showError(getString(R.string.lookup_bill_first));
                return;
            }
            amount = state.quote.getAmountMinor();
        }
        viewModel.prepare(accounts.get(binding.utilitySourceSpinner.getSelectedItemPosition()).getId(),
                item, text(binding.targetInput), amount);
    }

    private void render(UtilitiesViewModel.State state) {
        binding.utilityProgress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
        binding.prepareUtilityButton.setEnabled(!state.loading);
        binding.commitUtilityButton.setEnabled(!state.loading);
        showError(state.error);
        renderAccounts(state.accounts);
        if (catalog.size() != state.catalog.size()) {
            catalog = state.catalog;
            refreshItems();
        }
        binding.lookupButton.setVisibility("BILL".equals(category()) ? View.VISIBLE : View.GONE);
        if (state.quote != null) {
            binding.utilityQuote.setText(getString(R.string.utility_quote, state.quote.getItemName(),
                    state.quote.getTargetReference(), state.quote.getAmountMinor()));
        }
        boolean completed = state.order != null && "COMPLETED".equals(state.order.getStatus());
        binding.utilityOtpGroup.setVisibility(state.otp != null && !completed ? View.VISIBLE : View.GONE);
        if (state.otp != null && !completed) {
            binding.utilityDemoOtp.setText(getString(R.string.otp_demo_code,
                    state.otp.getDemoCode(), state.otp.getExpiresAt()));
        }
        binding.utilityReceipt.setVisibility(completed ? View.VISIBLE : View.GONE);
        if (completed) {
            binding.utilityReceipt.setText(getString(R.string.utility_receipt_success,
                    state.order.getItemName(), AccountDisplayRules.formatVnd(state.order.getAmountMinor()),
                    shortId(state.order.getTransactionId()),
                    AccountDisplayRules.formatTimestamp(state.order.getCompletedAt())));
            binding.utilityReceipt.announceForAccessibility(binding.utilityReceipt.getText());
        }
        renderHistory(state.history);
    }

    private void renderAccounts(List<BankAccount> updated) {
        StringBuilder signature = new StringBuilder();
        for (BankAccount account : updated) {
            signature.append(account.getId()).append(':').append(account.getBalanceMinor()).append(';');
        }
        if (signature.toString().equals(accountSignature)) return;
        int selected = binding.utilitySourceSpinner.getSelectedItemPosition();
        accounts = updated;
        accountSignature = signature.toString();
        List<String> labels = new ArrayList<>();
        for (BankAccount account : accounts) {
            labels.add(AccountDisplayRules.maskAccountNumber(account.getAccountNumber()) + "  •  "
                    + AccountDisplayRules.formatVnd(account.getBalanceMinor()));
        }
        binding.utilitySourceSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, labels));
        if (!labels.isEmpty()) binding.utilitySourceSpinner.setSelection(
                Math.min(Math.max(0, selected), labels.size() - 1));
    }

    private void renderHistory(List<UtilityOrder> source) {
        binding.utilityHistoryContainer.removeAllViews();
        Map<String, UtilityOrder> unique = new LinkedHashMap<>();
        for (UtilityOrder order : source) unique.putIfAbsent(order.getOrderId(), order);
        binding.utilityHistoryEmpty.setVisibility(unique.isEmpty() ? View.VISIBLE : View.GONE);
        for (UtilityOrder order : unique.values()) {
            MaterialCardView card = new MaterialCardView(requireContext());
            card.setRadius(dp(20));
            card.setCardElevation(dp(1));
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.tnbank_outline_variant));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.tnbank_surface_container));
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(12);
            card.setLayoutParams(cardParams);

            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(18), dp(16), dp(18), dp(16));

            LinearLayout header = new LinearLayout(requireContext());
            header.setGravity(Gravity.TOP);
            TextView title = text(order.getItemName(), 16, R.color.tnbank_text, true);
            header.addView(title, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView amount = text("−" + AccountDisplayRules.formatVnd(order.getAmountMinor()),
                    16, R.color.tnbank_error, true);
            header.addView(amount);
            content.addView(header);

            TextView context = text(categoryLabel(order.getCategory()) + "  •  "
                            + nonEmpty(order.getProviderName(), getString(R.string.bank_name)),
                    13, R.color.tnbank_text_secondary, false);
            LinearLayout.LayoutParams contextParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            contextParams.topMargin = dp(6);
            context.setLayoutParams(contextParams);
            content.addView(context);

            TextView reference = text(getString(R.string.utility_history_reference,
                    order.getTargetReference()), 13, R.color.tnbank_text_secondary, false);
            content.addView(reference);

            LinearLayout footer = new LinearLayout(requireContext());
            footer.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            footerParams.topMargin = dp(12);
            footer.setLayoutParams(footerParams);
            TextView status = text(AccountDisplayRules.transactionStatusLabel(order.getStatus()),
                    12, "COMPLETED".equals(order.getStatus())
                            ? R.color.tnbank_success : R.color.tnbank_text_secondary, true);
            footer.addView(status, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView time = text(AccountDisplayRules.formatTimestamp(order.getCompletedAt()),
                    12, R.color.tnbank_text_secondary, false);
            footer.addView(time);
            content.addView(footer);

            TextView transaction = text(getString(R.string.utility_history_transaction,
                    shortId(order.getTransactionId())), 11, R.color.tnbank_text_secondary, false);
            LinearLayout.LayoutParams transactionParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            transactionParams.topMargin = dp(5);
            transaction.setLayoutParams(transactionParams);
            content.addView(transaction);

            card.addView(content);
            binding.utilityHistoryContainer.addView(card);
        }
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(requireContext());
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(ContextCompat.getColor(requireContext(), color));
        if (bold) view.setTypeface(view.getTypeface(), Typeface.BOLD);
        return view;
    }

    private void refreshItems() {
        if (binding == null) return;
        visibleItems = new ArrayList<>();
        for (UtilityItem item : catalog) if (category().equals(item.getCategory())) visibleItems.add(item);
        binding.utilityItemSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item, visibleItems));
        binding.lookupButton.setVisibility("BILL".equals(category()) ? View.VISIBLE : View.GONE);
    }

    @Nullable
    private UtilityItem selectedItem() {
        int position = binding.utilityItemSpinner.getSelectedItemPosition();
        return position >= 0 && position < visibleItems.size() ? visibleItems.get(position) : null;
    }

    private String category() {
        return CATEGORIES[Math.max(0, binding.categorySpinner.getSelectedItemPosition())];
    }

    private static String categoryLabel(String value) {
        if ("BILL".equals(value)) return "Thanh toán hóa đơn";
        if ("MOBILE_TOPUP".equals(value)) return "Nạp tiền điện thoại";
        if ("FLIGHT".equals(value)) return "Vé máy bay";
        if ("MOVIE".equals(value)) return "Vé xem phim";
        if ("HOTEL".equals(value)) return "Khách sạn";
        if ("ECOMMERCE".equals(value)) return "Mua sắm";
        return "Dịch vụ";
    }

    private static String shortId(String value) {
        if (value == null || value.isEmpty()) return "—";
        return value.length() <= 18 ? value : value.substring(0, 8) + "…" + value.substring(value.length() - 6);
    }

    private static String nonEmpty(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void showError(String message) {
        if (message != null && !message.isEmpty()) FeedbackRenderer.error(binding.utilityError, message);
        else FeedbackRenderer.hide(binding.utilityError);
    }

    private static String text(android.widget.TextView view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private abstract static class SimpleSelection implements android.widget.AdapterView.OnItemSelectedListener {
        public abstract void selected(int position);
        @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                             int position, long id) { selected(position); }
        @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
    }
}
