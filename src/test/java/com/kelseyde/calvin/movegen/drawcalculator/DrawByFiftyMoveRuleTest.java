package com.kelseyde.calvin.movegen.drawcalculator;

import com.kelseyde.calvin.board.Board;
import com.kelseyde.calvin.search.Score;
import com.kelseyde.calvin.utils.TestUtils;
import com.kelseyde.calvin.utils.notation.FEN;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class DrawByFiftyMoveRuleTest {

    @Test
    public void testDrawByFiftyMovesSinceWhiteCapture() {

        String fen = "7K/8/8/3qn3/4n3/2N5/8/k7 w - - 0 1";
        Board board = FEN.parse(fen).toBoard();

        // black knight captures white queen
        board.makeMove(TestUtils.getLegalMove(board, "c3", "d5"), null);

        // kings walk about until 50 move rule reached
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);

        Assertions.assertFalse(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);

        // position now repeated once
        Assertions.assertTrue(Score.isDraw(board));

        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);

        // 50 move rule not yet reached
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);
        Assertions.assertFalse(Score.isFiftyMoveRule(board));

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        // 50 move rule reached
        Assertions.assertTrue(Score.isFiftyMoveRule(board));

    }

    @Test
    public void testDrawByFiftyMovesSinceWhitePawnMove() {

        String fen = "7K/8/8/4p3/8/8/4P3/k7 w - - 0 1";
        Board board = FEN.parse(fen).toBoard();

        // white pawn makes last possible pawn move
        board.makeMove(TestUtils.getLegalMove(board, "e2", "e4"), null);

        // kings walk about until 50 move rule reached
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "b8", "c8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "g1", "f1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "c8", "d8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "f1", "e1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "d8", "e8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "e1", "d1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "e8", "f8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "d1", "c1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "f8", "g8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "c1", "b1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "g8", "h8"), null);
        board.makeMove(TestUtils.getLegalMove(board, "b1", "a1"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h8", "h7"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a1", "a2"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h7", "h6"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a2", "a3"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h6", "h5"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a3", "a4"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h5", "h4"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a4", "a5"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h4", "h3"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a5", "a6"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h3", "h2"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a6", "a7"), null);

        board.makeMove(TestUtils.getLegalMove(board, "h2", "h1"), null);
        board.makeMove(TestUtils.getLegalMove(board, "a7", "a8"), null);

        // 50 move rule not yet reached
        board.makeMove(TestUtils.getLegalMove(board, "h1", "g1"), null);
        Assertions.assertFalse(Score.isFiftyMoveRule(board));

        board.makeMove(TestUtils.getLegalMove(board, "a8", "b8"), null);
        // 50 move rule reached
        Assertions.assertTrue(Score.isFiftyMoveRule(board));

    }

}
