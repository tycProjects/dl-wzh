package com.irham.blastbot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

/** Pure-Java 8x8 Block Blast placement solver. Shapes are never rotated. */
public final class BlastSolver {
    public static final int SIZE = 8;
    private static final long[] ROW_MASKS = new long[SIZE];
    private static final long[] COL_MASKS = new long[SIZE];

    static {
        for (int row = 0; row < SIZE; row++) {
            ROW_MASKS[row] = 0xFFL << (row * SIZE);
        }
        for (int col = 0; col < SIZE; col++) {
            long mask = 0L;
            for (int row = 0; row < SIZE; row++) mask |= 1L << (row * SIZE + col);
            COL_MASKS[col] = mask;
        }
    }

    private BlastSolver() { }

    public static final class Cell {
        public final int row;
        public final int col;

        public Cell(int row, int col) {
            this.row = row;
            this.col = col;
        }
    }

    public static final class Piece {
        public final int trayIndex;
        public final List<Cell> cells;
        public final float sourceX;
        public final float sourceY;
        /** Occupied-cell offset used as the drag anchor inside the piece shape. */
        public final int anchorRow;
        public final int anchorCol;

        public Piece(int trayIndex, List<Cell> cells, float sourceX, float sourceY) {
            this(trayIndex, cells, sourceX, sourceY,
                    defaultAnchorRow(cells), defaultAnchorCol(cells));
        }

        public Piece(int trayIndex, List<Cell> cells, float sourceX, float sourceY,
                     int anchorRow, int anchorCol) {
            this.trayIndex = trayIndex;
            List<Cell> safeCells = cells == null ? Collections.emptyList() : new ArrayList<>(cells);
            this.cells = Collections.unmodifiableList(safeCells);
            this.sourceX = sourceX;
            this.sourceY = sourceY;
            this.anchorRow = anchorRow;
            this.anchorCol = anchorCol;
        }

        private static int defaultAnchorRow(List<Cell> cells) {
            Cell anchor = firstOccupiedCell(cells);
            return anchor == null ? -1 : anchor.row;
        }

        private static int defaultAnchorCol(List<Cell> cells) {
            Cell anchor = firstOccupiedCell(cells);
            return anchor == null ? -1 : anchor.col;
        }

        private static Cell firstOccupiedCell(List<Cell> cells) {
            if (cells == null) return null;
            Cell best = null;
            for (Cell cell : cells) {
                if (cell == null) continue;
                if (best == null || cell.row < best.row
                        || (cell.row == best.row && cell.col < best.col)) best = cell;
            }
            return best;
        }

        public boolean isValid() {
            if (trayIndex < 0 || trayIndex > 2 || cells.isEmpty() || cells.size() > 25
                    || !Float.isFinite(sourceX) || !Float.isFinite(sourceY)
                    || sourceX < 0f || sourceY < 0f
                    || anchorRow < 0 || anchorRow >= SIZE || anchorCol < 0 || anchorCol >= SIZE) return false;
            Set<Integer> uniqueCells = new HashSet<>();
            boolean anchorExists = false;
            for (Cell cell : cells) {
                if (cell == null || cell.row < 0 || cell.row >= SIZE
                        || cell.col < 0 || cell.col >= SIZE) return false;
                int key = cell.row * SIZE + cell.col;
                if (!uniqueCells.add(key)) return false;
                if (cell.row == anchorRow && cell.col == anchorCol) anchorExists = true;
            }
            return anchorExists;
        }
    }

    public static final class Move {
        public final int trayIndex;
        public final int row;
        public final int col;
        public final Piece piece;

        Move(int trayIndex, int row, int col, Piece piece) {
            this.trayIndex = trayIndex;
            this.row = row;
            this.col = col;
            this.piece = piece;
        }
    }

    public static final class Plan {
        public final List<Move> moves;
        public final int totalLinesCleared;
        public final int placedPieces;
        public final int score;

        Plan(List<Move> moves, int totalLinesCleared, int score) {
            this.moves = Collections.unmodifiableList(new ArrayList<>(moves));
            this.placedPieces = moves.size();
            this.totalLinesCleared = totalLinesCleared;
            this.score = score;
        }

        public boolean hasMove() { return !moves.isEmpty(); }
    }

