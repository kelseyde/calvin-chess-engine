package com.kelseyde.calvin.board;

/**
 * Observer trait that reacts to changes to the {@link Board} during makemove. Used to update the accumulator on the fly.
 */
public interface BoardObserver {

    void onPieceCreate(Board board, Piece piece, boolean white, int sq);

    void onPieceDestroy(Board board, Piece piece, boolean white, int sq);

    void onPieceTeleport(Board board, Piece piece, boolean white, int from, int to);

    void onPieceTransform(Board board, Piece oldPiece, boolean oldSide, Piece newPiece, boolean newSide, int sq);

}
