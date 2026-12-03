package com.tnbank.mobile.ui.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentUtilitiesBinding;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.navigation.RootNavigator;

/** Premium utility hub. Payments are created only inside one of the six guarded flows. */
public final class UtilitiesFragment extends Fragment {
    private FragmentUtilitiesBinding binding;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = FragmentUtilitiesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) return;
        NavController nav = NavHostFragment.findNavController(this);
        binding.billsButton.setOnClickListener(v -> nav.navigate(R.id.billPaymentFragment));
        binding.topupButton.setOnClickListener(v -> nav.navigate(R.id.mobileTopUpFragment));
        binding.flightsButton.setOnClickListener(v -> nav.navigate(R.id.flightBookingFragment));
        binding.moviesButton.setOnClickListener(v -> nav.navigate(R.id.movieBookingFragment));
        binding.hotelsButton.setOnClickListener(v -> nav.navigate(R.id.hotelBookingFragment));
        binding.shoppingButton.setOnClickListener(v -> nav.navigate(R.id.shoppingFragment));
        String category = getArguments() == null ? "" : getArguments().getString("category", "");
        int destination = destinationFor(category);
        if (destination != 0) view.post(() -> nav.navigate(destination));
    }

    private static int destinationFor(String category) {
        switch (category.toLowerCase(java.util.Locale.ROOT)) {
            case "bill": case "bills": return R.id.billPaymentFragment;
            case "mobile_topup": case "topup": return R.id.mobileTopUpFragment;
            case "flight": case "flights": return R.id.flightBookingFragment;
            case "movie": case "movies": return R.id.movieBookingFragment;
            case "hotel": case "hotels": return R.id.hotelBookingFragment;
            case "ecommerce": case "shopping": return R.id.shoppingFragment;
            default: return 0;
        }
    }

    @Override public void onDestroyView() { binding = null; super.onDestroyView(); }
}
