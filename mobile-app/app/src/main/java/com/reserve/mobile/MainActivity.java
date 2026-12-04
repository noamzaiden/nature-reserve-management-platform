package com.reserve.mobile;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements OnMapReadyCallback, LocationController.Host, HomeScreenController.Host {

    private static final long SYNC_INTERVAL_MS = 30000L;
    private static final long RETRY_BASE_DELAY_MS = 5000L;
    private static final long RETRY_MAX_DELAY_MS = 60000L;
    private static final long SPLASH_DURATION_MS = 1400L;
    private static final float POINT_FOCUS_ZOOM = 15.5f;
    private static final int SCREEN_HOME = 0;
    private static final int SCREEN_RESERVES = 1;
    private static final int SCREEN_MAP = 2;
    private static final int SCREEN_REPORT = 3;
    private static final int SCREEN_ALERTS = 4;
    private static final int SCREEN_DUTY = 5;
    private static final int COLOR_OFFER_BADGE = android.graphics.Color.parseColor("#D97706");
    private static final int NO_REPORT_TYPE = -1;
    private static final String FILTER_ALL = "all";
    private static final String FILTER_ALERTS = "alerts";
    private static final String FILTER_ALERT_PREFIX = "alert:";
    private static final String FILTER_LEVEL_PREFIX = "level:";
    private static final String FILTER_PLACE_PREFIX = "place:";
    private static final int COLOR_PINE = android.graphics.Color.parseColor("#0F3D2E");
    private static final int COLOR_INK = android.graphics.Color.parseColor("#14231C");
    private static final int COLOR_TYPE_SELECTED = android.graphics.Color.parseColor("#E5F1EA");
    private static final int COLOR_TYPE_DEFAULT = android.graphics.Color.WHITE;
    private static final int COLOR_TYPE_DEFAULT_STROKE = android.graphics.Color.parseColor("#D5DDD7");
    private static final String STATE_SCREEN = "current_screen";
    private static final int COLOR_STATUS_CHECKING = android.graphics.Color.parseColor("#735A2E");
    private static final int COLOR_STATUS_ONLINE = android.graphics.Color.parseColor("#17803D");
    private static final int COLOR_STATUS_OFFLINE = android.graphics.Color.parseColor("#C8281E");
    private static final int COLOR_MENU_DEFAULT = android.graphics.Color.parseColor("#0F3D2E");
    private static final int COLOR_MENU_ALERT = android.graphics.Color.parseColor("#C8281E");
    private static final String[] LOCATION_PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    // UI fields
    private Spinner reserveSpinner;
    private Spinner reportTypeSpinner;
    private TextView locationHintText;
    private TextView reserveAlertText;
    private TextView statusText;
    private TextView hazardCountText;
    private TextView weatherNowText;
    private TextView weatherHourlyText;
    private TextView selectedMediaText;
    private TextView reportLocationText;
    private TextView serverStatusText;
    private EditText reporterNameInput;
    private EditText reportDescriptionInput;
    private Button attachMediaButton;
    private Button capturePhotoButton;
    private Button submitReportButton;
    private MaterialButton manualLocationButton;
    private MaterialButton reportToggleButton;
    private MaterialButton poiToggleButton;
    private MaterialButton hazardToggleButton;
    private TextView northUpButton;
    private ImageButton mapLayersButton;
    private ImageButton myLocationButton;
    private ImageButton weatherToggleButton;
    private ImageButton weatherExpandButton;
    private DrawerLayout drawerLayout;
    private ImageButton menuButton;
    private View reportPanel;
    private View bottomSpacer;
    private View weatherOverlay;
    private View weatherHourlyPanel;
    private View homeScreen;
    private View reservesScreen;
    private View mapScreen;
    private View mapBanner;
    private View splashScreen;
    private TextView mapFocusText;
    private ImageButton fitReserveButton;
    private BottomNavigationView bottomNavigation;
    private MaterialButton[] reportTypeButtons;
    private View alertsScreen;
    private View dutyScreen;
    private View reportFab;
    private View mapFilterScroller;
    private View mapPickBanner;
    private android.widget.LinearLayout mapFilterChips;

    // Activity result launchers
    private ActivityResultLauncher<String[]> mediaPickerLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String[]> locationPermissionLauncher;
    private ActivityResultLauncher<Intent> rangerSignInLauncher;

    // State fields
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final List<Reserve> reserves = new ArrayList<>();
    private final List<Poi> allPois = new ArrayList<>();
    private final List<Event> allHazards = new ArrayList<>();
    private final List<Event> resolvedHazards = new ArrayList<>();
    private final ReserveApiClient reserveApiClient = new ReserveApiClient();
    private final ReportApiClient reportApiClient = new ReportApiClient();
    private final WeatherApiClient weatherApiClient = new WeatherApiClient();
    private final ReserveStateResolver reserveStateResolver = new ReserveStateResolver();
    private final MapToggleUiController toggleUiController = new MapToggleUiController();
    private GoogleMap googleMap;
    private MapController mapController;
    private WeatherUiController weatherController;
    private TravelerFeedStore feedStore;
    private final android.os.Handler syncHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable syncRunnable = this::syncFeed;
    private EventReportUiController reportUiController;
    private ReportMediaController reportMediaController;
    private ReportSubmissionController reportSubmissionController;
    private LocationController locationController;
    private HomeScreenController homeController;
    private RangerDutyController rangerController;
    private ReportTracker reportTracker;
    private Reserve mapFocusReserve;
    private int currentScreen = SCREEN_HOME;
    private int previousScreen = SCREEN_HOME;
    private int selectedReportType = NO_REPORT_TYPE;
    private String mapFilterKey = FILTER_ALL;
    private boolean wasPickingLocation;
    private LatLng currentUserLatLng;
    private ReserveState currentReserveState = ReserveState.noLocation(0);
    private boolean followUserCamera = false;
    private boolean hasOpenedMap = false;
    private boolean showWeather = false;
    private boolean syncInFlight = false;
    private boolean isInForeground = false;
    private int failedSyncCount = 0;

    // Feed sync callbacks, always delivered on the main thread
    private final TravelerFeedStore.Listener feedListener = new TravelerFeedStore.Listener() {
        @Override
        public void onCachedFeedLoaded(TravelerFeed feed) {
            // a fresh network result may already be on screen
            if (reserves.isEmpty()) {
                applyFeed(feed);
            }
        }

        @Override
        public void onFeedLoaded(TravelerFeed feed) {
            applyFeed(feed);
            onSyncSucceeded();
        }

        @Override
        public void onFeedUnchanged() {
            onSyncSucceeded();
        }

        @Override
        public void onSyncFailed(Exception exception) {
            syncInFlight = false;
            failedSyncCount++;
            updateServerStatus(false);
            if (reserves.isEmpty()) {
                statusText.setText(R.string.status_reserve_load_failed);
            }
            scheduleNextSync(retryDelayMillis());
        }
    };

    // Controller hosts
    private final ReportSubmissionController.Host reportSubmissionHost = new ReportSubmissionController.Host() {
        @Override
        public void setBusyState(boolean busy, String message) {
            MainActivity.this.setBusyState(busy, message);
        }

        @Override
        public void requestLocationTracking() {
            startLocationTracking();
        }

        @Override
        public void onReportLocationResolved(LatLng latLng) {
            applyCurrentLocation(latLng, false, false);
        }

        @Override
        public void onMissingLocationForReport() {
            updateReportLocationText();
        }

        @Override
        public void onReportSubmitted(ReportApiClient.Receipt receipt) {
            reportTracker.add(receipt);
            homeController.setMyReports(reportTracker.getReports());
            resetReportDraft();
            showScreen(SCREEN_HOME);
        }

        @Override
        public void reloadHazards() {
            syncNow();
        }

        @Override
        public void updateServerStatus(boolean online) {
            MainActivity.this.updateServerStatus(online);
        }
    };

    private final RangerDutyController.Host rangerHost = new RangerDutyController.Host() {
        @Override
        public void openRangerSignIn() {
            rangerSignInLauncher.launch(new Intent(MainActivity.this, RangerSignInActivity.class));
        }

        @Override
        public void openDutyScreen() {
            showScreen(SCREEN_DUTY);
        }

        @Override
        public boolean isDutyScreenVisible() {
            return currentScreen == SCREEN_DUTY;
        }

        @Override
        public void showTaskOnMap(RangerTask task) {
            onActiveTaskChanged(task);
            showPointOnMap(task.latLng());
        }

        @Override
        public void openDirections(LatLng latLng) {
            MainActivity.this.openDirections(latLng);
        }

        // travelers never see the Duty tab; it appears only while a ranger is signed in
        @Override
        public void onRangerSignedInChanged(boolean signedIn) {
            bottomNavigation.getMenu().findItem(R.id.nav_duty).setVisible(signedIn);
            if (!signedIn && currentScreen == SCREEN_DUTY) {
                showScreen(SCREEN_HOME);
            }
        }

        @Override
        public void onActiveTaskChanged(RangerTask task) {
            boolean hasPin = task != null && task.hasLocation();
            mapController.setTaskLocation(hasPin ? task.latLng() : null, hasPin ? task.getTypeLabel() : null);
            refreshMapContent();
        }

        @Override
        public void setDutyBadge(boolean hasOffer, int unread) {
            if (!hasOffer && unread == 0) {
                bottomNavigation.removeBadge(R.id.nav_duty);
                return;
            }
            BadgeDrawable badge = bottomNavigation.getOrCreateBadge(R.id.nav_duty);
            badge.setBackgroundColor(hasOffer ? COLOR_OFFER_BADGE : COLOR_MENU_ALERT);
            if (hasOffer) {
                badge.clearNumber();
            } else {
                badge.setNumber(unread);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        FusedLocationProviderClient fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        mapController = new MapController(this);
        weatherController = new WeatherUiController(this, weatherApiClient, executorService);
        feedStore = new TravelerFeedStore(this, reserveApiClient, executorService);
        reportUiController = new EventReportUiController();
        locationController = new LocationController(fusedLocationClient);
        reportSubmissionController = new ReportSubmissionController(
                this,
                getContentResolver(),
                fusedLocationClient,
                executorService,
                reportApiClient
        );

        bindViews();
        reportMediaController = new ReportMediaController(this, selectedMediaText);
        homeController = new HomeScreenController(this, this, weatherApiClient, executorService);
        rangerController = new RangerDutyController(this, rangerHost);
        reportTracker = new ReportTracker(this, reportApiClient, executorService);
        homeController.setMyReports(reportTracker.getReports());
        configureRangerSignIn();
        configureTypeSpinner();
        configureMediaPicker();
        configureLocationPermissionLauncher();
        configureButtons();
        configureNavigation();
        configureSplash(savedInstanceState);
        boolean mapConfigured = configureMap();
        updateToggleLabels();
        updateServerStatus(null);
        reportMediaController.updateSelectedMediaText();
        updateReportLocationText();
        statusText.setText(mapConfigured
                ? R.string.status_loading_reserves
                : R.string.status_map_unavailable);
        renderHome();
        rangerHost.onRangerSignedInChanged(rangerController.isSignedIn());
        showScreen(savedInstanceState == null ? SCREEN_HOME : savedInstanceState.getInt(STATE_SCREEN, SCREEN_HOME));
        openDutyFromNotification(getIntent());

        // show the last saved data right away, then refresh it in onStart
        feedStore.loadCached(feedListener);
    }

    @Override
    protected void onStart() {
        super.onStart();
        isInForeground = true;
        syncNow();
        rangerController.onStart();
    }

    // no polling while the app is in the background, to save battery and server load
    @Override
    protected void onStop() {
        super.onStop();
        isInForeground = false;
        syncHandler.removeCallbacks(syncRunnable);
        rangerController.onStop();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openDutyFromNotification(intent);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SCREEN, currentScreen);
    }

    private void bindViews() {
        reserveSpinner = findViewById(R.id.reserve_spinner);
        reportTypeSpinner = findViewById(R.id.report_type_spinner);
        locationHintText = findViewById(R.id.location_hint_text);
        reserveAlertText = findViewById(R.id.reserve_alert_text);
        statusText = findViewById(R.id.status_text);
        hazardCountText = findViewById(R.id.event_count_text);
        weatherNowText = findViewById(R.id.weather_now_text);
        weatherHourlyText = findViewById(R.id.weather_hourly_text);
        selectedMediaText = findViewById(R.id.selected_media_text);
        reportLocationText = findViewById(R.id.report_location_text);
        serverStatusText = findViewById(R.id.server_status_text);
        reporterNameInput = findViewById(R.id.reporter_name_input);
        reportDescriptionInput = findViewById(R.id.report_description_input);
        attachMediaButton = findViewById(R.id.attach_media_button);
        capturePhotoButton = findViewById(R.id.capture_photo_button);
        submitReportButton = findViewById(R.id.submit_report_button);
        manualLocationButton = findViewById(R.id.manual_location_button);
        reportToggleButton = findViewById(R.id.report_toggle_button);
        poiToggleButton = findViewById(R.id.poi_toggle_button);
        hazardToggleButton = findViewById(R.id.hazard_toggle_button);
        northUpButton = findViewById(R.id.north_up_button);
        mapLayersButton = findViewById(R.id.map_layers_button);
        myLocationButton = findViewById(R.id.my_location_button);
        weatherToggleButton = findViewById(R.id.weather_toggle_button);
        weatherExpandButton = findViewById(R.id.weather_expand_button);
        drawerLayout = findViewById(R.id.drawer_layout);
        menuButton = findViewById(R.id.menu_button);
        reportPanel = findViewById(R.id.report_panel);
        bottomSpacer = findViewById(R.id.bottom_spacer);
        weatherOverlay = findViewById(R.id.weather_overlay);
        weatherHourlyPanel = findViewById(R.id.weather_hourly_panel);
        homeScreen = findViewById(R.id.home_screen);
        reservesScreen = findViewById(R.id.reserves_screen);
        mapScreen = findViewById(R.id.map_screen);
        mapBanner = findViewById(R.id.map_banner);
        splashScreen = findViewById(R.id.splash_screen);
        mapFocusText = findViewById(R.id.map_focus_text);
        fitReserveButton = findViewById(R.id.fit_reserve_button);
        bottomNavigation = findViewById(R.id.bottom_navigation);
        alertsScreen = findViewById(R.id.alerts_screen);
        dutyScreen = findViewById(R.id.duty_screen);
        reportFab = findViewById(R.id.report_fab);
        mapFilterScroller = findViewById(R.id.map_filter_scroller);
        mapPickBanner = findViewById(R.id.map_pick_banner);
        mapFilterChips = findViewById(R.id.map_filter_chips);
    }

    private void configureTypeSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                getResources().getStringArray(R.array.report_types)
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        reportTypeSpinner.setAdapter(adapter);

        buildReportTypeGrid();
    }

    private void buildReportTypeGrid() {
        GridLayout grid = findViewById(R.id.report_type_grid);
        TravelerCatalog.AlertType[] types = TravelerCatalog.ALERT_TYPES;
        reportTypeButtons = new MaterialButton[types.length];

        for (int index = 0; index < types.length; index++) {
            int typeIndex = index;
            MaterialButton button = (MaterialButton) getLayoutInflater().inflate(R.layout.item_report_type, grid, false);
            button.setText(types[index].labelRes);
            button.setIconResource(types[index].iconRes);
            button.setOnClickListener(view -> selectReportType(typeIndex));

            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
            );
            params.width = 0;
            params.setMargins(index % 2 == 0 ? 0 : dp(4), dp(4), index % 2 == 0 ? dp(4) : 0, dp(4));
            button.setLayoutParams(params);
            grid.addView(button);
            reportTypeButtons[index] = button;
        }
        selectReportType(NO_REPORT_TYPE);
    }

    private void selectReportType(int typeIndex) {
        selectedReportType = typeIndex;
        if (typeIndex != NO_REPORT_TYPE) {
            reportTypeSpinner.setSelection(typeIndex, false);
        }
        for (int index = 0; index < reportTypeButtons.length; index++) {
            boolean isSelected = index == typeIndex;
            int color = isSelected ? COLOR_PINE : COLOR_INK;
            reportTypeButtons[index].setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    isSelected ? COLOR_TYPE_SELECTED : COLOR_TYPE_DEFAULT
            ));
            reportTypeButtons[index].setStrokeColor(android.content.res.ColorStateList.valueOf(
                    isSelected ? COLOR_PINE : COLOR_TYPE_DEFAULT_STROKE
            ));
            reportTypeButtons[index].setStrokeWidth(dp(isSelected ? 2 : 1));
            reportTypeButtons[index].setTextColor(color);
            reportTypeButtons[index].setIconTint(android.content.res.ColorStateList.valueOf(color));
            reportTypeButtons[index].setSelected(isSelected);
        }
    }

    private void configureMediaPicker() {
        mediaPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenMultipleDocuments(),
                uris -> reportMediaController.onMediaPicked(uris)
        );
        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> reportMediaController.onCameraCaptureResult(Boolean.TRUE.equals(success))
        );
    }

    private void configureLocationPermissionLauncher() {
        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                            || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                    if (!granted) {
                        onLocationPermissionDenied();
                        return;
                    }
                    if (locationController != null) {
                        locationController.startTracking(googleMap, this);
                    }
                }
        );
    }

    private void configureButtons() {
        attachMediaButton.setOnClickListener(view -> reportMediaController.openMediaPicker(mediaPickerLauncher));
        capturePhotoButton.setOnClickListener(view -> launchCameraCapture());
        submitReportButton.setOnClickListener(view -> submitTravelerReport());
        manualLocationButton.setOnClickListener(view -> startManualLocationSelection());
        reportToggleButton.setOnClickListener(view -> openReportScreen());
        findViewById(R.id.report_close_button).setOnClickListener(view -> closeReportScreen());
        findViewById(R.id.map_pick_cancel).setOnClickListener(view -> cancelManualLocation());
        fitReserveButton.setOnClickListener(view -> {
            followUserCamera = false;
            fitMapToContext();
        });
        menuButton.setOnClickListener(view -> drawerLayout.openDrawer(GravityCompat.END));
        findViewById(R.id.drawer_layers_row).setOnClickListener(view -> showMapLayersMenu());
        findViewById(R.id.drawer_north_row).setOnClickListener(view -> {
            resetMapOrientation();
            drawerLayout.closeDrawer(GravityCompat.END);
        });
        findViewById(R.id.drawer_weather_row).setOnClickListener(view -> {
            toggleWeather();
            drawerLayout.closeDrawer(GravityCompat.END);
        });
        myLocationButton.setOnClickListener(view -> {
            followUserCamera = true;
            moveCameraToUser(true);
        });
        northUpButton.setOnClickListener(view -> {
            resetMapOrientation();
            drawerLayout.closeDrawer(GravityCompat.END);
        });
        poiToggleButton.setOnClickListener(view -> {
            mapController.setShowPois(!mapController.isShowingPois());
            onMapLayerChanged(false);
        });
        hazardToggleButton.setOnClickListener(view -> {
            mapController.setShowHazards(!mapController.isShowingHazards());
            onMapLayerChanged(true);
        });
        weatherExpandButton.setOnClickListener(view -> {
            weatherController.toggleExpanded();
            refreshWeather(false);
        });
    }

    private void configureNavigation() {
        bottomNavigation.setOnItemSelectedListener(this::onBottomNavigationSelected);
        bottomNavigation.setOnItemReselectedListener(item -> {
            if (item.getItemId() == R.id.nav_map) {
                fitMapToContext();
            }
        });
        statusText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                statusText.setVisibility(text.length() == 0 ? View.GONE : View.VISIBLE);
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackPressed(this);
            }
        });
    }

    private void handleBackPressed(OnBackPressedCallback callback) {
        if (drawerLayout.isDrawerOpen(GravityCompat.END)) {
            drawerLayout.closeDrawer(GravityCompat.END);
            return;
        }
        if (reportUiController.isSelectingManualLocation()) {
            cancelManualLocation();
            return;
        }
        if (currentScreen == SCREEN_REPORT) {
            closeReportScreen();
            return;
        }
        if (currentScreen != SCREEN_HOME) {
            showScreen(SCREEN_HOME);
            return;
        }
        callback.setEnabled(false);
        getOnBackPressedDispatcher().onBackPressed();
        callback.setEnabled(true);
    }

    private boolean onBottomNavigationSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.nav_home) {
            showScreen(SCREEN_HOME);
        } else if (itemId == R.id.nav_alerts) {
            showScreen(SCREEN_ALERTS);
        } else if (itemId == R.id.nav_reserves) {
            showScreen(SCREEN_RESERVES);
        } else if (itemId == R.id.nav_map) {
            openMapScreen();
        } else if (itemId == R.id.nav_duty) {
            showScreen(SCREEN_DUTY);
        }
        return true;
    }

    private void configureRangerSignIn() {
        rangerSignInLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK) {
                rangerController.onSignedIn();
            }
        });
    }

    // a tap on an assignment notification opens the Duty tab
    private void openDutyFromNotification(Intent intent) {
        if (intent != null && intent.getBooleanExtra(RangerNotifier.EXTRA_OPEN_DUTY, false)) {
            intent.removeExtra(RangerNotifier.EXTRA_OPEN_DUTY);
            if (rangerController.isSignedIn()) {
                showScreen(SCREEN_DUTY);
                rangerController.syncNow();
            }
        }
    }

    private void configureSplash(Bundle savedInstanceState) {
        getWindow().setBackgroundDrawableResource(android.R.color.white);
        if (savedInstanceState != null) {
            splashScreen.setVisibility(View.GONE);
            return;
        }
        splashScreen.postDelayed(() -> splashScreen.animate()
                .alpha(0f)
                .setDuration(280L)
                .withEndAction(() -> splashScreen.setVisibility(View.GONE))
                .start(), SPLASH_DURATION_MS);
    }

    private void closeReportScreen() {
        showScreen(previousScreen == SCREEN_REPORT ? SCREEN_HOME : previousScreen);
    }

    private void cancelManualLocation() {
        reportUiController.clearManualLocation(manualLocationButton, reportLocationText, currentUserLatLng, this);
        refreshMapContent();
        showScreen(SCREEN_REPORT);
    }

    private void showScreen(int screen) {
        if (screen == SCREEN_DUTY && !rangerController.isSignedIn()) {
            screen = SCREEN_HOME;
        }
        if (screen == SCREEN_REPORT && currentScreen != SCREEN_REPORT && !reportUiController.isSelectingManualLocation()
                && currentScreen != SCREEN_MAP) {
            previousScreen = currentScreen;
        } else if (screen == SCREEN_REPORT && currentScreen == SCREEN_MAP && !wasPickingLocation) {
            previousScreen = SCREEN_MAP;
        }
        wasPickingLocation = false;
        currentScreen = screen;
        homeScreen.setVisibility(screen == SCREEN_HOME ? View.VISIBLE : View.GONE);
        reservesScreen.setVisibility(screen == SCREEN_RESERVES ? View.VISIBLE : View.GONE);
        alertsScreen.setVisibility(screen == SCREEN_ALERTS ? View.VISIBLE : View.GONE);
        dutyScreen.setVisibility(screen == SCREEN_DUTY ? View.VISIBLE : View.GONE);
        reportFab.setVisibility(screen == SCREEN_HOME || screen == SCREEN_ALERTS ? View.VISIBLE : View.GONE);
        bottomNavigation.setVisibility(screen == SCREEN_REPORT ? View.GONE : View.VISIBLE);
        boolean isPicking = screen == SCREEN_MAP && reportUiController.isSelectingManualLocation();
        mapPickBanner.setVisibility(isPicking ? View.VISIBLE : View.GONE);
        mapFilterScroller.setVisibility(isPicking ? View.GONE : View.VISIBLE);
        mapBanner.setVisibility(isPicking ? View.GONE : View.VISIBLE);
        if (screen == SCREEN_RESERVES) {
            findViewById(R.id.reserves_scroll).scrollTo(0, 0);
        }

        // the map stays laid out so it is ready when opened
        mapScreen.setVisibility(screen == SCREEN_MAP ? View.VISIBLE : View.INVISIBLE);
        reportUiController.setReportPanelVisible(screen == SCREEN_REPORT, reportPanel, bottomSpacer, reportToggleButton);
        drawerLayout.closeDrawer(GravityCompat.END);
        drawerLayout.setDrawerLockMode(screen == SCREEN_MAP
                ? DrawerLayout.LOCK_MODE_UNLOCKED
                : DrawerLayout.LOCK_MODE_LOCKED_CLOSED);

        int navigationItem = R.id.nav_home;
        if (screen == SCREEN_RESERVES) {
            navigationItem = R.id.nav_reserves;
        } else if (screen == SCREEN_MAP) {
            navigationItem = R.id.nav_map;
        } else if (screen == SCREEN_ALERTS) {
            navigationItem = R.id.nav_alerts;
        } else if (screen == SCREEN_DUTY) {
            navigationItem = R.id.nav_duty;
        }
        bottomNavigation.getMenu().findItem(navigationItem).setChecked(true);
        if (screen == SCREEN_DUTY) {
            rangerController.onDutyScreenShown();
        }

        if (screen == SCREEN_MAP && !hasOpenedMap) {
            hasOpenedMap = true;
            fitMapWhenReady();
        }
        refreshWeather(false);
    }

    private void fitMapWhenReady() {
        mapScreen.post(this::fitMapToContext);
    }

    private void fitMapToContext() {
        if (googleMap == null || mapScreen.getWidth() == 0) {
            return;
        }

        Reserve reserve = getHighlightedReserve();
        boolean viewingOtherReserve = mapFocusReserve != null && !isActiveReserve(mapFocusReserve);
        if (reserve == null) {
            reserve = GeoUtils.nearestReserve(currentUserLatLng, reserves);
        }
        if (reserve == null || reserve.getAreaBounds() == null) {
            if (currentUserLatLng != null) {
                moveCameraToUser(true);
            }
            return;
        }

        AreaBounds area = reserve.getAreaBounds();
        LatLngBounds.Builder builder = new LatLngBounds.Builder()
                .include(new LatLng(area.getMinLatitude(), area.getMinLongitude()))
                .include(new LatLng(area.getMaxLatitude(), area.getMaxLongitude()));
        if (currentUserLatLng != null && !viewingOtherReserve) {
            builder.include(currentUserLatLng);
        }

        applyMapPadding();
        googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), dp(18)));
    }

    private void applyMapPadding() {
        int bottom = mapBanner.getVisibility() == View.VISIBLE ? mapScreen.getHeight() - mapBanner.getTop() : dp(12);
        googleMap.setPadding(dp(10), dp(58), dp(68), bottom);
    }

    private Reserve getHighlightedReserve() {
        return mapFocusReserve != null ? mapFocusReserve : currentReserveState.getActiveReserve();
    }

    private boolean isActiveReserve(Reserve reserve) {
        Reserve activeReserve = currentReserveState.getActiveReserve();
        return activeReserve != null && activeReserve.getId() == reserve.getId();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void renderHome() {
        homeController.render(currentUserLatLng, currentReserveState, reserves, allHazards, resolvedHazards, allPois,
                hasLocationPermission());
    }

    private void updateMapFocusText() {
        Reserve reserve = getHighlightedReserve();
        mapFocusText.setVisibility(reserve == null ? View.GONE : View.VISIBLE);

        // the reserve title already says where the user is
        locationHintText.setVisibility(reserve != null && isActiveReserve(reserve) ? View.GONE : View.VISIBLE);
        if (reserve != null && !isActiveReserve(reserve)) {
            showFocusedReserveDetails(reserve);
        }
        if (reserve != null) {
            mapFocusText.setText(getString(R.string.map_viewing_reserve, reserve.getDisplayName()));
        }
    }

    // the banner describes the reserve being viewed, not the one the user is in
    private void showFocusedReserveDetails(Reserve reserve) {
        int hazardCount = 0;
        boolean hasFire = false;
        for (Event hazard : allHazards) {
            if (hazard.hasCoordinates() && hazard.getReserveId() == reserve.getId()) {
                hazardCount++;
                hasFire = hasFire || hazard.isFire();
            }
        }

        if (currentUserLatLng != null && reserve.getAreaBounds() != null) {
            locationHintText.setText(getString(
                    R.string.map_focus_distance,
                    GeoUtils.formatDistance(GeoUtils.distanceToArea(currentUserLatLng, reserve.getAreaBounds()))
            ));
        } else {
            locationHintText.setText(R.string.map_focus_no_location);
        }
        reserveAlertText.setVisibility(hasFire ? View.VISIBLE : View.GONE);
        hazardCountText.setText(hazardCount == 0
                ? getString(R.string.no_hazards_inside)
                : getResources().getQuantityString(R.plurals.hazard_count_inside, hazardCount, hazardCount));
    }

    // Home screen actions
    @Override
    public void openMapScreen() {
        mapFilterKey = FILTER_ALL;
        openMapKeepingFilter();
    }

    private void openMapKeepingFilter() {
        mapFocusReserve = null;
        followUserCamera = false;
        updateReserveState();
        showScreen(SCREEN_MAP);
        fitMapWhenReady();
    }

    @Override
    public void openReportScreen() {
        showScreen(SCREEN_REPORT);
        if (!currentReserveState.hasActiveReserve()) {
            showShortToast(R.string.report_pick_location);
        }
    }

    @Override
    public void openAlertsScreen() {
        showScreen(SCREEN_ALERTS);
    }

    @Override
    public void openMapWithFilter(String filterKey) {
        mapFilterKey = filterKey;
        openMapKeepingFilter();
    }

    @Override
    public void showPointOnMap(LatLng latLng) {
        followUserCamera = false;
        showScreen(SCREEN_MAP);
        if (googleMap != null) {
            mapScreen.post(() -> {
                applyMapPadding();
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, POINT_FOCUS_ZOOM));
            });
        }
    }

    @Override
    public void showReserveOnMap(Reserve reserve) {
        mapFocusReserve = reserve;
        followUserCamera = false;
        updateReserveState();
        showScreen(SCREEN_MAP);
        fitMapWhenReady();
    }

    @Override
    public void openDirections(LatLng latLng) {
        Uri uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination="
                + latLng.latitude + "," + latLng.longitude);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException exception) {
            showShortToast(R.string.directions_unavailable);
        }
    }

    @Override
    public void requestLocationAccess() {
        startLocationTracking();
    }

    @Override
    public void refreshData() {
        syncNow();
    }

    @Override
    public void showEmergencyNumbers() {
        String[] labels = {
                getString(R.string.emergency_police),
                getString(R.string.emergency_ambulance),
                getString(R.string.emergency_fire)
        };
        String[] numbers = {"100", "101", "102"};
        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_title)
                .setItems(labels, (dialog, which) -> openDialer(numbers[which]))
                .show();
    }

    private void openDialer(String number) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number)));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, number, Toast.LENGTH_LONG).show();
        }
    }

    private boolean configureMap() {
        if (!hasConfiguredMapsApiKey()) {
            startLocationTracking();
            return false;
        }

        Fragment existingFragment = getSupportFragmentManager().findFragmentById(R.id.map_fragment_container);
        SupportMapFragment mapFragment;
        if (existingFragment instanceof SupportMapFragment) {
            mapFragment = (SupportMapFragment) existingFragment;
        } else {
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.map_fragment_container, mapFragment)
                    .commitNow();
        }
        mapFragment.getMapAsync(this);
        return true;
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setMapToolbarEnabled(false);
        googleMap.getUiSettings().setMyLocationButtonEnabled(false);
        googleMap.getUiSettings().setCompassEnabled(false);
        googleMap.getUiSettings().setIndoorLevelPickerEnabled(true);
        googleMap.setOnCameraMoveStartedListener(reason -> {
            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                followUserCamera = false;
            }
        });
        googleMap.setOnMapClickListener(this::handleMapClickForManualLocation);
        googleMap.setOnMarkerClickListener(this::handleMarkerClick);
        mapController.attachMap(map);
        refreshMapContent();
        startLocationTracking();
        if (currentScreen == SCREEN_MAP) {
            fitMapWhenReady();
        }
    }

    @Override
    public void onInitialLocationAvailable(LatLng latLng) {
        applyCurrentLocation(latLng, false, false);
        if (currentScreen == SCREEN_MAP) {
            fitMapWhenReady();
        }
    }

    @Override
    public void onLiveLocationAvailable(LatLng latLng) {
        applyCurrentLocation(latLng, followUserCamera, true);
    }

    @Override
    public void onLocationUnavailable() {
        updateReportLocationText();
        refreshWeather(false);
    }

    // Feed sync
    private void syncNow() {
        syncHandler.removeCallbacks(syncRunnable);
        syncFeed();
    }

    private void syncFeed() {
        if (syncInFlight) {
            return;
        }
        syncInFlight = true;
        feedStore.sync(feedListener);
    }

    private void onSyncSucceeded() {
        syncInFlight = false;
        failedSyncCount = 0;
        updateServerStatus(true);
        reportTracker.refresh(reports -> homeController.setMyReports(reports));
        scheduleNextSync(SYNC_INTERVAL_MS);
    }

    private void scheduleNextSync(long delayMillis) {
        syncHandler.removeCallbacks(syncRunnable);
        if (isInForeground) {
            syncHandler.postDelayed(syncRunnable, delayMillis);
        }
    }

    // waits longer after each failure, so a down server is not flooded with retries
    private long retryDelayMillis() {
        int exponent = Math.min(failedSyncCount - 1, 4);
        return Math.min(RETRY_MAX_DELAY_MS, RETRY_BASE_DELAY_MS << Math.max(0, exponent));
    }

    private void startManualLocationSelection() {
        reportUiController.startManualLocationSelection(manualLocationButton);
        wasPickingLocation = true;
        showScreen(SCREEN_MAP);
        fitMapWhenReady();
        showShortToast(R.string.report_manual_location_hint);
    }

    private boolean handleMarkerClick(com.google.android.gms.maps.model.Marker marker) {
        if (reportUiController.isSelectingManualLocation()) {
            handleMapClickForManualLocation(marker.getPosition());
            return true;
        }
        Object tag = marker.getTag();
        if (tag instanceof Event) {
            homeController.showAlertDetails((Event) tag);
            return true;
        }
        if (tag instanceof Poi) {
            homeController.showPlaceDetails((Poi) tag);
            return true;
        }
        return false;
    }

    private void handleMapClickForManualLocation(LatLng latLng) {
        if (!reportUiController.isSelectingManualLocation()) {
            return;
        }
        reportUiController.saveManualLocation(
                latLng,
                googleMap,
                manualLocationButton,
                reportLocationText,
                currentUserLatLng,
                this
        );
        showShortToast(R.string.report_manual_location_saved);
        wasPickingLocation = true;
        showScreen(SCREEN_REPORT);
    }

    private void toggleWeather() {
        showWeather = !showWeather;
        updateToggleLabels();
        refreshWeather(showWeather);
    }

    private void refreshMapContent() {
        Reserve focusReserve = getHighlightedReserve();
        if (focusReserve == null) {
            focusReserve = GeoUtils.nearestReserve(currentUserLatLng, reserves);
        }
        mapController.refresh(reserves, visibleMapPlaces(focusReserve), visibleMapAlerts(), focusReserve, hasLocationPermission());
        renderMapFilters(focusReserve);
        reportUiController.restoreManualLocationMarker(googleMap, this);
    }

    // places stay within the reserve in view, so the map is never crowded
    private List<Poi> visibleMapPlaces(Reserve focusReserve) {
        List<Poi> result = new ArrayList<>();
        boolean showsPlaces = FILTER_ALL.equals(mapFilterKey) || mapFilterKey.startsWith(FILTER_PLACE_PREFIX);
        if (!showsPlaces) {
            return result;
        }

        String placeKey = mapFilterKey.startsWith(FILTER_PLACE_PREFIX)
                ? mapFilterKey.substring(FILTER_PLACE_PREFIX.length())
                : "";
        for (Poi poi : allPois) {
            boolean inReserve = focusReserve != null && poi.getReserveId() == focusReserve.getId();
            if (inReserve && (placeKey.isEmpty() || placeKey.equals(placeFilterValue(poi)))) {
                result.add(poi);
            }
        }
        return result;
    }

    private String placeFilterValue(Poi poi) {
        String key = TravelerCatalog.essentialKey(poi.getType());
        return key.isEmpty() ? poi.getType() : key;
    }

    private List<Event> visibleMapAlerts() {
        List<Event> result = new ArrayList<>();
        if (mapFilterKey.startsWith(FILTER_PLACE_PREFIX)) {
            return result;
        }
        for (Event hazard : allHazards) {
            if (matchesMapFilter(hazard)) {
                result.add(hazard);
            }
        }
        return result;
    }

    private boolean matchesMapFilter(Event hazard) {
        if (mapFilterKey.startsWith(FILTER_ALERT_PREFIX)) {
            return mapFilterKey.substring(FILTER_ALERT_PREFIX.length())
                    .equals(TravelerCatalog.alertType(hazard.getType()).code);
        }
        if (mapFilterKey.startsWith(FILTER_LEVEL_PREFIX)) {
            return mapFilterKey.substring(FILTER_LEVEL_PREFIX.length()).equalsIgnoreCase(hazard.getPriority());
        }
        return true;
    }

    private void renderMapFilters(Reserve focusReserve) {
        mapFilterChips.removeAllViews();
        addMapFilterChip(FILTER_ALL, getString(R.string.map_filter_all), 0);
        addMapFilterChip(FILTER_ALERTS, getString(R.string.map_filter_alerts), R.drawable.ic_bell);

        for (TravelerCatalog.AlertType type : TravelerCatalog.ALERT_TYPES) {
            String key = FILTER_ALERT_PREFIX + type.code;
            if (key.equals(mapFilterKey) || hasAlertOfType(type)) {
                addMapFilterChip(key, getString(type.labelRes), type.iconRes);
            }
        }
        if (mapFilterKey.startsWith(FILTER_LEVEL_PREFIX)) {
            String level = mapFilterKey.substring(FILTER_LEVEL_PREFIX.length());
            addMapFilterChip(mapFilterKey, getString(TravelerCatalog.levelLabel(level)), R.drawable.ic_bell);
        }
        for (TravelerCatalog.Essential essential : TravelerCatalog.ESSENTIALS) {
            if (hasPlaceOfKind(focusReserve, essential.key)) {
                addMapFilterChip(FILTER_PLACE_PREFIX + essential.key, getString(essential.labelRes), essential.iconRes);
            }
        }
        scrollToSelectedMapFilter();
    }

    private void scrollToSelectedMapFilter() {
        mapFilterChips.post(() -> {
            for (int index = 0; index < mapFilterChips.getChildCount(); index++) {
                View chip = mapFilterChips.getChildAt(index);
                if (chip.isSelected()) {
                    mapFilterScroller.scrollTo(Math.max(0, chip.getLeft() - dp(12)), 0);
                    return;
                }
            }
        });
    }

    private boolean hasAlertOfType(TravelerCatalog.AlertType type) {
        for (Event hazard : allHazards) {
            if (TravelerCatalog.alertType(hazard.getType()) == type) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPlaceOfKind(Reserve reserve, String key) {
        if (reserve == null) {
            return false;
        }
        for (Poi poi : allPois) {
            if (poi.getReserveId() == reserve.getId() && key.equals(TravelerCatalog.essentialKey(poi.getType()))) {
                return true;
            }
        }
        return false;
    }

    private void addMapFilterChip(String key, String label, int iconRes) {
        boolean isSelected = key.equals(mapFilterKey);
        com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
        chip.setText(label);
        chip.setSelected(isSelected);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipMinHeight(dp(38));
        chip.setChipCornerRadius(dp(10));
        chip.setTextSize(14f);
        chip.setElevation(dp(2));
        chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(isSelected ? COLOR_PINE : android.graphics.Color.WHITE));
        chip.setTextColor(isSelected ? android.graphics.Color.WHITE : COLOR_INK);
        if (iconRes != 0) {
            chip.setChipIconResource(iconRes);
            chip.setChipIconVisible(true);
            chip.setChipIconSize(dp(16));
            chip.setChipIconTint(android.content.res.ColorStateList.valueOf(isSelected ? android.graphics.Color.WHITE : COLOR_PINE));
        }
        chip.setOnClickListener(view -> {
            mapFilterKey = key;
            refreshMapContent();
        });

        android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMarginEnd(dp(8));
        chip.setLayoutParams(params);
        mapFilterChips.addView(chip);
    }

    private void onMapLayerChanged(boolean updateReserveState) {
        refreshMapContent();
        updateToggleLabels();
        if (updateReserveState) {
            updateReserveState();
        }
    }

    private void applyFeed(TravelerFeed feed) {
        long selectedReserveId = getSelectedReserve() == null ? -1L : getSelectedReserve().getId();

        reserves.clear();
        reserves.addAll(feed.getReserves());
        allHazards.clear();
        allHazards.addAll(feed.getEvents());
        resolvedHazards.clear();
        resolvedHazards.addAll(feed.getResolvedEvents());
        allPois.clear();
        allPois.addAll(feed.getPois());

        ArrayAdapter<Reserve> adapter = new ArrayAdapter<>(this, R.layout.item_spinner, reserves);
        adapter.setDropDownViewResource(R.layout.item_spinner);
        reserveSpinner.setAdapter(adapter);
        if (selectedReserveId >= 0) {
            selectReserveInSpinner(selectedReserveId);
        }

        statusText.setText("");
        updateReserveState();
    }

    private void updateToggleLabels() {
        toggleUiController.updateLabels(
                mapController,
                poiToggleButton,
                hazardToggleButton,
                weatherToggleButton,
                showWeather
        );
    }

    private void updateReserveState() {
        currentReserveState = reserveStateResolver.resolve(currentUserLatLng, reserves, allHazards);
        boolean showHazards = mapController.isShowingHazards();
        updateCurrentReserveAlert();
        renderHome();

        if (currentReserveState.isNoLocation()) {
            renderNoLocationState(showHazards);
            return;
        }

        if (currentReserveState.hasActiveReserve()) {
            renderInsideReserveState(currentReserveState.getActiveReserve());
        } else {
            renderOutsideReserveState();
        }

        hazardCountText.setText(showHazards
                ? hazardCountTextForState(currentReserveState)
                : getString(R.string.no_hazards_total));
        finalizeReserveStateRefresh();
    }

    private void renderNoLocationState(boolean showHazards) {
        locationHintText.setText(hasLocationPermission()
                ? R.string.location_unavailable
                : R.string.status_location_permission_needed);
        hazardCountText.setText(showHazards
                ? hazardCountTextForState(currentReserveState)
                : getString(R.string.no_hazards_total));
        finalizeReserveStateRefresh();
    }

    private void renderInsideReserveState(Reserve reserve) {
        locationHintText.setText(getString(R.string.inside_reserve, reserve.getDisplayName()));
        selectReserveInSpinner(reserve.getId());
    }

    private void renderOutsideReserveState() {
        locationHintText.setText(R.string.outside_reserve);
    }

    private void finalizeReserveStateRefresh() {
        updateMapFocusText();
        updateReportLocationText();
        refreshMapContent();
        refreshWeather(false);
    }

    private void updateCurrentReserveAlert() {
        if (currentReserveState.hasActiveReserveFireHazard()) {
            reserveAlertText.setVisibility(View.VISIBLE);
            menuButton.setBackgroundResource(R.drawable.bg_map_control);
            menuButton.setColorFilter(COLOR_MENU_ALERT);
            menuButton.setContentDescription(getString(R.string.open_menu_fire_alert));
            return;
        }

        reserveAlertText.setVisibility(View.GONE);
        menuButton.setBackgroundResource(R.drawable.bg_map_control);
        menuButton.setColorFilter(COLOR_MENU_DEFAULT);
        menuButton.setContentDescription(getString(R.string.open_menu));
    }

    private String hazardCountTextForState(ReserveState reserveState) {
        int count = reserveState.getVisibleHazardCount();
        if (!reserveState.hasActiveReserve()) {
            return count == 0
                    ? getString(R.string.no_hazards_total)
                    : getResources().getQuantityString(R.plurals.hazard_count_total, count, count);
        }
        return count == 0
                ? getString(R.string.no_hazards_inside)
                : getResources().getQuantityString(R.plurals.hazard_count_inside, count, count);
    }

    private void selectReserveInSpinner(long reserveId) {
        for (int index = 0; index < reserves.size(); index++) {
            if (reserves.get(index).getId() == reserveId && reserveSpinner.getSelectedItemPosition() != index) {
                reserveSpinner.setSelection(index);
                return;
            }
        }
    }

    private void startLocationTracking() {
        if (!hasLocationPermission()) {
            locationPermissionLauncher.launch(LOCATION_PERMISSIONS);
            return;
        }
        if (locationController != null) {
            locationController.startTracking(googleMap, this);
        }
    }

    private void onLocationPermissionDenied() {
        updateReserveState();
    }

    private void applyCurrentLocation(LatLng latLng, boolean centerCamera, boolean animatedCamera) {
        currentUserLatLng = latLng;
        if (centerCamera) {
            moveCameraToUser(animatedCamera);
        }
        updateReserveState();
    }

    private void moveCameraToUser(boolean animated) {
        if (googleMap == null || currentUserLatLng == null) {
            showShortToast(R.string.location_unavailable);
            return;
        }
        CameraPosition position = new CameraPosition.Builder()
                .target(currentUserLatLng)
                .zoom(Math.max(googleMap.getCameraPosition().zoom, 14f))
                .bearing(googleMap.getCameraPosition().bearing)
                .tilt(googleMap.getCameraPosition().tilt)
                .build();
        if (animated) {
            googleMap.animateCamera(CameraUpdateFactory.newCameraPosition(position));
        } else {
            googleMap.moveCamera(CameraUpdateFactory.newCameraPosition(position));
        }
    }

    private void resetMapOrientation() {
        if (googleMap == null) {
            return;
        }

        CameraPosition currentPosition = googleMap.getCameraPosition();
        CameraPosition northUpPosition = new CameraPosition.Builder(currentPosition)
                .bearing(0f)
                .tilt(0f)
                .build();
        googleMap.animateCamera(CameraUpdateFactory.newCameraPosition(northUpPosition));
    }

    private void showMapLayersMenu() {
        if (googleMap == null) {
            return;
        }

        PopupMenu popupMenu = new PopupMenu(this, mapLayersButton);
        popupMenu.inflate(R.menu.map_layers_menu);

        int mapType = googleMap.getMapType();
        popupMenu.getMenu().findItem(R.id.layer_type_normal).setChecked(mapType == GoogleMap.MAP_TYPE_NORMAL);
        popupMenu.getMenu().findItem(R.id.layer_type_satellite).setChecked(mapType == GoogleMap.MAP_TYPE_SATELLITE);
        popupMenu.getMenu().findItem(R.id.layer_type_terrain).setChecked(mapType == GoogleMap.MAP_TYPE_TERRAIN);
        popupMenu.getMenu().findItem(R.id.layer_type_hybrid).setChecked(mapType == GoogleMap.MAP_TYPE_HYBRID);
        popupMenu.getMenu().findItem(R.id.layer_traffic).setChecked(googleMap.isTrafficEnabled());

        popupMenu.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.layer_type_normal) {
                googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
                return true;
            }
            if (itemId == R.id.layer_type_satellite) {
                googleMap.setMapType(GoogleMap.MAP_TYPE_SATELLITE);
                return true;
            }
            if (itemId == R.id.layer_type_terrain) {
                googleMap.setMapType(GoogleMap.MAP_TYPE_TERRAIN);
                return true;
            }
            if (itemId == R.id.layer_type_hybrid) {
                googleMap.setMapType(GoogleMap.MAP_TYPE_HYBRID);
                return true;
            }
            if (itemId == R.id.layer_traffic) {
                googleMap.setTrafficEnabled(!googleMap.isTrafficEnabled());
                return true;
            }
            return false;
        });
        popupMenu.show();
    }

    private void launchCameraCapture() {
        try {
            takePictureLauncher.launch(reportMediaController.prepareCameraCapture());
        } catch (Exception exception) {
            showShortToast(R.string.camera_capture_failed);
        }
    }

    private void submitTravelerReport() {
        if (selectedReportType == NO_REPORT_TYPE) {
            showShortToast(R.string.report_requires_type);
            return;
        }
        Object selectedType = reportTypeSpinner.getSelectedItem();
        reportSubmissionController.submitReport(
                getSelectedReserve(),
                selectedType == null ? null : selectedType.toString(),
                reporterNameInput.getText().toString(),
                reportDescriptionInput.getText().toString(),
                reportUiController.getManualReportLatLng(),
                reportMediaController.getSelectedMediaUris(),
                hasLocationPermission(),
                reportSubmissionHost
        );
    }

    private void resetReportDraft() {
        reporterNameInput.setText("");
        reportDescriptionInput.setText("");
        selectReportType(NO_REPORT_TYPE);
        reportMediaController.clearSelectedMedia();
        reportUiController.clearManualLocation(manualLocationButton, reportLocationText, currentUserLatLng, this);
    }

    private void setBusyState(boolean busy, String message) {
        statusText.setText(message);
        boolean enabled = !busy;
        View[] controls = {
                attachMediaButton,
                capturePhotoButton,
                submitReportButton,
                manualLocationButton,
                reserveSpinner,
                reportTypeSpinner,
                reportToggleButton,
                poiToggleButton,
                hazardToggleButton,
                weatherToggleButton,
                northUpButton,
                mapLayersButton,
                menuButton,
                myLocationButton,
                weatherExpandButton
        };
        for (View control : controls) {
            control.setEnabled(enabled);
        }
    }

    private void updateServerStatus(Boolean online) {
        homeController.setServerOnline(online, feedStore == null ? 0L : feedStore.getLastSyncMillis());
        if (online == null) {
            serverStatusText.setText(R.string.server_status_checking);
            serverStatusText.setTextColor(COLOR_STATUS_CHECKING);
            return;
        }

        if (online) {
            serverStatusText.setText(R.string.server_status_online);
            serverStatusText.setTextColor(COLOR_STATUS_ONLINE);
        } else {
            serverStatusText.setText(R.string.server_status_offline);
            serverStatusText.setTextColor(COLOR_STATUS_OFFLINE);
        }
    }

    private void showShortToast(int messageResId) {
        Toast.makeText(this, messageResId, Toast.LENGTH_SHORT).show();
    }

    private void refreshWeather(boolean forceRefresh) {
        weatherController.refreshWeather(
                showWeather && currentScreen == SCREEN_MAP,
                forceRefresh,
                currentUserLatLng,
                weatherOverlay,
                weatherNowText,
                weatherHourlyPanel,
                weatherHourlyText,
                weatherExpandButton
        );
    }

    private void updateReportLocationText() {
        reportUiController.updateReportLocationText(reportLocationText, currentUserLatLng, this);
    }

    private Reserve getSelectedReserve() {
        int position = reserveSpinner.getSelectedItemPosition();
        return position >= 0 && position < reserves.size() ? reserves.get(position) : null;
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasConfiguredMapsApiKey() {
        String mapsApiKey = readMapsApiKeyFromManifest();
        if (mapsApiKey == null) {
            return false;
        }

        String trimmedKey = mapsApiKey.trim();
        return !trimmedKey.isEmpty()
                && !trimmedKey.startsWith("YOUR_")
                && !trimmedKey.contains("${")
                && trimmedKey.length() > 20;
    }

    private String readMapsApiKeyFromManifest() {
        try {
            ApplicationInfo applicationInfo;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                applicationInfo = getPackageManager().getApplicationInfo(
                        getPackageName(),
                        PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA)
                );
            } else {
                applicationInfo = getPackageManager().getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            }

            Bundle metadata = applicationInfo.metaData;
            return metadata == null ? null : metadata.getString("com.google.android.geo.API_KEY");
        } catch (PackageManager.NameNotFoundException exception) {
            return null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        syncHandler.removeCallbacks(syncRunnable);
        if (rangerController != null) {
            rangerController.onDestroy();
        }
        if (locationController != null) {
            locationController.stopTracking();
        }
        executorService.shutdownNow();
    }
}
