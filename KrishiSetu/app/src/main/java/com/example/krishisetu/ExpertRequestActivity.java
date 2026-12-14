
package com.example.krishisetu;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ExpertRequestActivity extends AppCompatActivity {

    private static final String BASE_URL =
            "http://10.131.238.86:3000/api/expert-requests";

    private EditText etCropName, etProblem, etLocation;
    private Button btnSubmit;
    private ProgressBar progressBar;
    private TextView tvStatus;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private String language = "mr";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expert_request);

        etCropName = findViewById(R.id.etExpertCropName);
        etProblem = findViewById(R.id.etExpertProblem);
        etLocation = findViewById(R.id.etExpertLocation);
        btnSubmit = findViewById(R.id.btnSubmitExpertRequest);
        progressBar = findViewById(R.id.progressExpertRequest);
        tvStatus = findViewById(R.id.tvExpertRequestStatus);

        SharedPreferences prefs = getSharedPreferences(
                "KrishiSetu",
                MODE_PRIVATE
        );

        language = normalizeLanguage(
                prefs.getString("language", "mr")
        );

        progressBar.setVisibility(View.GONE);

        btnSubmit.setOnClickListener(v -> submitRequest());
    }

    private String normalizeLanguage(String value) {
        if (value == null) {
            return "mr";
        }

        value = value.trim().toLowerCase();

        if (value.startsWith("hi") ||
                value.equals("hindi")) {
            return "hi";
        }

        if (value.startsWith("en") ||
                value.equals("english")) {
            return "en";
        }

        return "mr";
    }

    private String message(String mr, String hi, String en) {
        switch (language) {
            case "hi":
                return hi;
            case "en":
                return en;
            default:
                return mr;
        }
    }

    private void submitRequest() {
        String crop = etCropName.getText().toString().trim();
        String problem = etProblem.getText().toString().trim();
        String location = etLocation.getText().toString().trim();

        if (crop.isEmpty()) {
            etCropName.setError(message(
                    "पिकाचे नाव भरा",
                    "फसल का नाम लिखें",
                    "Enter the crop name"
            ));
            return;
        }

        if (problem.isEmpty()) {
            etProblem.setError(message(
                    "समस्या लिहा",
                    "समस्या लिखें",
                    "Describe the problem"
            ));
            return;
        }

        if (crop.length() > 100 || problem.length() > 1000) {
            Toast.makeText(
                    this,
                    message(
                            "कृपया माहिती थोडक्यात लिहा",
                            "कृपया जानकारी संक्षेप में लिखें",
                            "Please shorten the information"
                    ),
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(
                "KrishiSetu",
                MODE_PRIVATE
        );

        String token = prefs.getString("token", null);
        language = normalizeLanguage(
                prefs.getString("language", "mr")
        );

        if (token == null || token.trim().isEmpty()) {
            tvStatus.setText(message(
                    "कृपया पुन्हा लॉगिन करा.",
                    "कृपया फिर से लॉगिन करें।",
                    "Please log in again."
            ));
            return;
        }

        btnSubmit.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        tvStatus.setText(message(
                "विनंती पाठवत आहे...",
                "अनुरोध भेजा जा रहा है...",
                "Submitting request..."
        ));

        final String selectedLanguage = language;

        executor.execute(() -> {
            HttpURLConnection connection = null;
            String responseText = "";
            int statusCode = -1;

            try {
                JSONObject body = new JSONObject();
                body.put("cropName", crop);
                body.put("problem", problem);
                body.put("location", location);
                body.put("language", selectedLanguage);

                URL url = new URL(BASE_URL);
                connection = (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);

                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + token
                );

                byte[] bytes = body.toString().getBytes(
                        StandardCharsets.UTF_8
                );

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(bytes);
                }

                statusCode = connection.getResponseCode();

                InputStream stream = statusCode >= 200 &&
                        statusCode < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();

                if (stream != null) {
                    StringBuilder response = new StringBuilder();

                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(
                                    stream,
                                    StandardCharsets.UTF_8
                            ))) {
                        String line;

                        while ((line = reader.readLine()) != null) {
                            response.append(line);
                        }
                    }

                    responseText = response.toString();
                }

            } catch (Exception e) {
                android.util.Log.e(
                        "ExpertRequest",
                        "Request failed",
                        e
                );
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            final int code = statusCode;
            final String resultText = responseText;

            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                btnSubmit.setEnabled(true);

                try {
                    JSONObject result = new JSONObject(resultText);

                    if (code >= 200 && code < 300 &&
                            result.optBoolean("success", false)) {

                        int requestId = result.optInt("requestId", -1);

                        tvStatus.setText(message(
                                "तुमची विनंती पाठवली आहे.\nRequest ID: "
                                        + requestId + "\nस्थिती: प्रलंबित",
                                "आपका अनुरोध भेज दिया गया है।\nRequest ID: "
                                        + requestId + "\nस्थिति: लंबित",
                                "Your request has been submitted.\nRequest ID: "
                                        + requestId + "\nStatus: Pending"
                        ));

                        etProblem.setText("");

                    } else {
                        String serverMessage = result.optString(
                                "message",
                                message(
                                        "विनंती पाठवता आली नाही.",
                                        "अनुरोध भेजा नहीं जा सका।",
                                        "Could not submit the request."
                                )
                        );

                        tvStatus.setText(serverMessage);
                    }

                } catch (Exception e) {
                    if (code == 401 || code == 403) {
                        tvStatus.setText(message(
                                "लॉगिन किंवा शेतकरी परवानगी तपासा.",
                                "लॉगिन या किसान की अनुमति जाँचें।",
                                "Check your login and farmer permissions."
                        ));
                    } else {
                        tvStatus.setText(message(
                                "सर्व्हरकडून प्रतिसाद मिळाला नाही. HTTP: "
                                        + code,
                                "सर्वर से जवाब नहीं मिला। HTTP: " + code,
                                "No valid server response. HTTP: " + code
                        ));
                    }
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
