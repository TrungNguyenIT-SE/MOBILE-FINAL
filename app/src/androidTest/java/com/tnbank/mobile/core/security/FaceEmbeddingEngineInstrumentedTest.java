package com.tnbank.mobile.core.security;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class FaceEmbeddingEngineInstrumentedTest {
    @Test
    public void bundledMobileFaceNetModelLoadsOnAndroidRuntime() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        try (FaceEmbeddingEngine engine = new FaceEmbeddingEngine(context)) {
            assertNotNull(engine);
        }
    }

    @Test
    public void cccdImageIsNormalizedToBoundedJpeg() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        File source = new File(context.getCacheDir(), "cccd-large-source.png");
        Bitmap bitmap = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.rgb(225, 232, 228));
        try (FileOutputStream output = new FileOutputStream(source)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally {
            bitmap.recycle();
        }
        byte[] jpeg = KycImageProcessor.prepareJpeg(source);
        assertTrue(jpeg.length > 2);
        assertTrue(jpeg.length <= 2_000_000);
        assertTrue((jpeg[0] & 0xff) == 0xff && (jpeg[1] & 0xff) == 0xd8);
        assertTrue(source.delete() || !source.exists());
    }
}
