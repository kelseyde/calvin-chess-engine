package com.kelseyde.calvin.movegen.drawcalculator;

import com.kelseyde.calvin.board.Board;
import com.kelseyde.calvin.search.Score;
import com.kelseyde.calvin.utils.TestUtils;
import com.kelseyde.calvin.utils.notation.FEN;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class DrawByRepetitionTest {

    @Test
    public void testSimpleDrawByRepetition() {

        Board board = FEN.startpos().toBoard();
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        Assertions.assertTrue(Score.isThreefoldRepetition(board));

    }

    @Test
    public void testNotRepetitionIfCastlingRightsAreDifferent() {

        Board board = FEN.startpos().toBoard();
        board.makeMove(TestUtils.getLegalMove(board, "e2", "e4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e7", "e5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e7"), null);

        // king can castle, moves instead
        board.makeMove(TestUtils.getLegalMove(board, "e1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e8"), null);
        Assertions.assertFalse(Score.isDraw(board));

        // position of pieces repeated twice, but now no castling rights
        board.makeMove(TestUtils.getLegalMove(board, "e1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        // position of pieces repeated thrice, but on the first occurrence castling rights were different
        Assertions.assertFalse(Score.isThreefoldRepetition(board));


    }

    @Test
    public void testRepetitionDependingOnCastlingRights() {

        Board board = FEN.startpos().toBoard();
        board.makeMove(TestUtils.getLegalMove(board, "e2", "e4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e7", "e5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e7"), null);

        // king can castle, moves instead
        board.makeMove(TestUtils.getLegalMove(board, "e1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e8"), null);
        Assertions.assertFalse(Score.isDraw(board));

        // position of pieces repeated twice, but different castling rights
        board.makeMove(TestUtils.getLegalMove(board, "e1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        // position of pieces repeated thrice, castling rights repeated 2 times
        board.makeMove(TestUtils.getLegalMove(board, "e1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "e8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        // position of pieces repeated four times, three times with same castling rights
        Assertions.assertTrue(Score.isThreefoldRepetition(board));


    }

    @Test
    public void testNotRepetitionIfEnPassantRightsAreDifferent() {

        Board board = FEN.startpos().toBoard();
        board.makeMove(TestUtils.getLegalMove(board, "e2", "e4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e7", "e6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e4", "e5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d7", "d5"), null);
        // white can en passant on d6
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);
        Assertions.assertFalse(Score.isDraw(board));

        // position of pieces repeated twice, but en passant rights different
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        // position of pieces repeated thrice, but en passant rights different
        Assertions.assertFalse(Score.isThreefoldRepetition(board));


    }

    @Test
    public void testRepetitionDependingOnEnPassantRights() {

        Board board = FEN.startpos().toBoard();
        board.makeMove(TestUtils.getLegalMove(board, "e2", "e4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e7", "e6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e4", "e5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d7", "d5"), null);

        // white can en passant on d6
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        // position of pieces repeated twice, but en passant rights different
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);
        Assertions.assertFalse(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "f6"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "f3", "g1"), null);
        // position of pieces repeated thrice, but en passant rights different
        board.makeMove(TestUtils.getLegalMove(board, "f6", "g8"), null);
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f3"), null);
        Assertions.assertTrue(Score.isThreefoldRepetition(board));


    }

}
