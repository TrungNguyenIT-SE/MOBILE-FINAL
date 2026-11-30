package com.tnbank.mobile.ui.security;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentSecurityBinding;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.OtpChallenge;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class SecurityFragment extends Fragment {
    private FragmentSecurityBinding binding;
    private SecurityViewModel viewModel;
    private File capturedFile;
    private String challengeId = "";

    private final ActivityResultLauncher<String> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCamera();
                else if (binding != null) FeedbackRenderer.error(
                        binding.kycStatusText, R.string.camera_permission_denied);
            });

    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> {
                if (binding == null) return;
                if (success && capturedFile != null && capturedFile.length() > 0) {
                    binding.selfiePreview.setImageURI(null);
                    binding.selfiePreview.setImageURI(Uri.fromFile(capturedFile));
                    binding.selfiePreview.setVisibility(View.VISIBLE);
                    binding.submitButton.setEnabled(true);
                    binding.captureButton.setText(R.string.retake_selfie);
                } else {
                    capturedFile = null;
                    FeedbackRenderer.error(binding.kycStatusText, R.string.camera_unavailable);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentSecurityBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(SecurityViewModel.class);
        binding.captureButton.setOnClickListener(ignored -> requestCapture());
        binding.submitButton.setOnClickListener(ignored -> submitKyc());
        binding.biometricButton.setOnClickListener(ignored -> authenticateBiometric());
        binding.createOtpButton.setOnClickListener(ignored -> viewModel.createOtp());
        binding.verifyOtpButton.setOnClickListener(ignored -> verifyOtp());
        binding.backButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this).popBackStack());
        observeState();
        viewModel.loadKyc();
    }

    private void requestCapture() {
        if (!binding.consentCheckbox.isChecked()) {
            FeedbackRenderer.warning(binding.kycStatusText, R.string.consent_required);
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File directory = new File(requireContext().getCacheDir(), "kyc");
            if (!directory.exists() && !directory.mkdirs()) throw new IOException("Cannot create cache directory");
            capturedFile = new File(directory, "selfie-" + UUID.randomUUID() + ".jpg");
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    BuildConfig.APPLICATION_ID + ".fileprovider", capturedFile);
            cameraLauncher.launch(uri);
        } catch (IOException error) {
            FeedbackRenderer.error(binding.kycStatusText, R.string.camera_unavailable);
        }
    }

    private void submitKyc() {
        if (!binding.consentCheckbox.isChecked()) {
            FeedbackRenderer.warning(binding.kycStatusText, R.string.consent_required);
        } else if (capturedFile == null || !capturedFile.exists() || capturedFile.length() == 0) {
            FeedbackRenderer.warning(binding.kycStatusText, R.string.image_required);
        } else {
            viewModel.submitKyc(capturedFile);
        }
    }

    private void authenticateBiometric() {
        int authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        if (BiometricManager.from(requireContext()).canAuthenticate(authenticators)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            FeedbackRenderer.warning(binding.biometricStatusText, R.string.biometric_unavailable);
            return;
        }
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(requireContext()),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            @NonNull BiometricPrompt.AuthenticationResult result) {
                        FeedbackRenderer.success(binding.biometricStatusText, R.string.biometric_success);
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence message) {
                        FeedbackRenderer.error(binding.biometricStatusText, message);
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.biometric_prompt_title))
                .setSubtitle(getString(R.string.biometric_prompt_subtitle))
                .setAllowedAuthenticators(authenticators)
                .build();
        prompt.authenticate(info);
    }

    private void verifyOtp() {
        String code = textOf(binding.otpInput.getText());
        if (challengeId.isEmpty() || !code.matches("^\\d{6}$")) {
            FeedbackRenderer.warning(binding.otpStatusText, R.string.otp_hint);
            return;
        }
        viewModel.verifyOtp(challengeId, code);
    }

    private void observeState() {
        viewModel.getKycState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.captureButton.setEnabled(!loading);
            binding.submitButton.setEnabled(!loading && capturedFile != null);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.kycStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                renderKyc(state.getData());
            }
        });
        viewModel.getOtpState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.createOtpButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.otpStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                OtpChallenge challenge = state.getData();
                challengeId = challenge.getChallengeId();
                binding.verifyOtpButton.setEnabled(true);
                FeedbackRenderer.info(binding.otpStatusText, R.string.otp_created);
                if (!challenge.getDemoCode().isEmpty()) {
                    binding.otpDemoText.setText(getString(R.string.otp_demo_code,
                            challenge.getDemoCode(), challenge.getExpiresAt()));
                    binding.otpDemoText.setVisibility(View.VISIBLE);
                }
            }
        });
        viewModel.getVerificationState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.verifyOtpButton.setEnabled(!loading && !challengeId.isEmpty());
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.otpStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.success(binding.otpStatusText, R.string.otp_verified);
                binding.verifyOtpButton.setEnabled(false);
                binding.otpInput.setText("");
            }
        });
    }

    private void renderKyc(KycSubmission submission) {
        String status = getString(KycStatusText.resourceFor(submission.getStatus()));
        FeedbackRenderer.info(binding.kycStatusText, submission.getSubmittedAt().isEmpty()
                ? getString(R.string.ekyc_status_only, status)
                : getString(R.string.ekyc_status_detail, status, submission.getSubmittedAt()));
        boolean active = "SUBMITTED".equals(submission.getStatus())
                || "APPROVED".equals(submission.getStatus());
        binding.captureButton.setEnabled(!active);
        binding.consentCheckbox.setEnabled(!active);
        if (!submission.getRejectionReason().isEmpty()) {
            FeedbackRenderer.error(binding.rejectionText, getString(R.string.ekyc_rejection_reason,
                    submission.getRejectionReason()));
        } else {
            FeedbackRenderer.hide(binding.rejectionText);
        }
        if (!submission.getId().isEmpty()) {
            capturedFile = null;
            binding.submitButton.setEnabled(false);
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
