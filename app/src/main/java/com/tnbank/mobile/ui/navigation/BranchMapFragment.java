package com.tnbank.mobile.ui.navigation;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentBranchMapBinding;
import com.tnbank.mobile.domain.model.Branch;
import com.tnbank.mobile.domain.model.RoutePoint;
import com.tnbank.mobile.domain.model.UserRole;
import com.tnbank.mobile.ui.common.FeedbackRenderer;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.annotations.Icon;
import org.maplibre.android.annotations.IconFactory;
import org.maplibre.android.annotations.PolylineOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;

public final class BranchMapFragment extends Fragment {
    private static final double FALLBACK_LAT = 10.7769;
    private static final double FALLBACK_LON = 106.7009;
    private static final double SERVICE_RADIUS_METERS = 120_000.0;
    private static final long PRIMARY_STYLE_TIMEOUT_MS = 12_000L;
    private static final String PRIMARY_STYLE = "https://tiles.openfreemap.org/styles/liberty";
    private static final String FALLBACK_RASTER_STYLE = "{\"version\":8,\"name\":\"TNBANK CARTO\"," +
            "\"sources\":{\"carto\":{\"type\":\"raster\",\"tiles\":[" +
            "\"https://a.basemaps.cartocdn.com/light_all/{z}/{x}/{y}.png\"],\"tileSize\":256," +
            "\"maxzoom\":20,\"attribution\":\"© OpenStreetMap contributors © CARTO\"}}," +
            "\"layers\":[{\"id\":\"offline-background\",\"type\":\"background\"," +
            "\"paint\":{\"background-color\":\"#DDEEF2\"}}," +
            "{\"id\":\"carto\",\"type\":\"raster\",\"source\":\"carto\"}]}";
    private static final String OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright";

