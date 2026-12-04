package com.irham.blastbot;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class BlastSolverTest {
    @Test
    public void solverPlacesAllThreeNonOverlappingPiecesOnEmptyBoard() {
        boolean[][] board = new boolean[8][8];
        BlastSolver.Piece p1 = piece(0, new int[][]{{0, 0}});
        BlastSolver.Piece p2 = piece(1, new int[][]{{0, 0}, {0, 1}});
        BlastSolver.Piece p3 = piece(2, new int[][]{{0, 0}, {1, 0}});

        BlastSolver.Plan plan = BlastSolver.solve(board, Arrays.asList(p1, p2, p3));

        assertNotNull(plan);
        assertEquals(3, plan.placedPieces);
        assertEquals(3, plan.moves.size());
        boolean[][] result = new boolean[8][8];
        for (BlastSolver.Move move : plan.moves) {
            assertTrue(BlastSolver.canPlace(result, move.piece, move.row, move.col));
            for (BlastSolver.Cell cell : move.piece.cells) {
                result[move.row + cell.row][move.col + cell.col] = true;
            }
        }
    }

    @Test
    public void canPlaceRejectsOutOfBoundsAndOverlap() {
        boolean[][] board = new boolean[8][8];
        board[7][7] = true;
        BlastSolver.Piece domino = piece(0, new int[][]{{0, 0}, {0, 1}});
        assertFalse(BlastSolver.canPlace(board, domino, 7, 7));
        assertFalse(BlastSolver.canPlace(board, domino, 0, 7));
        assertTrue(BlastSolver.canPlace(board, domino, 0, 0));
    }

    @Test
    public void completeRowsAndColumnsClearTogether() {
        boolean[][] board = new boolean[8][8];
        Arrays.fill(board[0], true);
        for (int row = 0; row < 8; row++) board[row][0] = true;

        int cleared = BlastSolver.clearCompleteLines(board);

        assertEquals(2, cleared);
        for (int col = 0; col < 8; col++) assertFalse(board[0][col]);
        for (int row = 0; row < 8; row++) assertFalse(board[row][0]);
    }

    @Test
    public void emptyPieceListReturnsNoMove() {
        BlastSolver.Plan plan = BlastSolver.solve(new boolean[8][8], Collections.emptyList());
        assertNotNull(plan);
        assertFalse(plan.hasMove());
    }



    @Test
    public void defaultDragAnchorAlwaysUsesAnOccupiedCell() {
        BlastSolver.Piece cornerGap = piece(0, new int[][]{{0, 1}, {1, 0}});
        assertEquals(0, cornerGap.anchorRow);
        assertEquals(1, cornerGap.anchorCol);
        assertTrue(cornerGap.isValid());
    }

    @Test
    public void solverRejectsDuplicateTrayIndexes() {
        boolean[][] board = new boolean[8][8];
        BlastSolver.Piece first = piece(0, new int[][]{{0, 0}});
        BlastSolver.Piece duplicateTray = piece(0, new int[][]{{0, 0}, {0, 1}});
        BlastSolver.Plan plan = BlastSolver.solve(board, Arrays.asList(first, duplicateTray));
        assertFalse(plan.hasMove());
    }

    @Test
    public void solverRejectsDuplicateCellsInsidePiece() {
        boolean[][] board = new boolean[8][8];
        BlastSolver.Piece invalid = piece(0, new int[][]{{0, 0}, {0, 0}});
        BlastSolver.Plan plan = BlastSolver.solve(board, Collections.singletonList(invalid));
        assertFalse(plan.hasMove());
    }

    @Test
    public void solverRejectsInvalidTrayIndexAndNonFiniteSource() {
        boolean[][] board = new boolean[8][8];
        BlastSolver.Piece badIndex = new BlastSolver.Piece(3,
                Collections.singletonList(new BlastSolver.Cell(0, 0)), 20, 30);
        BlastSolver.Piece badSource = new BlastSolver.Piece(0,
                Collections.singletonList(new BlastSolver.Cell(0, 0)), Float.NaN, 30);
        assertFalse(BlastSolver.solve(board, Collections.singletonList(badIndex)).hasMove());
        assertFalse(BlastSolver.solve(board, Collections.singletonList(badSource)).hasMove());
    }

    private BlastSolver.Piece piece(int tray, int[][] points) {
        java.util.ArrayList<BlastSolver.Cell> cells = new java.util.ArrayList<>();
        for (int[] point : points) cells.add(new BlastSolver.Cell(point[0], point[1]));
        return new BlastSolver.Piece(tray, cells, 20, 30);
    }
}
