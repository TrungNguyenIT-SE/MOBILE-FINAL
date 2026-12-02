package com.tnbank.mobile.core.security;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

public final class KycImageProcessor {
    private static final int MAX_DIMENSION = 1600;
    private static final int TARGET_BYTES = 1_500_000;
    private static final int MAX_BYTES = 2_000_000;

    private KycImageProcessor() { }

    public static byte[] prepareJpeg(File image) throws IOException {
        if (image == null || !image.isFile() || image.length() <= 0) {
            throw new IOException("Identity image is missing");
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(image.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Invalid identity image");
        }
        int sampleSize = 1;
        while (bounds.outWidth / sampleSize > MAX_DIMENSION
                || bounds.outHeight / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        Bitmap bitmap = BitmapFactory.decodeFile(image.getAbsolutePath(), options);
        if (bitmap == null) throw new IOException("Cannot decode identity image");
        try {
            int quality = 85;
            byte[] result;
            do {
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        throw new IOException("Cannot compress identity image");
                    }
                    result = output.toByteArray();
                }
                quality -= 10;
            } while (result.length > TARGET_BYTES && quality >= 45);
            if (result.length > MAX_BYTES) {
                throw new IOException("Compressed identity image is too large");
            }
            return result;
        } finally {
            bitmap.recycle();
        }
    }
}
