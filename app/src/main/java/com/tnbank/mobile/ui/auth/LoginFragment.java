package com.tnbank.mobile.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentLoginBinding;
import com.tnbank.mobile.databinding.DialogPasswordResetBinding;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

public final class LoginFragment extends Fragment {
    private FragmentLoginBinding binding;
    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        binding.loginButton.setOnClickListener(ignored -> submit());
        binding.forgotPasswordButton.setOnClickListener(ignored -> showRecoveryDialog());
        binding.passwordInput.setOnEditorActionListener((input, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        observeState();
    }

    private void observeState() {
        viewModel.getSessionState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            setLoading(loading);
            if (state.getStatus() == UiState.Status.SUCCESS && state.getData().isAuthenticated()) {
                RootNavigator.routeSession(this, state.getData());
            } else if (state.getStatus() == UiState.Status.ERROR) {
                showLoginError(state.getError().getUserMessage());
            }
        });
        viewModel.getRecoveryState().observe(getViewLifecycleOwner(), state -> {
            if (state.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.success(binding.loginError, R.string.password_reset_sent);
            } else if (state.getStatus() == UiState.Status.ERROR) {
                showLoginError(state.getError().getUserMessage());
            }
        });
    }

    private void submit() {
        FeedbackRenderer.hide(binding.loginError);
        binding.emailLayout.setError(null);
        binding.passwordLayout.setError(null);
        String email = textOf(binding.emailInput.getText());
        String password = textOf(binding.passwordInput.getText());
        if (TextUtils.isEmpty(email)) {
            binding.emailLayout.setError(getString(R.string.error_email_required));
            FeedbackRenderer.warning(binding.loginError, R.string.error_email_required);
            binding.emailInput.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailLayout.setError(getString(R.string.error_email_invalid));
            FeedbackRenderer.warning(binding.loginError, R.string.error_email_invalid);
            binding.emailInput.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            binding.passwordLayout.setError(getString(R.string.error_password_required));
            FeedbackRenderer.warning(binding.loginError, R.string.error_password_required);
            binding.passwordInput.requestFocus();
            return;
        }
        if (!AppContainer.getNetworkMonitor().isOnline()) {
            showLoginError(getString(R.string.offline_message));
            return;
        }
        viewModel.signIn(email, password);
    }

    private void showRecoveryDialog() {
        DialogPasswordResetBinding reset = DialogPasswordResetBinding.inflate(getLayoutInflater());
        reset.resetEmailInput.setText(textOf(binding.emailInput.getText()));
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(reset.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.password_reset_action, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            View submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            submit.setOnClickListener(button -> {
                String email = textOf(reset.resetEmailInput.getText());
                reset.resetEmailLayout.setError(null);
                FeedbackRenderer.hide(reset.resetFeedback);
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    reset.resetEmailLayout.setError(getString(R.string.error_email_invalid));
                    FeedbackRenderer.warning(reset.resetFeedback, R.string.error_email_invalid);
                    reset.resetEmailInput.requestFocus();
                    return;
                }
                viewModel.sendPasswordReset(email);
                dialog.dismiss();
            });
            reset.resetEmailInput.setOnEditorActionListener((input, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit.performClick();
                    return true;
                }
                return false;
            });
            reset.resetEmailInput.requestFocus();
        });
        dialog.show();
    }

    private void setLoading(boolean loading) {
        binding.loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.loginButton.setEnabled(!loading);
        binding.emailInput.setEnabled(!loading);
        binding.passwordInput.setEnabled(!loading);
    }

    private void showLoginError(String message) {
        FeedbackRenderer.error(binding.loginError, message);
        binding.loginError.requestFocus();
    }

    private static String textOf(@Nullable CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
