package com.kelseyde.calvin.evaluation.accumulator;

import com.kelseyde.calvin.board.Board;
import com.kelseyde.calvin.board.BoardObserver;
import com.kelseyde.calvin.board.Piece;
import com.kelseyde.calvin.evaluation.feature.PieceSquareFeature;

public class CombinedAccumulator implements BoardObserver {

    public PieceSquareAccumulator psq;
    public ThreatAccumulator threat;

    public CombinedAccumulator() {
        this.psq = new PieceSquareAccumulator();
        this.threat = new ThreatAccumulator();
    }

    @Override
    public void onPieceCreate(Board board, Piece piece, boolean white, int sq) {
        psq.update.pushAdd(new PieceSquareFeature(piece, sq, white));
        threat.pushPieceCreate(board, piece, white, sq);
    }

    @Override
    public void onPieceDestroy(Board board, Piece piece, boolean white, int sq) {
        psq.update.pushSub(new PieceSquareFeature(piece, sq, white));
        threat.pushPieceDestroy(board, piece, white, sq);
    }

    @Override
    public void onPieceTeleport(Board board, Piece piece, boolean white, int from, int to) {
        psq.update.pushSub(new PieceSquareFeature(piece, from, white));
        psq.update.pushAdd(new PieceSquareFeature(piece, to, white));
        threat.pushPieceTeleport(board, piece, white, from, to);
    }

    @Override
    public void onPieceTransform(Board board, Piece oldPiece, boolean oldSide, Piece newPiece, boolean newSide, int sq) {
        psq.update.pushSub(new PieceSquareFeature(oldPiece, sq, oldSide));
        psq.update.pushAdd(new PieceSquareFeature(newPiece, sq, newSide));
        threat.pushPieceTransform(board, oldPiece, oldSide, newPiece, newSide, sq);
    }

}
