package com.tnbank.mobile.ui.transactions;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.transition.AutoTransition;
import android.transition.TransitionManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.tnbank.mobile.R;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.core.security.BiometricKeyManager;
import com.tnbank.mobile.databinding.FragmentTransferBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.BiometricChallenge;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.security.FaceLivenessDialogFragment;

import java.security.Signature;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TransferFragment extends Fragment {
    private FragmentTransferBinding binding;
    private TransferViewModel viewModel;
    private List<BankAccount> accounts = new ArrayList<>();
    private final List<BankOption> bankOptions = new ArrayList<>();
    private String accountSignature = "";
    private String selectedBankCode = "TNBANK";
    private boolean applyingBeneficiary;
    private final BiometricKeyManager biometricKeys = new BiometricKeyManager();
    private float[] liveFaceEmbedding;
    private String renderedChallengeId = "";
    private int uiStep = 1;
    private int renderedStep;
    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) showFaceLiveness();
                else if (binding != null) showError(getString(R.string.camera_permission_denied));
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentTransferBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel = new ViewModelProvider(this).get(TransferViewModel.class);
        setupRecipientInputs();
        loadDefaultTransferNote();
        binding.resolveButton.setOnClickListener(ignored -> resolveRecipient());
        binding.prepareButton.setOnClickListener(ignored -> prepare());
        binding.backToRecipientButton.setOnClickListener(ignored -> showRecipientStep());
        binding.commitButton.setOnClickListener(ignored -> confirmVerification());
        binding.finishTransferButton.setOnClickListener(ignored ->
                RootNavigator.navigateRoot(this, R.id.customerDashboardFragment));
        getParentFragmentManager().setFragmentResultListener(
                FaceLivenessDialogFragment.RESULT_KEY, getViewLifecycleOwner(),
                (key, result) -> {
                    if (result.getBoolean(FaceLivenessDialogFragment.RESULT_PASSED, false)) {
                        liveFaceEmbedding = result.getFloatArray(
                                FaceLivenessDialogFragment.RESULT_EMBEDDING);
                        TransferViewModel.State current = viewModel.getState().getValue();
                        if (current != null && current.transfer != null
                                && current.transfer.isFaceRequired()
                                && !current.otpProofId.isEmpty()) {
                            requestStrongBiometric();
                        }
                    }
                });
        binding.faceButton.setOnClickListener(ignored -> requestFaceLiveness());
        binding.beneficiarySpinner.setOnItemClickListener((parent, item, position, id) -> {
            Object selected = parent.getItemAtPosition(position);
            if (selected instanceof Beneficiary) applyBeneficiary((Beneficiary) selected);
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void loadDefaultTransferNote() {
        AppContainer.getCustomerRepository().loadProfile(new ResultCallback<CustomerProfile>() {
            @Override public void onSuccess(@NonNull CustomerProfile profile) {
                if (binding == null || !text(binding.noteInput).isEmpty()) return;
                binding.noteInput.setText(getString(R.string.transfer_default_note,
                        profile.getFullName().trim()));
                binding.noteInput.setSelection(binding.noteInput.length());
            }

            @Override public void onError(@NonNull AppError error) {
                // The note remains optional if profile loading is temporarily unavailable.
            }
        });
    }

    private void setupRecipientInputs() {
        binding.beneficiarySpinner.setThreshold(0);
        binding.beneficiarySpinner.setOnClickListener(ignored ->
                binding.beneficiarySpinner.showDropDown());
        binding.kindSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                configureBankOptions();
                if (!applyingBeneficiary) invalidateRecipient();
            }

            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        binding.bankInput.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < bankOptions.size()) {
                BankOption selected = bankOptions.get(position);
                selectedBankCode = selected.code;
                renderSelectedBankLogo(selected);
                if (!applyingBeneficiary) invalidateRecipient();
            }
        });
        binding.destinationInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable value) {
                if (!applyingBeneficiary) invalidateRecipient();
            }
        });
        configureBankOptions();
    }

    private void configureBankOptions() {
        bankOptions.clear();
        if ("INTERNAL".equals(kind())) {
            bankOptions.add(bank("TNBANK", R.string.bank_tnbank, 0xFF063B5C));
        } else {
            bankOptions.add(bank("VCB", R.string.bank_vcb, 0xFF007A4D));
            bankOptions.add(bank("BIDV", R.string.bank_bidv, 0xFF00529B));
            bankOptions.add(bank("ACB", R.string.bank_acb, 0xFF005BAA));
            bankOptions.add(bank("CTG", R.string.bank_ctg, 0xFF005A9C));
            bankOptions.add(bank("MB", R.string.bank_mb, 0xFF0B2F82));
            bankOptions.add(bank("TCB", R.string.bank_tcb, 0xFFD71920));
            bankOptions.add(bank("VPB", R.string.bank_vpb, 0xFF008A45));
            bankOptions.add(bank("TPB", R.string.bank_tpb, 0xFF5F259F));
            bankOptions.add(bank("STB", R.string.bank_stb, 0xFF005BAC));
            bankOptions.add(bank("HDB", R.string.bank_hdb, 0xFFE31E24));
            bankOptions.add(bank("VIB", R.string.bank_vib, 0xFF0052A4));
            bankOptions.add(bank("SHB", R.string.bank_shb, 0xFFE87024));
            bankOptions.add(bank("MSB", R.string.bank_msb, 0xFFE30613));
            bankOptions.add(bank("OCB", R.string.bank_ocb, 0xFF008A5A));
            bankOptions.add(bank("SEAB", R.string.bank_seab, 0xFFD71920));
        }
        binding.bankInput.setAdapter(new BankOptionAdapter());
        selectedBankCode = bankOptions.get(0).code;
        binding.bankInput.setText(bankOptions.get(0).label, false);
        binding.bankInput.setEnabled(bankOptions.size() > 1);
        renderSelectedBankLogo(bankOptions.get(0));
    }

    private void selectBank(String bankCode) {
        for (BankOption option : bankOptions) {
            if (option.code.equals(bankCode)) {
                selectedBankCode = option.code;
                binding.bankInput.setText(option.label, false);
                renderSelectedBankLogo(option);
                return;
            }
        }
    }

    private BankOption bank(String code, int labelResource, int color) {
        String demoAccount;
        switch (code) {
            case "VCB": demoAccount = "001234567890"; break;
            case "BIDV": demoAccount = "9876543210"; break;
            case "ACB": demoAccount = "123456789"; break;
            case "CTG": demoAccount = "102030405060"; break;
            case "MB": demoAccount = "999888777666"; break;
            case "TCB": demoAccount = "190345678901"; break;
            case "VPB": demoAccount = "6868686868"; break;
            case "TPB": demoAccount = "12345678901"; break;
            case "STB": demoAccount = "020304050607"; break;
            case "HDB": demoAccount = "112233445566"; break;
            case "VIB": demoAccount = "998877665544"; break;
            case "SHB": demoAccount = "556677889900"; break;
            case "MSB": demoAccount = "123450987654"; break;
            case "OCB": demoAccount = "246813579024"; break;
            case "SEAB": demoAccount = "135792468013"; break;
            default: demoAccount = "";
        }
        return new BankOption(code, getString(labelResource), color, demoAccount);
    }

    private void renderSelectedBankLogo(BankOption option) {
        binding.bankLayout.setStartIconDrawable(new BankLogoDrawable(option.code, option.color));
        binding.bankLayout.setStartIconTintList(null);
        binding.destinationLayout.setHelperText(null);
        String currentNumber = text(binding.destinationInput);
        if (!option.demoAccount.isEmpty()) {
            if (!option.demoAccount.equals(currentNumber)) {
                binding.destinationInput.setText(option.demoAccount);
                binding.destinationInput.setSelection(option.demoAccount.length());
            }
        } else if (!currentNumber.isEmpty() && "TNBANK".equals(option.code)) {
            binding.destinationInput.setText("");
        }
    }

    private void resolveRecipient() {
        String number = text(binding.destinationInput);
        if (selectedBankCode.isEmpty() || !number.matches("^\\d{6,20}$")) {
            showError(getString(R.string.recipient_input_required));
            return;
        }
        viewModel.resolve(kind(), selectedBankCode, number);
    }

    private void invalidateRecipient() {
        if (binding == null || viewModel == null) return;
        uiStep = 1;
        renderedStep = 0;
        viewModel.clearResolution();
        renderStep(viewModel.getState().getValue());
    }

    private void showRecipientStep() {
        uiStep = 1;
        renderStep(viewModel.getState().getValue());
    }

    private void prepare() {
        TransferViewModel.State state = viewModel.getState().getValue();
        if (accounts.isEmpty() || binding.sourceSpinner.getSelectedItemPosition() < 0) return;
        if (state == null || !matchesCurrentRecipient(state.resolved)) {
            showError(getString(R.string.recipient_check_required));
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(text(binding.amountInput));
        } catch (NumberFormatException error) {
            showError(getString(R.string.invalid_amount));
            return;
        }
        viewModel.prepare(kind(), accounts.get(binding.sourceSpinner.getSelectedItemPosition()).getId(),
                selectedBankCode, text(binding.destinationInput), amount, text(binding.noteInput),
                binding.saveBeneficiary.isChecked());
    }

    private void confirmVerification() {
        TransferViewModel.State state = viewModel.getState().getValue();
        if (state == null || state.transfer == null) return;
        String code = text(binding.otpInput);
        if ("SMART_OTP".equals(state.transfer.getVerificationMode()) && state.otp == null) {
            if (!code.matches("^\\d{6}$")) {
                showError(getString(R.string.smart_otp_pin_rule));
                return;
            }
            viewModel.createSmartOtp(code);
        } else {
            if (!code.matches("^\\d{6}$")) {
                showError(getString(R.string.otp_hint));
                return;
            }
            if (state.transfer.isFaceRequired()) {
                viewModel.verifyOtpForFace(code);
            } else {
                viewModel.commit(code);
            }
        }
    }

    private void render(TransferViewModel.State state) {
        binding.progress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
        binding.resolveButton.setEnabled(!state.loading);
        binding.prepareButton.setEnabled(!state.loading);
        showError(state.error);
        StringBuilder signature = new StringBuilder();
        for (BankAccount account : state.accounts) {
            signature.append(account.getId()).append(':').append(account.getBalanceMinor()).append(';');
        }
        if (!accountSignature.equals(signature.toString())) {
            int selected = binding.sourceSpinner.getSelectedItemPosition();
            accounts = state.accounts;
            accountSignature = signature.toString();
            List<String> labels = new ArrayList<>();
            NumberFormat currency = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN"));
            for (BankAccount account : accounts) {
                labels.add(mask(account.getAccountNumber()) + " • "
                        + currency.format(account.getBalanceMinor()));
            }
            binding.sourceSpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_spinner_dropdown_item, labels));
            if (!labels.isEmpty()) binding.sourceSpinner.setSelection(
                    Math.min(Math.max(0, selected), labels.size() - 1));
        }
        binding.beneficiarySpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, state.beneficiaries));

        boolean verified = matchesCurrentRecipient(state.resolved);
        if (state.transfer != null && "COMPLETED".equals(state.transfer.getStatus())) uiStep = 5;
        else if (state.transfer != null && state.transfer.isFaceRequired()
                && !state.otpProofId.isEmpty()) uiStep = 4;
        else if (state.transfer != null) uiStep = 3;
        else if (verified && uiStep == 1) uiStep = 2;
        if (verified) {
            String masked = mask(state.resolved.getAccountNumber());
            binding.resolvedText.setText(getString(R.string.transfer_resolved,
                    state.resolved.getDisplayName(), masked));
            renderRecipientSummary(state.resolved);
        }

        boolean awaitingOtp = uiStep == 3 && state.transfer != null;
        if (awaitingOtp) {
            binding.authTransferSummary.setText(getString(R.string.transfer_auth_summary,
                    state.transfer.getDestinationName(),
                    state.transfer.getDestinationBankCode() + " • " + state.transfer.getDestinationMasked(),
                    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                            .format(state.transfer.getAmountMinor()), state.transfer.getNote()));
            boolean smartMode = "SMART_OTP".equals(state.transfer.getVerificationMode());
            if (smartMode && state.otp == null) {
                binding.demoOtpText.setText(R.string.smart_otp_enter_pin_notice);
                binding.otpTitleText.setText(R.string.smart_otp_pin_hint);
                binding.commitButton.setText(R.string.generate_smart_otp);
            } else if (smartMode) {
                binding.demoOtpText.setText(getString(R.string.smart_otp_generated_code,
                        state.otp.getDemoCode(), state.otp.getExpiresAt()));
                binding.otpTitleText.setText(R.string.smart_otp_code_hint);
                binding.commitButton.setText(state.transfer.isFaceRequired()
                        ? R.string.verify_otp_continue_face : R.string.commit_transfer);
                if (!state.otp.getChallengeId().equals(renderedChallengeId)) {
                    renderedChallengeId = state.otp.getChallengeId();
                    binding.otpInput.setText(state.otp.getDemoCode());
                }
            } else {
                binding.demoOtpText.setText(getString(R.string.sms_otp_demo_code,
                        state.otp.getDemoCode(), state.otp.getExpiresAt()));
                binding.otpTitleText.setText(R.string.sms_otp_hint);
                binding.commitButton.setText(state.transfer.isFaceRequired()
                        ? R.string.verify_otp_continue_face : R.string.commit_transfer);
            }
            binding.commitButton.setEnabled(!state.loading);
        }
        boolean awaitingFace = uiStep == 4 && state.transfer != null
                && state.transfer.isFaceRequired();
        if (awaitingFace) {
            binding.faceTransferSummary.setText(getString(R.string.transfer_auth_summary,
                    state.transfer.getDestinationName(),
                    state.transfer.getDestinationBankCode() + " • "
                            + state.transfer.getDestinationMasked(),
                    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                            .format(state.transfer.getAmountMinor()), state.transfer.getNote()));
            binding.faceStatus.setText(state.faceProofId.isEmpty()
                    ? R.string.face_after_otp_ready : R.string.face_uploaded);
            binding.faceButton.setEnabled(!state.loading && state.faceProofId.isEmpty());
        }
        boolean completed = uiStep == 5 && state.transfer != null;
        if (completed) {
            String amount = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                    .format(state.transfer.getAmountMinor()) + " VND";
            binding.successAmountText.setText(amount);
            binding.successRecipientText.setText(getString(R.string.transfer_success_recipient,
                    state.transfer.getDestinationName(), state.transfer.getDestinationBankCode(),
                    state.transfer.getDestinationMasked()));
            binding.receiptText.setText(getString(R.string.transfer_success_meta,
                    state.transfer.getTransactionId(), state.transfer.getCompletedAt(),
                    state.transfer.getNote()));
            binding.receiptText.announceForAccessibility(binding.receiptText.getText());
        }
        renderStep(state);
    }

    private void renderRecipientSummary(Beneficiary beneficiary) {
        BankOption option = null;
        for (BankOption item : bankOptions) {
            if (item.code.equals(beneficiary.getBankCode())) { option = item; break; }
        }
        int color = option == null ? 0xFF063B5C : option.color;
        String label = option == null ? beneficiary.getBankCode() : option.label;
        GradientDrawable badge = new GradientDrawable();
        badge.setColor(color);
        badge.setCornerRadius(dp(16));
        binding.recipientBankBadge.setBackground(badge);
        binding.recipientBankBadge.setText(beneficiary.getBankCode());
        binding.recipientNameText.setText(beneficiary.getDisplayName());
        binding.recipientAccountText.setText(getString(R.string.recipient_account_display,
                beneficiary.getAccountNumber()));
        binding.recipientBankText.setText(label);
    }

    private void renderStep(@Nullable TransferViewModel.State state) {
        if (binding == null) return;
        if (renderedStep != uiStep) {
            TransitionManager.beginDelayedTransition(binding.getRoot(),
                    new AutoTransition().setDuration(220));
            renderedStep = uiStep;
        }
        binding.recipientCard.setVisibility(uiStep == 1 ? View.VISIBLE : View.GONE);
        binding.resolvedText.setVisibility(View.GONE);
        binding.amountCard.setVisibility(uiStep == 2 ? View.VISIBLE : View.GONE);
        binding.confirmGroup.setVisibility(uiStep == 2 ? View.VISIBLE : View.GONE);
        binding.otpGroup.setVisibility(uiStep == 3 ? View.VISIBLE : View.GONE);
        binding.faceGroup.setVisibility(uiStep == 4 ? View.VISIBLE : View.GONE);
        binding.receiptGroup.setVisibility(uiStep == 5 ? View.VISIBLE : View.GONE);
        updateStepLabel(binding.stepRecipientText, 1);
        updateStepLabel(binding.stepAmountText, 2);
        updateStepLabel(binding.stepAuthText, 3);
        updateStepLabel(binding.stepFaceText, 4);
        updateStepLabel(binding.stepResultText, 5);
        binding.getRoot().post(() -> binding.getRoot().smoothScrollTo(0, 0));
    }

    private void updateStepLabel(TextView label, int step) {
        boolean reached = step <= uiStep;
        label.setTextColor(ContextCompat.getColor(requireContext(),
                reached ? R.color.white : R.color.tnbank_on_hero_secondary));
        label.setAlpha(reached ? 1f : 0.68f);
        label.setTypeface(label.getTypeface(), step == uiStep
                ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private boolean matchesCurrentRecipient(@Nullable Beneficiary beneficiary) {
        return beneficiary != null
                && kind().equals(beneficiary.getKind())
                && selectedBankCode.equals(beneficiary.getBankCode())
                && text(binding.destinationInput).equals(beneficiary.getAccountNumber());
    }

    private void applyBeneficiary(Beneficiary beneficiary) {
        applyingBeneficiary = true;
        binding.kindSpinner.setSelection("INTERNAL".equals(beneficiary.getKind()) ? 0 : 1);
        binding.kindSpinner.post(() -> {
            if (binding == null) return;
            configureBankOptions();
            selectBank(beneficiary.getBankCode());
            binding.destinationInput.setText(beneficiary.getAccountNumber());
            binding.beneficiarySpinner.setText(beneficiary.toString(), false);
            applyingBeneficiary = false;
            uiStep = 1;
            renderedStep = 0;
            viewModel.resolve(beneficiary.getKind(), beneficiary.getBankCode(),
                    beneficiary.getAccountNumber());
        });
    }

    private void requestFaceLiveness() {
        TransferViewModel.State state = viewModel.getState().getValue();
        if (state == null || state.transfer == null || !state.transfer.isFaceRequired()
                || state.otpProofId.isEmpty()) {
            showError(getString(R.string.verify_otp_before_face));
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            showFaceLiveness();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void showFaceLiveness() {
        if (getParentFragmentManager().findFragmentByTag("face-liveness") != null) return;
        new FaceLivenessDialogFragment().show(getParentFragmentManager(), "face-liveness");
    }

    private void requestStrongBiometric() {
        if (liveFaceEmbedding == null || liveFaceEmbedding.length != 128) {
            showError(getString(R.string.face_liveness_template_error));
            return;
        }
        int authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG;
        if (BiometricManager.from(requireContext()).canAuthenticate(authenticators)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            showError(getString(R.string.biometric_strong_unavailable));
            return;
        }
        try {
            BiometricKeyManager.Credential credential = biometricKeys.ensureCredential();
            viewModel.beginBiometric(credential.getKeyId(), credential.getPublicKey(),
                    liveFaceEmbedding,
                    new ResultCallback<BiometricChallenge>() {
                @Override public void onSuccess(BiometricChallenge challenge) {
                    if (isAdded() && binding != null) {
                        showBiometricPrompt(credential, challenge);
                    }
                }
                @Override public void onError(AppError ignored) {
                    // ViewModel already renders the server error in the form.
                }
            });
        } catch (Exception error) {
            showError(getString(R.string.biometric_key_error));
        }
    }

    private void showBiometricPrompt(BiometricKeyManager.Credential credential,
                                     BiometricChallenge challenge) {
        try {
            Signature signature = biometricKeys.createSignature();
            BiometricPrompt prompt = new BiometricPrompt(this,
                    ContextCompat.getMainExecutor(requireContext()),
                    new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(
                        @NonNull BiometricPrompt.AuthenticationResult result) {
                    try {
                        BiometricPrompt.CryptoObject crypto = result.getCryptoObject();
                        if (crypto == null || crypto.getSignature() == null) {
                            throw new IllegalStateException("Missing authenticated signature");
                        }
                        String signed = biometricKeys.sign(crypto.getSignature(),
                                challenge.getMessage());
                        viewModel.verifyBiometric(challenge.getChallengeId(),
                                credential.getKeyId(), signed);
                    } catch (Exception error) {
                        showError(getString(R.string.biometric_signature_error));
                    }
                }

                @Override public void onAuthenticationError(int errorCode,
                                                              @NonNull CharSequence message) {
                    if (binding != null) showError(message.toString());
                }

                @Override public void onAuthenticationFailed() {
                    if (binding != null) showError(getString(R.string.biometric_not_recognized));
                }
            });
            BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                    .setTitle(getString(R.string.biometric_transfer_title))
                    .setSubtitle(getString(R.string.biometric_transfer_subtitle))
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText(getString(R.string.cancel_action))
                    .setConfirmationRequired(true)
                    .build();
            prompt.authenticate(info, new BiometricPrompt.CryptoObject(signature));
        } catch (Exception error) {
            showError(getString(R.string.biometric_key_error));
        }
    }

    private void showError(String message) {
        if (binding == null) return;
        if (message != null && !message.isEmpty()) FeedbackRenderer.error(binding.errorText, message);
        else FeedbackRenderer.hide(binding.errorText);
    }

    private String kind() {
        return binding.kindSpinner.getSelectedItemPosition() == 0 ? "INTERNAL" : "INTERBANK";
    }

    private static String text(android.widget.TextView view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }

    private static String mask(String value) {
        if (value.length() <= 4) return value;
        return "••••" + value.substring(value.length() - 4);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private static final class BankOption {
        final String code;
        final String label;
        final int color;
        final String demoAccount;

        BankOption(String code, String label, int color, String demoAccount) {
            this.code = code;
            this.label = label;
            this.color = color;
            this.demoAccount = demoAccount;
        }

        @NonNull @Override public String toString() { return label; }
    }

    private final class BankOptionAdapter extends ArrayAdapter<BankOption> {
        BankOptionAdapter() { super(requireContext(), 0, bankOptions); }

        @NonNull @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            return bankRow(getItem(position));
        }

        @Override
        public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            return bankRow(getItem(position));
        }

        private View bankRow(@Nullable BankOption option) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.setMinimumHeight(dp(56));
            if (option == null) return row;
            TextView logo = new TextView(requireContext());
            logo.setGravity(Gravity.CENTER);
            logo.setText(option.code);
            logo.setTextColor(0xFFFFFFFF);
            logo.setTextSize(option.code.length() > 3 ? 9 : 11);
            logo.setTypeface(logo.getTypeface(), android.graphics.Typeface.BOLD);
            GradientDrawable background = new GradientDrawable();
            background.setColor(option.color);
            background.setCornerRadius(dp(12));
            logo.setBackground(background);
            row.addView(logo, new LinearLayout.LayoutParams(dp(42), dp(42)));
            TextView name = new TextView(requireContext());
            name.setText(option.label);
            name.setTextColor(ContextCompat.getColor(requireContext(), R.color.tnbank_text));
            name.setTextSize(15);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            params.setMarginStart(dp(12));
            row.addView(name, params);
            return row;
        }
    }

    private final class BankLogoDrawable extends Drawable {
        private final String code;
        private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BankLogoDrawable(String code, int color) {
            this.code = code;
            background.setColor(color);
            textPaint.setColor(0xFFFFFFFF);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        }

        @Override public void draw(@NonNull Canvas canvas) {
            float width = getBounds().width();
            float height = getBounds().height();
            canvas.drawRoundRect(0, 0, width, height, height * 0.28f, height * 0.28f, background);
            textPaint.setTextSize(height * (code.length() > 3 ? 0.25f : 0.31f));
            Paint.FontMetrics metrics = textPaint.getFontMetrics();
            float baseline = height / 2f - (metrics.ascent + metrics.descent) / 2f;
            canvas.drawText(code, width / 2f, baseline, textPaint);
        }

        @Override public void setAlpha(int alpha) {
            background.setAlpha(alpha); textPaint.setAlpha(alpha); invalidateSelf();
        }

        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) {
            background.setColorFilter(colorFilter); textPaint.setColorFilter(colorFilter); invalidateSelf();
        }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return dp(36); }
        @Override public int getIntrinsicHeight() { return dp(36); }
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence value, int start, int before, int count) { }
    }
}
