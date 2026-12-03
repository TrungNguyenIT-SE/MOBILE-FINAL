package com.tnbank.mobile.ui.security;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentSecurityBinding;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;
import com.tnbank.mobile.ui.navigation.RootNavigator;

/** Read-only customer view of the same eKYC package collected during officer onboarding. */
public final class SecurityFragment extends Fragment {
    private FragmentSecurityBinding binding;
    private SecurityViewModel viewModel;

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
        binding.backButton.setOnClickListener(ignored ->
                NavHostFragment.findNavController(this).popBackStack());
        observeState();
        viewModel.loadKyc();
    }

    private void observeState() {
        viewModel.getKycState().observe(getViewLifecycleOwner(), state -> {
            boolean loading = state.getStatus() == UiState.Status.LOADING;
            binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.evidenceGroup.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.kycStatusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                renderKyc(state.getData());
            }
        });
    }

    private void renderKyc(KycSubmission submission) {
        String status = getString(KycStatusText.resourceFor(submission.getStatus()));
        String submittedAt = submission.getSubmittedAt().isEmpty() ? ""
                : AccountDisplayRules.formatTimestamp(submission.getSubmittedAt());
        String detail = submittedAt.isEmpty()
                ? getString(R.string.ekyc_status_only, status)
                : getString(R.string.ekyc_status_detail, status, submittedAt);
        if ("APPROVED".equals(submission.getStatus())) {
            FeedbackRenderer.success(binding.kycStatusText, detail);
        } else if ("SUBMITTED".equals(submission.getStatus())) {
            FeedbackRenderer.info(binding.kycStatusText, detail);
        } else {
            FeedbackRenderer.warning(binding.kycStatusText, detail);
        }

        boolean officerEnrollment = "OFFICER_COUNTER_ENROLLMENT".equals(submission.getSource());
        binding.kycSourceText.setText(officerEnrollment
                ? R.string.ekyc_source_officer : R.string.ekyc_source_self_service);
        renderEvidence(binding.cccdFrontStatusText, submission.isDocumentFrontAvailable(),
                R.string.ekyc_cccd_front_verified, R.string.ekyc_cccd_front_missing);
        renderEvidence(binding.cccdBackStatusText, submission.isDocumentBackAvailable(),
                R.string.ekyc_cccd_back_verified, R.string.ekyc_cccd_back_missing);
        renderEvidence(binding.faceEnrollmentStatusText, submission.isFaceTemplateAvailable(),
                R.string.ekyc_face_enrolled, R.string.ekyc_face_missing);

        if (!submission.getReviewedAt().isEmpty()) {
            binding.reviewedAtText.setText(getString(R.string.ekyc_reviewed_at,
                    AccountDisplayRules.formatTimestamp(submission.getReviewedAt())));
            binding.reviewedAtText.setVisibility(View.VISIBLE);
        } else {
            binding.reviewedAtText.setVisibility(View.GONE);
        }
        if (!submission.getRejectionReason().isEmpty()) {
            FeedbackRenderer.error(binding.rejectionText, getString(
                    R.string.ekyc_rejection_reason, submission.getRejectionReason()));
        } else {
            FeedbackRenderer.hide(binding.rejectionText);
        }
    }

    private void renderEvidence(TextView view, boolean available, int availableText,
                                int missingText) {
        view.setText(available ? availableText : missingText);
        view.setTextColor(ContextCompat.getColor(requireContext(), available
                ? R.color.tnbank_success : R.color.tnbank_text_secondary));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(available
                ? R.drawable.ic_feedback_success : R.drawable.ic_feedback_info, 0, 0, 0);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
