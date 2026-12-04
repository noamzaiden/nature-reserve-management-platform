package com.reserve.mobile;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

// Shared HTTP setup so every request has timeouts and readable errors
final class ApiHttp {

    static final int CONNECT_TIMEOUT_MS = 10_000;
    static final int READ_TIMEOUT_MS = 20_000;
    static final int UPLOAD_READ_TIMEOUT_MS = 60_000;

    private ApiHttp() {
    }

    static HttpURLConnection open(String url, String method, int readTimeoutMs) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(readTimeoutMs);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "ReserveTraveler/" + BuildConfig.VERSION_NAME + " (Android)");
        return connection;
    }

    static String readBody(HttpURLConnection connection) throws IOException {
        try (InputStream input = new BufferedInputStream(connection.getInputStream())) {
            return readFully(input);
        }
    }

    // throws with the server's own message when the response is not 2xx
    static void requireSuccess(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status >= 200 && status < 300) {
            return;
        }
        throw new ApiException(status, readErrorMessage(connection));
    }

    // Helper methods
    private static String readErrorMessage(HttpURLConnection connection) {
        InputStream errorStream = connection.getErrorStream();
        if (errorStream == null) {
            return "";
        }
        try (InputStream input = new BufferedInputStream(errorStream)) {
            String body = readFully(input);
            return new JSONObject(body).optString("message", "");
        } catch (Exception exception) {
            return "";
        }
    }

    private static String readFully(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int bytesRead;
        while ((bytesRead = input.read(buffer)) != -1) {
            output.write(buffer, 0, bytesRead);
        }
        return new String(output.toByteArray(), StandardCharsets.UTF_8);
    }

    static final class ApiException extends IOException {

        private final int status;
        private final String serverMessage;

        ApiException(int status, String serverMessage) {
            super("Request failed with status " + status);
            this.status = status;
            this.serverMessage = serverMessage == null ? "" : serverMessage;
        }

        int getStatus() {
            return status;
        }

        String getServerMessage() {
            return serverMessage;
        }
    }
}
