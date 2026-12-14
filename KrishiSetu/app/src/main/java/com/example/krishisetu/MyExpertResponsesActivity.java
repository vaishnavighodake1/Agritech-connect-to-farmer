
package com.example.krishisetu;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MyExpertResponsesActivity extends AppCompatActivity {

    // Keep this IP the same as your running Node.js server.
    private static final String BASE_URL =
            "http://10.131.238.86:3000/api/expert-requests/my";

    private LinearLayout responsesLayout;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button refreshButton;

    private String token = "";

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_expert_responses);

        responsesLayout = findViewById(R.id.layoutMyResponses);
        messageText = findViewById(R.id.tvResponsesMessage);
        progressBar = findViewById(R.id.progressResponses);
        refreshButton = findViewById(R.id.btnRefreshResponses);

        android.content.SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);

        token = prefs.getString("token", "");

        refreshButton.setOnClickListener(v -> loadResponses());

        if (token.isEmpty()) {
            messageText.setText("Please log in again.");
            refreshButton.setEnabled(false);
        } else {
            loadResponses();
        }
    }

    private void loadResponses() {
        if (token.isEmpty()) return;

        progressBar.setVisibility(View.VISIBLE);
        refreshButton.setEnabled(false);
        messageText.setText("Loading your requests...");
        responsesLayout.removeAllViews();

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(
                        BASE_URL + "/api/expert-requests/my"
                );

                connection = (HttpURLConnection)
                        url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setRequestProperty(
                        "Authorization", "Bearer " + token
                );
                connection.setRequestProperty(
                        "Accept", "application/json"
                );

                int code = connection.getResponseCode();

                InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                if (stream != null) {
                    try (BufferedReader reader =
                                 new BufferedReader(
                                         new InputStreamReader(
                                                 stream,
                                                 StandardCharsets.UTF_8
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

                if (code < 200 || code >= 300
                        || !json.optBoolean("success", false)) {
                    throw new Exception(
                            json.optString(
                                    "message",
                                    "Unable to load responses"
                            )
                    );
                }

                JSONArray requests =
                        json.optJSONArray("requests");

                mainHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    responsesLayout.removeAllViews();

                    if (requests == null || requests.length() == 0) {
                        messageText.setText(
                                "You have not submitted any expert requests yet."
                        );
                        return;
                    }

                    messageText.setText(
                            "Your requests: " + requests.length()
                    );

                    for (int i = 0; i < requests.length(); i++) {
                        JSONObject item = requests.optJSONObject(i);

                        if (item != null) {
                            addResponseCard(item);
                        }
                    }
                });

            } catch (Exception e) {
                String errorMessage = e.getMessage();

                mainHandler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    refreshButton.setEnabled(true);
                    messageText.setText(
                            "Could not load responses: " + errorMessage
                    );
                });

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void addResponseCard(JSONObject item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 18, 18, 18);
        card.setBackgroundColor(0xFFFFFFFF);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(0, 8, 0, 16);
        card.setLayoutParams(params);

        String crop = item.optString(
                "crop_name", "Not specified"
        );

        String problem = item.optString(
                "problem", "Not specified"
        );

        String location = item.optString(
                "location", "Not provided"
        );

        String status = item.optString(
                "status", "pending"
        );

        String expertName = item.optString(
                "expert_name", ""
        );

        String answer = item.optString(
                "expert_response", ""
        );

        addText(card, "Crop: " + crop, 18, true);
        addText(card, "Problem: " + problem, 15, false);
        addText(card, "Location: " + location, 14, false);
        addText(card, "Status: " + status, 15, true);

        if (!expertName.isEmpty()
                && !"null".equalsIgnoreCase(expertName)) {
            addText(
                    card,
                    "Expert: " + expertName,
                    15,
                    true
            );
        }

        if (!answer.isEmpty()
                && !"null".equalsIgnoreCase(answer)) {
            addText(card, "Expert's Advice", 17, true);
            addText(card, answer, 15, false);
        } else {
            addText(
                    card,
                    "Waiting for the expert's reply.",
                    15,
                    false
            );
        }

        responsesLayout.addView(card);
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
