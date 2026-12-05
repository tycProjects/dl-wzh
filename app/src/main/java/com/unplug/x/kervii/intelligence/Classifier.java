package com.unplug.x.kervii.intelligence;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import com.unplug.x.kervii.core.Db;

/** Local, rule-based app categorisation. Manual overrides always win. */
public final class Classifier {
    public static final String SOCIAL = "Social Media", GAMES = "Games", ENTERTAINMENT = "Entertainment",
            BROWSERS = "Browsers", PRODUCTIVITY = "Productivity", EDUCATION = "Education",
            COMMUNICATION = "Communication", OTHER = "Other";
    public static final String[] ALL = {SOCIAL, GAMES, ENTERTAINMENT, BROWSERS, PRODUCTIVITY, EDUCATION, COMMUNICATION, OTHER};

    private static final String[][] KEYWORDS = {
            {SOCIAL, "facebook", "instagram", "tiktok", "musically", "twitter", "snapchat", "reddit", "pinterest", "threads", "tumblr", "bereal", "lemon8", "mastodon", "bluesky", "x.android"},
            {COMMUNICATION, "whatsapp", "telegram", "messenger", "signal", "dialer", "mms", "messaging", "gmail", "skype", "viber", "discord", "email", "outlook", "line.android", "wechat", "zoom", "meet"},
            {BROWSERS, "chrome", "firefox", "opera", "brave", "browser", "edge", "duckduckgo", "vivaldi", "kiwi", "samsung.android.app.sbrowser"},
            {ENTERTAINMENT, "youtube", "netflix", "spotify", "twitch", "hotstar", "primevideo", "disney", "music", "video", "vlc", "crunchyroll", "podcast", "shorts", "mxtech", "anime"},
            {EDUCATION, "duolingo", "khanacademy", "coursera", "udemy", "quizlet", "classroom", "anki", "edu", "school", "brainly", "photomath"},
            {PRODUCTIVITY, "docs", "sheets", "office", "notion", "keep", "calendar", "drive", "evernote", "todoist", "obsidian", "slack", "excel", "word", "powerpoint", "notes", "teams", "trello", "files"}
    };

    public static String category(Context c, String pkg, Db.Rule r) {
        if (r != null && r.cat != null && !r.cat.isEmpty()) return r.cat;
        try {
            ApplicationInfo ai = c.getPackageManager().getApplicationInfo(pkg, 0);
            switch (ai.category) {
                case ApplicationInfo.CATEGORY_GAME: return GAMES;
                case ApplicationInfo.CATEGORY_SOCIAL: return SOCIAL;
                case ApplicationInfo.CATEGORY_VIDEO:
                case ApplicationInfo.CATEGORY_AUDIO: return ENTERTAINMENT;
                case ApplicationInfo.CATEGORY_PRODUCTIVITY: return PRODUCTIVITY;
                default: break;
            }
        } catch (PackageManager.NameNotFoundException ignored) { }
        String p = pkg.toLowerCase();
        for (String[] row : KEYWORDS)
            for (int i = 1; i < row.length; i++) if (p.contains(row[i])) return row[0];
        return OTHER;
    }

    /** How strongly a category contributes to a distraction score (0 = never auto-distracting). */
    public static double weight(String cat) {
        switch (cat) {
            case SOCIAL: return 1.0;
            case GAMES: return 0.9;
            case ENTERTAINMENT: return 0.7;
            case BROWSERS: return 0.35;
            case OTHER: return 0.3;
            case COMMUNICATION: return 0.1;
            default: return 0.0; // Productivity, Education
        }
    }
}
