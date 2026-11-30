package com.mayaai.assistant.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppNameMatcherTest {
    private val apps = listOf(
        AppInfo("Chrome", "com.android.chrome"),
        AppInfo("Chrome Beta", "com.chrome.beta"),
        AppInfo("YouTube", "com.google.android.youtube"),
        AppInfo("YouTube Music", "com.google.android.apps.youtube.music"),
    )

    @Test fun exactBeatsPrefix() = assertEquals("com.google.android.youtube", AppNameMatcher.bestMatch("youtube", apps)?.packageName)

    @Test fun shorterLabelWinsOnPrefix() = assertEquals("com.android.chrome", AppNameMatcher.bestMatch("chro", apps)?.packageName)

    @Test fun hindiSpelling() = assertEquals("com.android.chrome", AppNameMatcher.bestMatch("क्रोम", apps)?.packageName)

    @Test fun unknownIsNull() = assertNull(AppNameMatcher.bestMatch("nonexistentapp", apps))
}
