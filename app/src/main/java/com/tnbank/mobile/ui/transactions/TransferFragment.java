package com.tnbank.mobile.ui.transactions;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentTransferBinding;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.model.Beneficiary;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class TransferFragment extends Fragment {
    private FragmentTransferBinding binding; private TransferViewModel viewModel;
    private List<BankAccount> accounts = new ArrayList<>();
    private File faceFile;
    private final ActivityResultLauncher<String> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> { if (granted) launchCamera(); });
    private final ActivityResultLauncher<Uri> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), success -> {
                if (success && faceFile != null && faceFile.length() > 0) viewModel.uploadFace(faceFile);
                else if (binding != null) showError(getString(R.string.camera_unavailable));
            });
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i, @Nullable ViewGroup c, @Nullable Bundle s) {
        binding=FragmentTransferBinding.inflate(i,c,false); return binding.getRoot(); }
    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        viewModel=new ViewModelProvider(this).get(TransferViewModel.class);
        binding.resolveButton.setOnClickListener(v -> viewModel.resolve(kind(), bank(), text(binding.destinationInput)));
        binding.prepareButton.setOnClickListener(v -> prepare());
        binding.commitButton.setOnClickListener(v -> viewModel.commit(text(binding.otpInput)));
        binding.faceButton.setOnClickListener(v -> requestFace());
        binding.beneficiarySpinner.setOnItemClickListener((p,v,pos,id) -> applyBeneficiary(viewModel.getState().getValue().beneficiaries.get(pos)));
        viewModel.getState().observe(getViewLifecycleOwner(), this::render); viewModel.load();
    }
    private void prepare() {
        if (accounts.isEmpty() || binding.sourceSpinner.getSelectedItemPosition()<0) return;
        long amount; try { amount=Long.parseLong(text(binding.amountInput)); } catch (NumberFormatException e) { showError(getString(R.string.invalid_amount)); return; }
        viewModel.prepare(kind(), accounts.get(binding.sourceSpinner.getSelectedItemPosition()).getId(), bank(),
                text(binding.destinationInput), amount, text(binding.noteInput), binding.saveBeneficiary.isChecked());
    }
    private void render(TransferViewModel.State s) {
        binding.progress.setVisibility(s.loading?View.VISIBLE:View.GONE); showError(s.error);
        if (accounts.size()!=s.accounts.size()) { accounts=s.accounts; List<String> labels=new ArrayList<>();
            for (BankAccount a:accounts) labels.add(mask(a.getAccountNumber())+" • "+NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN")).format(a.getBalanceMinor()));
            binding.sourceSpinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels)); }
        List<String> names=new ArrayList<>(); for(Beneficiary b:s.beneficiaries) names.add(b.toString());
        binding.beneficiarySpinner.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line,names));
        if(s.resolved!=null) { binding.resolvedText.setText(getString(R.string.transfer_resolved,s.resolved.getDisplayName(),mask(s.resolved.getAccountNumber()))); binding.confirmGroup.setVisibility(View.VISIBLE); }
        if(s.otp!=null) { binding.otpGroup.setVisibility(View.VISIBLE); binding.demoOtpText.setText(getString(R.string.otp_demo_code,s.otp.getDemoCode(),s.otp.getExpiresAt()));
            binding.faceGroup.setVisibility(s.transfer!=null && s.transfer.isFaceRequired()?View.VISIBLE:View.GONE);
            binding.commitButton.setEnabled(s.transfer==null || !s.transfer.isFaceRequired() || !s.faceProofId.isEmpty());
            binding.faceStatus.setText(s.faceProofId.isEmpty()?R.string.face_required:R.string.face_uploaded); }
        if(s.transfer!=null && "COMPLETED".equals(s.transfer.getStatus())) { binding.receiptGroup.setVisibility(View.VISIBLE);
            binding.receiptText.setText(getString(R.string.transfer_receipt,s.transfer.getTransactionId(),s.transfer.getStatus(),s.transfer.getDestinationName(),s.transfer.getDestinationMasked(),s.transfer.getAmountMinor(),s.transfer.getCompletedAt()));
            binding.receiptText.announceForAccessibility(binding.receiptText.getText()); }
    }
    private void applyBeneficiary(Beneficiary b) { binding.kindSpinner.setSelection("INTERNAL".equals(b.getKind())?0:1); binding.bankInput.setText(b.getBankCode()); binding.destinationInput.setText(b.getAccountNumber()); }
    private void requestFace() { if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) launchCamera(); else permissionLauncher.launch(Manifest.permission.CAMERA); }
    private void launchCamera() { try { File dir=new File(requireContext().getCacheDir(),"transfer-face"); if(!dir.exists()&&!dir.mkdirs()) throw new IOException();
        faceFile=new File(dir,"face-"+ UUID.randomUUID()+".jpg"); Uri uri= FileProvider.getUriForFile(requireContext(), BuildConfig.APPLICATION_ID+".fileprovider",faceFile); cameraLauncher.launch(uri);
    } catch(IOException error){ showError(getString(R.string.camera_unavailable)); } }
    private void showError(String message) { if (binding == null) return; boolean visible=message!=null&&!message.isEmpty();
        if (visible) FeedbackRenderer.error(binding.errorText, message); else FeedbackRenderer.hide(binding.errorText); }
    private String kind(){ return binding.kindSpinner.getSelectedItemPosition()==0?"INTERNAL":"INTERBANK"; }
    private String bank(){ return "INTERNAL".equals(kind())?"TNBANK":text(binding.bankInput).toUpperCase(Locale.ROOT); }
    private static String text(android.widget.TextView v){ return v.getText().toString().trim(); }
    private static String mask(String value) { if (value.length() <= 4) return value; return "••••" + value.substring(value.length()-4); }
    @Override public void onDestroyView(){ binding=null; super.onDestroyView(); }
}