    public static Plan solve(boolean[][] inputBoard, List<Piece> inputPieces) {
        if (!validBoard(inputBoard) || inputPieces == null || inputPieces.isEmpty()) {
            return new Plan(Collections.emptyList(), 0, Integer.MIN_VALUE);
        }

        boolean[][] board = copyBoard(inputBoard);
        ArrayList<Piece> pieces = new ArrayList<>();
        boolean[] seenTray = new boolean[3];
        for (Piece piece : inputPieces) {
            // A partially corrupted scan must not be turned into an executable move.
            if (piece == null || !piece.isValid() || seenTray[piece.trayIndex]) {
                return new Plan(Collections.emptyList(), 0, Integer.MIN_VALUE);
            }
            seenTray[piece.trayIndex] = true;
            pieces.add(piece);
        }
        if (pieces.isEmpty() || pieces.size() > 3) {
            return new Plan(Collections.emptyList(), 0, Integer.MIN_VALUE);
        }

        Search search = new Search(pieces);
        search.visit(toBitboard(board), 0, 0, new ArrayList<>(), 0);
        return search.best == null
                ? new Plan(Collections.emptyList(), 0, Integer.MIN_VALUE)
                : search.best;
    }

    private static final class StateKey {
        final long board;
        final int usedMask;
        final int placedMask;

        StateKey(long board, int usedMask, int placedMask) {
            this.board = board;
            this.usedMask = usedMask;
            this.placedMask = placedMask;
        }

