package com.tnbank.mobile.ui.splash;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.tnbank.mobile.core.model.UiState;
import com.tnbank.mobile.databinding.FragmentSplashBinding;
import com.tnbank.mobile.ui.auth.AuthViewModel;
import com.tnbank.mobile.ui.navigation.RootNavigator;

public final class SplashFragment extends Fragment {
    private static final long MINIMUM_DISPLAY_TIME_MS = 1800L;
    private FragmentSplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long displayStartedAt;
    private boolean navigationScheduled;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSplashBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        displayStartedAt = SystemClock.elapsedRealtime();
        playEntranceAnimation();
        AuthViewModel viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        viewModel.getSessionState().observe(getViewLifecycleOwner(), state -> {
            if (state.getStatus() == UiState.Status.SUCCESS) {
                navigateAfterMinimumTime(() -> RootNavigator.routeSession(this, state.getData()));
            } else if (state.getStatus() == UiState.Status.ERROR) {
                navigateAfterMinimumTime(() -> RootNavigator.navigateRoot(
                        this, com.tnbank.mobile.R.id.loginFragment));
            }
        });
        viewModel.restoreSession();
    }

    private void playEntranceAnimation() {
        binding.logoPlate.setAlpha(0f);
        binding.logoPlate.setScaleX(0.88f);
        binding.logoPlate.setScaleY(0.88f);
        binding.logoPlate.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(550L)
                .start();
        binding.appNameText.setAlpha(0f);
        binding.taglineText.setAlpha(0f);
        binding.appNameText.animate().alpha(1f).setStartDelay(220L).setDuration(420L).start();
        binding.taglineText.animate().alpha(1f).setStartDelay(360L).setDuration(420L).start();
    }

    private void navigateAfterMinimumTime(@NonNull Runnable navigation) {
        if (navigationScheduled) return;
        navigationScheduled = true;
        long elapsed = SystemClock.elapsedRealtime() - displayStartedAt;
        handler.postDelayed(() -> {
            if (isAdded() && binding != null) navigation.run();
        }, Math.max(0L, MINIMUM_DISPLAY_TIME_MS - elapsed));
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        binding = null;
        super.onDestroyView();
    }
}
