package com.reserve.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

// Keeps the signed-in ranger's token in the app's private storage; travelers never have one
final class RangerSession {

    private static final String PREFS_NAME = "ranger_session";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_EXPIRES_AT = "expires_at";

    private final SharedPreferences preferences;

    RangerSession(Context context) {
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    void save(String token, String email) {
        preferences.edit()
                .putString(KEY_TOKEN, token)
                .putString(KEY_EMAIL, email)
                .putLong(KEY_EXPIRES_AT, readExpiryMillis(token))
                .apply();
    }

    void clear() {
        preferences.edit().clear().apply();
    }

    // an expired token is treated as signed out, so the app never shows ranger tools it cannot use
    boolean isSignedIn() {
        String token = preferences.getString(KEY_TOKEN, null);
        long expiresAt = preferences.getLong(KEY_EXPIRES_AT, 0L);
        return token != null && (expiresAt == 0L || expiresAt > System.currentTimeMillis());
    }

    String getToken() {
        return isSignedIn() ? preferences.getString(KEY_TOKEN, null) : null;
    }

    String getEmail() {
        return preferences.getString(KEY_EMAIL, "");
    }

    // Helper methods
    private long readExpiryMillis(String token) {
        try {
            String[] parts = token.split("\\.");
            byte[] payload = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP);
            long expirySeconds = new JSONObject(new String(payload, StandardCharsets.UTF_8)).optLong("exp", 0L);
            return expirySeconds * 1000L;
        } catch (Exception exception) {
            return 0L;
        }
    }
}
