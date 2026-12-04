package com.irham.blastbot;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public final class OverlayHighlightView extends View {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    public OverlayHighlightView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        stroke.setColor(0xFF72FFD1);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2.5f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!BotController.running || !BotController.recommendationMode) return;
        BoardScanner.ScanResult scan = BotController.latestScan;
        BlastSolver.Plan plan = BotController.latestPlan;
        if (scan == null || plan == null || !plan.hasMove()) return;

        BlastSolver.Move move = plan.moves.get(0);
        float cellWidth = scan.cellSize * BotController.scaleX;
        float cellHeight = scan.cellSize * BotController.scaleY;
        for (BlastSolver.Cell part : move.piece.cells) {
            float left = (scan.boardBounds.left + (move.col + part.col) * scan.cellSize
                    - BotController.analysisOffsetX) * BotController.scaleX + 2f;
            float top = (scan.boardBounds.top + (move.row + part.row) * scan.cellSize
                    - BotController.analysisOffsetY) * BotController.scaleY + 2f;
            RectF rect = new RectF(left, top,
                    left + Math.max(1f, cellWidth - 4f),
                    top + Math.max(1f, cellHeight - 4f));
            // Outline only: a translucent fill would contaminate the next screenshot scan.
            canvas.drawRoundRect(rect, 5f, 5f, stroke);
        }
    }
}
