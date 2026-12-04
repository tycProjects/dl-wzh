package com.irham.blastbot;

import android.graphics.Bitmap;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Heuristic, calibration-free image scanner for the common 8x8 Block Blast layout. */
public final class BoardScanner {
    private static final int BOARD_SIZE = 8;

    public static final class ScanResult {
        public final boolean[][] board;
        public final RectF boardBounds;
        public final float cellSize;
        public final List<BlastSolver.Piece> pieces;
        public final float confidence;
        public final String fingerprint;

        ScanResult(boolean[][] board, RectF boardBounds, float cellSize,
                   List<BlastSolver.Piece> pieces, float confidence, String fingerprint) {
            this.board = copy(board);
            this.boardBounds = new RectF(boardBounds);
            this.cellSize = cellSize;
            this.pieces = Collections.unmodifiableList(new ArrayList<>(pieces));
            this.confidence = confidence;
            this.fingerprint = fingerprint;
        }

        private static boolean[][] copy(boolean[][] source) {
            boolean[][] result = new boolean[BOARD_SIZE][BOARD_SIZE];
            for (int r = 0; r < BOARD_SIZE; r++) {
                System.arraycopy(source[r], 0, result[r], 0, BOARD_SIZE);
            }
            return result;
        }
    }

    private static final class GridCandidate {
        final float left;
        final float top;
        final float cell;
        final float score;

        GridCandidate(float left, float top, float cell, float score) {
            this.left = left;
            this.top = top;
            this.cell = cell;
            this.score = score;
        }
    }

    private static final class Run {
        final int start;
        final int end;
        Run(int start, int end) { this.start = start; this.end = end; }
        int size() { return end - start + 1; }
        float center() { return (start + end) * 0.5f; }
    }

    public ScanResult scan(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled() || bitmap.getWidth() < 240 || bitmap.getHeight() < 400) {
            return null;
        }
        GridCandidate grid = findGrid(bitmap);
        // Reject weak grid candidates instead of deriving executable coordinates from noise.
        if (grid == null || !Float.isFinite(grid.cell) || grid.cell <= 0f || grid.score < 0.020f) return null;

