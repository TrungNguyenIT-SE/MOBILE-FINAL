package com.tnbank.mobile.ui.security;

import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.tnbank.mobile.R;
import com.tnbank.mobile.core.security.FaceEmbeddingEngine;
import com.tnbank.mobile.databinding.DialogFaceLivenessBinding;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Active motion challenge for presentation/demo purposes. ML Kit detects pose;
 * it does not recognize identity. A successful challenge must still be followed
 * against the server-side eKYC template before a high-value transaction can continue.
 */
@androidx.annotation.OptIn(markerClass = androidx.camera.core.ExperimentalGetImage.class)
public final class FaceLivenessDialogFragment extends DialogFragment {
    public static final String RESULT_KEY = "tnbank.face_liveness.result";
    public static final String RESULT_PASSED = "passed";
    public static final String RESULT_EMBEDDING = "embedding";

    private enum Direction { LEFT, RIGHT, UP, DOWN }

    private DialogFaceLivenessBinding binding;
    private ProcessCameraProvider cameraProvider;
    private FaceDetector detector;
    private final ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean processing = new AtomicBoolean(false);
    private final List<Direction> directions = new ArrayList<>();
    private CountDownTimer timer;
    private int directionIndex;
    private int stableFrames;
    private boolean waitingForCenter = true;
    private boolean movementsComplete;
    private boolean embeddingInProgress;
    private boolean completed;
    private boolean cameraStreaming;
    private boolean invertAnalysisYaw;
    @Nullable private Integer trackingId;

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = DialogFaceLivenessBinding.inflate(LayoutInflater.from(requireContext()));
        directions.add(Direction.LEFT);
        directions.add(Direction.RIGHT);
        directions.add(Direction.UP);
        directions.add(Direction.DOWN);
        Collections.shuffle(directions, new SecureRandom());

        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.22f)
                .enableTracking()
                .build();
        detector = FaceDetection.getClient(options);
        binding.cancelButton.setOnClickListener(ignored -> dismiss());
        showCenterInstruction();
        binding.statusText.setText(R.string.face_liveness_camera_starting);

        Dialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(binding.getRoot())
                .create();
        dialog.setOnShowListener(ignored -> {
            configureWindow(dialog.getWindow());
            startCamera();
        });
        dialog.setCanceledOnTouchOutside(false);
        return dialog;
    }

    private void configureWindow(@Nullable Window window) {
        if (window == null) return;
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            if (!isAdded() || binding == null || completed) return;
            try {
                cameraProvider = future.get();
                if (!tryBindCamera(CameraSelector.DEFAULT_FRONT_CAMERA, true)
                        && !tryBindCamera(CameraSelector.DEFAULT_BACK_CAMERA, false)) {
                    throw new IllegalStateException("No usable camera");
                }
            } catch (Exception error) {
                showFatal(R.string.face_liveness_camera_error);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private boolean tryBindCamera(@NonNull CameraSelector selector, boolean frontFacing) {
        if (cameraProvider == null || binding == null) return false;
        try {
            if (!cameraProvider.hasCamera(selector)) return false;
            Preview preview = new Preview.Builder().build();
            preview.setSurfaceProvider(binding.cameraPreview.getSurfaceProvider());
            // A host webcam exposed as BACK by the Android emulator is still mirrored by
            // the host camera pipeline. Correct both normal front cameras and AVD webcams.
            boolean emulatorWebcam = !frontFacing && isProbablyEmulator();
            binding.cameraPreview.setScaleX(frontFacing || emulatorWebcam ? -1f : 1f);
            // The AVD host webcam mirrors the raw analysis frame even though CameraX exposes
            // it as BACK. Preview is corrected above, so yaw must be corrected separately.
            invertAnalysisYaw = emulatorWebcam;
            binding.cameraPreview.getPreviewStreamState().observe(this, state -> {
                if (state != PreviewView.StreamState.STREAMING || cameraStreaming
                        || binding == null) return;
                cameraStreaming = true;
                binding.cameraLoadingGroup.setVisibility(android.view.View.GONE);
                showCenterInstruction();
                startTimeout();
            });
            ImageAnalysis analysis = new ImageAnalysis.Builder()
                    .setTargetResolution(new Size(640, 480))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();
            analysis.setAnalyzer(analysisExecutor, this::analyze);
            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(this, selector, preview, analysis);
            return true;
        } catch (Exception error) {
            cameraProvider.unbindAll();
            return false;
        }
    }

    private void analyze(@NonNull ImageProxy proxy) {
        if (!cameraStreaming || completed || !processing.compareAndSet(false, true)) {
            proxy.close();
            return;
        }
        android.media.Image mediaImage = proxy.getImage();
        if (mediaImage == null) {
            processing.set(false);
            proxy.close();
            return;
        }
        InputImage image = InputImage.fromMediaImage(mediaImage,
                proxy.getImageInfo().getRotationDegrees());
        detector.process(image)
                .addOnSuccessListener(analysisExecutor, faces -> evaluate(faces, proxy.getWidth()))
                .addOnFailureListener(analysisExecutor,
                        error -> postStatus(R.string.face_liveness_detection_error))
                .addOnCompleteListener(analysisExecutor, ignored -> {
                    processing.set(false);
                    proxy.close();
                });
    }

    private static boolean isProbablyEmulator() {
        return Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for")
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.PRODUCT.contains("sdk");
    }

    private void evaluate(List<Face> faces, int imageWidth) {
        if (completed) return;
        if (faces.size() != 1) {
            stableFrames = 0;
            postStatus(faces.isEmpty() ? R.string.face_liveness_no_face
                    : R.string.face_liveness_multiple_faces);
            return;
        }
        Face face = faces.get(0);
        if (face.getBoundingBox().width() < imageWidth * 0.22f) {
            stableFrames = 0;
            postStatus(R.string.face_liveness_move_closer);
            return;
        }
        Integer currentTrackingId = face.getTrackingId();
        if (trackingId != null && currentTrackingId != null &&
                !trackingId.equals(currentTrackingId)) {
            resetChallenge();
            postStatus(R.string.face_liveness_face_changed);
            trackingId = currentTrackingId;
            return;
        }
        if (trackingId == null && currentTrackingId != null) trackingId = currentTrackingId;

        float pitch = face.getHeadEulerAngleX();
        float rawYaw = face.getHeadEulerAngleY();
        float yaw = invertAnalysisYaw ? -rawYaw : rawYaw;
        float roll = face.getHeadEulerAngleZ();
        boolean poseMatches;
        if (waitingForCenter) {
            poseMatches = Math.abs(pitch) <= 10f && Math.abs(yaw) <= 10f &&
                    Math.abs(roll) <= 18f;
        } else {
            Direction direction = directions.get(directionIndex);
            switch (direction) {
                case LEFT: poseMatches = yaw <= -17f; break;
                case RIGHT: poseMatches = yaw >= 17f; break;
                case UP: poseMatches = pitch >= 13f; break;
                case DOWN: poseMatches = pitch <= -13f; break;
                default: poseMatches = false;
            }
        }
        if (!poseMatches) {
            stableFrames = 0;
            postStatus(waitingForCenter ? R.string.face_liveness_center_hint
                    : R.string.face_liveness_hold_pose);
            return;
        }
        stableFrames++;
        postStatus(R.string.face_liveness_hold_still);
        if (stableFrames < 4) return;
        stableFrames = 0;
        if (waitingForCenter) {
            if (movementsComplete) {
                captureFaceTemplate();
                return;
            }
            waitingForCenter = false;
            postInstruction(directionText(directions.get(directionIndex)));
            return;
        }
        directionIndex++;
        postProgress(directionIndex);
        if (directionIndex >= directions.size()) {
            movementsComplete = true;
            waitingForCenter = true;
            postInstruction(getString(R.string.face_liveness_final_center));
        } else {
            waitingForCenter = true;
            postInstruction(getString(R.string.face_liveness_return_center));
        }
    }

    private void resetChallenge() {
        directionIndex = 0;
        stableFrames = 0;
        waitingForCenter = true;
        movementsComplete = false;
        embeddingInProgress = false;
        postProgress(0);
        postInstruction(getString(R.string.face_liveness_center_instruction));
    }

    private void captureFaceTemplate() {
        if (embeddingInProgress) return;
        embeddingInProgress = true;
        completed = true;
        requireActivity().runOnUiThread(() -> {
            if (binding == null) return;
            binding.instructionText.setText(R.string.face_liveness_creating_template);
            binding.statusText.setText(R.string.face_liveness_hold_still);
            Bitmap frame = binding.cameraPreview.getBitmap();
            stopResources();
            if (frame == null) {
                showFatal(R.string.face_liveness_template_error);
                return;
            }
            analysisExecutor.execute(() -> {
                try (FaceEmbeddingEngine engine = new FaceEmbeddingEngine(requireContext())) {
                    float[] embedding = engine.embed(frame);
                    completeChallenge(embedding);
                } catch (Exception error) {
                    showFatal(R.string.face_liveness_template_error);
                } finally {
                    frame.recycle();
                }
            });
        });
    }

    private void completeChallenge(float[] embedding) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (binding == null) return;
            binding.challengeProgress.setProgress(4, true);
            binding.instructionText.setText(R.string.face_liveness_success);
            binding.statusText.setText(R.string.face_liveness_continue_biometric);
            Bundle result = new Bundle();
            result.putBoolean(RESULT_PASSED, true);
            result.putFloatArray(RESULT_EMBEDDING, embedding);
            getParentFragmentManager().setFragmentResult(RESULT_KEY, result);
            binding.getRoot().postDelayed(this::dismissAllowingStateLoss, 650);
        });
    }

    private void showCenterInstruction() {
        binding.instructionText.setText(R.string.face_liveness_center_instruction);
        binding.statusText.setText(R.string.face_liveness_center_hint);
    }

    private String directionText(Direction direction) {
        switch (direction) {
            case LEFT: return getString(R.string.face_liveness_look_left);
            case RIGHT: return getString(R.string.face_liveness_look_right);
            case UP: return getString(R.string.face_liveness_look_up);
            case DOWN: return getString(R.string.face_liveness_look_down);
            default: return "";
        }
    }

    private void startTimeout() {
        if (timer != null) timer.cancel();
        timer = new CountDownTimer(35_000, 1_000) {
            @Override public void onTick(long remaining) {
                if (binding != null) binding.countdownText.setText(
                        getString(R.string.face_liveness_seconds, remaining / 1_000));
            }

            @Override public void onFinish() {
                if (!completed) showFatal(R.string.face_liveness_timeout);
            }
        }.start();
    }

    private void showFatal(int message) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (binding == null) return;
            binding.statusText.setText(message);
            binding.statusText.setTextColor(ContextCompat.getColor(requireContext(),
                    R.color.tnbank_error));
            binding.cancelButton.setText(R.string.close_action);
            binding.cameraLoadingGroup.setVisibility(android.view.View.GONE);
            stopResources();
        });
    }

    private void postInstruction(String message) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (binding != null) binding.instructionText.setText(message);
        });
    }

    private void postStatus(int message) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (binding != null) binding.statusText.setText(message);
        });
    }

    private void postProgress(int progress) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> {
            if (binding != null) binding.challengeProgress.setProgress(progress, true);
        });
    }

    private void stopResources() {
        if (timer != null) { timer.cancel(); timer = null; }
        if (cameraProvider != null) cameraProvider.unbindAll();
        cameraStreaming = false;
    }

    @Override public void onDismiss(@NonNull DialogInterface dialog) {
        stopResources();
        if (detector != null) detector.close();
        analysisExecutor.shutdownNow();
        binding = null;
        super.onDismiss(dialog);
    }
}
