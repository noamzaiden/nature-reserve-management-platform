package com.reserve.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;

// Keeps the last feed on disk, so the app opens instantly and still works without signal inside a reserve
final class TravelerFeedStore {

    interface Listener {
        void onCachedFeedLoaded(TravelerFeed feed);

        void onFeedLoaded(TravelerFeed feed);

        void onFeedUnchanged();

        void onSyncFailed(Exception exception);
    }

    private static final String CACHE_FILE_NAME = "traveler_feed.json";
    private static final String PREFS_NAME = "traveler_feed";
    private static final String KEY_ETAG = "etag";
    private static final String KEY_FETCHED_AT = "fetched_at";

    private final File cacheFile;
    private final SharedPreferences preferences;
    private final ReserveApiClient apiClient;
    private final ExecutorService executorService;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean hasData;

    TravelerFeedStore(Context context, ReserveApiClient apiClient, ExecutorService executorService) {
        this.cacheFile = new File(context.getFilesDir(), CACHE_FILE_NAME);
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.apiClient = apiClient;
        this.executorService = executorService;
    }

    long getLastSyncMillis() {
        return preferences.getLong(KEY_FETCHED_AT, 0L);
    }

    void loadCached(Listener listener) {
        executorService.execute(() -> {
            if (!cacheFile.exists()) {
                return;
            }
            try {
                TravelerFeed feed = apiClient.parseFeed(readCacheFile(), getLastSyncMillis());
                hasData = true;
                mainHandler.post(() -> listener.onCachedFeedLoaded(feed));
            } catch (Exception exception) {
                // a damaged cache is simply replaced by the next sync
                clearCache();
            }
        });
    }

    void sync(Listener listener) {
        executorService.execute(() -> {
            try {
                // without local data a 304 would leave the app empty, so ask for the full feed
                String etag = hasData ? preferences.getString(KEY_ETAG, null) : null;
                ReserveApiClient.FeedResponse response = apiClient.fetchFeed(etag);
                long now = System.currentTimeMillis();

                if (response.isNotModified()) {
                    preferences.edit().putLong(KEY_FETCHED_AT, now).apply();
                    mainHandler.post(listener::onFeedUnchanged);
                    return;
                }

                TravelerFeed feed = apiClient.parseFeed(response.getBody(), now);
                writeCacheFile(response.getBody());
                preferences.edit()
                        .putString(KEY_ETAG, response.getEtag())
                        .putLong(KEY_FETCHED_AT, now)
                        .apply();
                hasData = true;
                mainHandler.post(() -> listener.onFeedLoaded(feed));
            } catch (Exception exception) {
                mainHandler.post(() -> listener.onSyncFailed(exception));
            }
        });
    }

    // Helper methods
    private String readCacheFile() throws IOException {
        try (InputStream input = new FileInputStream(cacheFile)) {
            byte[] bytes = new byte[(int) cacheFile.length()];
            int offset = 0;
            while (offset < bytes.length) {
                int read = input.read(bytes, offset, bytes.length - offset);
                if (read < 0) {
                    break;
                }
                offset += read;
            }
            return new String(bytes, 0, offset, StandardCharsets.UTF_8);
        }
    }

    // write to a temporary file first, so a crash never leaves a half-written cache
    private void writeCacheFile(String json) throws IOException {
        File tempFile = new File(cacheFile.getParentFile(), CACHE_FILE_NAME + ".tmp");
        try (OutputStream output = new FileOutputStream(tempFile)) {
            output.write(json.getBytes(StandardCharsets.UTF_8));
        }
        if (!tempFile.renameTo(cacheFile)) {
            throw new IOException("Could not save the feed cache");
        }
    }

    private void clearCache() {
        if (cacheFile.exists() && !cacheFile.delete()) {
            cacheFile.deleteOnExit();
        }
        preferences.edit().clear().apply();
    }
}
