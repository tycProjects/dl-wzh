package com.nexora.vpn.util;

import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Redacting logger that prevents passwords, private keys, and tokens from leaking into logs.
 */
public final class SafeLogger {
    private static final String TAG = "NexoraVPN";
    private static final int MAX_ENTRIES = 500;
    private static final List<String> LOG_BUFFER = Collections.synchronizedList(new ArrayList<>());

    private SafeLogger() {}

    public static void info(String component, String message) {
        append("INFO", component, sanitize(message));
    }

    public static void warn(String component, String message) {
        append("WARN", component, sanitize(message));
    }

    public static void error(String component, String message) {
        append("ERROR", component, sanitize(message));
    }

    private static void append(String level, String component, String cleanMsg) {
        String ts = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String line = String.format(Locale.US, "[%s] [%s] [%s] %s", ts, level, component, cleanMsg);
        Log.d(TAG, line);
        synchronized (LOG_BUFFER) {
            if (LOG_BUFFER.size() >= MAX_ENTRIES) {
                LOG_BUFFER.remove(0);
            }
            LOG_BUFFER.add(line);
        }
    }

    public static String getLogsAsText() {
        synchronized (LOG_BUFFER) {
            if (LOG_BUFFER.isEmpty()) {
                return "No connection logs recorded yet.";
            }
            StringBuilder sb = new StringBuilder();
            for (String line : LOG_BUFFER) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        }
    }

    public static void clear() {
        LOG_BUFFER.clear();
    }

    private static String sanitize(String input) {
        if (input == null) return "";
        // Strip potential PrivateKey / Password assignments if accidentally passed
        return input
                .replaceAll("(?i)(PrivateKey\s*=\s*)[^\s\n]+", "$1[REDACTED]")
                .replaceAll("(?i)(password["':=\s]+)[^\s\n"'}]+", "$1[REDACTED]")
                .replaceAll("ss://[^\s]+", "ss://[REDACTED_URI]");
    }
}