        boolean[][] occupied = readBoard(bitmap, grid);
        List<BlastSolver.Piece> pieces = readPieces(bitmap, grid);
        String fingerprint = fingerprint(occupied, pieces);
        float confidence = clamp(grid.score * 4.0f, 0f, 1f);
        return new ScanResult(occupied,
                new RectF(grid.left, grid.top, grid.left + grid.cell * BOARD_SIZE,
                        grid.top + grid.cell * BOARD_SIZE),
                grid.cell, pieces, confidence, fingerprint);
    }

    private GridCandidate findGrid(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        float minCell = width * 0.075f;
        float maxCell = width * 0.125f;
        GridCandidate best = null;

        // Search centered square grids. The y-range covers the normal board area on portrait phones.
        for (float cell = minCell; cell <= maxCell; cell += 1.6f) {
            float boardSide = cell * BOARD_SIZE;
            float left = (width - boardSide) * 0.5f;
            if (left < 0 || left + boardSide > width) continue;
            float minTop = height * 0.17f;
            // Keep the full 8x8 board in the expected play area. Without this bound,
            // a lower subset of the real grid can score better and include tray pixels.
            // We prefer a safe "board not found" result over sending coordinates from
            // a false grid candidate that overlaps the tray or bottom ad area.
            float maxTop = Math.min(height * 0.55f, height * 0.66f - boardSide);
            if (maxTop < minTop) continue;

            for (float top = minTop; top <= maxTop; top += 3.2f) {
                float score = gridLineScore(bitmap, left, top, cell);
                if (best == null || score > best.score) {
                    best = new GridCandidate(left, top, cell, score);
                }
            }
        }
        return best;
    }

    private float gridLineScore(Bitmap bitmap, float left, float top, float cell) {
        float total = 0f;
        int samples = 0;
        float delta = Math.max(2.0f, cell * 0.105f);

        for (int k = 1; k < BOARD_SIZE; k++) {
            float x = left + k * cell;
            for (int row = 0; row < BOARD_SIZE; row++) {
                float y = top + (row + 0.5f) * cell;
                float line = brightness(bitmap, x, y);
                float a = brightness(bitmap, x - delta, y);
                float b = brightness(bitmap, x + delta, y);
                total += Math.max(0f, (a + b) * 0.5f - line);
                samples++;
            }

            float y = top + k * cell;
            for (int col = 0; col < BOARD_SIZE; col++) {
                float xCenter = left + (col + 0.5f) * cell;
                float line = brightness(bitmap, xCenter, y);
                float a = brightness(bitmap, xCenter, y - delta);
                float b = brightness(bitmap, xCenter, y + delta);
                total += Math.max(0f, (a + b) * 0.5f - line);
                samples++;
            }
        }
        if (samples == 0) return 0f;
        return total / samples;
    }

    private boolean[][] readBoard(Bitmap bitmap, GridCandidate grid) {
        boolean[][] board = new boolean[BOARD_SIZE][BOARD_SIZE];
        float inset = grid.cell * 0.22f;
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                float cx = grid.left + (col + 0.5f) * grid.cell;
                float cy = grid.top + (row + 0.5f) * grid.cell;
                float saturation = 0f;
                float value = 0f;
                int count = 0;
                float[][] offsets = {
                        {0f, 0f}, {-inset, -inset}, {inset, -inset},
                        {-inset, inset}, {inset, inset}
                };
                for (float[] offset : offsets) {
                    float[] hsv = hsv(bitmap.getPixel(clampInt(Math.round(cx + offset[0]), 0, bitmap.getWidth() - 1),
                            clampInt(Math.round(cy + offset[1]), 0, bitmap.getHeight() - 1)));
                    saturation += hsv[0];
                    value += hsv[1];
                    count++;
                }
                float avgSat = saturation / count;
                float avgValue = value / count;
                // Do not classify a saturated but dark board background as a block.
                // The supplied Block Blast theme uses dark maroon empty cells (V≈0.39)
                // and vivid blocks (typically V>0.80), so value contrast is essential.
                board[row][col] = VisionThresholds.isBoardCellOccupied(avgSat, avgValue);
            }
        }
        return board;
    }

    private List<BlastSolver.Piece> readPieces(Bitmap bitmap, GridCandidate grid) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int trayTop = clampInt(Math.round(grid.top + grid.cell * BOARD_SIZE + height * 0.012f), 0, height - 1);
        // Tray pieces sit shortly below the board. Do not scan the entire bottom
        // of the display: ads, logos, and other UI can contain saturated pixels.
        int trayBottom = Math.min(Math.round(height * 0.90f),
                Math.round(trayTop + grid.cell * 4.5f));
        trayBottom = Math.max(trayTop + 1, trayBottom);
        List<BlastSolver.Piece> result = new ArrayList<>();

        for (int slot = 0; slot < 3; slot++) {
            int slotLeft = Math.round(slot * width / 3f + width * 0.025f);
            int slotRight = Math.round((slot + 1) * width / 3f - width * 0.025f);
            slotLeft = clampInt(slotLeft, 0, width - 1);
            slotRight = clampInt(slotRight, slotLeft + 1, width);
            int roiWidth = slotRight - slotLeft;
            int roiHeight = trayBottom - trayTop;
            if (roiWidth < 15 || roiHeight < 15) continue;

            boolean[][] mask = new boolean[roiHeight][roiWidth];
            int[] colCounts = new int[roiWidth];
            int[] rowCounts = new int[roiHeight];
            for (int y = 0; y < roiHeight; y++) {
                for (int x = 0; x < roiWidth; x++) {
                    int color = bitmap.getPixel(slotLeft + x, trayTop + y);
                    boolean brightBlock = VisionThresholds.isTrayBlockPixel(color);
                    mask[y][x] = brightBlock;
                    if (brightBlock) {
                        colCounts[x]++;
                        rowCounts[y]++;
                    }
                }
            }

            int xThreshold = Math.max(3, Math.round(roiHeight * 0.006f));
            int yThreshold = Math.max(3, Math.round(roiWidth * 0.018f));
            List<Run> xRuns = filterRuns(makeRuns(colCounts, xThreshold, 0), grid.cell);
            List<Run> yRuns = filterRuns(makeRuns(rowCounts, yThreshold, 0), grid.cell);
            if (xRuns.isEmpty() || yRuns.isEmpty()) continue;

            ArrayList<Run> keptX = new ArrayList<>();
            ArrayList<Run> keptY = new ArrayList<>();
            for (Run run : xRuns) keptX.add(run);
            for (Run run : yRuns) keptY.add(run);
            keptX.sort(Comparator.comparingInt(a -> a.start));
            keptY.sort(Comparator.comparingInt(a -> a.start));

            boolean[][] shapeGrid = new boolean[keptY.size()][keptX.size()];
            int tileCount = 0;
            for (int r = 0; r < keptY.size(); r++) {
                Run yr = keptY.get(r);
                for (int c = 0; c < keptX.size(); c++) {
                    Run xr = keptX.get(c);
                    int bright = 0;
                    int area = xr.size() * yr.size();
                    for (int y = yr.start; y <= yr.end; y++) {
                        for (int x = xr.start; x <= xr.end; x++) {
                            if (mask[y][x]) bright++;
                        }
                    }
                    float fillRatio = area == 0 ? 0f : bright / (float) area;
                    if (fillRatio >= 0.20f) {
                        shapeGrid[r][c] = true;
                        tileCount++;
                    }
                }
            }
            if (tileCount == 0 || tileCount > 25) continue;

            int minRow = keptY.size();
            int minCol = keptX.size();
            for (int r = 0; r < shapeGrid.length; r++) {
                for (int c = 0; c < shapeGrid[r].length; c++) {
                    if (shapeGrid[r][c]) {
                        minRow = Math.min(minRow, r);
                        minCol = Math.min(minCol, c);
                    }
                }
            }
            ArrayList<BlastSolver.Cell> cells = new ArrayList<>();
            for (int r = 0; r < shapeGrid.length; r++) {
                for (int c = 0; c < shapeGrid[r].length; c++) {
                    if (shapeGrid[r][c]) cells.add(new BlastSolver.Cell(r - minRow, c - minCol));
                }
            }
            if (cells.isEmpty()) continue;

            // The top-left corner of an L/zig-zag bounding box can be empty.
            // Pick an actually occupied cell as the drag anchor and preserve its shape offset.
            int anchorGridRow = -1;
            int anchorGridCol = -1;
            for (int r = 0; r < shapeGrid.length; r++) {
                for (int c = 0; c < shapeGrid[r].length; c++) {
                    if (shapeGrid[r][c] && (anchorGridRow < 0 || r < anchorGridRow
                            || (r == anchorGridRow && c < anchorGridCol))) {
                        anchorGridRow = r;
                        anchorGridCol = c;
                    }
                }
            }
            if (anchorGridRow < 0 || anchorGridCol < 0) continue;
            Run anchorX = keptX.get(anchorGridCol);
            Run anchorY = keptY.get(anchorGridRow);
            float sourceX = slotLeft + anchorX.center();
            float sourceY = trayTop + anchorY.center();
            if (!Float.isFinite(sourceX) || !Float.isFinite(sourceY)
                    || sourceX < 0f || sourceX >= width || sourceY < 0f || sourceY >= height) continue;
            BlastSolver.Piece piece = new BlastSolver.Piece(slot, cells, sourceX, sourceY,
                    anchorGridRow - minRow, anchorGridCol - minCol);
            if (piece.isValid()) result.add(piece);
        }
        return result;
    }

    private List<Run> makeRuns(int[] counts, int threshold, int maxGap) {
        ArrayList<Run> runs = new ArrayList<>();
        int start = -1;
        int lastActive = -1;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] >= threshold) {
                if (start < 0) start = i;
                lastActive = i;
            } else if (start >= 0 && i - lastActive > maxGap) {
                runs.add(new Run(start, lastActive));
                start = -1;
                lastActive = -1;
            }
        }
        if (start >= 0) runs.add(new Run(start, lastActive));
        return runs;
    }

    private List<Run> filterRuns(List<Run> runs, float boardCell) {
        ArrayList<Run> result = new ArrayList<>();
        // Tray blocks are normally about 0.4 of a board-cell in this portrait layout.
        // A pair/triple of touching previews can form one projection run; estimate how
        // many tiles it contains using both the expected tile span and the small gutter.
        float min = boardCell * 0.20f;
        float maxSingle = boardCell * 0.62f;
        float expectedTile = boardCell * 0.40f;
        int expectedGap = Math.max(1, Math.round(boardCell * 0.045f));
        for (Run run : runs) {
            int size = run.size();
            if (size < min) continue;
            if (size <= maxSingle) {
                result.add(run);
                continue;
            }

            int segments = Math.round((size + expectedGap) / (expectedTile + expectedGap));
            if (segments < 2 || segments > 5) continue;
            int distributable = size - (segments - 1) * expectedGap;
            if (distributable <= 0) continue;
            int baseSize = distributable / segments;
            int remainder = distributable % segments;
            float segmentSpan = distributable / (float) segments;
            if (segmentSpan < min || segmentSpan > maxSingle) continue;

            int cursor = run.start;
            for (int i = 0; i < segments; i++) {
                int segmentSize = baseSize + (i < remainder ? 1 : 0);
                result.add(new Run(cursor, cursor + segmentSize - 1));
                cursor += segmentSize + expectedGap;
            }
        }
        return result;
    }

    private float brightness(Bitmap bitmap, float x, float y) {
        int px = clampInt(Math.round(x), 0, bitmap.getWidth() - 1);
        int py = clampInt(Math.round(y), 0, bitmap.getHeight() - 1);
        int color = bitmap.getPixel(px, py);
        int max = Math.max(android.graphics.Color.red(color),
                Math.max(android.graphics.Color.green(color), android.graphics.Color.blue(color)));
        return max / 255f;
    }

    private float[] hsv(int color) {
        int red = android.graphics.Color.red(color);
        int green = android.graphics.Color.green(color);
        int blue = android.graphics.Color.blue(color);
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        float value = max / 255f;
        float saturation = max == 0 ? 0f : (max - min) / (float) max;
        return new float[]{saturation, value};
    }

    private String fingerprint(boolean[][] board, List<BlastSolver.Piece> pieces) {
        StringBuilder builder = new StringBuilder(160);
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) builder.append(board[row][col] ? '1' : '0');
        }
        builder.append('|');
        for (BlastSolver.Piece piece : pieces) {
            builder.append(piece.trayIndex).append(':').append(piece.anchorRow).append(',')
                    .append(piece.anchorCol).append(':');
            for (BlastSolver.Cell cell : piece.cells) builder.append(cell.row).append(',').append(cell.col).append(';');
            builder.append('|');
        }
        return builder.toString();
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
