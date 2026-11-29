package com.tnbank.mobile;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.FirebaseApp;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class ApplicationContextTest {
    @Test
    public void applicationId_matchesDebugVariant() {
        Context context = ApplicationProvider.getApplicationContext();
        assertEquals("com.tnbank.mobile.debug", context.getPackageName());
    }

    @Test
    public void firebase_usesDevelopmentProject() {
        FirebaseApp firebaseApp = FirebaseApp.getInstance();
        assertEquals("tnbank-c223d", firebaseApp.getOptions().getProjectId());
    }
}
