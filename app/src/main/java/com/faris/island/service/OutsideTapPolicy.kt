package com.faris.island.service

object OutsideTapPolicy {
    /** Sentuhan turun di jendela sentuh yang bukan kartu musik. */
    fun collapseOnDown(
        expanded: Boolean,
        mediaExpanded: Boolean,
        boundsReady: Boolean,
        settled: Boolean,
        cardDown: Boolean,
        insideCard: Boolean,
        replyOpen: Boolean,
        externalAi: Boolean,
        agentBusy: Boolean,
    ): Boolean = expanded && mediaExpanded && boundsReady && settled && !cardDown && !insideCard &&
        !replyOpen && !externalAi && !agentBusy

    /** Event ACTION_OUTSIDE: titik di luar jendela sentuh, tetapi tetap tidak menutup bila jatuh di atas kartu. */
    fun collapseOnOutside(
        expanded: Boolean,
        boundsReady: Boolean,
        settled: Boolean,
        insideCard: Boolean,
        replyOpen: Boolean,
        externalAi: Boolean,
        agentBusy: Boolean,
    ): Boolean = expanded && boundsReady && settled && !insideCard &&
        !replyOpen && !externalAi && !agentBusy
}
