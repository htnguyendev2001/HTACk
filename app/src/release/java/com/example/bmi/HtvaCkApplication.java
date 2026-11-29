package com.example.bmi;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Release Firebase initialization with Play Integrity App Check. */
public final class HtvaCkApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp app = FirebaseApp.initializeApp(this);
        if (app != null) {
            FirebaseFirestore.getInstance(app).setFirestoreSettings(
                    new FirebaseFirestoreSettings.Builder().setPersistenceEnabled(false).build());
            FirebaseAppCheck.getInstance(app)
                    .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance());
        }
    }
}
