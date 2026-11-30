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
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentLoginBinding;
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
                Snackbar.make(binding.getRoot(), R.string.password_reset_sent, Snackbar.LENGTH_LONG).show();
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
        TextInputEditText input = new TextInputEditText(requireContext());
        input.setHint(R.string.email_hint);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setText(textOf(binding.emailInput.getText()));
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        input.setPadding(padding, padding / 2, padding, padding / 2);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.password_reset_title)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.password_reset_action, (dialog, which) -> {
                    String email = textOf(input.getText());
                    if (Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        viewModel.sendPasswordReset(email);
                    } else {
                        FeedbackRenderer.warning(binding.loginError, R.string.error_email_invalid);
                    }
                })
                .show();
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
