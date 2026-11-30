package com.tnbank.mobile.ui.auth;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentFirstLoginPasswordBinding;
import com.tnbank.mobile.domain.security.PasswordPolicy;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

public final class FirstLoginPasswordFragment extends Fragment {
    private FragmentFirstLoginPasswordBinding binding;
    private FirstLoginPasswordViewModel viewModel;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentFirstLoginPasswordBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        viewModel = new ViewModelProvider(this).get(FirstLoginPasswordViewModel.class);
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderPolicy(); }
            @Override public void afterTextChanged(Editable s) { }
        };
        binding.newPasswordInput.addTextChangedListener(watcher);
        binding.confirmPasswordInput.addTextChangedListener(watcher);
        binding.changePasswordButton.setOnClickListener(ignored -> submit());
        viewModel.getState().observe(getViewLifecycleOwner(), stateValue -> {
            boolean loading = stateValue.getStatus() == UiState.Status.LOADING;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.changePasswordButton.setEnabled(!loading && inputsValid());
            if (stateValue.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.feedbackText, stateValue.getError().getUserMessage());
            } else if (stateValue.getStatus() == UiState.Status.SUCCESS) {
                RootNavigator.routeSession(this, stateValue.getData());
            }
        });
        renderPolicy();
    }

    private void submit() {
        String password = text(binding.newPasswordInput.getText());
        String confirmation = text(binding.confirmPasswordInput.getText());
        if (!PasswordPolicy.isValid(password)) {
            FeedbackRenderer.warning(binding.feedbackText, R.string.password_policy_incomplete);
        } else if (!password.equals(confirmation)) {
            binding.confirmPasswordLayout.setError(getString(R.string.password_confirmation_mismatch));
        } else {
            binding.confirmPasswordLayout.setError(null);
            FeedbackRenderer.hide(binding.feedbackText);
            viewModel.changePassword(password);
        }
    }

    private void renderPolicy() {
        if (binding == null) return;
        String password = text(binding.newPasswordInput.getText());
        renderCriterion(binding.lengthCriterion, PasswordPolicy.hasMinimumLength(password));
        renderCriterion(binding.lowercaseCriterion, PasswordPolicy.hasLowercase(password));
        renderCriterion(binding.uppercaseCriterion, PasswordPolicy.hasUppercase(password));
        renderCriterion(binding.numberSpecialCriterion, PasswordPolicy.hasNumberAndSpecial(password));
        int score = PasswordPolicy.score(password);
        binding.strengthProgress.setProgressCompat(score, true);
        binding.strengthText.setText(getResources().getStringArray(R.array.password_strength_labels)[score]);
        binding.confirmPasswordLayout.setError(null);
        binding.changePasswordButton.setEnabled(inputsValid());
    }

    private void renderCriterion(TextView view, boolean passed) {
        view.setTextColor(ContextCompat.getColor(requireContext(),
                passed ? R.color.tnbank_success : R.color.tnbank_text_secondary));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                passed ? android.R.drawable.checkbox_on_background
                        : android.R.drawable.checkbox_off_background, 0, 0, 0);
    }

    private boolean inputsValid() {
        String password = text(binding.newPasswordInput.getText());
        return PasswordPolicy.isValid(password) && password.equals(text(binding.confirmPasswordInput.getText()));
    }
    private static String text(CharSequence value) { return value == null ? "" : value.toString(); }
    @Override public void onDestroyView() { binding = null; super.onDestroyView(); }
}
