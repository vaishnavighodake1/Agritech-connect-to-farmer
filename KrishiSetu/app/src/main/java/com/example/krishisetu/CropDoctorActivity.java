
package com.example.krishisetu;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CropDoctorActivity extends AppCompatActivity {

    private ImageView imgCropPreview;
    private EditText etCropName, etCropProblem;
    private Spinner spinnerAnalysisType;
    private Button btnAnalyzePhoto, btnRequestExpert;
    private ProgressBar analysisProgress;
    private TextView tvAnalysisResult;

    private Uri selectedImageUri;
    private Bitmap capturedBitmap;

    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<Void> cameraLauncher;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    // Android emulator connecting to backend on your computer.

    private static final String API_URL =
            "http://10.131.238.86:3000/api/expert-advice/analyze";
    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop_doctor);

        imgCropPreview = findViewById(R.id.imgCropPreview);
        etCropName = findViewById(R.id.etCropName);
        etCropProblem = findViewById(R.id.etCropProblem);
        spinnerAnalysisType = findViewById(R.id.spinnerAnalysisType);
        btnAnalyzePhoto = findViewById(R.id.btnAnalyzePhoto);
        btnRequestExpert = findViewById(R.id.btnRequestExpert);
        analysisProgress = findViewById(R.id.analysisProgress);
        tvAnalysisResult = findViewById(R.id.tvAnalysisResult);

        Button btnTakePhoto = findViewById(R.id.btnTakePhoto);
        Button btnChoosePhoto = findViewById(R.id.btnChoosePhoto);

        analysisProgress.setVisibility(View.GONE);

        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        showSelectedPhoto(uri);
                    }
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicturePreview(),
                bitmap -> {
                    if (bitmap != null) {
                        capturedBitmap = bitmap;
                        selectedImageUri = null;

                        imgCropPreview.setImageBitmap(bitmap);
                        tvAnalysisResult.setText(
                                getString(R.string.photo_captured_message)
                        );
                    } else {
                        showToast(R.string.no_photo_captured);
                    }
                }
        );

        btnTakePhoto.setOnClickListener(v ->
                cameraLauncher.launch(null)
        );

        btnChoosePhoto.setOnClickListener(v ->
                galleryLauncher.launch("image/*")
        );

        btnAnalyzePhoto.setOnClickListener(v -> analyzeCropPhoto());

        // Expert request service is not connected yet.
        btnRequestExpert.setOnClickListener(v -> {
            Intent intent = new Intent(
                    CropDoctorActivity.this,
                    ExpertRequestActivity.class
            );
            startActivity(intent);
        });
    }

    private void showSelectedPhoto(Uri uri) {
        selectedImageUri = uri;
        capturedBitmap = null;

        imgCropPreview.setImageURI(uri);
        tvAnalysisResult.setText(
                getString(R.string.photo_selected)
        );
    }

    private void analyzeCropPhoto() {

        if (selectedImageUri == null && capturedBitmap == null) {
            showToast(R.string.photo_required);
            return;
        }

        // IMPORTANT: Match LoginActivity preferences.
        SharedPreferences prefs = getSharedPreferences(
                "KrishiSetu",
                MODE_PRIVATE
        );

        String token = prefs.getString("token", null);
        String language = prefs.getString("language", "en");

        if (token == null || token.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Login session not found. Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        final String cropName =
                etCropName.getText().toString().trim();

        final String problem =
                etCropProblem.getText().toString().trim();

        final String analysisType =
                spinnerAnalysisType.getSelectedItem() == null
                        ? "General crop analysis"
                        : spinnerAnalysisType.getSelectedItem().toString();

        btnAnalyzePhoto.setEnabled(false);
        analysisProgress.setVisibility(View.VISIBLE);
        tvAnalysisResult.setText("Analyzing crop photo...");

        executor.execute(() -> {
            HttpURLConnection connection = null;

            try {
                Bitmap bitmap;

                if (capturedBitmap != null) {
                    bitmap = capturedBitmap;
                } else {
                    try (InputStream input =
                                 getContentResolver().openInputStream(
                                         selectedImageUri
                                 )) {

                        if (input == null) {
                            throw new Exception(
                                    "Could not read selected photo."
                            );
                        }

                        bitmap = BitmapFactory.decodeStream(input);
                    }
                }

                if (bitmap == null) {
                    throw new Exception(
                            "Unsupported or unreadable image."
                    );
                }

                // Reduce image dimensions before uploading.
                Bitmap uploadBitmap = resizeBitmap(bitmap, 1024);

                ByteArrayOutputStream imageOutput =
                        new ByteArrayOutputStream();

                uploadBitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        75,
                        imageOutput
                );

                String imageBase64 = Base64.encodeToString(
                        imageOutput.toByteArray(),
                        Base64.NO_WRAP
                );

                JSONObject body = new JSONObject();
                body.put("imageBase64", imageBase64);
                body.put("imageMimeType", "image/jpeg");
                body.put("cropName", cropName);
                body.put("problem", problem);
                body.put("analysisType", analysisType);
                body.put("language", language);

                URL url = new URL(API_URL);

                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setDoOutput(true);

                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + token
                );

                byte[] requestBytes = body.toString().getBytes(
                        StandardCharsets.UTF_8
                );

                try (OutputStream stream =
                             connection.getOutputStream()) {
                    stream.write(requestBytes);
                }

                int statusCode = connection.getResponseCode();

                InputStream responseStream =
                        statusCode >= 200 && statusCode < 300
                                ? connection.getInputStream()
                                : connection.getErrorStream();

                if (responseStream == null) {
                    throw new Exception(
                            "Server returned HTTP " + statusCode
                    );
                }

                String responseText;

                try (InputStream stream = responseStream;
                     ByteArrayOutputStream responseOutput =
                             new ByteArrayOutputStream()) {

                    byte[] buffer = new byte[4096];
                    int count;

                    while ((count = stream.read(buffer)) != -1) {
                        responseOutput.write(buffer, 0, count);
                    }

                    responseText = responseOutput.toString("UTF-8");
                }

                JSONObject response = new JSONObject(responseText);

                if (statusCode < 200 || statusCode >= 300) {
                    String message = response.optString(
                            "message",
                            response.optString(
                                    "error",
                                    "Crop analysis failed. HTTP "
                                            + statusCode
                            )
                    );

                    throw new Exception(message);
                }

                if (!response.optBoolean("success", false)) {
                    throw new Exception(
                            response.optString(
                                    "message",
                                    "Could not analyze this photo."
                            )
                    );
                }

                String answer = response.optString(
                        "answer",
                        ""
                ).trim();

                if (answer.isEmpty()) {
                    throw new Exception(
                            "AI returned an empty answer."
                    );
                }

                runOnUiThread(() ->
                        tvAnalysisResult.setText(answer)
                );

            } catch (Exception error) {
                android.util.Log.e(
                        "CropDoctor",
                        "Analysis failed",
                        error
                );

                String message = error.getMessage();

                runOnUiThread(() ->
                        tvAnalysisResult.setText(
                                "Analysis failed: "
                                        + (message == null
                                        ? "Please try again."
                                        : message)
                        )
                );

            } finally {
                if (connection != null) {
                    connection.disconnect();
                }

                runOnUiThread(() -> {
                    analysisProgress.setVisibility(View.GONE);
                    btnAnalyzePhoto.setEnabled(true);
                });
            }
        });
    }

    private Bitmap resizeBitmap(Bitmap source, int maxSize) {
        int width = source.getWidth();
        int height = source.getHeight();

        int largestSide = Math.max(width, height);

        if (largestSide <= maxSize) {
            return source;
        }

        float scale = (float) maxSize / largestSide;

        int newWidth = Math.max(
                1,
                Math.round(width * scale)
        );

        int newHeight = Math.max(
                1,
                Math.round(height * scale)
        );

        return Bitmap.createScaledBitmap(
                source,
                newWidth,
                newHeight,
                true
        );
    }

    private void showToast(int messageResId) {
        Toast.makeText(
                this,
                getString(messageResId),
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
