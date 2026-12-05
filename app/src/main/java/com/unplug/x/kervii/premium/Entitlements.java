package com.unplug.x.kervii.premium;

/**
 * Premium architecture seam. No billing, no fake purchase flow.
 * A real BillingGateway (e.g. Google Play Billing) can be plugged in later via setGateway().
 * Until then every feature is unlocked and nothing is gated.
 */
public final class Entitlements {
    public enum Feature {
        ADVANCED_HISTORY, USAGE_COMPARISONS, ADAPTIVE_RECOMMENDATIONS, AUTO_ROUTINES,
        SMART_SCHEDULING, EXTENDED_REPORTS, EXTRA_PROFILES, ADVANCED_DETECTION, DISCIPLINE_INSIGHTS
    }

    public interface BillingGateway {
        boolean isEntitled(Feature f);
    }

    private static BillingGateway gateway = new BillingGateway() {
        @Override public boolean isEntitled(Feature f) { return true; }
    };

    public static void setGateway(BillingGateway g) { if (g != null) gateway = g; }

    public static boolean has(Feature f) { return gateway.isEntitled(f); }
}
