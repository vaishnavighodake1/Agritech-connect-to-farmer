
package com.example.krishisetu;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private EditText etPhone, etPassword;
    private Spinner spinnerLanguage;
    private Button btnLogin;
    private TextView tvRegister;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etPhone = findViewById(R.id.etPhone);
        etPassword = findViewById(R.id.etPassword);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        btnLogin = findViewById(R.id.btnLogin);
        tvRegister = findViewById(R.id.tvRegister);

        String savedLanguage = LanguageManager.getLanguage(this);
        spinnerLanguage.setSelection(
                getLanguagePosition(savedLanguage)
        );

        spinnerLanguage.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {

                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent,
                            View view,
                            int position,
                            long id) {

                        String newLanguage = getLanguageCode();

                        String currentLanguage =
                                LanguageManager.getLanguage(
                                        LoginActivity.this
                                );

                        if (!newLanguage.equals(currentLanguage)) {
                            LanguageManager.saveLanguage(
                                    LoginActivity.this,
                                    newLanguage
                            );

                            recreate();
                        }
                    }

                    @Override
                    public void onNothingSelected(
                            AdapterView<?> parent) {
                    }
                }
        );

        btnLogin.setOnClickListener(v -> loginUser());

        tvRegister.setOnClickListener(v -> {
            startActivity(new Intent(
                    LoginActivity.this,
                    RegisterActivity.class
            ));
        });
    }

    private int getLanguagePosition(String language) {
        switch (language) {
            case "mr":
                return 1;

            case "hi":
                return 2;

            default:
                return 0;
        }
    }

    private String getLanguageCode() {
        switch (spinnerLanguage.getSelectedItemPosition()) {
            case 1:
                return "mr";

            case 2:
                return "hi";

            default:
                return "en";
        }
    }

    private void showMessage(int stringId) {
        Toast.makeText(
                this,
                getString(stringId),
                Toast.LENGTH_LONG
        ).show();
    }

    private void loginUser() {

        String phone = etPhone.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(phone)) {
            etPhone.setError(
                    getString(R.string.error_enter_phone)
            );
            etPhone.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError(
                    getString(R.string.error_enter_password)
            );
            etPassword.requestFocus();
            return;
        }

        if (!phone.matches("[0-9]{10,15}")) {
            etPhone.setError(
                    getString(R.string.error_valid_phone)
            );
            etPhone.requestFocus();
            return;
        }

        String selectedLanguage = getLanguageCode();

        LanguageManager.saveLanguage(
                this,
                selectedLanguage
        );

        btnLogin.setEnabled(false);

        LoginRequest request = new LoginRequest(
                phone,
                password
        );

        ApiClient.getService()
                .login(request)
                .enqueue(new Callback<LoginResponse>() {

                    @Override
                    public void onResponse(
                            Call<LoginResponse> call,
                            Response<LoginResponse> response) {

                        btnLogin.setEnabled(true);

                        LoginResponse result = response.body();

                        if (response.isSuccessful()
                                && result != null
                                && result.success
                                && result.user != null) {

                            // Save login details for the whole app.
                            // CropDoctorActivity reads the token from
                            // this same preference file.
                            SharedPreferences prefs =
                                    getSharedPreferences(
                                            "KrishiSetu",
                                            MODE_PRIVATE
                                    );

                            prefs.edit()
                                    .putString("token", result.token)
                                    .putString("role", result.user.role)
                                    .putString("name", result.user.name)
                                    .putString("phone", result.user.phone)
                                    .putString(
                                            "language",
                                            selectedLanguage
                                    )
                                    .putString(
                                            "app_language",
                                            selectedLanguage
                                    )
                                    .apply();

                            Intent intent = new Intent(
                                    LoginActivity.this,
                                    MainActivity.class
                            );

                            intent.putExtra(
                                    "name",
                                    result.user.name
                            );

                            intent.putExtra(
                                    "role",
                                    result.user.role
                            );

                            startActivity(intent);
                            finish();

                        } else {
                            showMessage(R.string.login_failed);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<LoginResponse> call,
                            Throwable t) {

                        btnLogin.setEnabled(true);

                        android.util.Log.e(
                                "LoginActivity",
                                "Login request failed",
                                t
                        );

                        showMessage(R.string.connection_error);
                    }
                });
    }
}
