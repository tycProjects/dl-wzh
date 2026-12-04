package com.irham.blastbot;

import static org.junit.Assert.*;
import org.junit.Test;

public class VisionThresholdsTest {
    @Test public void darkSaturatedMaroonEmptyCellIsNotOccupied() {
        assertFalse(VisionThresholds.isBoardCellOccupied(0.69f, 0.39f));
    }

    @Test public void dimMaroonGridShadowIsNotOccupied() {
        assertFalse(VisionThresholds.isBoardCellOccupied(0.41f, 0.25f));
    }

    @Test public void vividBlueAndOrangeCellsAreOccupied() {
        assertTrue(VisionThresholds.isBoardCellOccupied(0.66f, 0.89f));
        assertTrue(VisionThresholds.isBoardCellOccupied(0.85f, 0.91f));
    }

    @Test public void saturatedRedGameBackgroundIsNotATrayBlock() {
        assertFalse(VisionThresholds.isTrayBlockPixel(0xFFB33534));
    }

    @Test public void vividOrangeTrayBlockIsDetected() {
        assertTrue(VisionThresholds.isTrayBlockPixel(0xFFE77523));
    }

    @Test public void veryDarkSaturatedPixelsAreNotTrayBlocks() {
        assertFalse(VisionThresholds.isTrayBlockPixel(0xFFAF4600));
    }
}
