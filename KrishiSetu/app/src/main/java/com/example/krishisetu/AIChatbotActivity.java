
package com.example.krishisetu;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AIChatbotActivity extends AppCompatActivity {

    private EditText etChatMessage;
    private TextView tvChatMessages;
    private Button btnSendMessage;
    private Button btnMic;
    private Button btnSpeakAnswer;
    private ProgressBar chatProgress;
    private ScrollView chatScrollView;

    private String token;
    private String latestAnswer = "";
    private boolean isSending = false;

    private SpeechRecognizer speechRecognizer;
    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;

    private ActivityResultLauncher<String> audioPermissionLauncher;

    // Use the device's current language, with Indian English as fallback.
    private String getSpeechLanguage() {
        String language = Locale.getDefault().toLanguageTag();

        if (language == null || language.trim().isEmpty()) {
            return "en-IN";
        }

        return language;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chatbot);

        etChatMessage = findViewById(R.id.etChatMessage);
        tvChatMessages = findViewById(R.id.tvChatMessages);
        btnSendMessage = findViewById(R.id.btnSendMessage);
        btnMic = findViewById(R.id.btnMic);
        btnSpeakAnswer = findViewById(R.id.btnSpeakAnswer);
        chatProgress = findViewById(R.id.chatProgress);
        chatScrollView = findViewById(R.id.chatScrollView);

        token = getSharedPreferences(
                "KrishiSetu",
                MODE_PRIVATE
        ).getString("token", "");

        audioPermissionLauncher =
                registerForActivityResult(
                        new ActivityResultContracts.RequestPermission(),
                        granted -> {
                            if (granted) {
                                startVoiceInput();
                            } else {
                                Toast.makeText(
                                        this,
                                        "Microphone permission is required for voice input.",
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                );

        initializeTextToSpeech();
        initializeSpeechRecognizer();

        btnSendMessage.setOnClickListener(v -> sendMessage());
        btnMic.setOnClickListener(v -> checkMicrophonePermission());
        btnSpeakAnswer.setOnClickListener(v -> speakLatestAnswer());
    }

    private void initializeSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            btnMic.setEnabled(false);
            Toast.makeText(
                    this,
                    "Speech recognition is not available on this device.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);

        speechRecognizer.setRecognitionListener(
                new android.speech.RecognitionListener() {

                    @Override
                    public void onReadyForSpeech(Bundle params) {
                        Toast.makeText(
                                AIChatbotActivity.this,
                                "Listening... Speak your farming question.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onBeginningOfSpeech() {
                    }

                    @Override
                    public void onRmsChanged(float rmsdB) {
                    }

                    @Override
                    public void onBufferReceived(byte[] buffer) {
                    }

                    @Override
                    public void onEndOfSpeech() {
                    }

                    @Override
                    public void onError(int error) {
                        String message;

                        if (error == SpeechRecognizer.ERROR_NO_MATCH
                                || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            message = "Speech not detected. Please try again.";
                        } else if (error
                                == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            message = "Please allow microphone permission.";
                        } else {
                            message = "Voice input failed. Please try again.";
                        }

                        Toast.makeText(
                                AIChatbotActivity.this,
                                message,
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    @Override
                    public void onResults(Bundle results) {
                        ArrayList<String> matches =
                                results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                );

                        if (matches != null && !matches.isEmpty()) {
                            etChatMessage.setText(matches.get(0));
                            etChatMessage.setSelection(
                                    etChatMessage.getText().length()
                            );
                        }
                    }

                    @Override
                    public void onPartialResults(Bundle partialResults) {
                    }

                    @Override
                    public void onEvent(int eventType, Bundle params) {
                    }
                }
        );
    }

    private void initializeTextToSpeech() {
        textToSpeech = new TextToSpeech(
                this,
                status -> {
                    if (status == TextToSpeech.SUCCESS) {
                        int result = textToSpeech.setLanguage(
                                Locale.forLanguageTag(getSpeechLanguage())
                        );

                        ttsReady =
                                result != TextToSpeech.LANG_MISSING_DATA
                                        && result != TextToSpeech.LANG_NOT_SUPPORTED;

                        if (!ttsReady) {
                            textToSpeech.setLanguage(Locale.US);
                            ttsReady = true;
                        }
                    }
                }
        );
    }

    private void checkMicrophonePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) != PackageManager.PERMISSION_GRANTED) {

            audioPermissionLauncher.launch(
                    Manifest.permission.RECORD_AUDIO
            );
        } else {
            startVoiceInput();
        }
    }

    private void startVoiceInput() {
        if (speechRecognizer == null) {
            Toast.makeText(
                    this,
                    "Speech recognition is not available.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        try {
            Intent intent = new Intent(
                    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    getSpeechLanguage()
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    getSpeechLanguage()
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "Speak your farming question"
            );

            speechRecognizer.startListening(intent);

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Could not start voice input. Please try again.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void sendMessage() {
        if (isSending) {
            return;
        }

        String message = etChatMessage.getText()
                .toString().trim();

        if (message.isEmpty()) {
            etChatMessage.setError(
                    "Please enter your farming question"
            );
            return;
        }

        if (token == null || token.trim().isEmpty()) {
            tvChatMessages.append(
                    "\n\nKrishiSetu AI: Please log in again to use the chatbot."
            );
            scrollToBottom();
            return;
        }

        isSending = true;
        btnSendMessage.setEnabled(false);
        chatProgress.setVisibility(View.VISIBLE);

        tvChatMessages.append("\n\nYou: " + message);
        etChatMessage.setText("");
        scrollToBottom();

        ApiClient.getService().sendChatMessage(
                "Bearer " + token,
                new ChatRequest(message)
        ).enqueue(new Callback<ChatResponse>() {

            @Override
            public void onResponse(
                    Call<ChatResponse> call,
                    Response<ChatResponse> response
            ) {
                finishSending();

                if (response.isSuccessful()
                        && response.body() != null
                        && response.body().isSuccess()) {

                    String answer = response.body().getAnswer();

                    if (answer != null && !answer.trim().isEmpty()) {
                        latestAnswer = answer.trim();

                        tvChatMessages.append(
                                "\n\nKrishiSetu AI: " + latestAnswer
                        );
                    } else {
                        tvChatMessages.append(
                                "\n\nKrishiSetu AI: Empty answer received."
                        );
                    }

                } else {
                    String errorMessage =
                            "Request failed. HTTP code: " + response.code();

                    if (response.code() == 401
                            || response.code() == 403) {
                        errorMessage += " - Please log in again.";
                    } else if (response.code() == 429) {
                        errorMessage += " - AI usage limit reached.";
                    } else if (response.code() >= 500) {
                        errorMessage += " - Check backend terminal.";
                    }

                    tvChatMessages.append(
                            "\n\nKrishiSetu AI: " + errorMessage
                    );
                }

                scrollToBottom();
            }

            @Override
            public void onFailure(
                    Call<ChatResponse> call,
                    Throwable t
            ) {
                finishSending();

                String error = t.getMessage();

                tvChatMessages.append(
                        "\n\nKrishiSetu AI: " +
                                (error != null
                                        ? error
                                        : "Network request failed.")
                );

                scrollToBottom();
            }
        });
    }

    private void speakLatestAnswer() {
        if (latestAnswer == null || latestAnswer.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Please ask a question first.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (textToSpeech == null || !ttsReady) {
            Toast.makeText(
                    this,
                    "Text-to-speech is not ready. Please try again.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        textToSpeech.speak(
                latestAnswer,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "krishisetu_answer"
        );
    }

    private void finishSending() {
        isSending = false;
        btnSendMessage.setEnabled(true);
        chatProgress.setVisibility(View.GONE);
    }

    private void scrollToBottom() {
        chatScrollView.post(
                () -> chatScrollView.fullScroll(View.FOCUS_DOWN)
        );
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }

        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
        }

        super.onDestroy();
    }
}
