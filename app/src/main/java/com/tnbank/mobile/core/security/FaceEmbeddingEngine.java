package com.tnbank.mobile.core.security;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.face.FaceLandmark;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;

import java.io.FileInputStream;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Produces an L2-normalized 128-dimensional MobileFaceNet descriptor. */
public final class FaceEmbeddingEngine implements AutoCloseable {
    public static final int EMBEDDING_SIZE = 128;
    private static final int INPUT_SIZE = 112;
    private final Interpreter interpreter;

    public FaceEmbeddingEngine(Context context) throws Exception {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(2);
        interpreter = new Interpreter(loadModel(context), options);
        validateModelContract();
    }

    public float[] embed(Bitmap source) throws Exception {
        if (source == null || source.getWidth() < 240 || source.getHeight() < 240) {
            throw new IllegalArgumentException("Face frame is too small");
        }
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.22f)
                .build();
        FaceDetector detector = FaceDetection.getClient(options);
        Face face;
        try {
            List<Face> faces = Tasks.await(detector.process(InputImage.fromBitmap(source, 0)));
            if (faces.size() != 1) {
                throw new IllegalArgumentException("Exactly one face is required");
            }
            face = faces.get(0);
        } finally {
            detector.close();
        }
        if (Math.abs(face.getHeadEulerAngleX()) > 12f ||
                Math.abs(face.getHeadEulerAngleY()) > 12f ||
                Math.abs(face.getHeadEulerAngleZ()) > 18f) {
            throw new IllegalArgumentException("Face must be centered");
        }
        Rect box = squareCrop(face.getBoundingBox(), source.getWidth(), source.getHeight());
        if (box.width() < source.getWidth() * 0.20f) {
            throw new IllegalArgumentException("Face is too far from camera");
        }
        Bitmap aligned = alignFace(source, face, box);
        try {
            float[][][][] tensor = rgbNchw(aligned);
            float[][] output = new float[2][EMBEDDING_SIZE];
            Map<Integer, Object> outputs = new HashMap<>();
            outputs.put(0, output);
            // Qualcomm's exported graph accepts two faces at once. Sending the
            // same normalized crop twice produces one deterministic descriptor.
            interpreter.runForMultipleInputsOutputs(new Object[]{tensor, tensor}, outputs);
            return l2Normalize(output[0]);
        } finally {
            aligned.recycle();
        }
    }

    private static Bitmap alignFace(Bitmap source, Face face, Rect fallbackBox) {
        FaceLandmark firstEyeLandmark = face.getLandmark(FaceLandmark.LEFT_EYE);
        FaceLandmark secondEyeLandmark = face.getLandmark(FaceLandmark.RIGHT_EYE);
        FaceLandmark noseLandmark = face.getLandmark(FaceLandmark.NOSE_BASE);
        if (firstEyeLandmark == null || secondEyeLandmark == null || noseLandmark == null) {
            Bitmap crop = Bitmap.createBitmap(source, fallbackBox.left, fallbackBox.top,
                    fallbackBox.width(), fallbackBox.height());
            Bitmap scaled = Bitmap.createScaledBitmap(crop, INPUT_SIZE, INPUT_SIZE, true);
            if (crop != scaled) crop.recycle();
            return scaled;
        }
        PointF firstEye = firstEyeLandmark.getPosition();
        PointF secondEye = secondEyeLandmark.getPosition();
        PointF imageLeftEye = firstEye.x <= secondEye.x ? firstEye : secondEye;
        PointF imageRightEye = firstEye.x <= secondEye.x ? secondEye : firstEye;
        PointF nose = noseLandmark.getPosition();
        float[] sourcePoints = {
                imageLeftEye.x, imageLeftEye.y,
                imageRightEye.x, imageRightEye.y,
                nose.x, nose.y
        };
        float[] destinationPoints = {38f, 42f, 74f, 42f, 56f, 64f};
        Matrix transform = new Matrix();
        if (!transform.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 3)) {
            throw new IllegalStateException("Cannot align face landmarks");
        }
        Bitmap aligned = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(aligned);
        canvas.drawColor(Color.BLACK);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(source, transform, paint);
        return aligned;
    }

    private static float[][][][] rgbNchw(Bitmap bitmap) {
        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        float[][][][] input = new float[1][3][INPUT_SIZE][INPUT_SIZE];
        for (int y = 0; y < INPUT_SIZE; y++) {
            for (int x = 0; x < INPUT_SIZE; x++) {
                int color = pixels[y * INPUT_SIZE + x];
                input[0][0][y][x] = ((color >> 16) & 0xff) / 255f;
                input[0][1][y][x] = ((color >> 8) & 0xff) / 255f;
                input[0][2][y][x] = (color & 0xff) / 255f;
            }
        }
        return input;
    }

    private static Rect squareCrop(Rect face, int width, int height) {
        int size = Math.round(Math.max(face.width(), face.height()) * 1.28f);
        size = Math.min(size, Math.min(width, height));
        int centerX = face.centerX();
        int centerY = face.centerY();
        int left = Math.max(0, Math.min(width - size, centerX - size / 2));
        int top = Math.max(0, Math.min(height - size, centerY - size / 2));
        return new Rect(left, top, left + size, top + size);
    }

    private static float[] l2Normalize(float[] values) {
        double sum = 0;
        for (float value : values) sum += value * value;
        double norm = Math.sqrt(sum);
        if (!Double.isFinite(norm) || norm < 1e-8) {
            throw new IllegalStateException("Face descriptor is invalid");
        }
        float[] normalized = new float[values.length];
        for (int index = 0; index < values.length; index++) {
            normalized[index] = (float) (values[index] / norm);
        }
        return normalized;
    }

    private void validateModelContract() {
        int[] expectedInput = {1, 3, INPUT_SIZE, INPUT_SIZE};
        int[] expectedOutput = {2, EMBEDDING_SIZE};
        if (interpreter.getInputTensorCount() != 2
                || interpreter.getOutputTensorCount() != 1
                || interpreter.getInputTensor(0).dataType() != DataType.FLOAT32
                || interpreter.getInputTensor(1).dataType() != DataType.FLOAT32
                || interpreter.getOutputTensor(0).dataType() != DataType.FLOAT32
                || !Arrays.equals(interpreter.getInputTensor(0).shape(), expectedInput)
                || !Arrays.equals(interpreter.getInputTensor(1).shape(), expectedInput)
                || !Arrays.equals(interpreter.getOutputTensor(0).shape(), expectedOutput)) {
            interpreter.close();
            throw new IllegalStateException("Unsupported MobileFaceNet tensor contract");
        }
    }

    private static MappedByteBuffer loadModel(Context context) throws Exception {
        try (AssetFileDescriptor descriptor = context.getAssets().openFd("mobile_facenet.tflite");
             FileInputStream stream = new FileInputStream(descriptor.getFileDescriptor());
             FileChannel channel = stream.getChannel()) {
            return channel.map(FileChannel.MapMode.READ_ONLY, descriptor.getStartOffset(),
                    descriptor.getDeclaredLength());
        }
    }

    @Override public void close() { interpreter.close(); }
}
