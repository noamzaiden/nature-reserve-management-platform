package com.reserve.mobile;

import android.Manifest;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.view.ViewCompat;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// The ranger's side of the app: the status pill, the Duty tab, syncing with the server, and phone notifications
final class RangerDutyController {

    interface Host {
        void openRangerSignIn();

        void openDutyScreen();

        boolean isDutyScreenVisible();

        void showTaskOnMap(RangerTask task);

        void openDirections(LatLng latLng);

        void onRangerSignedInChanged(boolean signedIn);

        void onActiveTaskChanged(RangerTask task);

        void setDutyBadge(boolean hasOffer, int unread);
    }

    private static final long FOREGROUND_SYNC_MS = 15_000L;
    // while on shift the app keeps checking in the background, until push messages are added
    private static final long BACKGROUND_SYNC_MS = 60_000L;
    private static final long RETRY_BASE_MS = 5_000L;
    private static final long RETRY_MAX_MS = 60_000L;
    private static final long NO_SYNC = -1L;
    private static final int UPDATES_SHOWN = 8;
    private static final int COLOR_AVAILABLE = Color.parseColor("#4ADE80");
    private static final int COLOR_BUSY = Color.parseColor("#FBBF24");
    private static final int COLOR_ON_ASSIGNMENT = Color.parseColor("#7DD3FC");
    private static final int COLOR_OFF_DUTY = Color.parseColor("#A3B1AA");
    private static final int COLOR_OFFER = Color.parseColor("#B45309");
    private static final int COLOR_TASK = Color.parseColor("#17624A");
    private static final int COLOR_PINE = Color.parseColor("#0F3D2E");

    private interface ProfileCall {
        RangerProfile call(String token) throws Exception;
    }

    private interface NoteCallback {
        void onNote(String note);
    }

    // UI fields
    private final View homeSignInButton;
    private final View homePill;
    private final View homeDot;
    private final TextView homeLabel;
    private final TextView nameText;
    private final TextView reserveText;
    private final View statusDot;
    private final TextView statusLabel;
    private final TextView statusHint;
    private final SwitchCompat availableSwitch;
    private final MaterialButton shiftButton;
    private final TextView connectionText;
    private final View offerCard;
    private final View taskCard;
    private final View idleCard;
    private final TextView idleTitle;
    private final TextView idleText;
    private final LinearLayout updatesList;
    private final TextView syncText;

    // State fields
    private final AppCompatActivity activity;
    private final Host host;
    private final LayoutInflater inflater;
    private final RangerSession session;
    private final RangerNotifier notifier;
    private final RangerApiClient apiClient = new RangerApiClient();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable syncRunnable = this::sync;
    private final ActivityResultLauncher<String> notificationPermissionLauncher;
    private final List<RangerNotification> updates = new ArrayList<>();
    private RangerProfile profile;
    private String etag;
    private boolean isForeground;
    private boolean isSyncing;
    private boolean isActing;
    private boolean isRendering;
    private int failedSyncs;
    private long lastSyncMillis;

    // must be created in onCreate, because it registers for an activity result
    RangerDutyController(AppCompatActivity activity, Host host) {
        this.activity = activity;
        this.host = host;
        this.inflater = LayoutInflater.from(activity);
        this.session = new RangerSession(activity);
        this.notifier = new RangerNotifier(activity);
        this.notificationPermissionLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> { });

        homeSignInButton = activity.findViewById(R.id.today_ranger_sign_in);
        homePill = activity.findViewById(R.id.today_ranger_pill);
        homeDot = activity.findViewById(R.id.today_ranger_dot);
        homeLabel = activity.findViewById(R.id.today_ranger_label);
        nameText = activity.findViewById(R.id.duty_name);
        reserveText = activity.findViewById(R.id.duty_reserve);
        statusDot = activity.findViewById(R.id.duty_status_dot);
        statusLabel = activity.findViewById(R.id.duty_status_label);
        statusHint = activity.findViewById(R.id.duty_status_hint);
        availableSwitch = activity.findViewById(R.id.duty_available_switch);
        shiftButton = activity.findViewById(R.id.duty_shift_button);
        connectionText = activity.findViewById(R.id.duty_connection);
        offerCard = activity.findViewById(R.id.duty_offer_card);
        taskCard = activity.findViewById(R.id.duty_task_card);
        idleCard = activity.findViewById(R.id.duty_idle_card);
        idleTitle = activity.findViewById(R.id.duty_idle_title);
        idleText = activity.findViewById(R.id.duty_idle_text);
        updatesList = activity.findViewById(R.id.duty_updates_list);
        syncText = activity.findViewById(R.id.duty_sync_text);

