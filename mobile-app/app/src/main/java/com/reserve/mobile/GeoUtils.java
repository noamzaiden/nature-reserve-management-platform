package com.reserve.mobile;

import android.location.Location;

import com.google.android.gms.maps.model.LatLng;

import java.util.List;
import java.util.Locale;

final class GeoUtils {

    private GeoUtils() {
    }

    static float distanceMeters(LatLng from, LatLng to) {
        float[] results = new float[1];
        Location.distanceBetween(from.latitude, from.longitude, to.latitude, to.longitude, results);
        return results[0];
    }

    // 0 when the point is inside the area
    static float distanceToArea(LatLng point, AreaBounds area) {
        double latitude = Math.max(area.getMinLatitude(), Math.min(point.latitude, area.getMaxLatitude()));
        double longitude = Math.max(area.getMinLongitude(), Math.min(point.longitude, area.getMaxLongitude()));
        return distanceMeters(point, new LatLng(latitude, longitude));
    }

    static float distanceToBoundary(LatLng point, AreaBounds area) {
        float toSouth = distanceMeters(point, new LatLng(area.getMinLatitude(), point.longitude));
        float toNorth = distanceMeters(point, new LatLng(area.getMaxLatitude(), point.longitude));
        float toWest = distanceMeters(point, new LatLng(point.latitude, area.getMinLongitude()));
        float toEast = distanceMeters(point, new LatLng(point.latitude, area.getMaxLongitude()));
        return Math.min(Math.min(toSouth, toNorth), Math.min(toWest, toEast));
    }

    static Reserve nearestReserve(LatLng point, List<Reserve> reserves) {
        if (point == null) {
            return null;
        }

        Reserve nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (Reserve reserve : reserves) {
            if (reserve.getAreaBounds() == null) {
                continue;
            }
            float distance = distanceToArea(point, reserve.getAreaBounds());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = reserve;
            }
        }
        return nearest;
    }

    static LatLng reserveCenter(Reserve reserve) {
        if (reserve.hasCenterPoint()) {
            return new LatLng(reserve.getCenterLatitude(), reserve.getCenterLongitude());
        }
        AreaBounds area = reserve.getAreaBounds();
        return new LatLng(
                (area.getMinLatitude() + area.getMaxLatitude()) / 2,
                (area.getMinLongitude() + area.getMaxLongitude()) / 2
        );
    }

    static String formatDistance(float meters) {
        if (meters < 1000f) {
            return String.format(Locale.US, "%d m", Math.round(meters / 10f) * 10);
        }
        return String.format(Locale.US, "%.1f km", meters / 1000f);
    }
}
