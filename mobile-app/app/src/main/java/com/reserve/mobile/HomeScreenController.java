package com.reserve.mobile;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;

final class HomeScreenController {

    interface Host {
        void openMapScreen();

        void openMapWithFilter(String filterKey);

        void openAlertsScreen();

        void openReportScreen();

        void showPointOnMap(LatLng latLng);

        void showReserveOnMap(Reserve reserve);

        void openDirections(LatLng latLng);

        void requestLocationAccess();

        void refreshData();

        void showEmergencyNumbers();
    }

    private static final int SCOPE_NEAR = 0;
    private static final int SCOPE_RESERVE = 1;
    private static final int SCOPE_ALL = 2;
    private static final float NEAR_ME_METERS = 25000f;
    private static final float EDGE_TIP_METERS = 300f;
    private static final float WALK_METERS_PER_MINUTE = 75f;
    private static final float MAX_WALK_METERS = 8000f;
    private static final int TODAY_ALERT_ROWS = 3;
    private static final int COLLAPSED_PLACES = 4;
    private static final int HOURLY_ITEMS = 6;
    private static final long WEATHER_MAX_AGE_MS = 30L * 60L * 1000L;
    private static final float WEATHER_RELOAD_METERS = 1000f;
    private static final long SUNSET_TIP_SECONDS = 90L * 60L;
    private static final double HEAT_TIP_CELSIUS = 32d;
    private static final double WIND_TIP_METERS_PER_SECOND = 12d;
    private static final int INK = Color.parseColor("#14231C");
    private static final int MUTED = Color.parseColor("#5A6B62");
    private static final int PINE = Color.parseColor("#0F3D2E");
    private static final int CLEAR = Color.parseColor("#17803D");

    private final Activity activity;
    private final Host host;
    private final WeatherApiClient weatherApiClient;
    private final ExecutorService executorService;
    private final LayoutInflater inflater;

    // UI fields
    private final TextView placeLabel;
    private final TextView titleText;
    private final TextView subtitleText;
    private final MaterialButton enableLocationButton;
    private final MaterialButton heroActionButton;
    private final View statusStrip;
    private final ImageView statusIcon;
    private final TextView statusText;
    private final TextView offlineText;
    private final TextView weatherValue;
    private final TextView weatherDetail;
    private final TextView sunsetValue;
    private final TextView sunsetDetail;
    private final TextView alertsValue;
    private final TextView alertsDetail;
    private final View tipCard;
    private final TextView tipText;
    private final View forecastSection;
    private final LinearLayout forecastList;
    private final View aroundSection;
    private final LinearLayout todayAlertsList;
    private final View essentialsSection;
    private final GridLayout essentialsGrid;
    private final View placesSection;
    private final LinearLayout placesList;
    private final LinearLayout alertScopeChips;
    private final LinearLayout alertTypeChips;
    private final LinearLayout alertLevelChips;
    private final TextView alertsSummary;
    private final LinearLayout alertsList;
    private final View resolvedSection;
    private final LinearLayout resolvedList;
    private final View myReportsSection;
    private final LinearLayout myReportsList;
    private final LinearLayout reservesList;
    private final TextView reservesEmptyText;

    // State fields
    private LatLng userLatLng;
    private ReserveState reserveState = ReserveState.noLocation(0);
    private boolean hasLocationPermission;
    private final List<Reserve> reserves = new ArrayList<>();
    private final List<Event> hazards = new ArrayList<>();
    private final List<Event> resolvedHazards = new ArrayList<>();
    private final List<TrackedReport> myReports = new ArrayList<>();
    private final List<Poi> pois = new ArrayList<>();
    private int alertScope = SCOPE_NEAR;
    private boolean isScopeChosen;
    private String alertTypeFilter = "";
    private String alertLevelFilter = "";
    private String reserveQuery = "";
    private boolean isShowingAllPlaces;
    private WeatherCurrent currentWeather;
    private List<WeatherHourlyForecast> hourlyWeather = new ArrayList<>();
    private LatLng weatherLatLng;
    private long weatherLoadedAt;
    private boolean isWeatherLoading;

    HomeScreenController(Activity activity, Host host, WeatherApiClient weatherApiClient, ExecutorService executorService) {
        this.activity = activity;
        this.host = host;
        this.weatherApiClient = weatherApiClient;
        this.executorService = executorService;
        this.inflater = LayoutInflater.from(activity);

        placeLabel = activity.findViewById(R.id.today_place_label);
        titleText = activity.findViewById(R.id.today_title);
        subtitleText = activity.findViewById(R.id.today_subtitle);
        enableLocationButton = activity.findViewById(R.id.today_enable_location);
        heroActionButton = activity.findViewById(R.id.today_hero_action);
        statusStrip = activity.findViewById(R.id.today_status_strip);
        statusIcon = activity.findViewById(R.id.today_status_icon);
        statusText = activity.findViewById(R.id.today_status_text);
        offlineText = activity.findViewById(R.id.today_offline);
        weatherValue = activity.findViewById(R.id.metric_weather_value);
        weatherDetail = activity.findViewById(R.id.metric_weather_detail);
        sunsetValue = activity.findViewById(R.id.metric_sunset_value);
        sunsetDetail = activity.findViewById(R.id.metric_sunset_detail);
        alertsValue = activity.findViewById(R.id.metric_alerts_value);
        alertsDetail = activity.findViewById(R.id.metric_alerts_detail);
        tipCard = activity.findViewById(R.id.today_tip);
        tipText = activity.findViewById(R.id.today_tip_text);
        forecastSection = activity.findViewById(R.id.today_forecast_section);
        forecastList = activity.findViewById(R.id.today_forecast_list);
        aroundSection = activity.findViewById(R.id.today_around_section);
        todayAlertsList = activity.findViewById(R.id.today_alerts_list);
        essentialsSection = activity.findViewById(R.id.today_essentials_section);
        essentialsGrid = activity.findViewById(R.id.today_essentials_grid);
        placesSection = activity.findViewById(R.id.today_places_section);
        placesList = activity.findViewById(R.id.today_places_list);
        alertScopeChips = activity.findViewById(R.id.alerts_scope_chips);
        alertTypeChips = activity.findViewById(R.id.alerts_type_chips);
        alertLevelChips = activity.findViewById(R.id.alerts_level_chips);
        alertsSummary = activity.findViewById(R.id.alerts_summary);
        alertsList = activity.findViewById(R.id.alerts_list);
        resolvedSection = activity.findViewById(R.id.alerts_resolved_section);
        resolvedList = activity.findViewById(R.id.alerts_resolved_list);
        myReportsSection = activity.findViewById(R.id.today_reports_section);
        myReportsList = activity.findViewById(R.id.today_reports_list);
        reservesList = activity.findViewById(R.id.reserves_list);
        reservesEmptyText = activity.findViewById(R.id.reserves_empty_text);

        configureActions();
    }

