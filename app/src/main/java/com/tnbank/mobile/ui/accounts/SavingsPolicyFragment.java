package com.tnbank.mobile.ui.accounts;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentSavingsPolicyBinding;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

public final class SavingsPolicyFragment extends Fragment {
    private FragmentSavingsPolicyBinding binding;
    private SavingsPolicyViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentSavingsPolicyBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.OFFICER)) return;
        viewModel = new ViewModelProvider(this).get(SavingsPolicyViewModel.class);
        binding.createButton.setOnClickListener(ignored -> submit());
        binding.backButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this).popBackStack());
        viewModel.getState().observe(getViewLifecycleOwner(), uiState -> {
            boolean loading = uiState.getStatus() == UiState.Status.LOADING;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.createButton.setEnabled(!loading);
            if (uiState.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.statusText, uiState.getError().getUserMessage());
            } else if (uiState.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.success(binding.statusText, R.string.policy_created);
            }
        });
    }

    private void submit() {
        String rateText = binding.rateInput.getText() == null
                ? "" : binding.rateInput.getText().toString().trim();
        String effectiveFrom = binding.effectiveFromInput.getText() == null
                ? "" : binding.effectiveFromInput.getText().toString().trim();
        int rate;
        try { rate = Integer.parseInt(rateText); }
        catch (NumberFormatException error) {
            FeedbackRenderer.warning(binding.statusText, R.string.invalid_policy);
            return;
        }
        if (rate < 0 || rate > 5000 || !effectiveFrom.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            FeedbackRenderer.warning(binding.statusText, R.string.invalid_policy);
            return;
        }
        viewModel.createPolicy(rate, effectiveFrom);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
