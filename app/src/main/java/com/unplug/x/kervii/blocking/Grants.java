package com.unplug.x.kervii.blocking;

import java.util.concurrent.ConcurrentHashMap;

/** Remembers that the user passed the 10-second opening delay for an app, until they leave it for a while. */
public final class Grants {
    private static final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private static final long TTL = 30000;

    public static void grant(String pkg) { seen.put(pkg, System.currentTimeMillis()); }
    public static void touch(String pkg) { if (seen.containsKey(pkg)) seen.put(pkg, System.currentTimeMillis()); }

    public static boolean valid(String pkg) {
        Long t = seen.get(pkg);
        return t != null && System.currentTimeMillis() - t < TTL;
    }
}
