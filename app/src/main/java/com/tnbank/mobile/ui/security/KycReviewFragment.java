package com.tnbank.mobile.ui.security;

import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentKycReviewBinding;
import com.tnbank.mobile.domain.model.KycSubmission;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import java.util.List;

public final class KycReviewFragment extends Fragment {
    private FragmentKycReviewBinding binding;
    private KycReviewViewModel viewModel;
    private KycSubmission selected;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        binding = FragmentKycReviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (!RootNavigator.requireRole(this, UserRole.OFFICER)) return;
        viewModel = new ViewModelProvider(this).get(KycReviewViewModel.class);
        binding.refreshButton.setOnClickListener(ignored -> viewModel.loadQueue());
        binding.backButton.setOnClickListener(ignored -> NavHostFragment.findNavController(this).popBackStack());
        binding.approveButton.setOnClickListener(ignored -> review("APPROVED"));
        binding.rejectButton.setOnClickListener(ignored -> review("REJECTED"));
        binding.resubmitButton.setOnClickListener(ignored -> review("RESUBMISSION_REQUIRED"));
        observeState();
        viewModel.loadQueue();
    }

    private void observeState() {
        viewModel.getQueueState().observe(getViewLifecycleOwner(), state -> {
            setLoading(state.getStatus() == UiState.Status.LOADING);
            if (state.getStatus() == UiState.Status.ERROR) {
                binding.reviewGroup.setVisibility(View.GONE);
                FeedbackRenderer.error(binding.statusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                List<KycSubmission> queue = state.getData();
                if (queue.isEmpty()) {
                    selected = null;
                    binding.reviewGroup.setVisibility(View.GONE);
                    FeedbackRenderer.info(binding.statusText, R.string.kyc_queue_empty);
                } else {
                    selected = queue.get(0);
                    FeedbackRenderer.hide(binding.statusText);
                    binding.reviewGroup.setVisibility(View.VISIBLE);
                    binding.headerText.setText(getString(R.string.kyc_review_header,
                            selected.getCustomerId(), selected.getId(), selected.getSubmittedAt()));
                    viewModel.loadImage(selected.getId());
                }
            }
        });
        viewModel.getImageState().observe(getViewLifecycleOwner(), state -> {
            setLoading(state.getStatus() == UiState.Status.LOADING);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.statusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                byte[] bytes = state.getData();
                binding.kycImage.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
            }
        });
        viewModel.getReviewState().observe(getViewLifecycleOwner(), state -> {
            setLoading(state.getStatus() == UiState.Status.LOADING);
            if (state.getStatus() == UiState.Status.ERROR) {
                FeedbackRenderer.error(binding.statusText, state.getError().getUserMessage());
            } else if (state.getStatus() == UiState.Status.SUCCESS) {
                Snackbar.make(binding.getRoot(), R.string.review_completed, Snackbar.LENGTH_LONG).show();
                binding.reasonInput.setText("");
                viewModel.loadQueue();
            }
        });
    }

    private void review(String decision) {
        if (selected == null) return;
        String reason = binding.reasonInput.getText() == null
                ? "" : binding.reasonInput.getText().toString().trim();
        if (!"APPROVED".equals(decision) && (reason.length() < 5 || reason.length() > 300)) {
            FeedbackRenderer.warning(binding.statusText, R.string.reason_required);
            return;
        }
        viewModel.review(selected.getId(), decision, reason);
    }

    private void setLoading(boolean loading) {
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.approveButton.setEnabled(!loading);
        binding.rejectButton.setEnabled(!loading);
        binding.resubmitButton.setEnabled(!loading);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
