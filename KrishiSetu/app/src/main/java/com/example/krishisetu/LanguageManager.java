
package com.example.krishisetu;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.Locale;

public class LanguageManager {

    private static final String PREFS_NAME = "KrishiSetu";
    private static final String KEY_LANGUAGE = "app_language";

    private LanguageManager() {
        // Utility class
    }

    public static String getLanguage(Context context) {
        SharedPreferences preferences =
                context.getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );

        return preferences.getString(KEY_LANGUAGE, "en");
    }

    public static void saveLanguage(
            Context context,
            String languageCode
    ) {
        if (!"en".equals(languageCode)
                && !"hi".equals(languageCode)
                && !"mr".equals(languageCode)) {
            languageCode = "en";
        }

        SharedPreferences preferences =
                context.getSharedPreferences(
                        PREFS_NAME,
                        Context.MODE_PRIVATE
                );

        preferences.edit()
                .putString(KEY_LANGUAGE, languageCode)
                .apply();
    }

    public static Context wrap(Context context) {
        String languageCode = getLanguage(context);

        Locale locale = new Locale(languageCode);
        Locale.setDefault(locale);

        Configuration configuration =
                new Configuration(
                        context.getResources().getConfiguration()
                );

        configuration.setLocale(locale);

        return context.createConfigurationContext(configuration);
    }
}
