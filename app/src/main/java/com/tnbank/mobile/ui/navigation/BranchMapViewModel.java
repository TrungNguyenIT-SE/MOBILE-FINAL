package com.tnbank.mobile.ui.navigation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.tnbank.mobile.core.di.AppContainer;
import com.tnbank.mobile.core.model.AppError;
import com.tnbank.mobile.core.model.ResultCallback;
import com.tnbank.mobile.domain.model.Branch;
import com.tnbank.mobile.domain.model.RoutePoint;
import com.tnbank.mobile.domain.model.WalkingRoute;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class BranchMapViewModel extends ViewModel {
    public static final class State {
        public final List<Branch> branches;
        public final WalkingRoute route;
        public final boolean routeEstimated;
        public final boolean loading;
        public final String error;

        State(List<Branch> branches, WalkingRoute route, boolean routeEstimated,
              boolean loading, String error) {
            this.branches = branches;
            this.route = route;
            this.routeEstimated = routeEstimated;
            this.loading = loading;
            this.error = error;
        }
    }

    private final MutableLiveData<State> state = new MutableLiveData<>(
            new State(new ArrayList<>(), null, false, false, ""));

    public LiveData<State> getState() {
        return state;
    }

    public void load() {
        State current = state.getValue();
        List<Branch> immediate = current.branches.isEmpty() ? defaultBranches() : current.branches;
        state.setValue(new State(immediate, current.route, current.routeEstimated, false, ""));
        AppContainer.getNavigationRepository().loadBranches(new ResultCallback<List<Branch>>() {
            @Override
            public void onSuccess(List<Branch> branches) {
                state.setValue(new State(branches, null, false, false,
                        branches.isEmpty() ? "Không có chi nhánh đang hoạt động." : ""));
            }

            @Override
            public void onError(AppError error) {
                // Branch discovery remains useful when the Worker or DNS is temporarily
                // unavailable. These public demo locations mirror the Worker seed data.
                state.setValue(new State(defaultBranches(), null, false, false, ""));
            }
        });
    }

    public void route(double latitude, double longitude) {
        State current = state.getValue();
        state.setValue(new State(current.branches, current.route, current.routeEstimated, true, ""));
        AppContainer.getNavigationRepository().walkingRoute(latitude, longitude,
                new ResultCallback<WalkingRoute>() {
                    @Override
                    public void onSuccess(WalkingRoute route) {
                        State latest = state.getValue();
                        state.setValue(new State(latest.branches, route, false, false, ""));
                    }

                    @Override
                    public void onError(AppError error) {
                        State latest = state.getValue();
                        WalkingRoute fallback = estimatedRoute(latitude, longitude, latest.branches);
                        if (fallback != null) {
                            state.setValue(new State(latest.branches, fallback, true, false, ""));
                        } else {
                            fail(error);
                        }
                    }
                });
    }

    private void fail(AppError error) {
        State current = state.getValue();
        state.setValue(new State(current.branches, current.route, current.routeEstimated,
                false, error.getUserMessage()));
    }

    private static WalkingRoute estimatedRoute(double latitude, double longitude,
                                               List<Branch> branches) {
        Branch nearest = null;
        double nearestMeters = Double.MAX_VALUE;
        for (Branch branch : branches) {
            double meters = haversine(latitude, longitude, branch.getLatitude(), branch.getLongitude());
            if (meters < nearestMeters) {
                nearest = branch;
                nearestMeters = meters;
            }
        }
        if (nearest == null) return null;
        long estimatedDistance = Math.max(1L, Math.round(nearestMeters * 1.18));
        long estimatedDuration = Math.max(60L, Math.round(estimatedDistance / 1.25));
        return new WalkingRoute(nearest, estimatedDistance, estimatedDuration, Arrays.asList(
                new RoutePoint(latitude, longitude),
                new RoutePoint(nearest.getLatitude(), nearest.getLongitude())));
    }

    static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double earthRadius = 6_371_000.0;
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lon2 - lon1);
        double a = Math.sin(deltaPhi / 2) * Math.sin(deltaPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2)
                * Math.sin(deltaLambda / 2) * Math.sin(deltaLambda / 2);
        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static List<Branch> defaultBranches() {
        return Arrays.asList(
                new Branch("HCM-HQ", "TNBANK Nguyễn Huệ", "22 Nguyễn Huệ, Quận 1, TP.HCM",
                        10.7739, 106.7035, "08:00-17:00 T2-T6"),
                new Branch("HCM-D3", "TNBANK Quận 3", "120 Võ Văn Tần, Quận 3, TP.HCM",
                        10.7824, 106.6873, "08:00-17:00 T2-T6"),
                new Branch("HCM-BT", "TNBANK Bình Thạnh", "180 Xô Viết Nghệ Tĩnh, Bình Thạnh, TP.HCM",
                        10.8015, 106.7107, "08:00-17:00 T2-T6"),
                new Branch("HCM-PN", "TNBANK Phú Nhuận", "90 Phan Đăng Lưu, Phú Nhuận, TP.HCM",
                        10.7991, 106.6799, "08:00-17:00 T2-T6"),
                new Branch("HCM-TD", "TNBANK Thủ Đức", "12 Võ Văn Ngân, Thủ Đức, TP.HCM",
                        10.8499, 106.7719, "08:00-17:00 T2-T6"));
    }
}
