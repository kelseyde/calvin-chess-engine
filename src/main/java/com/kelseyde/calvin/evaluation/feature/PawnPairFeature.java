package com.kelseyde.calvin.evaluation.feature;

import com.kelseyde.calvin.board.Bits.File;
import com.kelseyde.calvin.board.Bits.Square;
import com.kelseyde.calvin.evaluation.NNUE;

/**
 * Pawn pair inputs describe unordered pairs of pawns, of either colour, standing on the same or
 * adjacent files. They are a strict superset of 'pawn-attacks-pawn' inputs, since pawn attacks are
 * diagonal and therefore on adjacent files.
 * </b>
 * Each pawn is given a distinct identity based in its colour (perspective relative), and the
 * square it occupies. Since pawns can only occupy ranks 2-7, there are 48 sqaures x 2 colours, so
 * 96 identities in total. 96 * 95 gives 9120 ordered pairs, but we divide by 2 to get unordered
 * pairs, resulting in 4560 features.
 * </b>
 * This implementation is directly copied from my Rust chess engine Hobbes. Credit goes to chef, Pawnocchio and Torch 
 * author, for inventing this technique, upon whose implementation Calvin and Hobbes' are heavily based.
 */
public class PawnPairFeature {

    private static final int PAWN_SQUARES = 48;
    private static final int FIRST_PAWN_SQ = 8;
    private static final int PAWN_IDS = 2 * PAWN_SQUARES;
    public static final long[] PP_BANDS = initPawnPairBands();

    private static final int PP_IDX_SQ_B_SHIFT = 8;
    private static final int PP_IDX_SIDE_A_SHIFT = 16;
    private static final int PP_IDX_SIDE_B_SHIFT = 17;
    private static final int PP_IDX_ADD_SHIFT = 18;

    private static long[] initPawnPairBands() {
        long[] table = new long[64];
        int sq = FIRST_PAWN_SQ;
        while (sq < FIRST_PAWN_SQ + PAWN_SQUARES) {
            int file = File.of(sq);
            long fileMask = File.toBitboard(file);
            // Include the left adjacent file, if it exists
            if (file > 0) {
                fileMask |= File.toBitboard(file - 1);
            }
            // Include the right adjacent file, if it exists
            if (file < 7) {
                fileMask |= File.toBitboard(file + 1);
            }
            table[sq] = fileMask;
            sq++;
        }
        return table;
    }

    public static int pawnId(int sq, boolean whitePawn, boolean whitePerspective, boolean mirror) {
        if (!whitePerspective) {
            sq = Square.flipRank(sq);
        }
        if (mirror) {
            sq = Square.flipFile(sq);
        }
        // Friendly pawns occupy 0..48, enemy pawns occupy 48..96
        int enemyOffset = (whitePawn == whitePerspective) ? 0 : PAWN_SQUARES;
        return enemyOffset + (sq - FIRST_PAWN_SQ);
    }

    public static int pawnPairIndex(int id1, int id2) {
        int hi = Math.max(id1, id2);
        int lo = Math.min(id1, id2);
        return hi * (hi - 1) / 2 + lo;
    }

    public static int create(int sq1, boolean whiteSide1, int sq2, boolean whiteSide2, boolean add) {
        return sq1
                | (sq2 << PP_IDX_SQ_B_SHIFT)
                | (whiteSide1 ? 1 : 0) << PP_IDX_SIDE_A_SHIFT
                | (whiteSide2 ? 1 : 0) << PP_IDX_SIDE_B_SHIFT
                | (add ? 1 : 0) << PP_IDX_ADD_SHIFT;
    }

    public static int getIndex(int feature, boolean whitePerspective, int kingSquare) {
        boolean mirror = NNUE.shouldMirror(kingSquare);
        int square1 = getSquare1(feature);
        int square2 = getSquare2(feature);
        boolean whiteSide1 = isWhiteSide1(feature);
        boolean whiteSide2 = isWhiteSide2(feature);
        int id1 = pawnId(square1, whiteSide1, whitePerspective, mirror);
        int id2 = pawnId(square2, whiteSide2, whitePerspective, mirror);
        return pawnPairIndex(id1, id2);
    }

    public static boolean isAdd(int feature) {
        return decodeBool(feature >> PP_IDX_ADD_SHIFT);
    }

    private static int getSquare1(int feature) {
        return (byte) feature;
    }

    private static int getSquare2(int feature) {
        return (feature >> PP_IDX_SQ_B_SHIFT) & 0xFF;
    }

    private static boolean isWhiteSide1(int feature) {
        return decodeBool(feature >> PP_IDX_SIDE_A_SHIFT);
    }

    private static boolean isWhiteSide2(int feature) {
        return decodeBool(feature >> PP_IDX_SIDE_B_SHIFT);
    }

    private static boolean decodeBool(int bits) {
        return (bits & 1) == 1;
    }

}
