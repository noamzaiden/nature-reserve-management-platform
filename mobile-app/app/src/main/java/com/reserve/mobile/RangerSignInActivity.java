package com.reserve.mobile;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sign-in for rangers only; accounts are created by the reserve manager on the web dashboard
public class RangerSignInActivity extends AppCompatActivity {

    // UI fields
    private EditText emailInput;
    private EditText passwordInput;
    private TextView errorText;
    private MaterialButton signInButton;
    private View progress;

    // State fields
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final RangerApiClient apiClient = new RangerApiClient();
    private RangerSession session;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ranger_sign_in);
        session = new RangerSession(this);

        emailInput = findViewById(R.id.sign_in_email);
        passwordInput = findViewById(R.id.sign_in_password);
        errorText = findViewById(R.id.sign_in_error);
        signInButton = findViewById(R.id.sign_in_button);
        progress = findViewById(R.id.sign_in_progress);

        emailInput.setText(session.getEmail());
        findViewById(R.id.sign_in_close).setOnClickListener(view -> finish());
        signInButton.setOnClickListener(view -> signIn());
        passwordInput.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                signIn();
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void signIn() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(getString(R.string.ranger_sign_in_bad_email));
            return;
        }
        if (password.isEmpty()) {
            showError(getString(R.string.ranger_sign_in_no_password));
            return;
        }

        setBusy(true);
        executor.execute(() -> {
            try {
                String token = apiClient.signIn(email, password);
                // signing in starts the shift, so the manager sees the ranger as available right away
                apiClient.startShift(token);
                mainHandler.post(() -> onSignedIn(token, email));
            } catch (Exception exception) {
                mainHandler.post(() -> onSignInFailed(exception));
            }
        });
    }

    private void onSignedIn(String token, String email) {
        if (isFinishing()) {
            return;
        }
        session.save(token, email);
        setResult(RESULT_OK);
        finish();
    }

    private void onSignInFailed(Exception exception) {
        if (isFinishing()) {
            return;
        }
        setBusy(false);
        showError(describe(exception));
    }

    // Helper methods
    private String describe(Exception exception) {
        if (exception instanceof ApiHttp.ApiException) {
            ApiHttp.ApiException apiException = (ApiHttp.ApiException) exception;
            if (apiException.getStatus() == 401) {
                return getString(R.string.ranger_sign_in_wrong);
            }
            if (!apiException.getServerMessage().isEmpty()) {
                return apiException.getServerMessage();
            }
        }
        if (exception instanceof IOException) {
            return getString(R.string.ranger_offline);
        }
        return getString(R.string.ranger_sign_in_failed);
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void setBusy(boolean busy) {
        signInButton.setEnabled(!busy);
        emailInput.setEnabled(!busy);
        passwordInput.setEnabled(!busy);
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) {
            errorText.setVisibility(View.GONE);
        }
    }
}