        homeSignInButton.setOnClickListener(view -> host.openRangerSignIn());
        homePill.setOnClickListener(view -> host.openDutyScreen());
        activity.findViewById(R.id.duty_refresh).setOnClickListener(view -> syncNow());
        activity.findViewById(R.id.duty_sign_out).setOnClickListener(view -> confirmSignOut());
        shiftButton.setOnClickListener(view -> onShiftButtonClicked());
        availableSwitch.setOnCheckedChangeListener((view, isChecked) -> {
            if (!isRendering) {
                onAvailabilityToggled(isChecked);
            }
        });
    }

    boolean isSignedIn() {
        return session.isSignedIn();
    }

    // Lifecycle, forwarded from MainActivity

    void onStart() {
        isForeground = true;
        if (session.hasExpiredToken()) {
            endSession(R.string.duty_session_expired);
            return;
        }
        render();
        if (session.isSignedIn()) {
            syncNow();
        }
    }

    void onStop() {
        isForeground = false;
        scheduleSync(nextSyncDelay());
    }

    void onDestroy() {
        handler.removeCallbacks(syncRunnable);
        executor.shutdownNow();
    }

    void onSignedIn() {
        profile = null;
        etag = null;
        updates.clear();
        failedSyncs = 0;
        host.onRangerSignedInChanged(true);
        if (notifier.needsPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        render();
        syncNow();
        host.openDutyScreen();
    }

    void onDutyScreenShown() {
        render();
        markUpdatesRead();
    }

    // Sync

    void syncNow() {
        handler.removeCallbacks(syncRunnable);
        sync();
    }

    private void sync() {
        String token = session.getToken();
        if (token == null || isSyncing) {
            return;
        }
        isSyncing = true;
        String knownEtag = profile == null ? null : etag;
        executor.execute(() -> {
            try {
                RangerApiClient.MeResponse me = apiClient.fetchMe(token, knownEtag);
                // the unread count is part of the profile, so an unchanged profile means an unchanged inbox
                List<RangerNotification> inbox = me.getProfile() == null ? null : apiClient.fetchNotifications(token);
                handler.post(() -> onSynced(me, inbox));
            } catch (Exception exception) {
                handler.post(() -> onSyncFailed(exception));
            }
        });
    }

    private void onSynced(RangerApiClient.MeResponse me, List<RangerNotification> inbox) {
        isSyncing = false;
        if (activity.isDestroyed() || !session.isSignedIn()) {
            return;
        }
        failedSyncs = 0;
        lastSyncMillis = System.currentTimeMillis();
        if (me.getProfile() != null) {
            etag = me.getEtag();
            applyProfile(me.getProfile());
        }
        if (inbox != null) {
            applyInbox(inbox);
        }
        render();
        scheduleSync(nextSyncDelay());
    }

    private void onSyncFailed(Exception exception) {
        isSyncing = false;
        if (activity.isDestroyed()) {
            return;
        }
        if (isSessionRejected(exception)) {
            endSession(R.string.duty_session_ended);
            return;
        }
        failedSyncs++;
        render();
        long retry = Math.min(RETRY_MAX_MS, RETRY_BASE_MS << Math.min(failedSyncs - 1, 4));
        scheduleSync(isForeground ? retry : Math.max(retry, BACKGROUND_SYNC_MS));
    }

    private long nextSyncDelay() {
        if (isForeground) {
            return FOREGROUND_SYNC_MS;
        }
        return profile != null && profile.isOnShift() ? BACKGROUND_SYNC_MS : NO_SYNC;
    }

    private void scheduleSync(long delayMillis) {
        handler.removeCallbacks(syncRunnable);
        if (delayMillis != NO_SYNC && session.isSignedIn()) {
            handler.postDelayed(syncRunnable, delayMillis);
        }
    }

    private void applyProfile(RangerProfile fresh) {
        RangerTask previousTask = profile == null ? null : profile.getActiveTask();
        profile = fresh;
        if (!isSameTask(previousTask, fresh.getActiveTask())) {
            host.onActiveTaskChanged(fresh.getActiveTask());
        }
        host.setDutyBadge(fresh.getPendingOffer() != null, fresh.getUnreadNotifications());
    }

    private void applyInbox(List<RangerNotification> inbox) {
        updates.clear();
        updates.addAll(inbox);

        // the first inbox after signing in is history, not news, so it is not announced
        long lastNotifiedId = session.getLastNotifiedId();
        boolean isWatching = isForeground && host.isDutyScreenVisible();
        long newestId = Math.max(lastNotifiedId, 0L);
        for (RangerNotification notification : inbox) {
            if (notification.getId() <= lastNotifiedId) {
                continue;
            }
            newestId = Math.max(newestId, notification.getId());
            if (lastNotifiedId != RangerSession.NOTHING_NOTIFIED && !notification.isRead() && !isWatching) {
                notifier.show(notification);
            }
        }
        session.setLastNotifiedId(newestId);

        if (isWatching) {
            markUpdatesRead();
        }
    }

    private void markUpdatesRead() {
        String token = session.getToken();
        if (token == null || profile == null || profile.getUnreadNotifications() == 0) {
            return;
        }
        host.setDutyBadge(profile.getPendingOffer() != null, 0);
        executor.execute(() -> {
            try {
                apiClient.markNotificationsRead(token);
            } catch (Exception exception) {
                // tried again the next time the tab opens
            }
        });
    }

    // Actions

    private void act(ProfileCall call, int doneMessage) {
        String token = session.getToken();
        if (token == null) {
            endSession(R.string.duty_session_expired);
            return;
        }
        if (isActing) {
            return;
        }
        isActing = true;
        render();
        executor.execute(() -> {
            try {
                RangerProfile updated = call.call(token);
                handler.post(() -> onActionDone(updated, doneMessage));
            } catch (Exception exception) {
                handler.post(() -> onActionFailed(exception));
            }
        });
    }

    private void onActionDone(RangerProfile updated, int doneMessage) {
        isActing = false;
        if (activity.isDestroyed() || !session.isSignedIn()) {
            return;
        }
        applyProfile(updated);
        render();
        if (doneMessage != 0) {
            Toast.makeText(activity, doneMessage, Toast.LENGTH_SHORT).show();
        }
        syncNow();
    }

    private void onActionFailed(Exception exception) {
        isActing = false;
        if (activity.isDestroyed()) {
            return;
        }
        if (isSessionRejected(exception)) {
            endSession(R.string.duty_session_ended);
            return;
        }
        render();
        Toast.makeText(activity, describe(exception), Toast.LENGTH_LONG).show();
        // the offer may have expired or been withdrawn in the meantime
        syncNow();
    }

    private void onAvailabilityToggled(boolean available) {
        if (profile == null) {
            return;
        }
        if (!available && profile.getPendingOffer() != null) {
            confirm(R.string.duty_unavailable_title, R.string.duty_unavailable_with_offer, R.string.duty_mark_unavailable,
                    () -> act(token -> apiClient.setAvailable(token, false), 0));
            return;
        }
        act(token -> apiClient.setAvailable(token, available), 0);
    }

    private void onShiftButtonClicked() {
        if (profile == null) {
            return;
        }
        if (!profile.isOnShift()) {
            act(apiClient::startShift, R.string.duty_shift_started);
            return;
        }
        int message = profile.getPendingOffer() != null ? R.string.duty_end_shift_with_offer : R.string.duty_end_shift_message;
        confirm(R.string.duty_end_shift_title, message, R.string.duty_end_shift,
                () -> act(apiClient::endShift, R.string.duty_shift_ended));
    }

    private void acceptOffer(RangerTask offer) {
        act(token -> apiClient.accept(token, offer.getAssignmentId()), R.string.duty_accepted);
    }

    private void declineOffer(RangerTask offer) {
        askForNote(R.string.duty_decline_title, R.string.duty_decline_hint, R.array.duty_decline_reasons, true,
                R.string.duty_decline, note -> act(token -> apiClient.decline(token, offer.getAssignmentId(), note), R.string.duty_declined));
    }

    private void completeTask(RangerTask task) {
        askForNote(R.string.duty_complete_title, R.string.duty_complete_hint, 0, false,
                R.string.duty_complete, note -> act(token -> apiClient.complete(token, task.getAssignmentId(), note), R.string.duty_completed));
    }

    private void releaseTask(RangerTask task) {
        askForNote(R.string.duty_release_title, R.string.duty_release_hint, R.array.duty_release_reasons, true,
                R.string.duty_release, note -> act(token -> apiClient.release(token, task.getAssignmentId(), note), R.string.duty_released));
    }

    private void confirmSignOut() {
        boolean isHandling = profile != null && profile.getActiveTask() != null;
        confirm(R.string.duty_sign_out_title,
                isHandling ? R.string.duty_sign_out_on_task : R.string.duty_sign_out_message,
                R.string.duty_sign_out,
                () -> signOut(!isHandling));
    }

    // signing out ends the shift, unless the ranger still has a report, which stays theirs
    private void signOut(boolean endShift) {
        String token = session.getToken();
        endSession(0);
        if (token != null && endShift) {
            executor.execute(() -> {
                try {
                    apiClient.endShift(token);
                } catch (Exception exception) {
                    // the manager can still end the shift from the dashboard
                }
            });
        }
        Toast.makeText(activity, R.string.duty_signed_out, Toast.LENGTH_SHORT).show();
    }

    private void endSession(int messageRes) {
        session.clear();
        handler.removeCallbacks(syncRunnable);
        profile = null;
        etag = null;
        updates.clear();
        failedSyncs = 0;
        lastSyncMillis = 0L;
        notifier.cancelAll();
        host.onActiveTaskChanged(null);
        host.setDutyBadge(false, 0);
        host.onRangerSignedInChanged(false);
        render();
        if (messageRes != 0) {
            Toast.makeText(activity, messageRes, Toast.LENGTH_LONG).show();
        }
    }

    // Rendering

    void render() {
        isRendering = true;
        boolean isSignedIn = session.isSignedIn();
        homeSignInButton.setVisibility(isSignedIn ? View.GONE : View.VISIBLE);
        homePill.setVisibility(isSignedIn ? View.VISIBLE : View.GONE);
        if (isSignedIn) {
            renderSignedIn();
        }
        isRendering = false;
    }

    private void renderSignedIn() {
        if (profile == null) {
            renderConnecting();
            return;
        }

        String status = profile.getStatus();
        int color = statusColor(status);
        tint(homeDot, color);
        tint(statusDot, color);
        homeLabel.setText(statusLabel(status));
        statusLabel.setText(statusLabel(status));
        nameText.setText(profile.getFullName());
        reserveText.setText(profile.getReserveName());
        statusHint.setText(activity.getString(R.string.duty_status_hint_format,
                activity.getString(statusHint(status)), formatAge(profile.getStatusUpdatedAt())));

        boolean isOnShift = profile.isOnShift();
        boolean isHandling = profile.isOnAssignment();
        availableSwitch.setVisibility(isOnShift ? View.VISIBLE : View.GONE);
        if (!isActing) {
            availableSwitch.setChecked(profile.isAvailable());
        }
        availableSwitch.setEnabled(isOnShift && !isHandling && !isActing);
        shiftButton.setVisibility(View.VISIBLE);
        shiftButton.setText(isOnShift ? R.string.duty_end_shift : R.string.duty_start_shift);
        shiftButton.setEnabled(!isActing && !isHandling);
        shiftButton.setAlpha(shiftButton.isEnabled() ? 1f : 0.45f);
        styleShiftButton(!isOnShift);

        renderOffer(profile.getPendingOffer());
        renderTask(profile.getActiveTask());
        boolean isIdle = profile.getPendingOffer() == null && profile.getActiveTask() == null;
        idleCard.setVisibility(isIdle ? View.VISIBLE : View.GONE);
        if (isIdle) {
            idleTitle.setText(isOnShift ? R.string.duty_idle_title : R.string.duty_off_title);
            idleText.setText(idleText(status));
        }
        renderUpdates();
        renderConnection();
    }

    private void renderConnecting() {
        tint(homeDot, COLOR_OFF_DUTY);
        tint(statusDot, COLOR_OFF_DUTY);
        homeLabel.setText(R.string.duty_connecting);
        statusLabel.setText(R.string.duty_connecting);
        nameText.setText(session.getEmail());
        reserveText.setText("");
        statusHint.setText(R.string.duty_loading);
        availableSwitch.setVisibility(View.GONE);
        shiftButton.setVisibility(View.GONE);
        offerCard.setVisibility(View.GONE);
        taskCard.setVisibility(View.GONE);
        idleCard.setVisibility(View.GONE);
        renderUpdates();
        renderConnection();
    }

    private void renderOffer(RangerTask offer) {
        if (offer == null) {
            offerCard.setVisibility(View.GONE);
            return;
        }
        fillTaskCard(offerCard, offer, R.string.duty_offer_kicker, COLOR_OFFER, R.drawable.bg_offer_card);

        TextView timer = offerCard.findViewById(R.id.task_timer);
        long minutesLeft = minutesUntil(offer.getExpiresAt());
        timer.setVisibility(View.VISIBLE);
        timer.setText(minutesLeft > 0
                ? activity.getString(R.string.duty_offer_timer, (int) minutesLeft)
                : activity.getString(R.string.duty_offer_timer_ending));

        bindTaskButtons(offerCard, R.string.duty_decline, () -> declineOffer(offer), R.string.duty_accept, () -> acceptOffer(offer));
    }

    private void renderTask(RangerTask task) {
        if (task == null) {
            taskCard.setVisibility(View.GONE);
            return;
        }
        fillTaskCard(taskCard, task, R.string.duty_task_kicker, COLOR_TASK, R.drawable.bg_task_card);
        taskCard.findViewById(R.id.task_timer).setVisibility(View.GONE);
        bindTaskButtons(taskCard, R.string.duty_release, () -> releaseTask(task), R.string.duty_complete, () -> completeTask(task));
    }

    private void fillTaskCard(View card, RangerTask task, int kickerRes, int kickerColor, int backgroundRes) {
        card.setVisibility(View.VISIBLE);
        card.setBackgroundResource(backgroundRes);

        TextView kicker = card.findViewById(R.id.task_kicker);
        kicker.setText(kickerRes);
        kicker.setTextColor(kickerColor);

        TravelerCatalog.AlertType type = TravelerCatalog.alertType(task.getType());
        int levelColor = TravelerCatalog.levelColor(task.getPriority());
        ImageView icon = card.findViewById(R.id.task_icon);
        icon.setImageResource(type.iconRes);
        icon.setColorFilter(levelColor);

        String title = task.getTypeLabel().isEmpty() ? activity.getString(type.labelRes) : task.getTypeLabel();
        ((TextView) card.findViewById(R.id.task_title)).setText(title);
        ((TextView) card.findViewById(R.id.task_meta)).setText(
                activity.getString(R.string.duty_task_meta, task.getReserveName(), formatAge(task.getOfferedAt())));

        TextView level = card.findViewById(R.id.task_level);
        level.setText(TravelerCatalog.levelLabel(task.getPriority()));
        level.setTextColor(levelColor);

        String description = task.getDescription().isEmpty()
                ? activity.getString(R.string.detail_no_description)
                : task.getDescription();
        ((TextView) card.findViewById(R.id.task_description)).setText(description);

        TextView instructions = card.findViewById(R.id.task_instructions);
        instructions.setVisibility(task.getInstructions().isEmpty() ? View.GONE : View.VISIBLE);
        String from = task.getAssignedByName().isEmpty() ? activity.getString(R.string.duty_your_manager) : task.getAssignedByName();
        instructions.setText(activity.getString(R.string.duty_instructions_from, from, task.getInstructions()));

        card.findViewById(R.id.task_location_row).setVisibility(task.hasLocation() ? View.VISIBLE : View.GONE);
        card.findViewById(R.id.task_map_button).setOnClickListener(view -> host.showTaskOnMap(task));
        card.findViewById(R.id.task_navigate_button).setOnClickListener(view -> host.openDirections(task.latLng()));
    }

    private void bindTaskButtons(View card, int negativeRes, Runnable onNegative, int positiveRes, Runnable onPositive) {
        MaterialButton negative = card.findViewById(R.id.task_negative_button);
        MaterialButton positive = card.findViewById(R.id.task_positive_button);
        negative.setText(negativeRes);
        positive.setText(positiveRes);
        negative.setEnabled(!isActing);
        positive.setEnabled(!isActing);
        negative.setOnClickListener(view -> onNegative.run());
        positive.setOnClickListener(view -> onPositive.run());
    }

    private void renderUpdates() {
        updatesList.removeAllViews();
        if (updates.isEmpty()) {
            View empty = inflater.inflate(R.layout.item_empty_text, updatesList, false);
            ((TextView) empty.findViewById(R.id.empty_text)).setText(R.string.duty_no_updates);
            updatesList.addView(empty);
            return;
        }
        int shown = Math.min(UPDATES_SHOWN, updates.size());
        for (int index = 0; index < shown; index++) {
            RangerNotification update = updates.get(index);
            View row = inflater.inflate(R.layout.item_ranger_update, updatesList, false);
            ((TextView) row.findViewById(R.id.update_title)).setText(update.getTitle());
            ((TextView) row.findViewById(R.id.update_body)).setText(update.getBody());
            ((TextView) row.findViewById(R.id.update_time)).setText(formatAge(update.getCreatedAt()));
            row.findViewById(R.id.update_unread_dot).setVisibility(update.isRead() ? View.INVISIBLE : View.VISIBLE);
            updatesList.addView(row);
        }
    }

    private void renderConnection() {
        connectionText.setVisibility(failedSyncs > 0 ? View.VISIBLE : View.GONE);
        connectionText.setText(R.string.duty_no_connection);
        syncText.setText(lastSyncMillis == 0L
                ? ""
                : activity.getString(R.string.duty_synced, TimeUtils.formatAge(activity, lastSyncMillis).toLowerCase(Locale.US)));
    }

    // Helper methods
    private void askForNote(int titleRes, int hintRes, int reasonsRes, boolean isRequired, int confirmRes, NoteCallback onConfirm) {
        View view = inflater.inflate(R.layout.dialog_ranger_note, null, false);
        EditText input = view.findViewById(R.id.note_input);
        ChipGroup quickReasons = view.findViewById(R.id.note_quick_reasons);
        input.setHint(hintRes);
        if (reasonsRes == 0) {
            quickReasons.setVisibility(View.GONE);
        } else {
            for (String reason : activity.getResources().getStringArray(reasonsRes)) {
                Chip chip = new Chip(activity);
                chip.setText(reason);
                chip.setOnClickListener(clicked -> {
                    input.setText(reason);
                    input.setSelection(reason.length());
                });
                quickReasons.addView(chip);
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(titleRes)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(confirmRes, null)
                .create();
        // checked here instead of in the button listener, so a missing reason keeps the dialog open
        dialog.setOnShowListener(shown -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(clicked -> {
            String note = input.getText().toString().trim();
            if (isRequired && note.isEmpty()) {
                input.setError(activity.getString(R.string.duty_reason_required));
                return;
            }
            dialog.dismiss();
            onConfirm.onNote(note.isEmpty() ? null : note);
        }));
        dialog.show();
    }

    private void confirm(int titleRes, int messageRes, int confirmRes, Runnable onConfirm) {
        new AlertDialog.Builder(activity)
                .setTitle(titleRes)
                .setMessage(messageRes)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(confirmRes, (dialog, which) -> onConfirm.run())
                // puts the availability switch back if the ranger cancelled
                .setOnDismissListener(dialog -> render())
                .show();
    }

    private String describe(Exception exception) {
        if (exception instanceof ApiHttp.ApiException) {
            String message = ((ApiHttp.ApiException) exception).getServerMessage();
            if (!message.isEmpty()) {
                return message;
            }
        }
        if (exception instanceof IOException) {
            return activity.getString(R.string.ranger_offline);
        }
        return activity.getString(R.string.duty_action_failed);
    }

    // a revoked or expired token, or an account that is no longer a ranger
    private boolean isSessionRejected(Exception exception) {
        if (!(exception instanceof ApiHttp.ApiException)) {
            return false;
        }
        int status = ((ApiHttp.ApiException) exception).getStatus();
        return status == 401 || status == 403;
    }

    private boolean isSameTask(RangerTask left, RangerTask right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.getAssignmentId() == right.getAssignmentId();
    }

    private String formatAge(String serverTime) {
        long millis = TimeUtils.parseServerTimeMillis(serverTime);
        return millis < 0L ? activity.getString(R.string.time_now) : TimeUtils.formatAge(activity, millis);
    }

    private long minutesUntil(String serverTime) {
        long millis = TimeUtils.parseServerTimeMillis(serverTime);
        if (millis < 0L) {
            return 0L;
        }
        return (long) Math.ceil((millis - System.currentTimeMillis()) / 60000d);
    }

    // starting a shift is the main action when off shift, so it gets the filled look
    private void styleShiftButton(boolean isMainAction) {
        int foreground = isMainAction ? COLOR_PINE : Color.WHITE;
        shiftButton.setBackgroundTintList(ColorStateList.valueOf(isMainAction ? Color.WHITE : Color.TRANSPARENT));
        shiftButton.setTextColor(foreground);
        shiftButton.setIconTint(ColorStateList.valueOf(foreground));
    }

    private void tint(View dot, int color) {
        ViewCompat.setBackgroundTintList(dot, ColorStateList.valueOf(color));
    }

    private int statusColor(String status) {
        switch (status) {
            case RangerProfile.AVAILABLE:
                return COLOR_AVAILABLE;
            case RangerProfile.BUSY:
                return COLOR_BUSY;
            case RangerProfile.ON_ASSIGNMENT:
                return COLOR_ON_ASSIGNMENT;
            default:
                return COLOR_OFF_DUTY;
        }
    }

    private int statusLabel(String status) {
        switch (status) {
            case RangerProfile.AVAILABLE:
                return R.string.duty_status_available;
            case RangerProfile.BUSY:
                return R.string.duty_status_busy;
            case RangerProfile.ON_ASSIGNMENT:
                return R.string.duty_status_on_assignment;
            default:
                return R.string.duty_status_off;
        }
    }

    private int statusHint(String status) {
        switch (status) {
            case RangerProfile.AVAILABLE:
                return R.string.duty_hint_available;
            case RangerProfile.BUSY:
                return R.string.duty_hint_busy;
            case RangerProfile.ON_ASSIGNMENT:
                return R.string.duty_hint_on_assignment;
            default:
                return R.string.duty_hint_off;
        }
    }

    private int idleText(String status) {
        switch (status) {
            case RangerProfile.AVAILABLE:
                return R.string.duty_idle_available;
            case RangerProfile.BUSY:
                return R.string.duty_idle_busy;
            default:
                return R.string.duty_off_text;
        }
    }
}
