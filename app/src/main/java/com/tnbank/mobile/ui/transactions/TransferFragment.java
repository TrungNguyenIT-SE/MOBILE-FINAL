package com.tnbank.mobile.ui.transactions;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentTransferBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class TransferFragment extends Fragment {
    private FragmentTransferBinding binding;
    private TransferViewModel viewModel;
    private List<BankAccount> accounts = new ArrayList<>();
    private final List<BankOption> bankOptions = new ArrayList<>();
    private String accountSignature = "";
    private String selectedBankCode = "TNBANK";
    private boolean applyingBeneficiary;
    private File faceFile;
    private String renderedChallengeId = "";

    private final ActivityResultLauncher<String> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCamera();
            });
    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> {
                if (success && faceFile != null && faceFile.length() > 0) viewModel.uploadFace(faceFile);
                else if (binding != null) showError(getString(R.string.camera_unavailable));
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
        binding.resolveButton.setOnClickListener(ignored -> resolveRecipient());
        binding.prepareButton.setOnClickListener(ignored -> prepare());
        binding.commitButton.setOnClickListener(ignored -> confirmVerification());
        binding.faceButton.setOnClickListener(ignored -> requestFace());
        binding.beneficiarySpinner.setOnItemClickListener((parent, item, position, id) -> {
            TransferViewModel.State current = viewModel.getState().getValue();
            if (current != null && position < current.beneficiaries.size()) {
                applyBeneficiary(current.beneficiaries.get(position));
            }
        });
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void setupRecipientInputs() {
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
                selectedBankCode = bankOptions.get(position).code;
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
            bankOptions.add(new BankOption("TNBANK", getString(R.string.bank_tnbank)));
        } else {
            bankOptions.add(new BankOption("VCB", getString(R.string.bank_vcb)));
            bankOptions.add(new BankOption("BIDV", getString(R.string.bank_bidv)));
            bankOptions.add(new BankOption("ACB", getString(R.string.bank_acb)));
        }
        List<String> labels = new ArrayList<>();
        for (BankOption option : bankOptions) labels.add(option.label);
        binding.bankInput.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, labels));
        selectedBankCode = bankOptions.get(0).code;
        binding.bankInput.setText(bankOptions.get(0).label, false);
        binding.bankInput.setEnabled(bankOptions.size() > 1);
    }

    private void selectBank(String bankCode) {
        for (BankOption option : bankOptions) {
            if (option.code.equals(bankCode)) {
                selectedBankCode = option.code;
                binding.bankInput.setText(option.label, false);
                return;
            }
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
        binding.resolvedText.setVisibility(View.GONE);
        binding.amountCard.setVisibility(View.GONE);
        binding.confirmGroup.setVisibility(View.GONE);
        binding.otpGroup.setVisibility(View.GONE);
        binding.receiptGroup.setVisibility(View.GONE);
        viewModel.clearResolution();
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
            viewModel.commit(code);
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
        List<String> beneficiaries = new ArrayList<>();
        for (Beneficiary item : state.beneficiaries) beneficiaries.add(item.toString());
        binding.beneficiarySpinner.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, beneficiaries));

        boolean verified = matchesCurrentRecipient(state.resolved);
        binding.resolvedText.setVisibility(verified ? View.VISIBLE : View.GONE);
        binding.amountCard.setVisibility(verified ? View.VISIBLE : View.GONE);
        binding.confirmGroup.setVisibility(verified && state.transfer == null ? View.VISIBLE : View.GONE);
        if (verified) {
            binding.resolvedText.setText(getString(R.string.transfer_resolved,
                    state.resolved.getDisplayName(), mask(state.resolved.getAccountNumber())));
        }

        boolean awaitingSmartOtp = state.transfer != null && !"COMPLETED".equals(state.transfer.getStatus());
        binding.otpGroup.setVisibility(awaitingSmartOtp ? View.VISIBLE : View.GONE);
        if (awaitingSmartOtp) {
            boolean smartMode = "SMART_OTP".equals(state.transfer.getVerificationMode());
            if (smartMode && state.otp == null) {
                binding.demoOtpText.setText(R.string.smart_otp_enter_pin_notice);
                binding.otpInputLayout.setHint(R.string.smart_otp_pin_hint);
                binding.commitButton.setText(R.string.generate_smart_otp);
            } else if (smartMode) {
                binding.demoOtpText.setText(getString(R.string.smart_otp_generated_code,
                        state.otp.getDemoCode(), state.otp.getExpiresAt()));
                binding.otpInputLayout.setHint(R.string.smart_otp_code_hint);
                binding.commitButton.setText(R.string.commit_transfer);
                if (!state.otp.getChallengeId().equals(renderedChallengeId)) {
                    renderedChallengeId = state.otp.getChallengeId();
                    binding.otpInput.setText(state.otp.getDemoCode());
                }
            } else {
                binding.demoOtpText.setText(getString(R.string.sms_otp_demo_code,
                        state.otp.getDemoCode(), state.otp.getExpiresAt()));
                binding.otpInputLayout.setHint(R.string.sms_otp_hint);
                binding.commitButton.setText(R.string.commit_transfer);
            }
            binding.faceGroup.setVisibility(state.transfer != null && state.transfer.isFaceRequired()
                    ? View.VISIBLE : View.GONE);
            binding.commitButton.setEnabled(!state.transfer.isFaceRequired()
                    || !state.faceProofId.isEmpty());
            binding.faceStatus.setText(state.faceProofId.isEmpty()
                    ? R.string.face_required : R.string.face_uploaded);
        }
        boolean completed = state.transfer != null && "COMPLETED".equals(state.transfer.getStatus());
        binding.receiptGroup.setVisibility(completed ? View.VISIBLE : View.GONE);
        if (completed) {
            binding.receiptText.setText(getString(R.string.transfer_receipt,
                    state.transfer.getTransactionId(), state.transfer.getStatus(),
                    state.transfer.getDestinationName(), state.transfer.getDestinationMasked(),
                    state.transfer.getAmountMinor(), state.transfer.getCompletedAt()));
            binding.receiptText.announceForAccessibility(binding.receiptText.getText());
        }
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
        configureBankOptions();
        selectBank(beneficiary.getBankCode());
        binding.destinationInput.setText(beneficiary.getAccountNumber());
        applyingBeneficiary = false;
        invalidateRecipient();
    }

    private void requestFace() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) launchCamera();
        else permissionLauncher.launch(Manifest.permission.CAMERA);
    }

    private void launchCamera() {
        try {
            File directory = new File(requireContext().getCacheDir(), "transfer-face");
            if (!directory.exists() && !directory.mkdirs()) throw new IOException();
            faceFile = new File(directory, "face-" + UUID.randomUUID() + ".jpg");
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    BuildConfig.APPLICATION_ID + ".fileprovider", faceFile);
            cameraLauncher.launch(uri);
        } catch (IOException error) {
            showError(getString(R.string.camera_unavailable));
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

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private static final class BankOption {
        final String code;
        final String label;

        BankOption(String code, String label) {
            this.code = code;
            this.label = label;
        }
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
        @Override public void onTextChanged(CharSequence value, int start, int before, int count) { }
    }
}
