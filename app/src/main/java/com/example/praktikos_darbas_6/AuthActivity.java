package com.example.praktikos_darbas_6;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;

/**
 * Handles user sign-in and registration via Firebase Authentication.
 * Redirects authenticated users to {@link MainActivity}.
 */
public class AuthActivity extends AppCompatActivity {

    private FirebaseAuth firebaseAuth;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextView errorText;
    private ProgressBar authProgress;
    private MaterialButton loginButton;
    private MaterialButton registerButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        errorText = findViewById(R.id.errorText);
        authProgress = findViewById(R.id.authProgress);
        loginButton = findViewById(R.id.loginButton);
        registerButton = findViewById(R.id.registerButton);

        if (FirebaseApp.getApps(this).isEmpty()) {
            showError(getString(R.string.firebase_missing_config));
            loginButton.setEnabled(false);
            registerButton.setEnabled(false);
            return;
        }

        firebaseAuth = FirebaseAuth.getInstance();
        if (firebaseAuth.getCurrentUser() != null) {
            navigateToMap();
            return;
        }

        loginButton.setOnClickListener(v -> attemptAuth(true));
        registerButton.setOnClickListener(v -> attemptAuth(false));
    }

    private void attemptAuth(boolean isLogin) {
        String email = emailInput.getText() != null ? emailInput.getText().toString().trim() : "";
        String password = passwordInput.getText() != null ? passwordInput.getText().toString() : "";

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Įveskite galiojantį el. pašto adresą.");
            return;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            showError("Slaptažodis turi būti bent 6 simbolių ilgio.");
            return;
        }

        setLoading(true);
        errorText.setVisibility(View.GONE);

        var task = isLogin
                ? firebaseAuth.signInWithEmailAndPassword(email, password)
                : firebaseAuth.createUserWithEmailAndPassword(email, password);

        task.addOnCompleteListener(this, result -> {
            setLoading(false);
            if (result.isSuccessful()) {
                navigateToMap();
            } else {
                String msg = result.getException() != null && result.getException().getMessage() != null
                        ? result.getException().getMessage()
                        : "Autentifikacijos klaida.";
                showError(msg);
            }
        });
    }

    private void navigateToMap() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void setLoading(boolean loading) {
        authProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        registerButton.setEnabled(!loading);
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}
