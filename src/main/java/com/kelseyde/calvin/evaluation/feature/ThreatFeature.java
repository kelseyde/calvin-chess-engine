package com.kelseyde.calvin.evaluation.feature;

import com.kelseyde.calvin.board.Bits;
import com.kelseyde.calvin.board.Bits.Rank;
import com.kelseyde.calvin.board.Bits.Square;
import com.kelseyde.calvin.board.Piece;
import com.kelseyde.calvin.evaluation.NNUE;
import com.kelseyde.calvin.evaluation.Network;
import com.kelseyde.calvin.movegen.Attacks;

/**
 * This code computes the index of a given threat in the threat inputs accumulator. This implementation
 * is directly copied from my other engine Hobbes, which in turn was heavily inspired by other engines,
 * specifically Viridithas, Reckless, & Stormphrax. My only real contribution is comments to aid my own
 * understanding.
 * </b>
 * The total number of threat features encoded in the network is 59808.
 * </b>
 * Why 59808? Naively, the total possible space of threat features is side * piece * square * side
 * * piece * square = 2 * 6 * 64 * 2 * 6 * 64 = 589824 inputs. However, encoding the entire space
 * would be prohibitively slow. Fortunately for us, many of these encodings are redundant, for
 * reasons explained below. After deduplicating the redundant inputs, we arrive at a total of 59808.
 */
public class ThreatFeature {

    private static final int FROM_SHIFT = 8;
    private static final int VICTIM_SHIFT = 16;
    private static final int TO_SHIFT = 24;
    private static final int ADD_SHIFT = 31;

    // Threat index value that indicates the threat is excluded and should be skipped
    public static final int EXCLUDED_VALUE = -1;

    private static final int[][] PIECE_TARGET_MAP = {
            {-1, 0, -1,  1, -1, -1}, // pawn    -> N R
            { 0, 1,  2,  3,  4, -1}, // knight  -> P N B R Q
            { 0, 1,  2,  3, -1, -1}, // bishop  -> P N B R
            { 0, 1,  2,  3, -1, -1}, // rook    -> P N B R
            { 0, 1,  2,  3,  4, -1}, // queen   -> P N B R Q
            {-1, -1, -1, -1, -1, -1} // king    -> nothing
    };

    private static final int[] PIECE_TARGET_COUNT = {4, 10, 8, 8, 10, 0};
    private static final int[][][] PAIR_BASE = initPairBase();
    private static final int[][] FROM_OFFSET = initFromOffset();
    private static final int[][][] VICTIM_ORDINAL = initVictimOrdinal();

    private static int[][][] initPairBase() {
        int[][][] table = new int[Piece.COLOURED_COUNT][Piece.COLOURED_COUNT][2];
        int blockBase = 0;
        for (int colouredAttacker = 0; colouredAttacker < Piece.COLOURED_COUNT; colouredAttacker++) {
            Piece piece = Piece.fromColouredIndex(colouredAttacker);
            int targetCount = PIECE_TARGET_COUNT[piece.index()];

            int attacksCount = 0;
            for (int sq = 0; sq < Square.COUNT; sq++) {
                if (isValidPiecePlacement(piece, sq)) {
                    boolean white = Piece.isColouredPieceWhite(colouredAttacker);
                    long attacks = Attacks.attacks(sq, piece, Square.NONE, white);
                    attacksCount += Bits.count(attacks);
                }
            }

            for (int colouredVictim = 0; colouredVictim < Piece.COLOURED_COUNT; colouredVictim++) {
                int victimType = colouredVictim % Piece.COUNT;
                int target = PIECE_TARGET_MAP[piece.index()][victimType];
                boolean white = Piece.isColouredPieceWhite(colouredVictim);
                int colourBase = white ? 0 : targetCount / 2;
                int base = blockBase + (colourBase + target) * attacksCount;
                boolean excluded = target == EXCLUDED_VALUE;
                boolean forwardExcluded = excluded || piece.index() == victimType;

                table[colouredAttacker][colouredVictim][0] = excluded ? EXCLUDED_VALUE : base;
                table[colouredAttacker][colouredVictim][1] = forwardExcluded ? EXCLUDED_VALUE : base;
            }
            blockBase += targetCount * attacksCount;
        }
        return table;
    }

