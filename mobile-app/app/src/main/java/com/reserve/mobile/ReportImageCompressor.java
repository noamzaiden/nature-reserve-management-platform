package com.reserve.mobile;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

// Shrinks report photos before upload, since reserves often have weak mobile signal
final class ReportImageCompressor {

    private static final int MAX_EDGE_PX = 1920;
    private static final int JPEG_QUALITY = 82;

    private ReportImageCompressor() {
    }

    static boolean canCompress(String mimeType) {
        return mimeType != null && mimeType.startsWith("image/") && !mimeType.equals("image/gif");
    }

    // returns null when the image cannot be decoded, so the caller can upload the original
    static byte[] compressToJpeg(ContentResolver contentResolver, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = contentResolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight);
        Bitmap decoded;
        try (InputStream input = contentResolver.openInputStream(uri)) {
            decoded = BitmapFactory.decodeStream(input, null, options);
        }
        if (decoded == null) {
            return null;
        }

        Bitmap prepared = scaleAndRotate(decoded, readRotationDegrees(contentResolver, uri));
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            prepared.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output);
            return output.toByteArray();
        } finally {
            prepared.recycle();
            if (prepared != decoded) {
                decoded.recycle();
            }
        }
    }

    // Helper methods
    // power of two that keeps the decoded image at least twice the target size
    private static int sampleSizeFor(int width, int height) {
        int sampleSize = 1;
        int longestEdge = Math.max(width, height);
        while (longestEdge / (sampleSize * 2) >= MAX_EDGE_PX * 2) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private static Bitmap scaleAndRotate(Bitmap bitmap, int rotationDegrees) {
        int longestEdge = Math.max(bitmap.getWidth(), bitmap.getHeight());
        float scale = longestEdge > MAX_EDGE_PX ? (float) MAX_EDGE_PX / longestEdge : 1f;
        if (scale == 1f && rotationDegrees == 0) {
            return bitmap;
        }

        Matrix matrix = new Matrix();
        matrix.postScale(scale, scale);
        matrix.postRotate(rotationDegrees);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    // decoding drops the EXIF orientation, so it is applied to the pixels instead
    private static int readRotationDegrees(ContentResolver contentResolver, Uri uri) {
        try (InputStream input = contentResolver.openInputStream(uri)) {
            if (input == null) {
                return 0;
            }
            return new ExifInterface(input).getRotationDegrees();
        } catch (IOException exception) {
            return 0;
        }
    }
}
