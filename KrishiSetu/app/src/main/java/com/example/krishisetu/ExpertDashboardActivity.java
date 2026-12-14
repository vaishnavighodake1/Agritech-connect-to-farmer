
package com.example.krishisetu;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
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

public class ExpertDashboardActivity extends AppCompatActivity {

    // Replace this IP if your computer's local IP changes.
    private static final String BASE_URL =
            "http://10.131.238.86:3000/api/expert/requests";

    private LinearLayout requestsLayout;
    private TextView messageText;
    private TextView welcomeText;
    private ProgressBar progressBar;
    private Button refreshButton;

    private String token = "";
    private String expertName = "";

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expert_dashboard);

        requestsLayout = findViewById(R.id.layoutExpertRequests);
        messageText = findViewById(R.id.tvRequestsMessage);
        welcomeText = findViewById(R.id.tvExpertWelcome);
        progressBar = findViewById(R.id.progressRequests);
        refreshButton = findViewById(R.id.btnRefreshRequests);

        android.content.SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);

        token = prefs.getString("token", "");
        expertName = prefs.getString("name", "Expert");

        welcomeText.setText("Welcome, " + expertName);

        refreshButton.setOnClickListener(v -> loadRequests());

        if (token.isEmpty()) {
            messageText.setText("Please log in again.");
            refreshButton.setEnabled(false);
        } else {
            loadRequests();
        }
    }

    private void loadRequests() {
        if (token.isEmpty()) return;

        progressBar.setVisibility(View.VISIBLE);
        refreshButton.setEnabled(false);
        messageText.setText("Loading requests...");
        requestsLayout.removeAllViews();

        executor.execute(() -> {
            try {
                JSONObject result = request(
                        "GET",
                        BASE_URL + "/api/expert/requests",
                        null
                );

                JSONArray requests =
                        result.optJSONArray("requests");

                mainHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    requestsLayout.removeAllViews();

                    if (requests == null || requests.length() == 0) {
                        messageText.setText(
                                "No farmer requests available."
                        );
                        return;
                    }

                    messageText.setText(
                            "Farmer requests: " + requests.length()
                    );

                    for (int i = 0; i < requests.length(); i++) {
                        JSONObject item = requests.optJSONObject(i);

                        if (item != null) {
                            addRequestCard(item);
                        }
                    }
                });

            } catch (Exception e) {
                mainHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    messageText.setText(
                            "Could not load requests: " + e.getMessage()
                    );
                });
            }
        });
    }

    private void addRequestCard(JSONObject item) {
        int requestId = item.optInt("id", -1);

        String farmer = item.optString(
                "farmer_name", "Farmer"
        );
        String crop = item.optString(
                "crop_name", "Not specified"
        );
        String problem = item.optString(
                "problem", "No problem description"
        );
        String location = item.optString(
                "location", "Not provided"
        );
        String language = item.optString(
                "preferred_language", "mr"
        );
        String status = item.optString(
                "status", "pending"
        );

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 18, 18, 18);
        card.setBackgroundColor(0xFFFFFFFF);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 8, 0, 16);
        card.setLayoutParams(cardParams);

        addText(card, "Request #" + requestId, 19, true);
        addText(card, "Farmer: " + farmer, 16, true);
        addText(card, "Crop: " + crop, 15, false);
        addText(card, "Problem: " + problem, 15, false);
        addText(card, "Location: " + location, 15, false);
        addText(card, "Preferred language: " + language, 14, false);
        addText(card, "Status: " + status, 14, true);

        EditText replyInput = new EditText(this);
        replyInput.setHint("Write your farming advice here");
        replyInput.setGravity(
                android.view.Gravity.TOP | android.view.Gravity.START
        );
        replyInput.setMinLines(3);
        replyInput.setMaxLines(6);
        replyInput.setPadding(12, 12, 12, 12);
        card.addView(replyInput);

        Button replyButton = new Button(this);
        replyButton.setText("Send Expert Reply");
        replyButton.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        0xFF2E7D32
                )
        );
        replyButton.setTextColor(0xFFFFFFFF);
        card.addView(replyButton);

        if ("resolved".equalsIgnoreCase(status)) {
            replyInput.setVisibility(View.GONE);
            replyButton.setVisibility(View.GONE);
        }

        replyButton.setOnClickListener(v -> {
            String reply = replyInput.getText().toString().trim();

            if (requestId < 1) {
                Toast.makeText(
                        this,
                        "Invalid request ID.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            if (reply.isEmpty()) {
                replyInput.setError("Please enter your advice");
                return;
            }

            replyButton.setEnabled(false);
            replyButton.setText("Sending...");

            executor.execute(() -> {
                try {
                    JSONObject body = new JSONObject();
                    body.put("response", reply);

                    JSONObject result = request(
                            "PUT",
                            BASE_URL + "/api/expert/requests/"
                                    + requestId + "/reply",
                            body
                    );

                    mainHandler.post(() -> {
                        Toast.makeText(
                                this,
                                result.optString(
                                        "message",
                                        "Reply submitted successfully."
                                ),
                                Toast.LENGTH_LONG
                        ).show();

                        loadRequests();
                    });

                } catch (Exception e) {
                    mainHandler.post(() -> {
                        replyButton.setEnabled(true);
                        replyButton.setText("Send Expert Reply");

                        Toast.makeText(
                                this,
                                "Reply failed: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    });
                }
            });
        });

        requestsLayout.addView(card);
    }

    private void addText(
            LinearLayout parent,
            String value,
            int size,
            boolean bold
    ) {
        TextView textView = new TextView(this);
        textView.setText(value);
        textView.setTextSize(size);
        textView.setTextColor(0xFF29452E);

        if (bold) {
            textView.setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
            );
        }

        textView.setPadding(0, 5, 0, 5);
        parent.addView(textView);
    }

    private JSONObject request(
            String method,
            String urlString,
            JSONObject body
    ) throws Exception {

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(urlString).openConnection();

            connection.setRequestMethod(method);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty(
                    "Authorization", "Bearer " + token
            );
            connection.setRequestProperty(
                    "Accept", "application/json"
            );

            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8"
                );

                try (OutputStream os =
                             connection.getOutputStream()) {
                    os.write(body.toString().getBytes(
                            StandardCharsets.UTF_8
                    ));
                }
            }

            int statusCode = connection.getResponseCode();

            InputStream stream = statusCode >= 200
                    && statusCode < 400
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            StringBuilder response = new StringBuilder();

            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                stream, StandardCharsets.UTF_8
                        ))) {
                    String line;

                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            JSONObject json = response.length() > 0
                    ? new JSONObject(response.toString())
                    : new JSONObject();

            if (statusCode < 200 || statusCode >= 300) {
                throw new Exception(
                        json.optString(
                                "message",
                                "Server error (" + statusCode + ")"
                        )
                );
            }

            if (!json.optBoolean("success", false)) {
                throw new Exception(
                        json.optString(
                                "message", "Request unsuccessful"
                        )
                );
            }

            return json;

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