    private FragmentBranchMapBinding binding;
    private BranchMapViewModel viewModel;
    private MapLibreMap map;
    private boolean styleReady;
    private boolean usingFallbackStyle;
    private final Handler mapHandler = new Handler(Looper.getMainLooper());
    private final Runnable primaryStyleTimeout = () -> {
        if (binding != null && map != null && !styleReady && !usingFallbackStyle) {
            loadFallbackStyle();
        }
    };
    private final Runnable fallbackStyleTimeout = () -> {
        if (binding != null && usingFallbackStyle && !styleReady) {
            showBasemapError();
        }
    };
    private FusedLocationProviderClient locationClient;
    private double currentLat = FALLBACK_LAT;
    private double currentLon = FALLBACK_LON;
    private boolean fallbackLocation = true;
    private boolean outsideServiceArea;

    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) {
                    locate();
                } else {
                    useFallback(R.string.location_permission_denied);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        // Keep native map initialization scoped to the feature that needs it so app
        // startup and authentication do not depend on the map renderer.
        MapLibre.getInstance(requireContext().getApplicationContext());
        binding = FragmentBranchMapBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (!RootNavigator.requireRole(this, UserRole.CUSTOMER)) {
            return;
        }
        viewModel = new ViewModelProvider(this).get(BranchMapViewModel.class);
        locationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        binding.mapLibreMap.onCreate(savedInstanceState);
        binding.mapLibreMap.addOnDidFailLoadingMapListener(error -> {
            if (!usingFallbackStyle) {
                loadFallbackStyle();
            }
        });
        binding.mapLibreMap.getMapAsync(value -> {
            map = value;
            map.getUiSettings().setLogoEnabled(false);
            map.getUiSettings().setAttributionEnabled(false);
            map.getUiSettings().setRotateGesturesEnabled(false);
            loadPrimaryStyle();
        });
        binding.mapAttribution.setContentDescription(getString(R.string.map_attribution_content_description));
        binding.mapAttribution.setOnClickListener(ignored -> startActivity(
                new Intent(Intent.ACTION_VIEW, Uri.parse(OSM_COPYRIGHT))));
        binding.routeButton.setOnClickListener(ignored -> viewModel.route(currentLat, currentLon));
        binding.locationSettingsButton.setOnClickListener(ignored -> startActivity(
                new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        binding.retryMapButton.setOnClickListener(ignored -> {
            viewModel.load();
            requestLocation();
        });
        binding.mapStyleRetryButton.setOnClickListener(ignored -> loadPrimaryStyle());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.load();
    }

    private void loadPrimaryStyle() {
        if (map == null || binding == null) return;
        mapHandler.removeCallbacks(primaryStyleTimeout);
        mapHandler.removeCallbacks(fallbackStyleTimeout);
        styleReady = false;
        usingFallbackStyle = false;
        binding.mapTileError.setVisibility(View.GONE);
        binding.mapProgress.setVisibility(View.VISIBLE);
        map.setStyle(PRIMARY_STYLE, style -> onStyleReady());
        mapHandler.postDelayed(primaryStyleTimeout, PRIMARY_STYLE_TIMEOUT_MS);
    }

    private void loadFallbackStyle() {
        if (map == null || binding == null || usingFallbackStyle) return;
        mapHandler.removeCallbacks(primaryStyleTimeout);
        mapHandler.removeCallbacks(fallbackStyleTimeout);
        styleReady = false;
        usingFallbackStyle = true;
        binding.mapTileError.setVisibility(View.GONE);
        binding.mapProgress.setVisibility(View.VISIBLE);
        map.setStyle(new Style.Builder().fromJson(FALLBACK_RASTER_STYLE), style -> onStyleReady());
        mapHandler.postDelayed(fallbackStyleTimeout, PRIMARY_STYLE_TIMEOUT_MS);
    }

    private void onStyleReady() {
        if (binding == null) return;
        mapHandler.removeCallbacks(primaryStyleTimeout);
        mapHandler.removeCallbacks(fallbackStyleTimeout);
        styleReady = true;
        binding.mapProgress.setVisibility(View.GONE);
        binding.mapTileError.setVisibility(View.GONE);
        binding.mapAttribution.setText(usingFallbackStyle
                ? R.string.map_attribution_carto : R.string.map_attribution_openfreemap);
        render(viewModel.getState().getValue());
        requestLocation();
    }

    private void showBasemapError() {
        if (binding == null) return;
        styleReady = false;
        binding.mapProgress.setVisibility(View.GONE);
        binding.mapTileError.setVisibility(View.VISIBLE);
    }

    private void requestLocation() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            locate();
            return;
        }
        if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.location_permission_title)
                    .setMessage(R.string.location_permission_rationale)
                    .setPositiveButton(R.string.continue_label,
                            (dialog, which) -> permission.launch(Manifest.permission.ACCESS_FINE_LOCATION))
                    .setNegativeButton(R.string.use_fallback,
                            (dialog, which) -> useFallback(R.string.location_permission_denied))
                    .show();
        } else {
            permission.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void locate() {
        LocationManager manager = (LocationManager) requireContext()
                .getSystemService(android.content.Context.LOCATION_SERVICE);
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                && !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            binding.locationSettingsButton.setVisibility(View.VISIBLE);
            useFallback(R.string.location_disabled);
            return;
        }
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        binding.locationSettingsButton.setVisibility(View.GONE);
        CancellationTokenSource token = new CancellationTokenSource();
        locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, token.getToken())
                .addOnSuccessListener(location -> {
                    if (location == null) {
                        locationClient.getLastLocation().addOnSuccessListener(last -> {
                            if (last == null) {
                                useFallback(R.string.location_unavailable);
                            } else {
                                applyLocation(last);
                            }
                        });
                    } else {
                        applyLocation(location);
                    }
                })
                .addOnFailureListener(error -> useFallback(R.string.location_unavailable));
    }

    private void applyLocation(Location location) {
        double latitude = location.getLatitude();
        double longitude = location.getLongitude();
        currentLat = latitude;
        currentLon = longitude;
        fallbackLocation = false;
        outsideServiceArea = BranchMapViewModel.haversine(
                latitude, longitude, FALLBACK_LAT, FALLBACK_LON) > SERVICE_RADIUS_METERS;
        binding.mapStatus.setText(outsideServiceArea
                ? R.string.location_outside_service_area : R.string.location_ready);
        binding.routeButton.setEnabled(!outsideServiceArea);
        render(viewModel.getState().getValue());
    }

    private void useFallback(int message) {
        currentLat = FALLBACK_LAT;
        currentLon = FALLBACK_LON;
        fallbackLocation = true;
        outsideServiceArea = false;
        if (binding != null) {
            binding.routeButton.setEnabled(true);
            binding.mapStatus.setText(getString(R.string.location_fallback_status,
                    getString(message), getString(R.string.location_fallback)));
            render(viewModel.getState().getValue());
        }
    }

    private void render(BranchMapViewModel.State state) {
        if (binding == null || state == null) {
            return;
        }
        if (styleReady) {
            binding.mapProgress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
        }
        boolean hasError = !state.error.isEmpty();
        if (hasError) FeedbackRenderer.error(binding.mapError, state.error);
        else FeedbackRenderer.hide(binding.mapError);
        binding.retryMapButton.setVisibility(hasError ? View.VISIBLE : View.GONE);
        binding.routeNotice.setVisibility(state.routeEstimated ? View.VISIBLE : View.GONE);
        if (map == null || !styleReady) {
            return;
        }

        map.clear();
        LatLng user = new LatLng(currentLat, currentLon);
        IconFactory icons = IconFactory.getInstance(requireContext());
        Icon userIcon = icons.fromBitmap(drawableBitmap(R.drawable.ic_map_user_marker));
        Icon branchIcon = icons.fromBitmap(drawableBitmap(R.drawable.ic_map_branch_marker));
        map.addMarker(new MarkerOptions().position(user)
                .icon(userIcon)
                .title(getString(fallbackLocation
                        ? R.string.map_reference_location : R.string.your_location)));
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        bounds.include(user);
        for (Branch branch : state.branches) {
            LatLng point = new LatLng(branch.getLatitude(), branch.getLongitude());
            if (!outsideServiceArea) {
                bounds.include(point);
            }
            map.addMarker(new MarkerOptions()
                    .position(point)
                    .icon(branchIcon)
                    .title(branch.getName())
                    .snippet(getString(R.string.branch_marker_details,
                            branch.getAddress(), branch.getOpeningHours())));
        }
        if (state.route != null) {
            PolylineOptions line = new PolylineOptions()
                    .width(12f)
                    .color(ContextCompat.getColor(requireContext(), R.color.tnbank_navy));
            for (RoutePoint point : state.route.getPolyline()) {
                line.add(new LatLng(point.getLatitude(), point.getLongitude()));
            }
            map.addPolyline(line);
            Branch branch = state.route.getBranch();
            binding.routeResult.setText(getString(state.routeEstimated
                            ? R.string.route_result_estimated : R.string.route_result,
                    branch.getName(), state.route.getDistanceMeters() / 1000.0,
                    Math.max(1, state.route.getDurationSeconds() / 60)));
            binding.routeResult.setVisibility(View.VISIBLE);
        } else {
            binding.routeResult.setVisibility(View.GONE);
        }
        if (outsideServiceArea) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(user, 13.0));
        } else if (!state.branches.isEmpty()) {
            try {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 80));
            } catch (IllegalStateException ignored) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(user, 13.0));
            }
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(user, 13.0));
        }
    }

    private Bitmap drawableBitmap(@DrawableRes int resourceId) {
        Drawable source = ContextCompat.getDrawable(requireContext(), resourceId);
        if (source == null) {
            throw new IllegalArgumentException("Missing map marker resource " + resourceId);
        }
        Drawable drawable = DrawableCompat.wrap(source).mutate();
        int width = Math.max(1, drawable.getIntrinsicWidth());
        int height = Math.max(1, drawable.getIntrinsicHeight());
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (binding != null) {
            binding.mapLibreMap.onStart();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            binding.mapLibreMap.onResume();
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                locate();
            }
        }
    }

    @Override
    public void onPause() {
        if (binding != null) {
            binding.mapLibreMap.onPause();
        }
        super.onPause();
    }

    @Override
    public void onStop() {
        if (binding != null) {
            binding.mapLibreMap.onStop();
        }
        super.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (binding != null) {
            binding.mapLibreMap.onLowMemory();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding != null) {
            binding.mapLibreMap.onSaveInstanceState(outState);
        }
    }

    @Override
    public void onDestroyView() {
        if (binding != null) {
            binding.mapLibreMap.onDestroy();
        }
        mapHandler.removeCallbacks(primaryStyleTimeout);
        mapHandler.removeCallbacks(fallbackStyleTimeout);
        map = null;
        styleReady = false;
        binding = null;
        super.onDestroyView();
    }
}