    private static int[][] initFromOffset() {
        int[][] table = new int[Piece.COLOURED_COUNT][Square.COUNT];
        for (int attacker = 0; attacker < Piece.COLOURED_COUNT; attacker++) {
            int offset = 0;
            for (int from = 0; from < Square.COUNT; from++) {
                table[attacker][from] = offset;
                Piece piece = Piece.fromColouredIndex(attacker);
                if (isValidPiecePlacement(piece, from)) {
                    boolean white = Piece.isColouredPieceWhite(attacker);
                    long attacks = Attacks.attacks(from, piece, Square.NONE, white);
                    offset += Bits.count(attacks);
                }
            }
        }
        return table;
    }

    private static int[][][] initVictimOrdinal() {
        int[][][] table = new int[Piece.COLOURED_COUNT][Square.COUNT][Square.COUNT];

        for (int attacker = 0; attacker < Piece.COLOURED_COUNT; attacker++) {
            for (int from = 0; from < Square.COUNT; from++) {
                Piece piece = Piece.fromColouredIndex(attacker);
                long attacks = isValidPiecePlacement(piece, from)
                        ? Attacks.attacks(from, piece, Square.NONE, Piece.isColouredPieceWhite(attacker))
                        : Square.NONE;
                for (int to = 0; to < Square.COUNT; to++) {
                    long squaresBelow = Bits.of(to) - 1;
                    table[attacker][from][to] = Bits.count(attacks & squaresBelow);
                }
            }
        }
        return table;
    }

    private static boolean isValidPiecePlacement(Piece piece, int sq) {
        int rank = Rank.of(sq);
        return !(piece == Piece.PAWN && (rank == 0 || rank == 7));
    }

    public static int create(Piece attacker,
                             boolean isWhiteAttacker,
                             int from,
                             Piece victimPiece,
                             boolean isWhiteVictim,
                             int to,
                             boolean add) {
        return colouredIndex(attacker, isWhiteAttacker)
                | (from << FROM_SHIFT)
                | (colouredIndex(victimPiece, isWhiteVictim) << VICTIM_SHIFT)
                | (to << TO_SHIFT)
                | (add ? 1 : 0) << ADD_SHIFT;
    }

    /**
     * Compute the index of the given threat, or -1 if the threat is excluded.
     */
    public static int getIndex(int feature, boolean whitePerspective, int kingSquare) {
        int attacker = getColouredAttacker(feature);
        int victim = getColouredVictim(feature);
        int from = getFrom(feature);
        int to = getTo(feature);
        if (!whitePerspective) {
            attacker = flipColour(attacker);
            victim = flipColour(victim);
            from = Square.flipRank(from);
            to = Square.flipRank(to);
        }
        if (NNUE.shouldMirror(kingSquare)) {
            from = Square.flipFile(from);
            to = Square.flipFile(to);
        }
        int forward = from < to ? 1 : 0;
        int base = PAIR_BASE[attacker][victim][forward];
        if (base == EXCLUDED_VALUE) {
            return EXCLUDED_VALUE;
        }
        int fromOffset = FROM_OFFSET[attacker][from];
        int victimOrdinal = VICTIM_ORDINAL[attacker][from][to];;
        return Network.L0_PAWN_PAIR_FEATURES + base + fromOffset + victimOrdinal;
    }

    public static boolean isAdd(int feature) {
        return (feature >>> ADD_SHIFT) == 1;
    }

    private static int getColouredAttacker(int feature) {
        return feature & 0xFF;
    }

    private static int getFrom(int feature) {
        return (feature >> FROM_SHIFT) & 0xFF;
    }

    private static int getColouredVictim(int feature) {
        return (feature >> VICTIM_SHIFT) & 0xFF;
    }

    private static int getTo(int feature) {
        return (feature >> TO_SHIFT) & 0x7F;
    }

    private static int colouredIndex(Piece piece, boolean white) {
        return piece.index() + (white ? 0 : Piece.COUNT);
    }

    private static int flipColour(int colouredPiece) {
        return Piece.isColouredPieceWhite(colouredPiece)
                ? colouredPiece + Piece.COUNT
                : colouredPiece - Piece.COUNT;
    }

}
