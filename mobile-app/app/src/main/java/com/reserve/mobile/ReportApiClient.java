package com.reserve.mobile;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.BufferedInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class ReportApiClient {

    private static final String REPORTS_PATH = "/reports";
    private static final String BOUNDARY_PREFIX = "----ReserveTraveler";
    private static final String ATTACHMENTS_FIELD = "attachments";
    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";
    private static final String LINE_BREAK = "\r\n";
    private static final int CHUNK_SIZE_BYTES = 64 * 1024;

    public void submitTravelerReport(ContentResolver contentResolver, TravelerReportData reportData) throws IOException {
        String boundary = BOUNDARY_PREFIX + UUID.randomUUID().toString().replace("-", "");
        HttpURLConnection connection = openMultipartPostConnection(boundary);

        try {
            writeReportRequest(contentResolver, reportData, boundary, connection);
            ApiHttp.requireSuccess(connection);
        } finally {
            connection.disconnect();
        }
    }

    private void writeReportRequest(ContentResolver contentResolver, TravelerReportData reportData,
                                    String boundary, HttpURLConnection connection) throws IOException {
        try (DataOutputStream output = new DataOutputStream(connection.getOutputStream())) {
            writeReportFields(output, boundary, reportData);
            int index = 1;
            for (Uri attachmentUri : reportData.getAttachmentUris()) {
                writeAttachment(contentResolver, output, boundary, attachmentUri, index);
                index++;
            }
            output.writeBytes("--" + boundary + "--" + LINE_BREAK);
        }
    }

    private void writeReportFields(DataOutputStream output, String boundary, TravelerReportData reportData) throws IOException {
        writeFormField(output, boundary, "reserveId", String.valueOf(reportData.getReserveId()));
        writeFormField(output, boundary, "type", reportData.getType());
        writeFormField(output, boundary, "reporterName", reportData.getReporterName());
        writeFormField(output, boundary, "description", reportData.getDescription());
        writeFormField(output, boundary, "latitude", String.valueOf(reportData.getLatitude()));
        writeFormField(output, boundary, "longitude", String.valueOf(reportData.getLongitude()));
    }

    private void writeFormField(DataOutputStream output, String boundary, String name, String value) throws IOException {
        output.writeBytes("--" + boundary + LINE_BREAK);
        output.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"" + LINE_BREAK + LINE_BREAK);
        output.write(value.getBytes(StandardCharsets.UTF_8));
        output.writeBytes(LINE_BREAK);
    }

    // photos are shrunk before upload; videos and other files are streamed as they are
    private void writeAttachment(ContentResolver contentResolver, DataOutputStream output, String boundary,
                                 Uri attachmentUri, int index) throws IOException {
        String mimeType = contentResolver.getType(attachmentUri);
        if (mimeType == null) {
            mimeType = DEFAULT_MIME_TYPE;
        }

        if (ReportImageCompressor.canCompress(mimeType)) {
            byte[] jpeg = ReportImageCompressor.compressToJpeg(contentResolver, attachmentUri);
            if (jpeg != null) {
                writeFilePartHeader(output, boundary, "photo-" + index + ".jpg", "image/jpeg");
                output.write(jpeg);
                output.writeBytes(LINE_BREAK);
                return;
            }
        }

        writeFilePartHeader(output, boundary, "attachment-" + index, mimeType);
        InputStream input = contentResolver.openInputStream(attachmentUri);
        if (input == null) {
            throw new IOException("Could not open selected file");
        }
        try (BufferedInputStream buffered = new BufferedInputStream(input)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = buffered.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
        }
        output.writeBytes(LINE_BREAK);
    }

    private void writeFilePartHeader(DataOutputStream output, String boundary, String fileName, String mimeType)
            throws IOException {
        output.writeBytes("--" + boundary + LINE_BREAK);
        output.writeBytes("Content-Disposition: form-data; name=\"" + ATTACHMENTS_FIELD + "\"; filename=\"" + fileName + "\"" + LINE_BREAK);
        output.writeBytes("Content-Type: " + mimeType + LINE_BREAK + LINE_BREAK);
    }

    private HttpURLConnection openMultipartPostConnection(String boundary) throws IOException {
        HttpURLConnection connection = ApiHttp.open(
                BuildConfig.BACKEND_API_BASE + REPORTS_PATH,
                "POST",
                ApiHttp.UPLOAD_READ_TIMEOUT_MS
        );
        connection.setDoOutput(true);

        // stream the body instead of holding large videos in memory
        connection.setChunkedStreamingMode(CHUNK_SIZE_BYTES);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        return connection;
    }
}
