package com.tnbank.mobile.ui.splash;

import android.os.Bundle;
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
    private FragmentSplashBinding binding;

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
        AuthViewModel viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        viewModel.getSessionState().observe(getViewLifecycleOwner(), state -> {
            if (state.getStatus() == UiState.Status.SUCCESS) {
                RootNavigator.routeSession(this, state.getData());
            } else if (state.getStatus() == UiState.Status.ERROR) {
                RootNavigator.navigateRoot(this, com.tnbank.mobile.R.id.loginFragment);
            }
        });
        viewModel.restoreSession();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
