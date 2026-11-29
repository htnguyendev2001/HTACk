package com.example.bmi;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/** Debug-only Firebase initialization with the App Check debug provider. */
public final class HtvaCkApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp app = FirebaseApp.initializeApp(this);
        if (app != null) {
            FirebaseAppCheck.getInstance(app)
                    .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
            FirebaseFirestore.getInstance(app).setFirestoreSettings(
                    new FirebaseFirestoreSettings.Builder().setPersistenceEnabled(false).build());
        }
    }
}
