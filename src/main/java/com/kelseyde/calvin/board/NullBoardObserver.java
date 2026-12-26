package com.kelseyde.calvin.board;

/**
 * Implementation of {@link BoardObserver} that does nothing. Used when calling makeMove outside of search when there
 * is no accumulator to update.
 */
public class NullBoardObserver implements BoardObserver {

    public static final NullBoardObserver SINGLETON = new NullBoardObserver();

    @Override
    public void onPieceCreate(Board board, Piece piece, boolean white, int sq) {
        // do nothing
    }

    @Override
    public void onPieceDestroy(Board board, Piece piece, boolean white, int sq) {
        // do nothing
    }

    @Override
    public void onPieceTeleport(Board board, Piece piece, boolean white, int from, int to) {
        // do nothing
    }

    @Override
    public void onPieceTransform(Board board, Piece oldPiece, boolean oldSide, Piece newPiece, boolean newSide, int sq) {
        // do nothing
    }

}
