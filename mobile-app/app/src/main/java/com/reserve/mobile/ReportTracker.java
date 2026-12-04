package com.reserve.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;

// Remembers the reports sent from this device and follows their status, without any account
final class ReportTracker {

    interface Listener {
        void onReportsChanged(List<TrackedReport> reports);
    }

    private static final String PREFS_NAME = "my_reports";
    private static final String KEY_REPORTS = "reports";
    private static final int MAX_REPORTS = 20;
    private static final long KEEP_MS = 30L * 24L * 60L * 60L * 1000L;

    private final SharedPreferences preferences;
    private final ReportApiClient apiClient;
    private final ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    ReportTracker(Context context, ReportApiClient apiClient, ExecutorService executor) {
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.apiClient = apiClient;
        this.executor = executor;
    }

    // newest first
    synchronized List<TrackedReport> getReports() {
        List<TrackedReport> reports = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(preferences.getString(KEY_REPORTS, "[]"));
            long oldestKept = System.currentTimeMillis() - KEEP_MS;
            for (int index = 0; index < array.length() && reports.size() < MAX_REPORTS; index++) {
                TrackedReport report = fromJson(array.getJSONObject(index));
                if (TimeUtils.parseServerTimeMillis(report.getSentAt()) >= oldestKept) {
                    reports.add(report);
                }
            }
        } catch (JSONException exception) {
            // a damaged list is dropped rather than crashing the app
        }
        return reports;
    }

    synchronized void add(ReportApiClient.Receipt receipt) {
        if (receipt == null || receipt.getTrackingToken().isEmpty()) {
            return;
        }
        List<TrackedReport> reports = getReports();
        reports.add(0, new TrackedReport(receipt.getId(), receipt.getTrackingToken(), receipt.getType(),
                receipt.getStatus(), receipt.getCreatedAt(), receipt.getCreatedAt()));
        save(reports);
    }

    // asks the server only while some report is still open; handled reports never change again
    void refresh(Listener listener) {
        List<TrackedReport> reports = getReports();
        List<TrackedReport> open = new ArrayList<>();
        for (TrackedReport report : reports) {
            if (!report.isHandled()) {
                open.add(report);
            }
        }
        if (open.isEmpty()) {
            return;
        }
        executor.execute(() -> {
            try {
                List<TrackedReport> updated = apiClient.fetchStatuses(open);
                List<TrackedReport> merged = merge(updated);
                mainHandler.post(() -> listener.onReportsChanged(merged));
            } catch (Exception exception) {
                // statuses are refreshed again on the next sync
            }
        });
    }

    // Helper methods
    private synchronized List<TrackedReport> merge(List<TrackedReport> updated) {
        List<TrackedReport> reports = getReports();
        for (int index = 0; index < reports.size(); index++) {
            for (TrackedReport fresh : updated) {
                if (fresh.getId() == reports.get(index).getId()) {
                    reports.set(index, reports.get(index).withStatus(fresh.getStatus(), fresh.getUpdatedAt()));
                }
            }
        }
        save(reports);
        return reports;
    }

    private void save(List<TrackedReport> reports) {
        JSONArray array = new JSONArray();
        try {
            for (int index = 0; index < reports.size() && index < MAX_REPORTS; index++) {
                array.put(toJson(reports.get(index)));
            }
        } catch (JSONException exception) {
            return;
        }
        preferences.edit().putString(KEY_REPORTS, array.toString()).apply();
    }

    private JSONObject toJson(TrackedReport report) throws JSONException {
        return new JSONObject()
                .put("id", report.getId())
                .put("token", report.getToken())
                .put("type", report.getType())
                .put("status", report.getStatus())
                .put("sentAt", report.getSentAt())
                .put("updatedAt", report.getUpdatedAt());
    }

    private TrackedReport fromJson(JSONObject json) {
        return new TrackedReport(json.optLong("id"), json.optString("token"), json.optString("type"),
                json.optString("status"), json.optString("sentAt"), json.optString("updatedAt"));
    }
}
