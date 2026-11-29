package com.tnbank.mobile.ui.navigation;

import android.Manifest;import android.content.Intent;import android.content.pm.PackageManager;import android.location.Location;
import android.location.LocationManager;import android.os.Bundle;import android.provider.Settings;import android.view.LayoutInflater;import android.view.View;import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;import androidx.annotation.Nullable;import androidx.core.content.ContextCompat;import androidx.fragment.app.Fragment;import androidx.lifecycle.ViewModelProvider;
import com.google.android.gms.location.FusedLocationProviderClient;import com.google.android.gms.location.LocationServices;import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;import com.google.android.gms.maps.GoogleMap;import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;import com.google.android.gms.maps.model.LatLng;import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;import com.google.android.gms.maps.model.PolylineOptions;import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.gms.tasks.CancellationTokenSource;import com.tnbank.mobile.BuildConfig;import com.tnbank.mobile.R;
import com.tnbank.mobile.databinding.FragmentBranchMapBinding;import com.tnbank.mobile.domain.model.Branch;import com.tnbank.mobile.domain.model.RoutePoint;
import com.tnbank.mobile.domain.model.UserRole;import java.util.Locale;

public final class BranchMapFragment extends Fragment{
    private static final double FALLBACK_LAT=10.7769,FALLBACK_LON=106.7009;
    private FragmentBranchMapBinding binding;private BranchMapViewModel viewModel;private GoogleMap map;
    private FusedLocationProviderClient locationClient;private double currentLat=FALLBACK_LAT,currentLon=FALLBACK_LON;
    private final ActivityResultLauncher<String>permission=registerForActivityResult(new ActivityResultContracts.RequestPermission(),granted->{if(granted)locate();else useFallback(R.string.location_permission_denied);});
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater i,@Nullable ViewGroup c,@Nullable Bundle s){binding=FragmentBranchMapBinding.inflate(i,c,false);return binding.getRoot();}
    @Override public void onViewCreated(@NonNull View v,@Nullable Bundle s){if(!RootNavigator.requireRole(this, UserRole.CUSTOMER))return;viewModel=new ViewModelProvider(this).get(BranchMapViewModel.class);locationClient= LocationServices.getFusedLocationProviderClient(requireActivity());
        SupportMapFragment mapFragment=(SupportMapFragment)getChildFragmentManager().findFragmentById(R.id.googleMap);if(mapFragment!=null)mapFragment.getMapAsync(value->{map=value;render(viewModel.getState().getValue());requestLocation();});
        binding.routeButton.setOnClickListener(x->viewModel.route(currentLat,currentLon));binding.locationSettingsButton.setOnClickListener(x->startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        binding.retryMapButton.setOnClickListener(x->{viewModel.load();requestLocation();});viewModel.getState().observe(getViewLifecycleOwner(),this::render);viewModel.load();
        if(!BuildConfig.MAPS_CONFIGURED)binding.mapStatus.setText(R.string.maps_key_missing);}
    private void requestLocation(){if(ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED){locate();return;}
        if(shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)){new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.location_permission_title).setMessage(R.string.location_permission_rationale).setPositiveButton(R.string.continue_label,(d,w)->permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)).setNegativeButton(R.string.use_fallback,(d,w)->useFallback(R.string.location_permission_denied)).show();}
        else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION);}
    private void locate(){LocationManager manager=(LocationManager)requireContext().getSystemService(android.content.Context.LOCATION_SERVICE);if(!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)&&!manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)){binding.locationSettingsButton.setVisibility(View.VISIBLE);useFallback(R.string.location_disabled);return;}
        if(ContextCompat.checkSelfPermission(requireContext(),Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;binding.locationSettingsButton.setVisibility(View.GONE);CancellationTokenSource token=new CancellationTokenSource();
        locationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY,token.getToken()).addOnSuccessListener(location->{if(location==null)locationClient.getLastLocation().addOnSuccessListener(last->{if(last==null)useFallback(R.string.location_unavailable);else applyLocation(last);});else applyLocation(location);}).addOnFailureListener(e->useFallback(R.string.location_unavailable));}
    private void applyLocation(Location location){currentLat=location.getLatitude();currentLon=location.getLongitude();binding.mapStatus.setText(R.string.location_ready);render(viewModel.getState().getValue());}
    private void useFallback(int message){currentLat=FALLBACK_LAT;currentLon=FALLBACK_LON;if(binding!=null){binding.mapStatus.setText(getString(R.string.location_fallback_status,getString(message),getString(R.string.location_fallback)));render(viewModel.getState().getValue());}}
    private void render(BranchMapViewModel.State state){if(binding==null||state==null)return;binding.mapProgress.setVisibility(state.loading?View.VISIBLE:View.GONE);boolean hasError=!state.error.isEmpty();binding.mapError.setText(hasError?getString(R.string.error_message_format,state.error):"");binding.mapError.setVisibility(hasError?View.VISIBLE:View.GONE);binding.retryMapButton.setVisibility(hasError?View.VISIBLE:View.GONE);if(map==null)return;map.clear();LatLng user=new LatLng(currentLat,currentLon);map.addMarker(new MarkerOptions().position(user).title(getString(R.string.your_location)).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
        LatLngBounds.Builder bounds=new LatLngBounds.Builder();bounds.include(user);for(Branch b:state.branches){LatLng p=new LatLng(b.getLatitude(),b.getLongitude());bounds.include(p);map.addMarker(new MarkerOptions().position(p).title(b.getName()).snippet(getString(R.string.branch_marker_details,b.getAddress(),b.getOpeningHours())));}
        if(state.route!=null){PolylineOptions line=new PolylineOptions().width(12f).color(ContextCompat.getColor(requireContext(),R.color.tnbank_navy));for(RoutePoint p:state.route.getPolyline())line.add(new LatLng(p.getLatitude(),p.getLongitude()));map.addPolyline(line);Branch b=state.route.getBranch();binding.routeResult.setText(getString(R.string.route_result,b.getName(),state.route.getDistanceMeters()/1000.0,Math.max(1,state.route.getDurationSeconds()/60)));}
        if(!state.branches.isEmpty())try{map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(),80));}catch(IllegalStateException ignored){map.moveCamera(CameraUpdateFactory.newLatLngZoom(user,13f));}}
    @Override public void onResume(){super.onResume();if(binding!=null&&ContextCompat.checkSelfPermission(requireContext(),Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)locate();}
    @Override public void onDestroyView(){binding=null;map=null;super.onDestroyView();}
}
