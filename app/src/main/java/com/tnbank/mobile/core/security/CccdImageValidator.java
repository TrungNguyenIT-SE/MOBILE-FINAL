package com.tnbank.mobile.core.security;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.IOException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** On-device structural/OCR validation for Vietnamese chip-based identity cards. */
public final class CccdImageValidator {
    public enum Side { FRONT, BACK }
    public enum Result { VALID, WRONG_SIDE, NOT_CCCD, UNREADABLE }

    public interface Callback {
        void onResult(@NonNull Result result);
    }

    private static final Pattern TWELVE_DIGIT_ID =
            Pattern.compile("(?<!\\d)\\d(?:[ .-]?\\d){11}(?!\\d)");

    private CccdImageValidator() { }

    public static void validate(@NonNull Context context, @NonNull File file,
                                @NonNull Side side, @NonNull Callback callback) {
        if (!file.isFile() || file.length() == 0) {
            callback.onResult(Result.UNREADABLE);
            return;
        }
        final InputImage image;
        try {
            image = InputImage.fromFilePath(context, Uri.fromFile(file));
        } catch (IOException | RuntimeException error) {
            callback.onResult(Result.UNREADABLE);
            return;
        }

        TextRecognizer recognizer = TextRecognition.getClient(
                TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(image)
                .addOnSuccessListener(text -> {
                    String normalized = normalize(text.getText());
                    if (side == Side.BACK) {
                        Result result = classifyBack(normalized);
                        recognizer.close();
                        callback.onResult(result);
                        return;
                    }
                    FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                            .setMinFaceSize(0.05f)
                            .build();
                    FaceDetector detector = FaceDetection.getClient(options);
                    detector.process(image)
                            .addOnSuccessListener(faces -> callback.onResult(
                                    classifyFront(normalized, faces.size())))
                            .addOnFailureListener(error -> callback.onResult(Result.UNREADABLE))
                            .addOnCompleteListener(ignored -> {
                                detector.close();
                                recognizer.close();
                            });
                })
                .addOnFailureListener(error -> {
                    recognizer.close();
                    callback.onResult(Result.UNREADABLE);
                });
    }

    static Result classifyFront(String text, int faceCount) {
        if (backScore(text) >= 2 && !hasFrontTitle(text)) return Result.WRONG_SIDE;
        boolean title = hasFrontTitle(text);
        boolean identityField = containsAny(text, "SO DINH DANH", "PERSONAL IDENTIFICATION")
                || TWELVE_DIGIT_ID.matcher(text).find();
        boolean personalField = containsAny(text, "HO CHU DEM", "FULL NAME",
                "NGAY THANG NAM SINH", "DATE OF BIRTH");
        return title && identityField && personalField && faceCount == 1
                ? Result.VALID : Result.NOT_CCCD;
    }

    static Result classifyBack(String text) {
        if (hasFrontTitle(text) && backScore(text) < 2) return Result.WRONG_SIDE;
        return backScore(text) >= 2 ? Result.VALID : Result.NOT_CCCD;
    }

    static String normalize(String input) {
        String decomposed = Normalizer.normalize(input == null ? "" : input,
                Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replace('Đ', 'D')
                .replaceAll("[^A-Z0-9<]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static boolean hasFrontTitle(String text) {
        return containsAny(text, "CAN CUOC", "IDENTITY CARD", "CITIZEN ID");
    }

    private static int backScore(String text) {
        int score = 0;
        if (containsAny(text, "NOI CU TRU", "PLACE OF RESIDENCE")) score++;
        if (containsAny(text, "NGAY THANG NAM CAP", "DATE OF ISSUE")) score++;
        if (containsAny(text, "BO CONG AN", "MINISTRY OF PUBLIC SECURITY")) score++;
        if (containsAny(text, "IDVNM", "<<<")) score++;
        return score;
    }

    private static boolean containsAny(String text, String... values) {
        for (String value : values) if (text.contains(value)) return true;
        return false;
    }
}
