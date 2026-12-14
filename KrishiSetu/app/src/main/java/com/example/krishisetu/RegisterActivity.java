
package com.example.krishisetu;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etRegisterPhone, etRegisterPassword;
    private Spinner spinnerRegisterLanguage;
    private RadioGroup rgRole;
    private Button btnRegister;
    private TextView tvBackToLogin;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etName = findViewById(R.id.etName);
        etRegisterPhone = findViewById(R.id.etRegisterPhone);
        etRegisterPassword = findViewById(R.id.etRegisterPassword);
        spinnerRegisterLanguage = findViewById(R.id.spinnerRegisterLanguage);
        rgRole = findViewById(R.id.rgRole);
        btnRegister = findViewById(R.id.btnRegister);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);

        String savedLanguage = LanguageManager.getLanguage(this);
        spinnerRegisterLanguage.setSelection(
                getLanguagePosition(savedLanguage));

        spinnerRegisterLanguage.setOnItemSelectedListener(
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
                                        RegisterActivity.this);

                        if (!newLanguage.equals(currentLanguage)) {
                            LanguageManager.saveLanguage(
                                    RegisterActivity.this, newLanguage);
                            recreate();
                        }
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });

        btnRegister.setOnClickListener(v -> registerUser());
        tvBackToLogin.setOnClickListener(v -> finish());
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
        switch (spinnerRegisterLanguage.getSelectedItemPosition()) {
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
                this, getString(stringId), Toast.LENGTH_LONG).show();
    }

    private void registerUser() {
        String name = etName.getText().toString().trim();
        String phone = etRegisterPhone.getText().toString().trim();
        String password = etRegisterPassword.getText().toString();

        if (TextUtils.isEmpty(name)) {
            etName.setError(getString(R.string.error_enter_name));
            etName.requestFocus();
            return;
        }

        if (!phone.matches("[0-9]{10,15}")) {
            etRegisterPhone.setError(
                    getString(R.string.error_valid_phone));
            etRegisterPhone.requestFocus();
            return;
        }

        if (password.length() < 8 || password.length() > 72) {
            etRegisterPassword.setError(
                    getString(R.string.error_password_length));
            etRegisterPassword.requestFocus();
            return;
        }

        int selectedRoleId = rgRole.getCheckedRadioButtonId();

        if (selectedRoleId == -1) {
            showMessage(R.string.error_select_role);
            return;
        }

        String role = selectedRoleId == R.id.rbFarmer
                ? "farmer" : "buyer";

        String language = getLanguageCode();
        LanguageManager.saveLanguage(this, language);

        RegisterRequest request =
                new RegisterRequest(name, phone, password, role, language);

        btnRegister.setEnabled(false);

        ApiClient.getService().register(request)
                .enqueue(new Callback<RegisterResponse>() {

                    @Override
                    public void onResponse(
                            Call<RegisterResponse> call,
                            Response<RegisterResponse> response) {

                        btnRegister.setEnabled(true);
                        RegisterResponse result = response.body();

                        if (response.isSuccessful()
                                && result != null
                                && result.success) {

                            SharedPreferences prefs =
                                    getSharedPreferences(
                                            "KrishiSetu", MODE_PRIVATE);

                            prefs.edit()
                                    .putString("language", language)
                                    .putString("app_language", language)
                                    .apply();

                            showMessage(R.string.register_success);
                            finish();

                        } else {
                            // Server ka English message dikhane ke bajay
                            // translated generic error show karenge.
                            showMessage(R.string.register_failed);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<RegisterResponse> call,
                            Throwable t) {

                        btnRegister.setEnabled(true);
                        showMessage(R.string.connection_error);
                    }
                });
    }
}
