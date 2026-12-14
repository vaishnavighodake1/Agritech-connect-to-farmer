
package com.example.krishisetu;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WeatherCropActivity extends AppCompatActivity {

    private EditText etWeatherCity;
    private Button btnGetWeather, btnGetCropSuggestions;
    private TextView tvWeatherLocation, tvTemperature, tvHumidity;
    private TextView tvRain, tvWeatherCondition, tvCropSuggestions;
    private Spinner soilSpinner, seasonSpinner;
    private ProgressBar weatherProgress;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private double currentTemperature = Double.NaN;
    private double currentHumidity = Double.NaN;
    private double currentPrecipitation = 0;
    private double rainProbability = 0;
    private int currentWeatherCode = -1;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_weather_crop);

        etWeatherCity = findViewById(R.id.etWeatherCity);
        btnGetWeather = findViewById(R.id.btnGetWeather);
        btnGetCropSuggestions = findViewById(R.id.btnGetCropSuggestions);

        tvWeatherLocation = findViewById(R.id.tvWeatherLocation);
        tvTemperature = findViewById(R.id.tvTemperature);
        tvHumidity = findViewById(R.id.tvHumidity);
        tvRain = findViewById(R.id.tvRain);
        tvWeatherCondition = findViewById(R.id.tvWeatherCondition);
        tvCropSuggestions = findViewById(R.id.tvCropSuggestions);

        soilSpinner = findViewById(R.id.spinnerSoilType);
        seasonSpinner = findViewById(R.id.spinnerSowingSeason);
        weatherProgress = findViewById(R.id.weatherProgress);

        setupSpinners();

        btnGetWeather.setOnClickListener(v -> {
            String city = etWeatherCity.getText().toString().trim();

            if (city.isEmpty()) {
                Toast.makeText(
                        this,
                        tr("Please enter a city name.",
                                "कृपया शहर का नाम दर्ज करें।",
                                "कृपया शहराचे नाव टाका."),
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            fetchWeather(city);
        });

        btnGetCropSuggestions.setOnClickListener(v -> {
            int soilPosition = soilSpinner.getSelectedItemPosition();
            int seasonPosition = seasonSpinner.getSelectedItemPosition();

            if (soilPosition == 0 || seasonPosition == 0) {
                Toast.makeText(
                        this,
                        tr("Please select soil type and sowing season.",
                                "कृपया मिट्टी और बुवाई का मौसम चुनें।",
                                "कृपया मातीचा प्रकार आणि पेरणीचा हंगाम निवडा."),
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            tvCropSuggestions.setText(
                    generateCropSuggestions(soilPosition, seasonPosition)
            );
        });
    }

    private void setupSpinners() {
        ArrayAdapter<CharSequence> soilAdapter =
                ArrayAdapter.createFromResource(
                        this,
                        R.array.soil_types,
                        android.R.layout.simple_spinner_item
                );

        soilAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        soilSpinner.setAdapter(soilAdapter);

        ArrayAdapter<CharSequence> seasonAdapter =
                ArrayAdapter.createFromResource(
                        this,
                        R.array.sowing_seasons,
                        android.R.layout.simple_spinner_item
                );

        seasonAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        seasonSpinner.setAdapter(seasonAdapter);
    }

    // Returns the appropriate text for the currently selected language.
    private String tr(String english, String hindi, String marathi) {
        String language = LanguageManager.getLanguage(this);

        if ("hi".equals(language)) {
            return hindi;
        }

        if ("mr".equals(language)) {
            return marathi;
        }

        return english;
    }

    private String requestUrl(String urlString) throws Exception {
        HttpURLConnection connection = null;

        try {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept", "application/json");

            int responseCode = connection.getResponseCode();

            InputStream stream;
            if (responseCode >= 200 && responseCode < 300) {
                stream = connection.getInputStream();
            } else {
                stream = connection.getErrorStream();
                if (stream != null) {
                    stream.close();
                }
                throw new Exception("HTTP " + responseCode);
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            return response.toString();

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void fetchWeather(String city) {
        btnGetWeather.setEnabled(false);
        weatherProgress.setVisibility(View.VISIBLE);

        tvWeatherLocation.setText(
                tr("Loading weather...", "मौसम लोड हो रहा है...",
                        "हवामान लोड होत आहे...")
        );

        executor.execute(() -> {
            try {
                String encodedCity = URLEncoder.encode(
                        city, StandardCharsets.UTF_8.name()
                );

                String geoUrl =
                        "https://geocoding-api.open-meteo.com/v1/search"
                                + "?name=" + encodedCity
                                + "&count=1&language=en&format=json";

                JSONObject geoResponse =
                        new JSONObject(requestUrl(geoUrl));

                JSONArray results = geoResponse.optJSONArray("results");

                if (results == null || results.length() == 0) {
                    throw new Exception("CITY_NOT_FOUND");
                }

                JSONObject place = results.getJSONObject(0);

                double latitude = place.getDouble("latitude");
                double longitude = place.getDouble("longitude");

                String placeName = place.optString("name", city);
                String country = place.optString("country", "");

                String forecastUrl =
                        "https://api.open-meteo.com/v1/forecast"
                                + "?latitude=" + latitude
                                + "&longitude=" + longitude
                                + "&current=temperature_2m,relative_humidity_2m,"
                                + "apparent_temperature,precipitation,weather_code,"
                                + "wind_speed_10m"
                                + "&daily=precipitation_probability_max,"
                                + "precipitation_sum,temperature_2m_max,"
                                + "temperature_2m_min"
                                + "&forecast_days=3&timezone=auto";

                JSONObject forecast =
                        new JSONObject(requestUrl(forecastUrl));

                JSONObject current = forecast.getJSONObject("current");
                JSONObject daily = forecast.getJSONObject("daily");

                double temperature =
                        current.optDouble("temperature_2m", Double.NaN);

                double humidity =
                        current.optDouble("relative_humidity_2m", Double.NaN);

                double feelsLike =
                        current.optDouble("apparent_temperature", Double.NaN);

                double precipitation =
                        current.optDouble("precipitation", 0);

                double wind =
                        current.optDouble("wind_speed_10m", Double.NaN);

                int weatherCode = current.optInt("weather_code", -1);

                JSONArray dates = daily.optJSONArray("time");
                JSONArray maximum = daily.optJSONArray("temperature_2m_max");
                JSONArray minimum = daily.optJSONArray("temperature_2m_min");
                JSONArray rainChance =
                        daily.optJSONArray("precipitation_probability_max");
                JSONArray rainAmount =
                        daily.optJSONArray("precipitation_sum");

                double todayRainChance = 0;

                if (rainChance != null && rainChance.length() > 0
                        && !rainChance.isNull(0)) {
                    todayRainChance = rainChance.optDouble(0, 0);
                }

                String forecastText = buildForecast(
                        dates, maximum, minimum, rainChance, rainAmount
                );


                final String finalPlace = country.isEmpty()
                        ? placeName
                        : placeName + ", " + country;


                double finalTemperature = temperature;
                double finalHumidity = humidity;
                double finalFeelsLike = feelsLike;
                double finalWind = wind;
                double finalPrecipitation = precipitation;
                int finalWeatherCode = weatherCode;
                double finalRainChance = todayRainChance;

                runOnUiThread(() -> {
                    currentTemperature = finalTemperature;
                    currentHumidity = finalHumidity;
                    currentPrecipitation = finalPrecipitation;
                    currentWeatherCode = finalWeatherCode;
                    rainProbability = finalRainChance;

                    tvWeatherLocation.setText(
                            tr("Location: ", "स्थान: ", "ठिकाण: ")
                                    + finalPlace
                    );

                    tvTemperature.setText(
                            tr("Temperature: ", "तापमान: ", "तापमान: ")
                                    + formatNumber(finalTemperature)
                                    + " °C"
                                    + tr("\nFeels like: ", "\nमहसूस हो रहा है: ",
                                    "\nजाणवणारे तापमान: ")
                                    + formatNumber(finalFeelsLike) + " °C"
                    );

                    tvHumidity.setText(
                            tr("Humidity: ", "नमी: ", "आर्द्रता: ")
                                    + formatNumber(finalHumidity) + "%"
                                    + tr("\nWind speed: ", "\nहवा की गति: ",
                                    "\nवाऱ्याचा वेग: ")
                                    + formatNumber(finalWind) + " km/h"
                    );

                    tvRain.setText(
                            tr("Today's rain probability: ",
                                    "आज बारिश की संभावना: ",
                                    "आज पावसाची शक्यता: ")
                                    + formatNumber(finalRainChance) + "%"
                                    + tr("\nCurrent precipitation: ",
                                    "\nवर्तमान वर्षा: ",
                                    "\nसध्याचा पाऊस: ")
                                    + formatNumber(finalPrecipitation) + " mm"
                    );

                    tvWeatherCondition.setText(
                            tr("Condition: ", "मौसम की स्थिति: ",
                                    "हवामानाची स्थिती: ")
                                    + describeWeather(finalWeatherCode)
                                    + "\n\n" + forecastText
                    );

                    weatherProgress.setVisibility(View.GONE);
                    btnGetWeather.setEnabled(true);

                    Toast.makeText(
                            this,
                            tr("Weather updated successfully.",
                                    "मौसम की जानकारी अपडेट हो गई।",
                                    "हवामानाची माहिती अपडेट झाली."),
                            Toast.LENGTH_SHORT
                    ).show();
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    weatherProgress.setVisibility(View.GONE);
                    btnGetWeather.setEnabled(true);

                    String errorMessage;

                    if ("CITY_NOT_FOUND".equals(e.getMessage())) {
                        errorMessage = tr(
                                "City not found. Check the spelling and try again.",
                                "शहर नहीं मिला। नाम की वर्तनी जाँचें और फिर प्रयास करें।",
                                "शहर सापडले नाही. नाव तपासून पुन्हा प्रयत्न करा."
                        );
                    } else {
                        errorMessage = tr(
                                "Could not load live weather. Please check your internet and retry.",
                                "मौसम की जानकारी नहीं मिली। इंटरनेट जाँचें और फिर प्रयास करें।",
                                "हवामानाची माहिती मिळाली नाही. इंटरनेट तपासून पुन्हा प्रयत्न करा."
                        );
                    }

                    tvWeatherLocation.setText(errorMessage);

                    Toast.makeText(
                            this,
                            errorMessage,
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        });
    }

    private String buildForecast(
            JSONArray dates,
            JSONArray maximum,
            JSONArray minimum,
            JSONArray rainChance,
            JSONArray rainAmount
    ) {
        StringBuilder result = new StringBuilder();

        result.append(tr("3-Day Forecast", "3-दिन का पूर्वानुमान",
                "3 दिवसांचा अंदाज"));

        if (dates == null) {
            return result.toString();
        }

        for (int i = 0; i < dates.length(); i++) {
            result.append("\n\n").append(dates.optString(i, ""));

            if (maximum != null && !maximum.isNull(i)) {
                result.append("\n")
                        .append(tr("Maximum: ", "अधिकतम: ", "कमाल: "))
                        .append(formatNumber(maximum.optDouble(i)))
                        .append(" °C");
            }

            if (minimum != null && !minimum.isNull(i)) {
                result.append("\n")
                        .append(tr("Minimum: ", "न्यूनतम: ", "किमान: "))
                        .append(formatNumber(minimum.optDouble(i)))
                        .append(" °C");
            }

            if (rainChance != null && !rainChance.isNull(i)) {
                result.append("\n")
                        .append(tr("Rain probability: ",
                                "बारिश की संभावना: ",
                                "पावसाची शक्यता: "))
                        .append(formatNumber(rainChance.optDouble(i)))
                        .append("%");
            }

            if (rainAmount != null && !rainAmount.isNull(i)) {
                result.append("\n")
                        .append(tr("Expected rainfall: ",
                                "अनुमानित बारिश: ",
                                "अपेक्षित पाऊस: "))
                        .append(formatNumber(rainAmount.optDouble(i)))
                        .append(" mm");
            }
        }

        return result.toString();
    }

    private String formatNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "N/A";
        }

        return String.format(Locale.getDefault(), "%.1f", value);
    }

    private String describeWeather(int code) {
        if (code == 0) {
            return tr("Clear sky", "साफ आसमान", "निरभ्र आकाश");
        } else if (code == 1 || code == 2) {
            return tr("Mainly clear / Partly cloudy",
                    "मुख्यतः साफ / आंशिक बादल",
                    "मुख्यतः निरभ्र / अंशतः ढगाळ");
        } else if (code == 3) {
            return tr("Overcast", "बादल छाए हुए", "ढगाळ");
        } else if (code == 45 || code == 48) {
            return tr("Fog", "कोहरा", "धुके");
        } else if (code >= 51 && code <= 57) {
            return tr("Drizzle", "बूंदाबांदी", "रिमझिम पाऊस");
        } else if (code >= 61 && code <= 67) {
            return tr("Rain", "बारिश", "पाऊस");
        } else if (code >= 71 && code <= 77) {
            return tr("Snow", "बर्फबारी", "हिमवृष्टी");
        } else if (code >= 80 && code <= 82) {
            return tr("Rain showers", "बारिश की बौछारें", "पावसाच्या सरी");
        } else if (code == 85 || code == 86) {
            return tr("Snow showers", "बर्फ की बौछारें", "हिमवृष्टीच्या सरी");
        } else if (code >= 95 && code <= 99) {
            return tr("Thunderstorm", "आंधी-तूफान", "वादळी पाऊस");
        }

        return tr("Other conditions", "अन्य मौसम की स्थिति",
                "इतर हवामान स्थिती");
    }

    private String generateCropSuggestions(int soil, int season) {
        StringBuilder result = new StringBuilder();

        result.append(tr("Selected soil: ", "चुनी गई मिट्टी: ",
                        "निवडलेली माती: "))
                .append(soilSpinner.getSelectedItem())
                .append("\n")
                .append(tr("Selected season: ", "चुना गया मौसम: ",
                        "निवडलेला हंगाम: "))
                .append(seasonSpinner.getSelectedItem())
                .append("\n\n")
                .append(tr("Potential crops to consider:",
                        "इन फसलों पर विचार कर सकते हैं:",
                        "या पिकांचा विचार करू शकता:"))
                .append("\n");

        if (season == 1) {
            // Kharif / Monsoon
            if (soil == 1) {
                result.append(tr(
                        "• Cotton\n• Soybean\n• Pigeon pea (Tur)",
                        "• कपास\n• सोयाबीन\n• अरहर (तूर)",
                        "• कापूस\n• सोयाबीन\n• तूर"));
            } else if (soil == 2) {
                result.append(tr(
                        "• Groundnut\n• Finger millet (Ragi)\n• Pigeon pea (Tur)",
                        "• मूंगफली\n• रागी\n• अरहर (तूर)",
                        "• भुईमूग\n• नाचणी\n• तूर"));
            } else if (soil == 3) {
                result.append(tr(
                        "• Rice (where water is adequate)\n• Maize\n• Soybean",
                        "• धान (पर्याप्त पानी होने पर)\n• मक्का\n• सोयाबीन",
                        "• भात (पुरेसे पाणी असल्यास)\n• मका\n• सोयाबीन"));
            } else if (soil == 4) {
                result.append(tr(
                        "• Pearl millet (Bajra)\n• Groundnut",
                        "• बाजरा\n• मूंगफली",
                        "• बाजरी\n• भुईमूग"));
            } else if (soil == 5) {
                result.append(tr(
                        "• Rice (where water and drainage suit)\n• Soybean",
                        "• धान (पानी और जल निकासी उपयुक्त होने पर)\n• सोयाबीन",
                        "• भात (पाणी व निचरा योग्य असल्यास)\n• सोयाबीन"));
            } else {
                result.append(tr(
                        "• Maize\n• Soybean\n• Groundnut",
                        "• मक्का\n• सोयाबीन\n• मूंगफली",
                        "• मका\n• सोयाबीन\n• भुईमूग"));
            }

        } else if (season == 2) {
            // Rabi / Winter
            if (soil == 1) {
                result.append(tr(
                        "• Chickpea (Chana)\n• Safflower\n• Wheat (if irrigated)",
                        "• चना\n• कुसुम\n• गेहूँ (सिंचाई उपलब्ध होने पर)",
                        "• हरभरा\n• करडई\n• गहू (सिंचन असल्यास)"));
            } else if (soil == 2) {
                result.append(tr(
                        "• Chickpea\n• Sorghum (Jowar)",
                        "• चना\n• ज्वार",
                        "• हरभरा\n• ज्वारी"));
            } else if (soil == 3) {
                result.append(tr(
                        "• Wheat\n• Mustard\n• Chickpea",
                        "• गेहूँ\n• सरसों\n• चना",
                        "• गहू\n• मोहरी\n• हरभरा"));
            } else if (soil == 4) {
                result.append(tr(
                        "• Mustard\n• Chickpea (where suitable)",
                        "• सरसों\n• चना (उपयुक्त होने पर)",
                        "• मोहरी\n• हरभरा (योग्य असल्यास)"));
            } else {
                result.append(tr(
                        "• Wheat (if suitable)\n• Chickpea\n• Mustard",
                        "• गेहूँ (उपयुक्त होने पर)\n• चना\n• सरसों",
                        "• गहू (योग्य असल्यास)\n• हरभरा\n• मोहरी"));
            }

        } else if (season == 3) {
            // Summer
            if (soil == 4) {
                result.append(tr(
                        "• Watermelon\n• Muskmelon",
                        "• तरबूज\n• खरबूजा",
                        "• कलिंगड\n• खरबूज"));
            } else if (soil == 1) {
                result.append(tr(
                        "• Green gram (Moong)\n• Sesame",
                        "• मूंग\n• तिल",
                        "• मूग\n• तीळ"));
            } else {
                result.append(tr(
                        "• Green gram (Moong)\n• Watermelon\n• Vegetables with irrigation",
                        "• मूंग\n• तरबूज\n• सिंचाई के साथ सब्जियाँ",
                        "• मूग\n• कलिंगड\n• सिंचनासह भाजीपाला"));
            }
        }

        result.append("\n\n")
                .append(tr("Weather-based checks:",
                        "मौसम के अनुसार जाँच:",
                        "हवामानानुसार तपासणी:"))
                .append("\n");

        if (currentTemperature > 35) {
            result.append(tr(
                    "• High temperature: check heat tolerance and irrigation needs.",
                    "• तापमान अधिक है: गर्मी सहन करने की क्षमता और सिंचाई की जरूरत जाँचें।",
                    "• तापमान जास्त आहे: उष्णता सहनशीलता आणि सिंचनाची गरज तपासा."));
        } else if (!Double.isNaN(currentTemperature)) {
            result.append(tr(
                            "• Current temperature: ",
                            "• वर्तमान तापमान: ",
                            "• सध्याचे तापमान: "))
                    .append(formatNumber(currentTemperature))
                    .append(" °C");
        } else {
            result.append(tr(
                    "• Check the local forecast before sowing.",
                    "• बुवाई से पहले स्थानीय मौसम पूर्वानुमान जाँचें।",
                    "• पेरणीपूर्वी स्थानिक हवामानाचा अंदाज तपासा."));
        }

        result.append("\n");

        if (!Double.isNaN(currentHumidity) && currentHumidity >= 80) {
            result.append(tr(
                    "• High humidity: monitor crops for fungal disease.",
                    "• नमी अधिक है: फसलों में फफूंद रोग पर नजर रखें।",
                    "• आर्द्रता जास्त आहे: पिकांवर बुरशीजन्य रोगांसाठी लक्ष ठेवा."
            )).append("\n");
        }

        if ((currentWeatherCode >= 61 && currentWeatherCode <= 82)
                || currentPrecipitation > 0
                || rainProbability >= 60) {
            result.append(tr(
                    "• Rain risk: check drainage and avoid unnecessary irrigation.",
                    "• बारिश का जोखिम: जल निकासी जाँचें और अनावश्यक सिंचाई से बचें।",
                    "• पावसाची शक्यता: निचरा तपासा आणि अनावश्यक सिंचन टाळा."
            ));
        } else {
            result.append(tr(
                    "• Check soil moisture and irrigation availability.",
                    "• मिट्टी की नमी और सिंचाई की उपलब्धता जाँचें।",
                    "• मातीतील ओलावा आणि सिंचनाची उपलब्धता तपासा."
            ));
        }

        result.append("\n\n").append(tr(
                "These are general suggestions, not guaranteed recommendations. Confirm local rainfall, soil condition, water availability, crop variety and sowing dates with your local agriculture officer.",
                "ये सामान्य सुझाव हैं, निश्चित सिफारिशें नहीं। स्थानीय कृषि अधिकारी से वर्षा, मिट्टी, पानी, फसल की किस्म और बुवाई की तारीख की पुष्टि करें।",
                "या सर्वसाधारण सूचना आहेत, निश्चित शिफारसी नाहीत. पाऊस, माती, पाण्याची उपलब्धता, पिकाची जात आणि पेरणीची तारीख याबाबत स्थानिक कृषी अधिकाऱ्यांचा सल्ला घ्या."
        ));

        return result.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