        @Override public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof StateKey)) return false;
            StateKey that = (StateKey) other;
            return board == that.board && usedMask == that.usedMask && placedMask == that.placedMask;
        }

        @Override public int hashCode() {
            int hash = (int) (board ^ (board >>> 32));
            return (hash * 31 + usedMask) * 31 + placedMask;
        }
    }

    private static final class Search {
        final List<Piece> pieces;
        final long[][][] placementMasks;
        final String[] shapeSignatures;
        final Map<StateKey, Integer> bestLinesForState = new HashMap<>();
        Plan best;
        int bestPlaced = -1;
        int bestLines = -1;
        int bestScore = Integer.MIN_VALUE;

        Search(List<Piece> pieces) {
            this.pieces = pieces;
            this.placementMasks = new long[pieces.size()][SIZE][SIZE];
            this.shapeSignatures = new String[pieces.size()];
            for (int i = 0; i < pieces.size(); i++) {
                Piece piece = pieces.get(i);
                shapeSignatures[i] = shapeSignature(piece);
                int maxRow = maxRow(piece);
                int maxCol = maxCol(piece);
                for (int row = 0; row <= SIZE - 1 - maxRow; row++) {
                    for (int col = 0; col <= SIZE - 1 - maxCol; col++) {
                        long mask = 0L;
                        for (Cell cell : piece.cells) {
                            mask |= 1L << ((row + cell.row) * SIZE + col + cell.col);
                        }
                        placementMasks[i][row][col] = mask;
                    }
                }
            }
        }

        void visit(long board, int usedMask, int placedMask, ArrayList<Move> moves, int lines) {
            int quality = evaluateBoard(board);
            int score = moves.size() * 100000 + lines * 1000 - quality;
            if (moves.size() > bestPlaced
                    || (moves.size() == bestPlaced && lines > bestLines)
                    || (moves.size() == bestPlaced && lines == bestLines && score > bestScore)) {
                bestPlaced = moves.size();
                bestLines = lines;
                bestScore = score;
                best = new Plan(moves, lines, score);
            }

            if (moves.size() == pieces.size()) return;

            StateKey state = new StateKey(board, usedMask, placedMask);
            Integer previousLines = bestLinesForState.get(state);
            // At an identical board/remaining-piece state, fewer cleared lines can never win.
            if (previousLines != null && previousLines >= lines) return;
            bestLinesForState.put(state, lines);

            for (int i = 0; i < pieces.size(); i++) {
                int bit = 1 << i;
                if ((usedMask & bit) != 0 || hasEarlierUnusedEquivalent(i, usedMask)) continue;
                Piece piece = pieces.get(i);
                for (int row = 0; row < SIZE; row++) {
                    for (int col = 0; col < SIZE; col++) {
                        long placement = placementMasks[i][row][col];
                        if (placement == 0L || (board & placement) != 0L) continue;

                        long merged = board | placement;
                        long clearMask = 0L;
                        int cleared = 0;
                        for (int r = 0; r < SIZE; r++) {
                            if ((merged & ROW_MASKS[r]) == ROW_MASKS[r]) {
                                clearMask |= ROW_MASKS[r];
                                cleared++;
                            }
                        }
                        for (int c = 0; c < SIZE; c++) {
                            if ((merged & COL_MASKS[c]) == COL_MASKS[c]) {
                                clearMask |= COL_MASKS[c];
                                cleared++;
                            }
                        }
                        long nextBoard = merged & ~clearMask;
                        moves.add(new Move(piece.trayIndex, row, col, piece));
                        visit(nextBoard, usedMask | bit, placedMask | bit, moves, lines + cleared);
                        moves.remove(moves.size() - 1);
                    }
                }
            }

            // Skipping only the first unused member of an identical-shape group removes symmetric branches.
            for (int i = 0; i < pieces.size(); i++) {
                int bit = 1 << i;
                if ((usedMask & bit) != 0 || hasEarlierUnusedEquivalent(i, usedMask)) continue;
                visit(board, usedMask | bit, placedMask, moves, lines);
            }
        }

        private boolean hasEarlierUnusedEquivalent(int index, int usedMask) {
            for (int earlier = 0; earlier < index; earlier++) {
                if ((usedMask & (1 << earlier)) == 0
                        && shapeSignatures[earlier].equals(shapeSignatures[index])) return true;
            }
            return false;
        }

        private String shapeSignature(Piece piece) {
            int[] cells = new int[piece.cells.size()];
            for (int i = 0; i < piece.cells.size(); i++) {
                Cell cell = piece.cells.get(i);
                cells[i] = cell.row * SIZE + cell.col;
            }
            Arrays.sort(cells);
            StringBuilder signature = new StringBuilder();
            signature.append(piece.anchorRow).append(',').append(piece.anchorCol).append(':');
            for (int cell : cells) signature.append(cell).append(',');
            return signature.toString();
        }
    }

    private static int evaluateBoard(long board) {
        int holes = 0;
        int occupied = Long.bitCount(board);
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                int index = row * SIZE + col;
                if ((board & (1L << index)) != 0L) continue;
                int neighbours = 0;
                if (row > 0 && (board & (1L << (index - SIZE))) != 0L) neighbours++;
                if (row + 1 < SIZE && (board & (1L << (index + SIZE))) != 0L) neighbours++;
                if (col > 0 && (board & (1L << (index - 1))) != 0L) neighbours++;
                if (col + 1 < SIZE && (board & (1L << (index + 1))) != 0L) neighbours++;
                if (neighbours >= 3) holes += neighbours - 2;
            }
        }
        return holes * 5 + occupied / 8;
    }

    private static long toBitboard(boolean[][] board) {
        long bits = 0L;
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                if (board[row][col]) bits |= 1L << (row * SIZE + col);
            }
        }
        return bits;
    }

    public static boolean canPlace(boolean[][] board, Piece piece, int row, int col) {
        if (!validBoard(board) || piece == null || !piece.isValid()) return false;
        for (Cell cell : piece.cells) {
            int targetRow = row + cell.row;
            int targetCol = col + cell.col;
            if (targetRow < 0 || targetRow >= SIZE || targetCol < 0 || targetCol >= SIZE
                    || board[targetRow][targetCol]) return false;
        }
        return true;
    }

    /** Clears all completed rows and columns simultaneously, matching the game rule. */
    static int clearCompleteLines(boolean[][] board) {
        if (!validBoard(board)) return 0;
        boolean[] fullRows = new boolean[SIZE];
        boolean[] fullCols = new boolean[SIZE];
        int count = 0;

        for (int row = 0; row < SIZE; row++) {
            boolean full = true;
            for (int col = 0; col < SIZE; col++) full &= board[row][col];
            fullRows[row] = full;
            if (full) count++;
        }
        for (int col = 0; col < SIZE; col++) {
            boolean full = true;
            for (int row = 0; row < SIZE; row++) full &= board[row][col];
            fullCols[col] = full;
            if (full) count++;
        }

        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                if (fullRows[row] || fullCols[col]) board[row][col] = false;
            }
        }
        return count;
    }

    private static int maxRow(Piece piece) {
        int result = 0;
        for (Cell cell : piece.cells) result = Math.max(result, cell.row);
        return result;
    }

    private static int maxCol(Piece piece) {
        int result = 0;
        for (Cell cell : piece.cells) result = Math.max(result, cell.col);
        return result;
    }

    private static boolean validBoard(boolean[][] board) {
        if (board == null || board.length != SIZE) return false;
        for (boolean[] row : board) if (row == null || row.length != SIZE) return false;
        return true;
    }

    private static boolean[][] copyBoard(boolean[][] board) {
        boolean[][] copy = new boolean[SIZE][SIZE];
        for (int row = 0; row < SIZE; row++) copy[row] = Arrays.copyOf(board[row], SIZE);
        return copy;
    }
}
