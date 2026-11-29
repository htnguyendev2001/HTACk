package com.example.bmi;

import android.app.Application;

import com.google.firebase.FirebaseApp;

/** Initializes the shared Firebase project before teacher authentication or Firestore access. */
public final class HtvaCkApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp.initializeApp(this);
    }
}
