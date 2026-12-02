package com.tnbank.mobile.ui.customer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentCustomerSettingsBinding;
import com.tnbank.mobile.domain.model.SmartOtpStatus;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.theme.AppBackgroundManager;

public final class CustomerSettingsFragment extends Fragment {
    private FragmentCustomerSettingsBinding binding;
    private CustomerSettingsViewModel viewModel;
    private boolean applyingSmartOtpState;
    private SmartOtpStatus smartOtpStatus = new SmartOtpStatus(false, false);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentCustomerSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(CustomerSettingsViewModel.class);
        binding.backButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).navigateUp());
        binding.backgroundThemeButton.setOnClickListener(ignored -> showBackgroundPicker());
        binding.saveSmartOtpButton.setOnClickListener(ignored -> saveSmartOtpPin());
        binding.smartOtpSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (applyingSmartOtpState || checked == smartOtpStatus.isEnabled()) return;
            if (checked && !smartOtpStatus.isConfigured()) {
                applyingSmartOtpState = true;
                binding.smartOtpSwitch.setChecked(false);
                applyingSmartOtpState = false;
                FeedbackRenderer.warning(binding.smartOtpStatusText,
                        R.string.smart_otp_set_pin_before_enable);
                binding.smartOtpPinInput.requestFocus();
            } else {
                viewModel.setSmartOtpEnabled(checked);
            }
        });
        renderBackgroundTheme();
        viewModel.getState().observe(getViewLifecycleOwner(), this::renderSmartOtp);
        viewModel.load();
    }

    private void showBackgroundPicker() {
        String[] labels = {
                getString(R.string.background_theme_classic),
                getString(R.string.background_theme_aurora),
                getString(R.string.background_theme_lotus)
        };
        int selected = AppBackgroundManager.selected(requireContext());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_background_theme)
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    AppBackgroundManager.select(requireContext(), which);
                    View appRoot = requireActivity().findViewById(R.id.appRoot);
                    if (appRoot != null) AppBackgroundManager.apply(requireContext(), appRoot);
                    renderBackgroundTheme();
                    Snackbar.make(binding.getRoot(), R.string.background_theme_updated,
                            Snackbar.LENGTH_LONG).show();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void renderBackgroundTheme() {
        int selected = AppBackgroundManager.selected(requireContext());
        binding.backgroundThemeText.setText(getString(R.string.background_theme_current,
                getString(AppBackgroundManager.labelResource(selected))));
    }

    private void saveSmartOtpPin() {
        String pin = textOf(binding.smartOtpPinInput.getText());
        String confirmation = textOf(binding.smartOtpConfirmInput.getText());
        if (!pin.matches("^\\d{6}$")) {
            FeedbackRenderer.warning(binding.smartOtpStatusText, R.string.smart_otp_pin_rule);
            return;
        }
        if (!pin.equals(confirmation)) {
            binding.smartOtpConfirmLayout.setError(getString(R.string.smart_otp_pin_mismatch));
            return;
        }
        binding.smartOtpConfirmLayout.setError(null);
        viewModel.configureSmartOtp(pin);
    }

    private void renderSmartOtp(UiState<SmartOtpStatus> state) {
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.saveSmartOtpButton.setEnabled(!loading);
        binding.smartOtpSwitch.setEnabled(!loading);
        if (state.getStatus() == UiState.Status.ERROR) {
            applyingSmartOtpState = true;
            binding.smartOtpSwitch.setChecked(smartOtpStatus.isEnabled());
            applyingSmartOtpState = false;
            FeedbackRenderer.error(binding.smartOtpStatusText, state.getError().getUserMessage());
        } else if (state.getStatus() == UiState.Status.SUCCESS) {
            smartOtpStatus = state.getData();
            applyingSmartOtpState = true;
            binding.smartOtpSwitch.setChecked(smartOtpStatus.isEnabled());
            applyingSmartOtpState = false;
            if (smartOtpStatus.isEnabled()) {
                FeedbackRenderer.success(binding.smartOtpStatusText, R.string.smart_otp_enabled_status);
            } else if (smartOtpStatus.isConfigured()) {
                FeedbackRenderer.info(binding.smartOtpStatusText, R.string.smart_otp_disabled_status);
            } else {
                FeedbackRenderer.info(binding.smartOtpStatusText, R.string.smart_otp_not_configured);
            }
            binding.smartOtpPinInput.setText("");
            binding.smartOtpConfirmInput.setText("");
        }
    }

    private static String textOf(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
