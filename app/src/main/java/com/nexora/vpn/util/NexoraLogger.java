package com.nexora.vpn.util;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;

public class NexoraLogger {
    private static final StringBuilder buffer = new StringBuilder();
    private static final MutableLiveData<String> logLiveData = new MutableLiveData<>("");
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss", Locale.US);

    // Redact PrivateKey, PresharedKey, passwords, and ss:// credential payloads
    private static final Pattern SECRET_KV_PATTERN = Pattern.compile(
            "(?i)(PrivateKey|PresharedKey|Password|Secret|auth-user-pass|token)\s*[:=]\s*\S+"
    );
    private static final Pattern SS_URI_PATTERN = Pattern.compile("ss://[^\s@#]+@");

    public static synchronized void log(String message) {
        String sanitized = sanitize(message);
        String line = "[" + TIME_FMT.format(new Date()) + "] " + sanitized + "\n";
        if (buffer.length() > 32000) {
            buffer.delete(0, 8000);
        }
        buffer.append(line);
        logLiveData.postValue(buffer.toString());
    }

    public static String sanitize(String input) {
        if (input == null) return "";
        String out = SECRET_KV_PATTERN.matcher(input).replaceAll("$1 = [REDACTED]");
        out = SS_URI_PATTERN.matcher(out).replaceAll("ss://[REDACTED]@");
        return out;
    }

    public static synchronized void clear() {
        buffer.setLength(0);
        logLiveData.postValue("");
    }

    public static LiveData<String> getLogs() {
        return logLiveData;
    }
}
