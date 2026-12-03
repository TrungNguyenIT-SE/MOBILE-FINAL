package com.tnbank.mobile.ui.officer;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.tnbank.mobile.R;
import com.tnbank.mobile.BuildConfig;
import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.core.security.CccdImageValidator;
import com.tnbank.mobile.databinding.FragmentOfficerDashboardBinding;
import com.tnbank.mobile.domain.customer.CustomerInputRules;
import com.tnbank.mobile.domain.model.BankAccount;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.CustomerOverview;
import com.tnbank.mobile.domain.model.CustomerProfile;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.domain.model.UserStatus;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.AddressSelectionController;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.security.FaceLivenessDialogFragment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class OfficerDashboardFragment extends Fragment {
    private static final String STATE_ACTIVE_SECTION = "officer_active_section";
    private static final String SECTION_NONE = "NONE";
    private static final String SECTION_CREATE = "CREATE";
    private static final String SECTION_SEARCH = "SEARCH";
    private static final String SCREEN_DASHBOARD = "DASHBOARD";
    private static final String STATE_KYC_ID = "officer_kyc_enrollment_id";
    private static final String STATE_CCCD_FRONT = "officer_cccd_front";
    private static final String STATE_CCCD_BACK = "officer_cccd_back";
    private static final String STATE_CCCD_FRONT_VALID = "officer_cccd_front_valid";
    private static final String STATE_CCCD_BACK_VALID = "officer_cccd_back_valid";
    private static final String STATE_FACE_EMBEDDING = "officer_face_embedding";
    private FragmentOfficerDashboardBinding binding;
    private OfficerDashboardViewModel viewModel;
    private CustomerOverview selectedCustomer;
    private AddressSelectionController createAddressController;
    private AddressSelectionController editAddressController;
    private String activeSection = SECTION_NONE;
    private String screenMode = SCREEN_DASHBOARD;
    private OfficerTransactionAdapter transactionAdapter;
    private String kycEnrollmentId = UUID.randomUUID().toString();
    private File cccdFrontFile;
    private File cccdBackFile;
    private float[] customerFaceEmbedding;
    private boolean cccdFrontValidated;
    private boolean cccdBackValidated;
    private boolean validatingFront;
    private boolean validatingBack;
    private int frontValidationGeneration;
    private int backValidationGeneration;
    private boolean captureFront;
    private boolean galleryFront;
    private boolean pendingFaceEnrollment;
    private File pendingCameraFile;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted || binding == null) {
                    if (binding != null) FeedbackRenderer.warning(binding.createStatusText,
                            R.string.camera_permission_denied);
                    return;
                }
                if (pendingFaceEnrollment) showFaceEnrollment();
                else launchDocumentCamera();
            });

    private final ActivityResultLauncher<Uri> documentCameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (binding == null) return;
                File captured = pendingCameraFile;
                pendingCameraFile = null;
                if (!success || captured == null || !captured.isFile() || captured.length() == 0) {
                    if (captured != null && captured.isFile()) captured.delete();
                    FeedbackRenderer.error(binding.createStatusText, R.string.kyc_capture_failed);
                    return;
                }
                customerFaceEmbedding = null;
                replaceDocumentFile(captured, captureFront);
                validateDocument(captured, captureFront);
            });

    private final ActivityResultLauncher<String> documentGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || binding == null) return;
                importDocumentFromGallery(uri, galleryFront);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentOfficerDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.OFFICER)) return;
        if (getArguments() != null) {
            screenMode = getArguments().getString("screenMode", SCREEN_DASHBOARD);
        }
        if (SECTION_CREATE.equals(screenMode)) activeSection = SECTION_CREATE;
        else if (SECTION_SEARCH.equals(screenMode)) activeSection = SECTION_SEARCH;
        viewModel = new ViewModelProvider(this).get(OfficerDashboardViewModel.class);
        createAddressController = new AddressSelectionController(requireContext(),
                binding.createAddressProvinceLayout, binding.createAddressProvinceInput,
                binding.createAddressWardLayout, binding.createAddressWardInput,
                binding.createAddressDetailLayout, binding.createAddressDetailInput);
        editAddressController = new AddressSelectionController(requireContext(),
                binding.editAddressProvinceLayout, binding.editAddressProvinceInput,
                binding.editAddressWardLayout, binding.editAddressWardInput,
                binding.editAddressDetailLayout, binding.editAddressDetailInput);
        transactionAdapter = new OfficerTransactionAdapter();
        binding.customerTransactionsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.customerTransactionsList.setAdapter(transactionAdapter);
        if (state != null) {
            if (SCREEN_DASHBOARD.equals(screenMode)) {
                activeSection = state.getString(STATE_ACTIVE_SECTION, SECTION_NONE);
            }
            kycEnrollmentId = state.getString(STATE_KYC_ID, kycEnrollmentId);
            String front = state.getString(STATE_CCCD_FRONT, "");
            String back = state.getString(STATE_CCCD_BACK, "");
            if (!front.isEmpty()) cccdFrontFile = new File(front);
            if (!back.isEmpty()) cccdBackFile = new File(back);
            cccdFrontValidated = state.getBoolean(STATE_CCCD_FRONT_VALID, false);
            cccdBackValidated = state.getBoolean(STATE_CCCD_BACK_VALID, false);
            customerFaceEmbedding = state.getFloatArray(STATE_FACE_EMBEDDING);
        }
        getParentFragmentManager().setFragmentResultListener(
                FaceLivenessDialogFragment.RESULT_KEY, getViewLifecycleOwner(), (key, result) -> {
                    float[] embedding = result.getFloatArray(
                            FaceLivenessDialogFragment.RESULT_EMBEDDING);
                    if (result.getBoolean(FaceLivenessDialogFragment.RESULT_PASSED, false) &&
                            embedding != null && embedding.length == 128) {
                        customerFaceEmbedding = embedding;
                        updateKycEnrollmentStatus();
                    }
                });
        bindActions();
        restoreKycPreviews();
        applyActiveSection(false);
        observeState();
    }

    private void bindActions() {
        binding.createCustomerMenuButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).navigate(
                        R.id.action_officerDashboardFragment_to_officerCreateCustomerFragment));
        binding.searchCustomerMenuButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).navigate(
                        R.id.action_officerDashboardFragment_to_officerCustomerManagementFragment));
        binding.closeCreateFormButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).popBackStack());
        binding.closeSearchFormButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).popBackStack());
        binding.subscreenToolbar.setNavigationOnClickListener(ignored ->
                NavHostFragment.findNavController(this).popBackStack());
        binding.createButton.setOnClickListener(ignored -> createCustomer());
        binding.captureCccdFrontButton.setOnClickListener(ignored -> requestDocumentCapture(true));
        binding.captureCccdBackButton.setOnClickListener(ignored -> requestDocumentCapture(false));
        binding.selectCccdFrontButton.setOnClickListener(ignored -> selectDocumentFromGallery(true));
        binding.selectCccdBackButton.setOnClickListener(ignored -> selectDocumentFromGallery(false));
        binding.enrollFaceButton.setOnClickListener(ignored -> requestFaceEnrollment());
        binding.createCheckingAccountCheck.setChecked(true);
        binding.createInitialDepositLayout.setEnabled(true);
        binding.createDobInput.setOnClickListener(ignored -> showDatePicker(true));
        binding.createDobLayout.setEndIconOnClickListener(ignored -> showDatePicker(true));
        binding.editDobInput.setOnClickListener(ignored -> showDatePicker(false));
        binding.editDobLayout.setEndIconOnClickListener(ignored -> showDatePicker(false));
        binding.searchButton.setOnClickListener(ignored -> searchCustomer());
        binding.updateButton.setOnClickListener(ignored -> updateCustomer());
        binding.activateButton.setOnClickListener(ignored -> setStatus(UserStatus.ACTIVE));
        binding.disableButton.setOnClickListener(ignored -> setStatus(UserStatus.LOCKED));
        binding.deleteButton.setOnClickListener(ignored -> confirmDeleteCustomer());
        binding.officerOpenAccountButton.setOnClickListener(ignored -> openAdditionalAccounts());
        binding.kycReviewButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_kycReviewFragment));
        binding.savingsPolicyButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_officerDashboardFragment_to_savingsPolicyFragment));
        binding.logoutButton.setOnClickListener(ignored -> {
            AppContainer.getAuthRepository().signOut();
            RootNavigator.navigateRoot(this, R.id.loginFragment);
        });
    }

    private void showSection(String section) {
        activeSection = section;
        applyActiveSection(true);
    }

    private void applyActiveSection(boolean moveFocus) {
        if (binding == null) return;
        boolean createVisible = SECTION_CREATE.equals(activeSection);
        boolean searchVisible = SECTION_SEARCH.equals(activeSection);
        boolean dashboardVisible = SCREEN_DASHBOARD.equals(screenMode);
        binding.dashboardHeroCard.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.functionsTitle.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.functionsDescription.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.functionGridPrimary.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.functionGridSecondary.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.logoutButton.setVisibility(dashboardVisible ? View.VISIBLE : View.GONE);
        binding.subscreenToolbar.setVisibility(dashboardVisible ? View.GONE : View.VISIBLE);
        if (!dashboardVisible) {
            binding.subscreenToolbar.setTitle(createVisible
                    ? R.string.officer_create_short : R.string.officer_manage_short);
        }
        binding.createFormGroup.setVisibility(createVisible ? View.VISIBLE : View.GONE);
        binding.searchFormGroup.setVisibility(searchVisible ? View.VISIBLE : View.GONE);
        View target = createVisible ? binding.createFormGroup
                : searchVisible ? binding.searchFormGroup : null;
        if (target != null && moveFocus) {
            target.setFocusable(true);
            target.post(() -> {
                target.requestFocus();
                binding.getRoot().smoothScrollTo(0, Math.max(0, target.getTop() - dp(12)));
            });
        } else if (target == null && moveFocus && dashboardVisible) {
            binding.createCustomerMenuButton.requestFocus();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void observeState() {
        viewModel.getCreateState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.createProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.createButton.setEnabled(!loading && isKycEnrollmentReady());
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.createStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                String customerId = String.valueOf(state.getData().get("customerId"));
                FeedbackRenderer.success(binding.createStatusText,
                        getString(R.string.customer_created, customerId));
                binding.createPasswordInput.setText("");
                binding.createInitialDepositInput.setText("");
                resetKycEnrollment();
            }
        });
        viewModel.getCustomerState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.searchProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.searchButton.setEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.customerResultGroup.setVisibility(View.GONE);
                FeedbackRenderer.error(binding.searchStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                FeedbackRenderer.hide(binding.searchStatusText);
                showCustomer(state.getData());
            }
        });
        viewModel.getMutationState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.mutationProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
            setMutationButtonsEnabled(!loading);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.searchStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS && selectedCustomer != null) {
                Snackbar.make(binding.getRoot(), R.string.customer_updated, Snackbar.LENGTH_LONG).show();
                viewModel.search(selectedCustomer.getProfile().getCustomerId());
            }
        });
    }

    private void createCustomer() {
        clearCreateErrors();
        if (!isKycEnrollmentReady()) {
            FeedbackRenderer.warning(binding.createStatusText, R.string.kyc_onboarding_required);
            return;
        }
        String email = textOf(binding.createEmailInput.getText());
        String password = textOf(binding.createPasswordInput.getText());
        String fullName = textOf(binding.createFullNameInput.getText());
        String dob = textOf(binding.createDobInput.getText());
        String phone = CustomerInputRules.normalizeVietnamPhone(
                textOf(binding.createPhoneInput.getText()));
        String address = createAddressController.validatedAddress();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.createEmailLayout.setError(getString(R.string.error_email_invalid));
            FeedbackRenderer.warning(binding.createStatusText, R.string.error_email_invalid);
            return;
        }
        if (password.length() < 12 || !password.matches(".*[a-z].*")
                || !password.matches(".*[A-Z].*") || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            binding.createPasswordLayout.setError(getString(R.string.validation_password_policy));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_password_policy);
            return;
        }
        if (fullName.length() < 2) {
            binding.createFullNameLayout.setError(getString(R.string.validation_full_name));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_full_name);
            return;
        }
        try {
            dob = CustomerInputRules.toBackendDate(dob);
        } catch (IllegalArgumentException error) {
            binding.createDobLayout.setError(getString(R.string.validation_birth_date));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_birth_date);
            return;
        }
        if (!CustomerInputRules.isE164Phone(phone)) {
            binding.createPhoneLayout.setError(getString(R.string.validation_phone_vietnam));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_phone_vietnam);
            return;
        }
        binding.createPhoneInput.setText(phone);
        if (address.isEmpty()) {
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_address_selection);
            return;
        }
        List<String> accountTypes = new ArrayList<>();
        accountTypes.add("CHECKING");
        if (binding.createSavingAccountCheck.isChecked()) accountTypes.add("SAVING");
        if (binding.createMortgageAccountCheck.isChecked()) accountTypes.add("MORTGAGE");
        long initialDepositMinor = 0L;
        String initialDepositText = textOf(binding.createInitialDepositInput.getText());
        if (!initialDepositText.isEmpty()) {
            try {
                initialDepositMinor = Long.parseLong(initialDepositText);
            } catch (NumberFormatException error) {
                binding.createInitialDepositLayout.setError(getString(R.string.validation_initial_deposit));
                FeedbackRenderer.warning(binding.createStatusText, R.string.validation_initial_deposit);
                return;
            }
        }
        if (initialDepositMinor < 0 || initialDepositMinor > 100_000_000L) {
            binding.createInitialDepositLayout.setError(getString(R.string.validation_initial_deposit));
            FeedbackRenderer.warning(binding.createStatusText, R.string.validation_initial_deposit);
            return;
        }
        Map<String, Object> input = new HashMap<>();
        input.put("requestId", UUID.randomUUID().toString());
        input.put("email", email);
        input.put("temporaryPassword", password);
        input.put("fullName", fullName);
        input.put("dateOfBirth", dob);
        input.put("phone", phone);
        input.put("address", address);
        input.put("accountTypes", accountTypes);
        input.put("initialDepositMinor", initialDepositMinor);
        input.put("kycEnrollmentId", kycEnrollmentId);
        List<Double> embedding = new ArrayList<>(customerFaceEmbedding.length);
        for (float value : customerFaceEmbedding) embedding.add((double) value);
        viewModel.createCustomer(input, cccdFrontFile, cccdBackFile, embedding);
    }

    private void requestDocumentCapture(boolean front) {
        captureFront = front;
        pendingFaceEnrollment = false;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) launchDocumentCamera();
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
    }

    private void launchDocumentCamera() {
        try {
            File target = createDocumentTarget(captureFront);
            pendingCameraFile = target;
            Uri uri = FileProvider.getUriForFile(requireContext(),
                    BuildConfig.APPLICATION_ID + ".fileprovider", target);
            documentCameraLauncher.launch(uri);
        } catch (IOException | IllegalArgumentException error) {
            FeedbackRenderer.error(binding.createStatusText, R.string.kyc_capture_failed);
        }
    }

    private void selectDocumentFromGallery(boolean front) {
        galleryFront = front;
        documentGalleryLauncher.launch("image/*");
    }

    private void importDocumentFromGallery(@NonNull Uri source, boolean front) {
        File temporary = null;
        try {
            File target = createDocumentTarget(front);
            temporary = new File(target.getParentFile(), target.getName() + ".importing");
            long copied = 0L;
            try (InputStream input = requireContext().getContentResolver().openInputStream(source);
                 FileOutputStream output = new FileOutputStream(temporary, false)) {
                if (input == null) throw new IOException("Unable to open selected image");
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    copied += count;
                    if (copied > 20L * 1024L * 1024L) {
                        throw new IOException("Selected image is too large");
                    }
                    output.write(buffer, 0, count);
                }
            }
            if (copied == 0L) throw new IOException("Selected image is empty");
            if (target.exists() && !target.delete()) throw new IOException("Cannot replace image");
            if (!temporary.renameTo(target)) throw new IOException("Cannot save selected image");
            replaceDocumentFile(target, front);
            customerFaceEmbedding = null;
            validateDocument(target, front);
        } catch (IOException | SecurityException error) {
            if (temporary != null && temporary.exists()) temporary.delete();
            FeedbackRenderer.error(binding.createStatusText, R.string.kyc_gallery_import_failed);
        }
    }

    @NonNull
    private File createDocumentTarget(boolean front) throws IOException {
        File directory = new File(requireContext().getCacheDir(), "kyc/officer");
        if (!directory.exists() && !directory.mkdirs()) throw new IOException();
        return new File(directory, (front ? "cccd-front-" : "cccd-back-") +
                kycEnrollmentId + "-" + System.nanoTime() + ".jpg");
    }

    private void replaceDocumentFile(@NonNull File replacement, boolean front) {
        File previous = front ? cccdFrontFile : cccdBackFile;
        if (front) cccdFrontFile = replacement;
        else cccdBackFile = replacement;
        if (previous != null && !previous.equals(replacement) && previous.isFile()) {
            previous.delete();
        }
    }

    private void requestFaceEnrollment() {
        if (validatingFront || validatingBack) {
            FeedbackRenderer.info(binding.createStatusText, R.string.cccd_validation_in_progress);
            return;
        }
        if (!cccdFrontValidated || !cccdBackValidated) {
            FeedbackRenderer.warning(binding.createStatusText, R.string.cccd_validation_required);
            return;
        }
        pendingFaceEnrollment = true;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) showFaceEnrollment();
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
    }

    private void showFaceEnrollment() {
        pendingFaceEnrollment = false;
        if (getParentFragmentManager().findFragmentByTag("officer-face-enrollment") != null) return;
        new FaceLivenessDialogFragment().show(getParentFragmentManager(),
                "officer-face-enrollment");
    }

    private boolean isKycEnrollmentReady() {
        return cccdFrontValidated && cccdBackValidated &&
                cccdFrontFile != null && cccdFrontFile.isFile() && cccdFrontFile.length() > 0 &&
                cccdBackFile != null && cccdBackFile.isFile() && cccdBackFile.length() > 0 &&
                customerFaceEmbedding != null && customerFaceEmbedding.length == 128;
    }

    private void updateKycEnrollmentStatus() {
        if (binding == null) return;
        boolean documentsReady = cccdFrontValidated && cccdBackValidated;
        boolean ready = isKycEnrollmentReady();
        binding.enrollFaceButton.setEnabled(documentsReady);
        binding.createButton.setEnabled(ready);
        if (validatingFront || validatingBack) {
            FeedbackRenderer.info(binding.kycEnrollmentStatusText,
                    R.string.cccd_validation_in_progress);
        } else if (hasUnvalidatedDocument()) {
            FeedbackRenderer.error(binding.kycEnrollmentStatusText,
                    R.string.cccd_validation_required);
        } else if (ready) {
            FeedbackRenderer.success(binding.kycEnrollmentStatusText,
                    R.string.kyc_onboarding_complete);
        } else {
            FeedbackRenderer.info(binding.kycEnrollmentStatusText,
                    R.string.kyc_onboarding_incomplete);
        }
    }

    private void restoreKycPreviews() {
        if (cccdFrontFile != null && cccdFrontFile.isFile()) {
            refreshDocumentPreview(binding.cccdFrontPreview, cccdFrontFile);
        }
        if (cccdBackFile != null && cccdBackFile.isFile()) {
            refreshDocumentPreview(binding.cccdBackPreview, cccdBackFile);
        }
        updateKycEnrollmentStatus();
        if (cccdFrontFile != null && cccdFrontFile.isFile() && !cccdFrontValidated) {
            validateDocument(cccdFrontFile, true);
        }
        if (cccdBackFile != null && cccdBackFile.isFile() && !cccdBackValidated) {
            validateDocument(cccdBackFile, false);
        }
    }

    private void resetKycEnrollment() {
        kycEnrollmentId = UUID.randomUUID().toString();
        cccdFrontFile = null;
        cccdBackFile = null;
        cccdFrontValidated = false;
        cccdBackValidated = false;
        validatingFront = false;
        validatingBack = false;
        customerFaceEmbedding = null;
        binding.cccdFrontPreview.setImageDrawable(null);
        binding.cccdBackPreview.setImageDrawable(null);
        updateKycEnrollmentStatus();
    }

    private boolean hasUnvalidatedDocument() {
        return (cccdFrontFile != null && cccdFrontFile.isFile() && !cccdFrontValidated)
                || (cccdBackFile != null && cccdBackFile.isFile() && !cccdBackValidated);
    }

    private void validateDocument(@NonNull File document, boolean front) {
        int generation;
        if (front) {
            cccdFrontValidated = false;
            validatingFront = true;
            generation = ++frontValidationGeneration;
            refreshDocumentPreview(binding.cccdFrontPreview, document);
        } else {
            cccdBackValidated = false;
            validatingBack = true;
            generation = ++backValidationGeneration;
            refreshDocumentPreview(binding.cccdBackPreview, document);
        }
        customerFaceEmbedding = null;
        updateKycEnrollmentStatus();
        CccdImageValidator.validate(requireContext().getApplicationContext(), document,
                front ? CccdImageValidator.Side.FRONT : CccdImageValidator.Side.BACK,
                result -> applyDocumentValidationResult(front, generation, result));
    }

    private static void refreshDocumentPreview(@NonNull android.widget.ImageView preview,
                                               @NonNull File document) {
        preview.setImageURI(null);
        preview.setImageURI(Uri.fromFile(document));
    }

    private void applyDocumentValidationResult(boolean front, int generation,
                                               @NonNull CccdImageValidator.Result result) {
        if ((front && generation != frontValidationGeneration)
                || (!front && generation != backValidationGeneration)) return;
        if (front) {
            validatingFront = false;
            cccdFrontValidated = result == CccdImageValidator.Result.VALID;
        } else {
            validatingBack = false;
            cccdBackValidated = result == CccdImageValidator.Result.VALID;
        }
        if (binding == null) return;
        if (result == CccdImageValidator.Result.VALID) {
            FeedbackRenderer.success(binding.createStatusText, front
                    ? R.string.cccd_front_valid : R.string.cccd_back_valid);
        } else if (result == CccdImageValidator.Result.WRONG_SIDE) {
            FeedbackRenderer.error(binding.createStatusText, front
                    ? R.string.cccd_front_wrong_side : R.string.cccd_back_wrong_side);
        } else if (result == CccdImageValidator.Result.UNREADABLE) {
            FeedbackRenderer.error(binding.createStatusText, R.string.cccd_unreadable);
        } else {
            FeedbackRenderer.error(binding.createStatusText, front
                    ? R.string.cccd_front_invalid : R.string.cccd_back_invalid);
        }
        updateKycEnrollmentStatus();
    }

    private void searchCustomer() {
        String query = textOf(binding.searchInput.getText());
        if (query.length() < 5) {
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_required);
            return;
        }
        viewModel.search(query);
    }

    private void showCustomer(CustomerOverview overview) {
        selectedCustomer = overview;
        CustomerProfile profile = overview.getProfile();
        binding.customerResultGroup.setVisibility(View.VISIBLE);
        binding.customerResultHeader.setText(getString(R.string.officer_customer_header,
                profile.getCustomerId(), overview.getEmail(), overview.getStatus().name()));
        StringBuilder accounts = new StringBuilder();
        for (BankAccount account : overview.getAccounts()) {
            if (accounts.length() > 0) accounts.append('\n');
            accounts.append(AccountDisplayRules.typeLabel(account.getType())).append(" • ")
                    .append(AccountDisplayRules.maskAccountNumber(account.getAccountNumber())).append('\n')
                    .append(AccountDisplayRules.formatVnd(account.getBalanceMinor())).append(" • ")
                    .append(AccountDisplayRules.statusLabel(account.getStatus()));
        }
        binding.customerAccountsText.setText(accounts.toString());
        transactionAdapter.submitList(overview.getTransactions());
        boolean hasTransactions = !overview.getTransactions().isEmpty();
        binding.customerTransactionsList.setVisibility(hasTransactions ? View.VISIBLE : View.GONE);
        binding.customerTransactionsEmpty.setVisibility(hasTransactions ? View.GONE : View.VISIBLE);
        configureOfficerAccountOptions(overview.getAccounts());
        binding.editFullNameInput.setText(profile.getFullName());
        binding.editDobInput.setText(CustomerInputRules.toDisplayDate(profile.getDateOfBirth()));
        binding.editPhoneInput.setText(profile.getPhone());
        editAddressController.setAddress(profile.getAddress());
        setMutationButtonsEnabled(true);
    }

    private void configureOfficerAccountOptions(List<BankAccount> accounts) {
        Set<String> owned = new HashSet<>();
        for (BankAccount account : accounts) owned.add(account.getType());
        configureOfficerOption(binding.officerOpenCheckingCheck, !owned.contains("CHECKING"));
        configureOfficerOption(binding.officerOpenSavingCheck, !owned.contains("SAVING"));
        configureOfficerOption(binding.officerOpenMortgageCheck, !owned.contains("MORTGAGE"));
        binding.officerOpenAccountCard.setVisibility(owned.size() < 3 ? View.VISIBLE : View.GONE);
    }

    private void configureOfficerOption(com.google.android.material.checkbox.MaterialCheckBox check,
                                        boolean available) {
        check.setVisibility(available ? View.VISIBLE : View.GONE);
        check.setChecked(false);
    }

    private void openAdditionalAccounts() {
        if (selectedCustomer == null) return;
        List<String> types = new ArrayList<>();
        if (binding.officerOpenCheckingCheck.isChecked()) types.add("CHECKING");
        if (binding.officerOpenSavingCheck.isChecked()) types.add("SAVING");
        if (binding.officerOpenMortgageCheck.isChecked()) types.add("MORTGAGE");
        if (types.isEmpty()) {
            FeedbackRenderer.warning(binding.searchStatusText, R.string.open_account_select_required);
            return;
        }
        viewModel.openAdditionalAccounts(selectedCustomer.getProfile().getUid(), types);
    }

    private void updateCustomer() {
        if (selectedCustomer == null) return;
        clearEditErrors();
        String fullName = textOf(binding.editFullNameInput.getText());
        String dob = textOf(binding.editDobInput.getText());
        String phone = CustomerInputRules.normalizeVietnamPhone(textOf(binding.editPhoneInput.getText()));
        String address = editAddressController.validatedAddress();
        if (fullName.length() < 2) {
            binding.editFullNameLayout.setError(getString(R.string.validation_full_name));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_full_name);
            return;
        }
        try {
            dob = CustomerInputRules.toBackendDate(dob);
        } catch (IllegalArgumentException error) {
            binding.editDobLayout.setError(getString(R.string.validation_birth_date));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_birth_date);
            return;
        }
        if (!CustomerInputRules.isE164Phone(phone)) {
            binding.editPhoneLayout.setError(getString(R.string.validation_phone_vietnam));
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_phone_vietnam);
            return;
        }
        binding.editPhoneInput.setText(phone);
        if (address.isEmpty()) {
            FeedbackRenderer.warning(binding.searchStatusText, R.string.validation_address_selection);
            return;
        }
        Map<String, Object> patch = new HashMap<>();
        patch.put("fullName", fullName);
        patch.put("dateOfBirth", dob);
        patch.put("phone", phone);
        patch.put("address", address);
        viewModel.update(selectedCustomer.getProfile().getUid(), patch);
    }


    private void showDatePicker(boolean createMode) {
        String currentText = textOf(createMode
                ? binding.createDobInput.getText() : binding.editDobInput.getText());
        LocalDate initialDate;
        try {
            initialDate = CustomerInputRules.parseBirthDate(currentText);
        } catch (IllegalArgumentException error) {
            initialDate = LocalDate.now().minusYears(18);
        }
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (picker, year, month, day) -> {
                    String displayDate = CustomerInputRules.formatDisplayDate(
                            LocalDate.of(year, month + 1, day));
                    if (createMode) {
                        binding.createDobInput.setText(displayDate);
                        binding.createDobLayout.setError(null);
                    } else {
                        binding.editDobInput.setText(displayDate);
                        binding.editDobLayout.setError(null);
                    }
                },
                initialDate.getYear(),
                initialDate.getMonthValue() - 1,
                initialDate.getDayOfMonth()
        );
        dialog.getDatePicker().setMinDate(LocalDate.of(1900, 1, 1)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void clearCreateErrors() {
        FeedbackRenderer.hide(binding.createStatusText);
        binding.createEmailLayout.setError(null);
        binding.createPasswordLayout.setError(null);
        binding.createFullNameLayout.setError(null);
        binding.createDobLayout.setError(null);
        binding.createPhoneLayout.setError(null);
        createAddressController.clearErrors();
        binding.createInitialDepositLayout.setError(null);
    }

    private void clearEditErrors() {
        binding.editFullNameLayout.setError(null);
        binding.editDobLayout.setError(null);
        binding.editPhoneLayout.setError(null);
        editAddressController.clearErrors();
    }

    private void setStatus(UserStatus status) {
        if (selectedCustomer != null) {
            viewModel.setStatus(selectedCustomer.getProfile().getUid(), status);
        }
    }

    private void confirmDeleteCustomer() {
        if (selectedCustomer == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_customer_title)
                .setMessage(R.string.delete_customer_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_customer, (dialog, which) ->
                        viewModel.deleteCustomer(selectedCustomer.getProfile().getUid()))
                .show();
    }

    private void setMutationButtonsEnabled(boolean enabled) {
        UserStatus status = selectedCustomer == null ? UserStatus.UNKNOWN : selectedCustomer.getStatus();
        binding.updateButton.setEnabled(enabled && status != UserStatus.DELETED);
        binding.activateButton.setEnabled(enabled && status == UserStatus.LOCKED);
        binding.disableButton.setEnabled(enabled && status == UserStatus.ACTIVE);
        binding.deleteButton.setEnabled(enabled &&
                (status == UserStatus.ACTIVE || status == UserStatus.LOCKED ||
                        status == UserStatus.DELETED));
        binding.officerOpenAccountButton.setEnabled(enabled && status != UserStatus.DELETED);
    }

    private static String textOf(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }


    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACTIVE_SECTION, activeSection);
        outState.putString(STATE_KYC_ID, kycEnrollmentId);
        if (cccdFrontFile != null) outState.putString(STATE_CCCD_FRONT, cccdFrontFile.getAbsolutePath());
        if (cccdBackFile != null) outState.putString(STATE_CCCD_BACK, cccdBackFile.getAbsolutePath());
        outState.putBoolean(STATE_CCCD_FRONT_VALID, cccdFrontValidated);
        outState.putBoolean(STATE_CCCD_BACK_VALID, cccdBackValidated);
        if (customerFaceEmbedding != null) outState.putFloatArray(
                STATE_FACE_EMBEDDING, customerFaceEmbedding);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
