package com.faris.island.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupGateTest {
    @Test fun headsUpImportanceShowsPopup() {
        assertTrue(PopupGate.isPopup(importance = 4, passesInterruptionFilter = true))
        assertTrue(PopupGate.isPopup(importance = 5, passesInterruptionFilter = true))
    }

    @Test fun silentOrDefaultImportanceIsNotPopup() {
        assertFalse(PopupGate.isPopup(importance = 3, passesInterruptionFilter = true))
        assertFalse(PopupGate.isPopup(importance = 2, passesInterruptionFilter = true))
    }

    @Test fun doNotDisturbBlocksPopupHide() {
        assertFalse(PopupGate.isPopup(importance = 5, passesInterruptionFilter = false))
    }

    @Test fun transportCategoryIsMediaNotification() {
        assertTrue(PopupGate.isMediaNotification(PopupGate.TRANSPORT_CATEGORY, hasMediaSessionExtra = false, fromActivePlayer = false))
    }

    @Test fun mediaSessionExtraIsMediaNotification() {
        assertTrue(PopupGate.isMediaNotification(null, hasMediaSessionExtra = true, fromActivePlayer = false))
    }

    @Test fun activePlayerPackageIsMediaNotificationEvenWhenNotPopup() {
        assertTrue(PopupGate.isMediaNotification("msg", hasMediaSessionExtra = false, fromActivePlayer = true))
    }

    @Test fun plainChatNotificationIsNotMedia() {
        assertFalse(PopupGate.isMediaNotification("msg", hasMediaSessionExtra = false, fromActivePlayer = false))
    }
}
