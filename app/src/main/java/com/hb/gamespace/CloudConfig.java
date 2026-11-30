package com.hb.gamespace;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Where the admin app stores ads and messages (Firebase Realtime Database, plain HTTPS).
 * Put your database URL below, for example: "https://my-project-default-rtdb.firebaseio.com"
 * Leave it empty to switch ads and messages off.
 */
public final class CloudConfig {

    public static final String DB_URL = "";
    public static final String ADS_NODE = "hbgs/ads";
    public static final String MSG_NODE = "hbgs/messages";

    private CloudConfig() {
    }

    public static boolean configured() {
        return DB_URL != null && DB_URL.trim().length() > 0;
    }

    /** Blocking GET of a node as JSON text. Returns null on any problem. Call from a background thread. */
    public static String fetch(String node) {
        HttpURLConnection con = null;
        try {
            String base = DB_URL.trim();
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            con = (HttpURLConnection) new URL(base + "/" + node + ".json").openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(6000);
            if (con.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(con.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
