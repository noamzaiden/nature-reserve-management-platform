package com.reserve.mobile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;

// The ranger part of the backend: sign-in, shift, availability, and assignments
final class RangerApiClient {

    private static final String RANGER_ROLE = "RANGER";

    // only ranger accounts may use the app's sign-in; staff use the web dashboard
    String signIn(String email, String password) throws IOException, JSONException {
        JSONObject body = new JSONObject().put("email", email).put("password", password);
        JSONObject response = new JSONObject(ApiHttp.sendJson("POST", ApiHttp.apiRoot() + "/auth/login", null, body.toString()));
        if (!RANGER_ROLE.equals(response.optString("role"))) {
            throw new ApiHttp.ApiException(403, "This sign-in is for rangers. Reserve staff use the web dashboard.");
        }
        return response.getString("token");
    }

    // sends the last ETag, so an unchanged state costs an empty 304
    MeResponse fetchMe(String token, String etag) throws IOException, JSONException {
        HttpURLConnection connection = ApiHttp.open(ApiHttp.apiRoot() + "/ranger/me", "GET", ApiHttp.READ_TIMEOUT_MS);
        connection.setRequestProperty("Authorization", "Bearer " + token);
        if (etag != null) {
            connection.setRequestProperty("If-None-Match", etag);
        }
        try {
            if (connection.getResponseCode() == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return new MeResponse(null, etag);
            }
            ApiHttp.requireSuccess(connection);
            return new MeResponse(parseProfile(new JSONObject(ApiHttp.readBody(connection))), connection.getHeaderField("ETag"));
        } finally {
            connection.disconnect();
        }
    }

    RangerProfile startShift(String token) throws IOException, JSONException {
        return post(token, "/ranger/me/shift/start", null);
    }

    RangerProfile endShift(String token) throws IOException, JSONException {
        return post(token, "/ranger/me/shift/end", null);
    }

    RangerProfile setAvailable(String token, boolean available) throws IOException, JSONException {
        String body = new JSONObject().put("available", available).toString();
        return parseProfile(new JSONObject(ApiHttp.sendJson("PUT", ApiHttp.apiRoot() + "/ranger/me/availability", token, body)));
    }

    RangerProfile accept(String token, long assignmentId) throws IOException, JSONException {
        return post(token, "/ranger/assignments/" + assignmentId + "/accept", null);
    }

    RangerProfile decline(String token, long assignmentId, String reason) throws IOException, JSONException {
        return post(token, "/ranger/assignments/" + assignmentId + "/decline", note(reason));
    }

    RangerProfile complete(String token, long assignmentId, String note) throws IOException, JSONException {
        return post(token, "/ranger/assignments/" + assignmentId + "/complete", note(note));
    }

    RangerProfile release(String token, long assignmentId, String reason) throws IOException, JSONException {
        return post(token, "/ranger/assignments/" + assignmentId + "/release", note(reason));
    }

    List<RangerNotification> fetchNotifications(String token) throws IOException, JSONException {
        JSONObject inbox = new JSONObject(ApiHttp.sendJson("GET", ApiHttp.apiRoot() + "/notifications", token, null));
        return parseNotifications(inbox.optJSONArray("items"));
    }

    void markNotificationsRead(String token) throws IOException {
        ApiHttp.sendJson("POST", ApiHttp.apiRoot() + "/notifications/read", token, "{}");
    }

    // Helper methods
    private RangerProfile post(String token, String path, String jsonBody) throws IOException, JSONException {
        return parseProfile(new JSONObject(ApiHttp.sendJson("POST", ApiHttp.apiRoot() + path, token, jsonBody)));
    }

    private String note(String text) throws JSONException {
        return new JSONObject().put("note", text == null ? JSONObject.NULL : text).toString();
    }

    RangerProfile parseProfile(JSONObject json) {
        return new RangerProfile(
                json.optLong("rangerId"),
                text(json, "fullName"),
                text(json, "reserveName"),
                text(json, "status"),
                json.optBoolean("onShift"),
                text(json, "statusUpdatedAt"),
                parseTask(json.optJSONObject("pendingOffer")),
                parseTask(json.optJSONObject("activeTask")),
                json.optInt("unreadNotifications")
        );
    }

    private RangerTask parseTask(JSONObject json) {
        if (json == null) {
            return null;
        }
        List<String> photos = new ArrayList<>();
        JSONArray photoArray = json.optJSONArray("photoUrls");
        if (photoArray != null) {
            for (int index = 0; index < photoArray.length(); index++) {
                photos.add(photoArray.optString(index));
            }
        }
        return new RangerTask(
                json.optLong("assignmentId"),
                text(json, "status"),
                text(json, "instructions"),
                text(json, "assignedByName"),
                text(json, "offeredAt"),
                text(json, "expiresAt"),
                json.optLong("eventId"),
                text(json, "type"),
                text(json, "typeLabel"),
                text(json, "priority"),
                text(json, "description"),
                text(json, "reporterName"),
                json.optDouble("latitude", Double.NaN),
                json.optDouble("longitude", Double.NaN),
                text(json, "reserveName"),
                photos
        );
    }

    private List<RangerNotification> parseNotifications(JSONArray array) {
        List<RangerNotification> notifications = new ArrayList<>();
        if (array == null) {
            return notifications;
        }
        for (int index = 0; index < array.length(); index++) {
            JSONObject item = array.optJSONObject(index);
            if (item != null) {
                notifications.add(new RangerNotification(item.optLong("id"), text(item, "type"), text(item, "title"), text(item, "body"),
                        text(item, "createdAt"), item.optBoolean("read")));
            }
        }
        return notifications;
    }

    // optString turns a JSON null into the text "null"
    private String text(JSONObject json, String key) {
        return json.isNull(key) ? "" : json.optString(key, "");
    }

    static final class MeResponse {

        private final RangerProfile profile;
        private final String etag;

        MeResponse(RangerProfile profile, String etag) {
            this.profile = profile;
            this.etag = etag;
        }

        // null when nothing changed since the last sync
        RangerProfile getProfile() { return profile; }
        String getEtag() { return etag; }
    }
}
