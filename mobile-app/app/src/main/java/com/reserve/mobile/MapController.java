package com.reserve.mobile;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;

import androidx.appcompat.content.res.AppCompatResources;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolygonOptions;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MapController {

    private static final LatLng DEFAULT_MAP_CENTER = new LatLng(31.4117, 35.0818);
    private static final float DEFAULT_MAP_ZOOM = 7f;
    private static final int ACTIVE_RESERVE_STROKE = Color.parseColor("#0F6B4A");
    private static final int ACTIVE_RESERVE_FILL = Color.parseColor("#1417A36B");
    private static final int OUTSIDE_RESERVE_MASK = Color.parseColor("#3D1D2A24");
    private static final int OTHER_RESERVE_STROKE = Color.parseColor("#8FB5A2");
    private static final int OTHER_RESERVE_FILL = Color.parseColor("#0F17A36B");
    private static final double MASK_PADDING_DEGREES = 25d;
    private static final int ALERT_MARKER_DP = 34;
    private static final int PLACE_MARKER_DP = 26;

    private final Context context;
    private final Map<String, BitmapDescriptor> iconCache = new HashMap<>();
    private GoogleMap googleMap;
    private boolean showingPois = true;
    private boolean showingHazards = true;
    private LatLng taskLocation;
    private String taskTitle;

    public MapController(Context context) {
        this.context = context;
    }

    public void attachMap(GoogleMap googleMap) {
        this.googleMap = googleMap;
        this.googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(DEFAULT_MAP_CENTER, DEFAULT_MAP_ZOOM));
        applyMapStyle();
    }

    public boolean isShowingPois() {
        return showingPois;
    }

    public void setShowPois(boolean showingPois) {
        this.showingPois = showingPois;
    }

    public boolean isShowingHazards() {
        return showingHazards;
    }

    public void setShowHazards(boolean showingHazards) {
        this.showingHazards = showingHazards;
    }

    // the signed-in ranger's current report stays pinned on the map until it is finished
    public void setTaskLocation(LatLng location, String title) {
        this.taskLocation = location;
        this.taskTitle = title;
    }

    @SuppressLint("MissingPermission")
    public void refresh(List<Reserve> reserves, List<Poi> pois, List<Event> hazards,
                        Reserve focusReserve, boolean hasLocationPermission) {
        if (googleMap == null) {
            return;
        }

        googleMap.clear();
        applyMapStyle();
        if (hasLocationPermission) {
            googleMap.setMyLocationEnabled(true);
        }

        drawReserves(reserves, focusReserve);
        if (showingPois) {
            for (Poi poi : pois) {
                drawPlace(poi);
            }
        }
        if (showingHazards) {
            for (Event hazard : hazards) {
                drawAlert(hazard);
            }
        }
        if (taskLocation != null) {
            googleMap.addMarker(new MarkerOptions()
                    .position(taskLocation)
                    .title(taskTitle)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE))
                    .zIndex(20f));
        }
    }

    private void drawReserves(List<Reserve> reserves, Reserve focusReserve) {
        for (Reserve reserve : reserves) {
            boolean isFocus = focusReserve != null && reserve.getId() == focusReserve.getId();
            if (!isFocus && reserve.getAreaBounds() != null) {
                googleMap.addPolygon(new PolygonOptions()
                        .addAll(boundaryPoints(reserve.getAreaBounds()))
                        .strokeWidth(2f)
                        .strokeColor(OTHER_RESERVE_STROKE)
                        .fillColor(OTHER_RESERVE_FILL));
            }
        }
        if (focusReserve != null && focusReserve.getAreaBounds() != null) {
            drawFocusReserve(focusReserve.getAreaBounds());
        }
    }

    // soften everything outside the reserve so its shape reads at a glance
    private void drawFocusReserve(AreaBounds area) {
        double south = Math.max(-85d, area.getMinLatitude() - MASK_PADDING_DEGREES);
        double north = Math.min(85d, area.getMaxLatitude() + MASK_PADDING_DEGREES);
        double west = area.getMinLongitude() - MASK_PADDING_DEGREES;
        double east = area.getMaxLongitude() + MASK_PADDING_DEGREES;

        googleMap.addPolygon(new PolygonOptions()
                .add(new LatLng(south, west), new LatLng(south, east), new LatLng(north, east), new LatLng(north, west))
                .addHole(boundaryPoints(area))
                .strokeWidth(0f)
                .fillColor(OUTSIDE_RESERVE_MASK)
                .zIndex(1f));

        googleMap.addPolygon(new PolygonOptions()
                .addAll(boundaryPoints(area))
                .strokeWidth(dp(2.5f))
                .strokeColor(ACTIVE_RESERVE_STROKE)
                .fillColor(ACTIVE_RESERVE_FILL)
                .zIndex(2f));
    }

    private List<LatLng> boundaryPoints(AreaBounds area) {
        return Arrays.asList(
                new LatLng(area.getMinLatitude(), area.getMinLongitude()),
                new LatLng(area.getMinLatitude(), area.getMaxLongitude()),
                new LatLng(area.getMaxLatitude(), area.getMaxLongitude()),
                new LatLng(area.getMaxLatitude(), area.getMinLongitude())
        );
    }

    private void drawAlert(Event hazard) {
        if (!hazard.hasCoordinates()) {
            return;
        }

        TravelerCatalog.AlertType type = TravelerCatalog.alertType(hazard.getType());
        int color = TravelerCatalog.levelColor(hazard.getPriority());
        Marker marker = googleMap.addMarker(new MarkerOptions()
                .position(hazard.latLng())
                .anchor(0.5f, 0.5f)
                .icon(markerIcon(type.iconRes, color, Color.WHITE, ALERT_MARKER_DP))
                .zIndex(8f - TravelerCatalog.levelRank(hazard.getPriority())));
        if (marker != null) {
            marker.setTag(hazard);
        }
    }

    private void drawPlace(Poi poi) {
        if (!poi.hasCoordinates()) {
            return;
        }

        Marker marker = googleMap.addMarker(new MarkerOptions()
                .position(poi.latLng())
                .anchor(0.5f, 0.5f)
                .icon(markerIcon(TravelerCatalog.placeIcon(poi.getType()), Color.WHITE, TravelerCatalog.COLOR_PLACE, PLACE_MARKER_DP))
                .zIndex(4f));
        if (marker != null) {
            marker.setTag(poi);
        }
    }

    private void applyMapStyle() {
        if (googleMap != null) {
            googleMap.setMapStyle(MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_nature));
        }
    }

    private BitmapDescriptor markerIcon(int iconRes, int fillColor, int glyphColor, int sizeDp) {
        String key = iconRes + ":" + fillColor + ":" + glyphColor + ":" + sizeDp;
        BitmapDescriptor cached = iconCache.get(key);
        if (cached != null) {
            return cached;
        }

        BitmapDescriptor descriptor = BitmapDescriptorFactory.fromBitmap(createMarkerBitmap(iconRes, fillColor, glyphColor, sizeDp));
        iconCache.put(key, descriptor);
        return descriptor;
    }

    private Bitmap createMarkerBitmap(int iconRes, int fillColor, int glyphColor, int sizeDp) {
        int size = Math.round(dp(sizeDp));
        float center = size / 2f;
        float shadow = dp(2f);
        float radius = center - shadow;

        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(Color.parseColor("#33000000"));
        canvas.drawCircle(center, center + shadow / 2f, radius + shadow / 2f, shadowPaint);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(fillColor == Color.WHITE ? TravelerCatalog.COLOR_PLACE : Color.WHITE);
        canvas.drawCircle(center, center, radius, borderPaint);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(fillColor);
        canvas.drawCircle(center, center, radius - dp(1.5f), fillPaint);

        Drawable icon = AppCompatResources.getDrawable(context, iconRes);
        if (icon != null) {
            Drawable glyph = icon.mutate();
            glyph.setColorFilter(glyphColor, PorterDuff.Mode.SRC_IN);
            int inset = Math.round(size * 0.26f);
            glyph.setBounds(inset, inset, size - inset, size - inset);
            glyph.draw(canvas);
        }
        return bitmap;
    }

    private float dp(float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }
}