    private void configureActions() {
        activity.findViewById(R.id.today_sos).setOnClickListener(view -> host.showEmergencyNumbers());
        activity.findViewById(R.id.today_refresh).setOnClickListener(view -> {
            host.refreshData();
            loadWeather(true);
        });
        activity.findViewById(R.id.today_all_alerts).setOnClickListener(view -> host.openAlertsScreen());
        activity.findViewById(R.id.metric_alerts).setOnClickListener(view -> host.openAlertsScreen());
        statusStrip.setOnClickListener(view -> host.openAlertsScreen());
        enableLocationButton.setOnClickListener(view -> host.requestLocationAccess());
        activity.findViewById(R.id.alerts_map_button).setOnClickListener(view -> host.openMapWithFilter(currentMapFilterKey()));
        activity.findViewById(R.id.report_fab).setOnClickListener(view -> host.openReportScreen());

        EditText searchInput = activity.findViewById(R.id.reserves_search_input);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                reserveQuery = text.toString().trim().toLowerCase(Locale.US);
                renderReserves();
            }
        });
    }

    void render(LatLng userLatLng, ReserveState reserveState, List<Reserve> reserves, List<Event> hazards,
                List<Event> resolvedHazards, List<Poi> pois, boolean hasLocationPermission) {
        this.userLatLng = userLatLng;
        this.reserveState = reserveState;
        this.hasLocationPermission = hasLocationPermission;
        replace(this.reserves, reserves);
        replace(this.hazards, hazards);
        replace(this.resolvedHazards, resolvedHazards);
        replace(this.pois, pois);

        chooseDefaultScope();
        renderHero();
        renderMetrics();
        renderTip();
        renderTodayAlerts();
        renderMyReports();
        renderEssentials();
        renderPlaces();
        renderForecast();
        renderAlerts();
        renderReserves();
        loadWeather(false);
    }

    void setMyReports(List<TrackedReport> reports) {
        replace(myReports, reports);
        renderMyReports();
    }

    // tells the user how old the saved information is when the server cannot be reached
    void setServerOnline(Boolean online, long lastSyncMillis) {
        boolean isOffline = Boolean.FALSE.equals(online);
        offlineText.setVisibility(isOffline ? View.VISIBLE : View.GONE);
        if (!isOffline) {
            return;
        }
        if (lastSyncMillis <= 0L) {
            offlineText.setText(R.string.home_offline_no_data);
            return;
        }
        offlineText.setText(activity.getString(R.string.home_offline_since, formatSyncAge(lastSyncMillis)));
    }

    // start where the user is, until they pick another scope
    private void chooseDefaultScope() {
        if (isScopeChosen) {
            return;
        }
        if (reserveState.hasActiveReserve()) {
            alertScope = SCOPE_RESERVE;
        } else if (userLatLng != null && hasAlertWithin(NEAR_ME_METERS)) {
            alertScope = SCOPE_NEAR;
        } else {
            alertScope = SCOPE_ALL;
        }
    }

    private boolean hasAlertWithin(float meters) {
        for (Event hazard : hazards) {
            if (hazard.hasCoordinates() && GeoUtils.distanceMeters(userLatLng, hazard.latLng()) <= meters) {
                return true;
            }
        }
        return false;
    }

    // Today hero
    private void renderHero() {
        Reserve activeReserve = reserveState.getActiveReserve();
        Reserve focusReserve = contextReserve();
        enableLocationButton.setVisibility(hasLocationPermission ? View.GONE : View.VISIBLE);
        heroActionButton.setVisibility(View.GONE);

        if (activeReserve != null) {
            placeLabel.setText(R.string.today_inside);
            titleText.setText(activeReserve.getDisplayName());
            subtitleText.setText(activeReserve.getAreaBounds() == null
                    ? ""
                    : activity.getString(R.string.today_edge_inside,
                    GeoUtils.formatDistance(GeoUtils.distanceToBoundary(userLatLng, activeReserve.getAreaBounds()))));
        } else if (userLatLng != null && focusReserve != null) {
            placeLabel.setText(R.string.today_outside);
            titleText.setText(focusReserve.getDisplayName());
            subtitleText.setText(activity.getString(R.string.today_edge_outside,
                    GeoUtils.formatDistance(GeoUtils.distanceToArea(userLatLng, focusReserve.getAreaBounds()))));
            LatLng destination = GeoUtils.reserveCenter(focusReserve);
            showHeroAction(R.string.directions, R.drawable.ic_navigate, view -> host.openDirections(destination));
        } else if (userLatLng != null) {
            placeLabel.setText(R.string.today_no_location);
            titleText.setText(R.string.today_no_reserves);
            subtitleText.setText("");
        } else if (!hasLocationPermission) {
            placeLabel.setText(R.string.today_no_location);
            titleText.setText(R.string.today_permission_title);
            subtitleText.setText(R.string.today_permission_detail);
        } else {
            placeLabel.setText(R.string.today_no_location);
            titleText.setText(R.string.today_finding);
            subtitleText.setText(R.string.today_finding_detail);
        }
        subtitleText.setVisibility(subtitleText.getText().length() == 0 ? View.GONE : View.VISIBLE);
        renderStatusStrip();
    }

    private void showHeroAction(int textRes, int iconRes, View.OnClickListener onClick) {
        heroActionButton.setVisibility(View.VISIBLE);
        heroActionButton.setText(textRes);
        heroActionButton.setIconResource(iconRes);
        heroActionButton.setOnClickListener(onClick);
    }

    private void renderStatusStrip() {
        List<Event> relevant = relevantAlerts();
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(12));

        if (relevant.isEmpty()) {
            background.setColor(Color.parseColor("#1F5442"));
            statusIcon.setImageResource(R.drawable.ic_leaf);
            statusText.setText(reserveState.hasActiveReserve() ? R.string.today_clear : R.string.today_clear_outside);
        } else {
            Event top = relevant.get(0);
            background.setColor(TravelerCatalog.levelColor(top.getPriority()));
            statusIcon.setImageResource(TravelerCatalog.alertType(top.getType()).iconRes);
            String label = activity.getString(TravelerCatalog.alertType(top.getType()).labelRes);
            String distance = userLatLng == null ? "" : GeoUtils.formatDistance(GeoUtils.distanceMeters(userLatLng, top.latLng()));
            if (relevant.size() == 1) {
                statusText.setText(userLatLng == null ? label : activity.getString(R.string.today_nearest_alert, label, distance));
            } else if (userLatLng == null) {
                statusText.setText(activity.getResources().getQuantityString(R.plurals.hazard_count_inside, relevant.size(), relevant.size()));
            } else {
                statusText.setText(activity.getString(R.string.today_alerts_count, relevant.size(), label, distance));
            }
        }
        statusStrip.setBackground(background);
    }

    // Metrics
    private void renderMetrics() {
        if (currentWeather == null) {
            weatherValue.setText(R.string.metric_none);
            weatherDetail.setText(isWeatherLoading ? R.string.home_weather_loading : R.string.metric_weather);
            sunsetValue.setText(R.string.metric_none);
            sunsetDetail.setText(R.string.metric_sunset);
        } else {
            weatherValue.setText(String.format(Locale.US, "%.0f°", currentWeather.getTemperatureCelsius()));
            weatherDetail.setText(currentWeather.getCondition());
            renderSunset();
        }

        List<Event> relevant = relevantAlerts();
        alertsValue.setText(String.valueOf(relevant.size()));
        alertsValue.setTextColor(relevant.isEmpty() ? CLEAR : TravelerCatalog.levelColor(relevant.get(0).getPriority()));
        if (relevant.isEmpty()) {
            alertsDetail.setText(R.string.metric_clear);
        } else if (userLatLng == null) {
            alertsDetail.setText(R.string.metric_alerts);
        } else {
            alertsDetail.setText(activity.getString(R.string.metric_nearest, GeoUtils.formatDistance(nearestDistance(relevant))));
        }
    }

    private void renderSunset() {
        long sunset = currentWeather.getSunsetEpochSeconds();
        if (sunset <= 0L) {
            sunsetValue.setText(R.string.metric_none);
            sunsetDetail.setText(R.string.metric_sunset);
            return;
        }

        sunsetValue.setText(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(sunset * 1000L)));
        long secondsLeft = sunset - System.currentTimeMillis() / 1000L;
        sunsetDetail.setText(secondsLeft <= 0L
                ? activity.getString(R.string.metric_passed)
                : activity.getString(R.string.metric_in, formatDuration(secondsLeft)));
    }

    private void renderTip() {
        String tip = chooseTip();
        tipCard.setVisibility(tip == null ? View.GONE : View.VISIBLE);
        if (tip != null) {
            tipText.setText(tip);
        }
    }

    // one tip at a time, most important first
    private String chooseTip() {
        Reserve activeReserve = reserveState.getActiveReserve();
        if (reserveState.hasActiveReserveFireHazard()) {
            return activity.getString(R.string.tip_fire);
        }
        if (currentWeather != null) {
            String condition = currentWeather.getCondition().toLowerCase(Locale.US);
            if (activeReserve != null && (condition.contains("rain") || condition.contains("storm") || condition.contains("drizzle"))) {
                return activity.getString(R.string.tip_rain);
            }
            long secondsToSunset = currentWeather.getSunsetEpochSeconds() - System.currentTimeMillis() / 1000L;
            if (activeReserve != null && currentWeather.getSunsetEpochSeconds() > 0L) {
                if (secondsToSunset <= 0L) {
                    return activity.getString(R.string.tip_after_sunset);
                }
                if (secondsToSunset <= SUNSET_TIP_SECONDS) {
                    return activity.getString(R.string.tip_before_sunset, formatDuration(secondsToSunset));
                }
            }
            if (currentWeather.getTemperatureCelsius() >= HEAT_TIP_CELSIUS) {
                return activity.getString(R.string.tip_heat);
            }
            if (currentWeather.getWindMetersPerSecond() >= WIND_TIP_METERS_PER_SECOND) {
                return activity.getString(R.string.tip_wind);
            }
        }
        if (activeReserve != null && activeReserve.getAreaBounds() != null
                && GeoUtils.distanceToBoundary(userLatLng, activeReserve.getAreaBounds()) <= EDGE_TIP_METERS) {
            return activity.getString(R.string.tip_edge);
        }
        return null;
    }

    private void renderTodayAlerts() {
        List<Event> relevant = relevantAlerts();
        todayAlertsList.removeAllViews();
        aroundSection.setVisibility(relevant.isEmpty() ? View.GONE : View.VISIBLE);
        int count = Math.min(TODAY_ALERT_ROWS, relevant.size());
        for (int index = 0; index < count; index++) {
            todayAlertsList.addView(alertRow(todayAlertsList, relevant.get(index), index < count - 1));
        }
    }

    private void renderMyReports() {
        myReportsList.removeAllViews();
        myReportsSection.setVisibility(myReports.isEmpty() ? View.GONE : View.VISIBLE);
        for (int index = 0; index < myReports.size(); index++) {
            myReportsList.addView(myReportRow(myReports.get(index), index < myReports.size() - 1));
        }
    }

    private void renderEssentials() {
        List<Poi> scoped = placesInContext();
        essentialsGrid.removeAllViews();

        for (TravelerCatalog.Essential essential : TravelerCatalog.ESSENTIALS) {
            Poi nearest = nearestPlace(scoped, essential.key);
            if (nearest != null) {
                essentialsGrid.addView(essentialTile(essential, nearest));
            }
        }
        essentialsSection.setVisibility(essentialsGrid.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private Poi nearestPlace(List<Poi> places, String key) {
        Poi nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (Poi poi : places) {
            if (!key.equals(TravelerCatalog.essentialKey(poi.getType()))) {
                continue;
            }
            float distance = userLatLng == null ? 0f : GeoUtils.distanceMeters(userLatLng, poi.latLng());
            if (nearest == null || distance < nearestDistance) {
                nearest = poi;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private View essentialTile(TravelerCatalog.Essential essential, Poi poi) {
        View tile = inflater.inflate(R.layout.item_essential, essentialsGrid, false);
        ((ImageView) tile.findViewById(R.id.essential_icon)).setImageResource(essential.iconRes);
        ((TextView) tile.findViewById(R.id.essential_label)).setText(essential.labelRes);
        ((TextView) tile.findViewById(R.id.essential_distance)).setText(userLatLng == null
                ? poi.getName()
                : GeoUtils.formatDistance(GeoUtils.distanceMeters(userLatLng, poi.latLng())));
        tile.setContentDescription(activity.getString(essential.labelRes) + ", " + poi.getName());
        tile.setOnClickListener(view -> showPlaceDetails(poi));

        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
        );
        params.width = 0;
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        tile.setLayoutParams(params);
        return tile;
    }

    private void renderPlaces() {
        List<Poi> places = new ArrayList<>(placesInContext());
        sortPlaces(places);
        placesList.removeAllViews();
        placesSection.setVisibility(places.isEmpty() ? View.GONE : View.VISIBLE);

        int count = isShowingAllPlaces ? places.size() : Math.min(COLLAPSED_PLACES, places.size());
        for (int index = 0; index < count; index++) {
            placesList.addView(placeRow(places.get(index), index < count - 1));
        }

        if (places.size() > COLLAPSED_PLACES) {
            MaterialButton button = (MaterialButton) inflater.inflate(R.layout.item_show_more, placesList, false);
            button.setText(isShowingAllPlaces
                    ? activity.getString(R.string.today_fewer_places)
                    : activity.getString(R.string.today_more_places, places.size()));
            button.setOnClickListener(view -> {
                isShowingAllPlaces = !isShowingAllPlaces;
                renderPlaces();
            });
            placesList.addView(button);
        }
    }

    private void sortPlaces(List<Poi> places) {
        if (userLatLng != null) {
            Collections.sort(places, Comparator.comparingDouble(poi -> GeoUtils.distanceMeters(userLatLng, poi.latLng())));
        }
    }

    private void renderForecast() {
        forecastList.removeAllViews();
        for (WeatherHourlyForecast hour : hourlyWeather) {
            View item = inflater.inflate(R.layout.item_hourly_weather, forecastList, false);
            ((TextView) item.findViewById(R.id.hourly_time)).setText(hour.getHourLabel());
            ((TextView) item.findViewById(R.id.hourly_temperature)).setText(
                    String.format(Locale.US, "%.0f°", hour.getTemperatureCelsius())
            );
            forecastList.addView(item);
        }
        forecastSection.setVisibility(hourlyWeather.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // Alerts screen
    private void renderAlerts() {
        renderScopeChips();
        renderTypeChips();
        renderLevelChips();

        renderResolvedAlerts();

        List<Event> scoped = alertsInScope();
        List<Event> filtered = new ArrayList<>();
        for (Event hazard : scoped) {
            if (matchesFilters(hazard)) {
                filtered.add(hazard);
            }
        }
        sortAlerts(filtered);

        alertsSummary.setText(activity.getString(R.string.alerts_summary, filtered.size(), scoped.size()));
        alertsList.removeAllViews();
        if (filtered.isEmpty()) {
            alertsList.addView(emptyState());
            return;
        }
        for (int index = 0; index < filtered.size(); index++) {
            alertsList.addView(alertRow(alertsList, filtered.get(index), index < filtered.size() - 1));
        }
    }

    // shows that reports get dealt with, in the same area as the alerts above
    private void renderResolvedAlerts() {
        List<Event> scoped = inScope(resolvedHazards);
        resolvedList.removeAllViews();
        resolvedSection.setVisibility(scoped.isEmpty() ? View.GONE : View.VISIBLE);
        for (int index = 0; index < scoped.size(); index++) {
            resolvedList.addView(alertRow(resolvedList, scoped.get(index), index < scoped.size() - 1));
        }
    }

    private View emptyState() {
        View empty = inflater.inflate(R.layout.item_empty_text, alertsList, false);
        ((TextView) empty.findViewById(R.id.empty_text)).setText(R.string.alerts_empty);
        View clear = empty.findViewById(R.id.empty_action);
        boolean hasFilters = !alertTypeFilter.isEmpty() || !alertLevelFilter.isEmpty();
        clear.setVisibility(hasFilters ? View.VISIBLE : View.GONE);
        clear.setOnClickListener(view -> {
            alertTypeFilter = "";
            alertLevelFilter = "";
            renderAlerts();
        });
        return empty;
    }

    private void renderScopeChips() {
        alertScopeChips.removeAllViews();
        addScopeChip(SCOPE_NEAR, R.string.alerts_scope_near, userLatLng != null);
        addScopeChip(SCOPE_RESERVE, R.string.alerts_scope_reserve, contextReserve() != null);
        addScopeChip(SCOPE_ALL, R.string.alerts_scope_all, true);
    }

    private void addScopeChip(int scope, int labelRes, boolean isAvailable) {
        if (!isAvailable) {
            return;
        }
        alertScopeChips.addView(filterChip(activity.getString(labelRes), alertScope == scope, view -> {
            alertScope = scope;
            isScopeChosen = true;
            renderAlerts();
        }));
    }

    private void renderTypeChips() {
        Set<String> present = new LinkedHashSet<>();
        for (TravelerCatalog.AlertType type : TravelerCatalog.ALERT_TYPES) {
            for (Event hazard : alertsInScope()) {
                if (type == TravelerCatalog.alertType(hazard.getType())) {
                    present.add(type.code);
                    break;
                }
            }
        }
        if (!alertTypeFilter.isEmpty()) {
            present.add(alertTypeFilter);
        }

        alertTypeChips.removeAllViews();
        alertTypeChips.addView(filterChip(activity.getString(R.string.alerts_any_type), alertTypeFilter.isEmpty(), view -> {
            alertTypeFilter = "";
            renderAlerts();
        }));
        for (String code : present) {
            TravelerCatalog.AlertType type = TravelerCatalog.alertType(code);
            Chip chip = filterChip(activity.getString(type.labelRes), code.equals(alertTypeFilter), view -> {
                alertTypeFilter = code.equals(alertTypeFilter) ? "" : code;
                renderAlerts();
            });
            chip.setChipIconResource(type.iconRes);
            chip.setChipIconVisible(true);
            chip.setChipIconSize(dp(16));
            chip.setChipIconTint(ColorStateList.valueOf(code.equals(alertTypeFilter) ? Color.WHITE : PINE));
            alertTypeChips.addView(chip);
        }
    }

    private void renderLevelChips() {
        alertLevelChips.removeAllViews();
        alertLevelChips.addView(filterChip(activity.getString(R.string.alerts_any_level), alertLevelFilter.isEmpty(), view -> {
            alertLevelFilter = "";
            renderAlerts();
        }));
        for (String level : new String[]{"HIGH", "MEDIUM", "LOW"}) {
            alertLevelChips.addView(filterChip(activity.getString(TravelerCatalog.levelLabel(level)), level.equals(alertLevelFilter), view -> {
                alertLevelFilter = level.equals(alertLevelFilter) ? "" : level;
                renderAlerts();
            }));
        }
    }

    private List<Event> alertsInScope() {
        return inScope(hazards);
    }

    private List<Event> inScope(List<Event> events) {
        List<Event> result = new ArrayList<>();
        Reserve scopeReserve = contextReserve();
        for (Event hazard : events) {
            if (!hazard.hasCoordinates()) {
                continue;
            }
            if (alertScope == SCOPE_RESERVE && (scopeReserve == null || hazard.getReserveId() != scopeReserve.getId())) {
                continue;
            }
            if (alertScope == SCOPE_NEAR && userLatLng != null
                    && GeoUtils.distanceMeters(userLatLng, hazard.latLng()) > NEAR_ME_METERS) {
                continue;
            }
            result.add(hazard);
        }
        return result;
    }

    private boolean matchesFilters(Event hazard) {
        boolean matchesType = alertTypeFilter.isEmpty()
                || alertTypeFilter.equals(TravelerCatalog.alertType(hazard.getType()).code);
        boolean matchesLevel = alertLevelFilter.isEmpty() || alertLevelFilter.equalsIgnoreCase(hazard.getPriority());
        return matchesType && matchesLevel;
    }

    private String currentMapFilterKey() {
        if (!alertTypeFilter.isEmpty()) {
            return "alert:" + alertTypeFilter;
        }
        if (!alertLevelFilter.isEmpty()) {
            return "level:" + alertLevelFilter;
        }
        return "alerts";
    }

    private void sortAlerts(List<Event> items) {
        if (userLatLng == null) {
            Collections.sort(items, Comparator.comparingInt(event -> TravelerCatalog.levelRank(event.getPriority())));
            return;
        }
        Collections.sort(items, Comparator.comparingDouble(event -> GeoUtils.distanceMeters(userLatLng, event.latLng())));
    }

    // Reserves screen
    private void renderReserves() {
        List<Reserve> matches = new ArrayList<>();
        for (Reserve reserve : reserves) {
            if (reserveQuery.isEmpty() || reserve.getDisplayName().toLowerCase(Locale.US).contains(reserveQuery)) {
                matches.add(reserve);
            }
        }
        if (userLatLng != null) {
            Collections.sort(matches, Comparator.comparingDouble(this::distanceToReserve));
        } else {
            Collections.sort(matches, Comparator.comparing(Reserve::getDisplayName));
        }

        reservesList.removeAllViews();
        reservesEmptyText.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        for (int index = 0; index < matches.size(); index++) {
            reservesList.addView(reserveRow(matches.get(index), index < matches.size() - 1));
        }
    }

    private double distanceToReserve(Reserve reserve) {
        return reserve.getAreaBounds() == null ? Double.MAX_VALUE : GeoUtils.distanceToArea(userLatLng, reserve.getAreaBounds());
    }

    private View reserveRow(Reserve reserve, boolean hasDivider) {
        int alertCount = alertsForReserve(reserve).size();
        boolean isCurrent = reserveState.getActiveReserve() != null
                && reserveState.getActiveReserve().getId() == reserve.getId();

        String distance;
        if (isCurrent) {
            distance = activity.getString(R.string.reserves_you_are_here);
        } else if (userLatLng != null && reserve.getAreaBounds() != null) {
            distance = activity.getString(R.string.reserves_distance,
                    GeoUtils.formatDistance(GeoUtils.distanceToArea(userLatLng, reserve.getAreaBounds())));
        } else {
            distance = "";
        }
        String status = alertCount == 0
                ? activity.getString(R.string.reserves_no_hazards)
                : activity.getResources().getQuantityString(R.plurals.home_pill_hazards, alertCount, alertCount);

        View row = listRow(reservesList, R.drawable.ic_brand, PINE, reserve.getDisplayName(), status,
                alertCount == 0 ? MUTED : TravelerCatalog.COLOR_MEDIUM, distance, hasDivider);
        row.setOnClickListener(view -> host.showReserveOnMap(reserve));
        return row;
    }

    // Rows and details
    private View alertRow(ViewGroup parent, Event hazard, boolean hasDivider) {
        TravelerCatalog.AlertType type = TravelerCatalog.alertType(hazard.getType());
        boolean isHandled = "CLOSED".equalsIgnoreCase(hazard.getStatus());
        int color = isHandled ? TravelerCatalog.COLOR_STATUS_HANDLED : TravelerCatalog.levelColor(hazard.getPriority());
        String detail = isHandled
                ? activity.getString(R.string.report_status_handled) + " · " + formatAge(hazard.getUpdatedAt())
                : activity.getString(TravelerCatalog.levelLabel(hazard.getPriority())) + " · "
                + activity.getString(TravelerCatalog.statusLabel(hazard.getStatus())) + " · " + formatAge(hazard.getCreatedAt());
        String distance = userLatLng == null ? "" : formatDistanceWithDirection(hazard.latLng());
        View row = listRow(parent, type.iconRes, color, activity.getString(type.labelRes), detail, color, distance, hasDivider);

        TextView description = row.findViewById(R.id.row_description);
        if (!hazard.getDescription().isEmpty()) {
            description.setVisibility(View.VISIBLE);
            description.setText(hazard.getDescription());
        }
        row.setOnClickListener(view -> showAlertDetails(hazard));
        return row;
    }

    private View myReportRow(TrackedReport report, boolean hasDivider) {
        TravelerCatalog.AlertType type = TravelerCatalog.alertType(report.getType());
        int statusColor = TravelerCatalog.statusColor(report.getStatus());
        String sent = activity.getString(R.string.my_report_sent, formatAge(report.getSentAt()).toLowerCase(Locale.US));
        View row = listRow(myReportsList, type.iconRes, statusColor, activity.getString(type.labelRes), sent, MUTED,
                activity.getString(TravelerCatalog.statusLabel(report.getStatus())), hasDivider);
        ((TextView) row.findViewById(R.id.row_trailing)).setTextColor(statusColor);
        row.setClickable(false);
        return row;
    }

    private View placeRow(Poi poi, boolean hasDivider) {
        String detail = poi.getDescription().isEmpty() ? poi.getType() : poi.getDescription();
        String distance = userLatLng == null ? "" : GeoUtils.formatDistance(GeoUtils.distanceMeters(userLatLng, poi.latLng()));
        View row = listRow(placesList, TravelerCatalog.placeIcon(poi.getType()), PINE, poi.getName(), detail, MUTED, distance, hasDivider);
        row.setOnClickListener(view -> showPlaceDetails(poi));
        return row;
    }

    private View listRow(ViewGroup parent, int iconRes, int color, String title, String detail, int detailColor,
                         String trailing, boolean hasDivider) {
        View row = inflater.inflate(R.layout.item_info_row, parent, false);
        ImageView icon = row.findViewById(R.id.row_icon);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(color));

        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setCornerRadius(dp(12));
        iconBackground.setColor(tint(color));
        icon.setBackground(iconBackground);

        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        TextView detailText = row.findViewById(R.id.row_meta);
        detailText.setText(detail);
        detailText.setTextColor(detailColor);

        TextView trailingText = row.findViewById(R.id.row_trailing);
        trailingText.setText(trailing);
        trailingText.setVisibility(trailing.isEmpty() ? View.GONE : View.VISIBLE);
        row.findViewById(R.id.row_divider).setVisibility(hasDivider ? View.VISIBLE : View.GONE);
        return row;
    }

    void showAlertDetails(Event hazard) {
        TravelerCatalog.AlertType type = TravelerCatalog.alertType(hazard.getType());
        int color = TravelerCatalog.levelColor(hazard.getPriority());
        String meta = activity.getString(R.string.detail_status_meta,
                activity.getString(TravelerCatalog.levelLabel(hazard.getPriority())),
                activity.getString(TravelerCatalog.statusLabel(hazard.getStatus())),
                formatAge(hazard.getCreatedAt()).toLowerCase(Locale.US));

        Reserve reserve = reserveById(hazard.getReserveId());
        String place = reserve == null ? "" : reserve.getDisplayName();
        String description = hazard.getDescription().isEmpty()
                ? activity.getString(R.string.detail_no_description)
                : hazard.getDescription();
        showDetailSheet(type.iconRes, color, activity.getString(type.labelRes), meta, place, description, hazard.latLng());
    }

    void showPlaceDetails(Poi poi) {
        Reserve reserve = reserveById(poi.getReserveId());
        String place = reserve == null ? "" : reserve.getDisplayName();
        String description = poi.getDescription().isEmpty()
                ? activity.getString(R.string.detail_no_description)
                : poi.getDescription();
        showDetailSheet(TravelerCatalog.placeIcon(poi.getType()), PINE, poi.getName(), poi.getType(), place, description, poi.latLng());
    }

    private void showDetailSheet(int iconRes, int color, String title, String meta, String place, String description, LatLng latLng) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View sheet = inflater.inflate(R.layout.sheet_detail, null, false);

        ImageView icon = sheet.findViewById(R.id.detail_icon);
        icon.setImageResource(iconRes);
        icon.setImageTintList(ColorStateList.valueOf(color));
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setCornerRadius(dp(14));
        iconBackground.setColor(tint(color));
        icon.setBackground(iconBackground);

        ((TextView) sheet.findViewById(R.id.detail_title)).setText(title);
        TextView metaText = sheet.findViewById(R.id.detail_meta);
        metaText.setText(meta);
        metaText.setTextColor(color == PINE ? MUTED : color);
        ((TextView) sheet.findViewById(R.id.detail_description)).setText(description);

        TextView placeText = sheet.findViewById(R.id.detail_place);
        placeText.setText(place);
        placeText.setVisibility(place.isEmpty() ? View.GONE : View.VISIBLE);

        TextView distanceText = sheet.findViewById(R.id.detail_distance);
        if (userLatLng == null) {
            distanceText.setVisibility(View.GONE);
        } else {
            distanceText.setText(formatDistanceWithWalk(latLng));
        }

        sheet.findViewById(R.id.detail_map).setOnClickListener(view -> {
            dialog.dismiss();
            host.showPointOnMap(latLng);
        });
        sheet.findViewById(R.id.detail_directions).setOnClickListener(view -> {
            dialog.dismiss();
            host.openDirections(latLng);
        });
        dialog.setContentView(sheet);
        dialog.show();
    }

    private Chip filterChip(String label, boolean isSelected, View.OnClickListener onClick) {
        Chip chip = new Chip(activity);
        chip.setText(label);
        chip.setCheckable(false);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipMinHeight(dp(38));
        chip.setChipCornerRadius(dp(10));
        chip.setTextSize(14f);
        chip.setChipBackgroundColor(ColorStateList.valueOf(isSelected ? PINE : Color.WHITE));
        chip.setTextColor(isSelected ? Color.WHITE : INK);
        chip.setChipStrokeColor(ColorStateList.valueOf(isSelected ? PINE : Color.parseColor("#D5DDD7")));
        chip.setChipStrokeWidth(dp(1));
        chip.setOnClickListener(onClick);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMarginEnd(dp(8));
        chip.setLayoutParams(params);
        return chip;
    }

    // Weather
    private void loadWeather(boolean force) {
        if (userLatLng == null || isWeatherLoading || !weatherApiClient.hasApiKey() || !shouldLoadWeather(force)) {
            return;
        }

        LatLng target = userLatLng;
        isWeatherLoading = true;
        executorService.execute(() -> {
            try {
                WeatherCurrent loadedCurrent = weatherApiClient.loadCurrentWeather(target.latitude, target.longitude);
                List<WeatherHourlyForecast> loadedHourly = weatherApiClient.loadHourlyWeather(
                        target.latitude,
                        target.longitude,
                        HOURLY_ITEMS
                );
                activity.runOnUiThread(() -> {
                    isWeatherLoading = false;
                    currentWeather = loadedCurrent;
                    hourlyWeather = loadedHourly;
                    weatherLatLng = target;
                    weatherLoadedAt = System.currentTimeMillis();
                    renderMetrics();
                    renderTip();
                    renderForecast();
                });
            } catch (Exception exception) {
                activity.runOnUiThread(() -> {
                    isWeatherLoading = false;
                    weatherLatLng = target;
                    weatherLoadedAt = System.currentTimeMillis();
                    renderMetrics();
                });
            }
        });
    }

    private boolean shouldLoadWeather(boolean force) {
        if (force || weatherLatLng == null) {
            return true;
        }
        return System.currentTimeMillis() - weatherLoadedAt > WEATHER_MAX_AGE_MS
                || GeoUtils.distanceMeters(weatherLatLng, userLatLng) > WEATHER_RELOAD_METERS;
    }

    // Helper methods
    private Reserve contextReserve() {
        Reserve activeReserve = reserveState.getActiveReserve();
        return activeReserve != null ? activeReserve : GeoUtils.nearestReserve(userLatLng, reserves);
    }

    private List<Event> relevantAlerts() {
        Reserve activeReserve = reserveState.getActiveReserve();
        List<Event> result;
        if (activeReserve != null) {
            result = alertsForReserve(activeReserve);
        } else {
            result = new ArrayList<>();
            for (Event hazard : hazards) {
                boolean isNear = userLatLng == null || GeoUtils.distanceMeters(userLatLng, hazard.latLng()) <= NEAR_ME_METERS;
                if (hazard.hasCoordinates() && isNear) {
                    result.add(hazard);
                }
            }
        }

        Collections.sort(result, Comparator
                .comparingInt((Event event) -> TravelerCatalog.levelRank(event.getPriority()))
                .thenComparingDouble(event -> userLatLng == null ? 0 : GeoUtils.distanceMeters(userLatLng, event.latLng())));
        return result;
    }

    private List<Event> alertsForReserve(Reserve reserve) {
        List<Event> result = new ArrayList<>();
        for (Event hazard : hazards) {
            if (hazard.hasCoordinates() && hazard.getReserveId() == reserve.getId()) {
                result.add(hazard);
            }
        }
        return result;
    }

    private List<Poi> placesInContext() {
        Reserve scopeReserve = contextReserve();
        List<Poi> result = new ArrayList<>();
        for (Poi poi : pois) {
            if (poi.hasCoordinates() && (scopeReserve == null || poi.getReserveId() == scopeReserve.getId())) {
                result.add(poi);
            }
        }
        return result;
    }

    private Reserve reserveById(long id) {
        for (Reserve reserve : reserves) {
            if (reserve.getId() == id) {
                return reserve;
            }
        }
        return null;
    }

    private float nearestDistance(List<Event> items) {
        float nearest = Float.MAX_VALUE;
        for (Event event : items) {
            nearest = Math.min(nearest, GeoUtils.distanceMeters(userLatLng, event.latLng()));
        }
        return nearest;
    }

    private String formatDistanceWithDirection(LatLng target) {
        return GeoUtils.formatDistance(GeoUtils.distanceMeters(userLatLng, target)) + " " + compassDirection(target);
    }

    private String formatDistanceWithWalk(LatLng target) {
        float meters = GeoUtils.distanceMeters(userLatLng, target);
        String text = formatDistanceWithDirection(target);
        if (meters > MAX_WALK_METERS) {
            return text;
        }

        int minutes = Math.max(1, Math.round(meters / WALK_METERS_PER_MINUTE));
        String walk = minutes < 60
                ? activity.getString(R.string.walk_minutes, minutes)
                : activity.getString(R.string.walk_hours, minutes / 60, minutes % 60);
        return text + " · " + walk;
    }

    private String compassDirection(LatLng target) {
        float[] results = new float[2];
        Location.distanceBetween(userLatLng.latitude, userLatLng.longitude, target.latitude, target.longitude, results);
        String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int index = Math.round(((results[1] + 360f) % 360f) / 45f) % directions.length;
        return directions[index];
    }

    private String formatAge(String createdAt) {
        long createdMillis = TimeUtils.parseServerTimeMillis(createdAt);
        if (createdMillis < 0L) {
            return activity.getString(R.string.time_now);
        }

        long minutes = Math.max(0L, (System.currentTimeMillis() - createdMillis) / 60000L);
        if (minutes < 1L) {
            return activity.getString(R.string.time_now);
        }
        if (minutes < 60L) {
            return activity.getString(R.string.time_minutes, (int) minutes);
        }
        if (minutes < 1440L) {
            return activity.getString(R.string.time_hours, (int) (minutes / 60L));
        }
        return activity.getString(R.string.time_days, (int) (minutes / 1440L));
    }

    private String formatSyncAge(long syncMillis) {
        long minutes = Math.max(0L, (System.currentTimeMillis() - syncMillis) / 60000L);
        if (minutes < 1L) {
            return activity.getString(R.string.time_now).toLowerCase(Locale.US);
        }
        if (minutes < 60L) {
            return activity.getString(R.string.time_minutes, (int) minutes);
        }
        if (minutes < 1440L) {
            return activity.getString(R.string.time_hours, (int) (minutes / 60L));
        }
        return activity.getString(R.string.time_days, (int) (minutes / 1440L));
    }

    private String formatDuration(long seconds) {
        long minutes = Math.max(1L, seconds / 60L);
        if (minutes < 60L) {
            return minutes + " min";
        }
        return (minutes / 60L) + " h " + (minutes % 60L) + " min";
    }

    private int tint(int color) {
        return Color.argb(28, Color.red(color), Color.green(color), Color.blue(color));
    }

    private <T> void replace(List<T> target, List<T> source) {
        if (target == source) {
            return;
        }
        target.clear();
        target.addAll(source);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
