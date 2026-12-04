package com.irham.blastbot;

/** Conservative RGB thresholds for the common saturated Block Blast palette. */
public final class VisionThresholds {
    private static final float BOARD_MIN_VALUE = 0.58f;
    private static final float BOARD_MIN_SATURATION = 0.22f;
    private static final float TRAY_MIN_VALUE = 0.78f;
    private static final float TRAY_MIN_SATURATION = 0.20f;

    private VisionThresholds() { }

    public static boolean isBoardCellOccupied(float averageSaturation, float averageValue) {
        return Float.isFinite(averageSaturation) && Float.isFinite(averageValue)
                && averageSaturation >= BOARD_MIN_SATURATION
                && averageValue >= BOARD_MIN_VALUE;
    }

    public static boolean isTrayBlockPixel(int color) {
        int red = (color >>> 16) & 0xFF;
        int green = (color >>> 8) & 0xFF;
        int blue = color & 0xFF;
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        if (max == 0) return false;
        float saturation = (max - min) / (float) max;
        float value = max / 255f;
        return saturation >= TRAY_MIN_SATURATION && value >= TRAY_MIN_VALUE;
    }
}
