package com.reserve.mobile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;

public class ReserveApiClient {

    private static final String FEED_PATH = "/feed";

    // sends the last ETag so an unchanged feed costs an empty 304 response
    FeedResponse fetchFeed(String etag) throws IOException {
        HttpURLConnection connection = ApiHttp.open(BuildConfig.BACKEND_API_BASE + FEED_PATH, "GET", ApiHttp.READ_TIMEOUT_MS);
        if (etag != null && !etag.isEmpty()) {
            connection.setRequestProperty("If-None-Match", etag);
        }

        try {
            if (connection.getResponseCode() == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return FeedResponse.notModified(etag);
            }
            ApiHttp.requireSuccess(connection);
            return FeedResponse.changed(connection.getHeaderField("ETag"), ApiHttp.readBody(connection));
        } finally {
            connection.disconnect();
        }
    }

    TravelerFeed parseFeed(String json, long fetchedAtMillis) throws JSONException {
        JSONObject feed = new JSONObject(json);
        return new TravelerFeed(
                parseReserves(feed.optJSONArray("reserves")),
                parseEvents(feed.optJSONArray("events")),
                parseEvents(feed.optJSONArray("resolvedEvents")),
                parsePois(feed.optJSONArray("pois")),
                fetchedAtMillis
        );
    }

    // Helper methods
    private List<Reserve> parseReserves(JSONArray array) throws JSONException {
        List<Reserve> reserves = new ArrayList<>();
        if (array == null) {
            return reserves;
        }
        for (int index = 0; index < array.length(); index++) {
            JSONObject reserve = array.getJSONObject(index);
            String name = reserve.optString("name", "Unknown reserve");
            reserves.add(new Reserve(
                    reserve.getLong("id"),
                    name,
                    reserve.optString("displayName", name),
                    reserve.optDouble("centerLatitude", Double.NaN),
                    reserve.optDouble("centerLongitude", Double.NaN),
                    parseAreaBounds(reserve.optJSONObject("area"))
            ));
        }
        return reserves;
    }

    private List<Event> parseEvents(JSONArray array) throws JSONException {
        List<Event> events = new ArrayList<>();
        if (array == null) {
            return events;
        }
        for (int index = 0; index < array.length(); index++) {
            JSONObject event = array.getJSONObject(index);
            events.add(new Event(
                    event.optLong("id", 0L),
                    event.optLong("reserveId", 0L),
                    event.optString("type", "OTHER"),
                    event.optString("priority", "LOW"),
                    optText(event, "description"),
                    event.optDouble("latitude", Double.NaN),
                    event.optDouble("longitude", Double.NaN),
                    event.optString("status", ""),
                    event.optString("createdAt", ""),
                    event.optString("updatedAt", "")
            ));
        }
        return events;
    }

    private List<Poi> parsePois(JSONArray array) throws JSONException {
        List<Poi> pois = new ArrayList<>();
        if (array == null) {
            return pois;
        }
        for (int index = 0; index < array.length(); index++) {
            JSONObject poi = array.getJSONObject(index);
            pois.add(new Poi(
                    poi.optLong("reserveId", 0L),
                    poi.optString("typeName", "POI"),
                    poi.optString("name", "POI"),
                    optText(poi, "description"),
                    poi.optDouble("latitude", Double.NaN),
                    poi.optDouble("longitude", Double.NaN)
            ));
        }
        return pois;
    }

    // optString turns a JSON null into the text "null"
    private String optText(JSONObject object, String key) {
        return object.isNull(key) ? "" : object.optString(key, "");
    }

    private AreaBounds parseAreaBounds(JSONObject area) {
        if (area == null) {
            return null;
        }
        return new AreaBounds(
                area.optDouble("minLatitude"),
                area.optDouble("maxLatitude"),
                area.optDouble("minLongitude"),
                area.optDouble("maxLongitude")
        );
    }

    static final class FeedResponse {

        private final boolean notModified;
        private final String etag;
        private final String body;

        private FeedResponse(boolean notModified, String etag, String body) {
            this.notModified = notModified;
            this.etag = etag;
            this.body = body;
        }

        static FeedResponse notModified(String etag) {
            return new FeedResponse(true, etag, null);
        }

        static FeedResponse changed(String etag, String body) {
            return new FeedResponse(false, etag, body);
        }

        boolean isNotModified() {
            return notModified;
        }

        String getEtag() {
            return etag;
        }

        String getBody() {
            return body;
        }
    }
}
