package com.tnbank.mobile.ui.accounts;

import android.graphics.Typeface;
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

import com.google.android.material.card.MaterialCardView;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentAccountListBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.CustomerHomeData;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.customer.CustomerDashboardViewModel;
import com.tnbank.mobile.ui.navigation.RootNavigator;

public final class AccountListFragment extends Fragment {
    private FragmentAccountListBinding binding;
    private CustomerDashboardViewModel viewModel;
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
        binding.retryButton.setOnClickListener(ignored -> viewModel.load());
        binding.transferButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.transferFragment));
        binding.sensitiveToggleButton.setOnClickListener(ignored -> {
            sensitiveVisible = !sensitiveVisible;
            binding.sensitiveToggleButton.setText(sensitiveVisible
                    ? R.string.hide_sensitive_information : R.string.show_sensitive_information);
            if (lastData != null) renderAccounts(lastData);
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void render(UiState<CustomerHomeData> state) {
        binding.progress.setVisibility(state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        binding.errorText.setVisibility(View.GONE);
        binding.retryButton.setVisibility(View.GONE);
        if (state.getStatus() == UiState.Status.ERROR) {
            binding.contentGroup.setVisibility(View.GONE);
            binding.errorText.setText(getString(R.string.error_message_format,
                    state.getError().getUserMessage()));
            binding.errorText.setVisibility(View.VISIBLE);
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
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(12);
            card.setLayoutParams(params);
            card.setRadius(dp(20));
            card.setCardElevation(dp(1));
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.tnbank_outline_variant));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.tnbank_surface_container));
            card.setClickable(true);
            card.setFocusable(true);
            card.setContentDescription(getString(R.string.account_accessibility_summary,
                    account.getType(), account.getStatus(), number, amount));

            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(20), dp(18), dp(20), dp(18));
            TextView type = text(account.getType() + "  •  " + account.getStatus(), true);
            type.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_teal));
            content.addView(type);
            TextView balance = text(amount, true);
            balance.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_HeadlineSmall);
            LinearLayout.LayoutParams balanceParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            balanceParams.topMargin = dp(10);
            balance.setLayoutParams(balanceParams);
            content.addView(balance);
            TextView accountNumber = text(number, false);
            accountNumber.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text_secondary));
            LinearLayout.LayoutParams numberParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            numberParams.topMargin = dp(6);
            accountNumber.setLayoutParams(numberParams);
            content.addView(accountNumber);
            card.addView(content);
            card.setOnClickListener(ignored -> {
                Bundle arguments = new Bundle();
                arguments.putString("accountId", account.getId());
                NavHostFragment.findNavController(this).navigate(R.id.accountDetailFragment, arguments);
            });
            binding.accountsContainer.addView(card);
        }
    }

    private TextView text(String value, boolean bold) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        text.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text));
        if (bold) text.setTypeface(text.getTypeface(), Typeface.BOLD);
        return text;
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
