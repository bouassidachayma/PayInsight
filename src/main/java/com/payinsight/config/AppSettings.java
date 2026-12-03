package com.payinsight.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * General settings, never stored in the source code. A setting "token.secret" is looked up in:
 *   1. environment variable PAYINSIGHT_TOKEN_SECRET
 *   2. Java system property -Dpayinsight.token.secret
 *   3. db.properties on the classpath (git-ignored), key "token.secret"
 *   4. the default value
 */
public final class AppSettings {

    private static final Properties FILE = load();

    private AppSettings() {
    }

    public static String get(String key, String defaultValue) {
        String value = System.getenv("PAYINSIGHT_" + key.toUpperCase().replace('.', '_').replace('-', '_'));
        if (value == null) {
            value = System.getProperty("payinsight." + key);
        }
        if (value == null) {
            value = FILE.getProperty(key);
        }
        return value != null && !value.isBlank() ? value.trim() : defaultValue;
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        return Boolean.parseBoolean(get(key, String.valueOf(defaultValue)));
    }

    public static int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = AppSettings.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            // defaults apply
        }
        return properties;
    }
}
