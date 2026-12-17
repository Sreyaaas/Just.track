package com.justtrack.app

/** Tests start past the first-launch question, as if it had been answered with the usual set. */
class TestApp : JustTrackApp() {
    override fun onCreate() {
        getSharedPreferences("just_track_prefs", MODE_PRIVATE).edit().putBoolean("features_picked", true).commit()
        super.onCreate()
    }
}
