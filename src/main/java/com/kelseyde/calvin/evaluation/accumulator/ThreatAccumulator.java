package com.kelseyde.calvin.evaluation.accumulator;

import com.kelseyde.calvin.board.Bits;
import com.kelseyde.calvin.board.Bits.Ray;
import com.kelseyde.calvin.board.Board;
import com.kelseyde.calvin.board.Colour;
import com.kelseyde.calvin.board.Piece;
import com.kelseyde.calvin.evaluation.NNUE;
import com.kelseyde.calvin.evaluation.Network;
import com.kelseyde.calvin.evaluation.feature.PawnPairFeature;
import com.kelseyde.calvin.evaluation.feature.ThreatFeature;
import com.kelseyde.calvin.movegen.Attacks;
import jdk.incubator.vector.ByteVector;
import jdk.incubator.vector.ShortVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorShape;
import jdk.incubator.vector.VectorSpecies;

import java.util.Arrays;

public class ThreatAccumulator {

    private static final VectorSpecies<Short> SHORT_SPECIES = ShortVector.SPECIES_PREFERRED;
    // Threat weights are bytes, so we load half a vector at a time and widen to shorts
    private static final VectorSpecies<Byte> WEIGHT_SPECIES =
            VectorSpecies.of(byte.class, VectorShape.forBitSize(SHORT_SPECIES.vectorBitSize() / 2));
    private static final int LOOP_LENGTH = SHORT_SPECIES.loopBound(Network.L1_SIZE);

    private static final int MAX_THREAT_FEATURES = 80;
    private static final int MAX_PAWN_PAIR_FEATURES = 64;
    private static final int MAX_FEATURES = MAX_THREAT_FEATURES + MAX_PAWN_PAIR_FEATURES;
    private static final int MAX_ACTIVE_INDICES = 4096;

    private final short[][] features;
    public int[] threatUpdates;
    public int[] pawnPairUpdates;
    public int threatCount;
    public int pawnPairCount;

    // Whether the update has already been applied to this accumulator
    public final boolean[] computed;
    // Whether the update contains a king move that changes bucket/crosses the central axis,
    // meaning a full refresh is required.
    public final boolean[] needsRefresh;

    private final int[] adds = new int[MAX_FEATURES];
    private final int[] subs = new int[MAX_FEATURES];

    public ThreatAccumulator() {
        this.features = new short[2][Network.L1_SIZE];
        this.threatUpdates = new int[MAX_THREAT_FEATURES];
        this.pawnPairUpdates = new int[MAX_PAWN_PAIR_FEATURES];
        this.needsRefresh = new boolean[2];
        this.computed = new boolean[2];
    }

    public short[] getFeatures(boolean whitePerspective) {
        return features[Colour.index(whitePerspective)];
    }

    public void refresh(Board board, boolean white) {
        int[] adds = new int[MAX_ACTIVE_INDICES];

        int count = 0;
        count = collectThreatIndices(board, white, adds, count);
        count = collectPawnPairIndices(board, white, adds, count);
        accumulate(null, getFeatures(white), adds, count, new int[0], 0);

        int colourIndex = Colour.index(white);
        this.computed[colourIndex] = true;
        this.needsRefresh[colourIndex] = false;
    }

    public void apply(ThreatAccumulator parent, int kingSquare, boolean whitePerspective) {
        int addCount = 0;
        int subCount = 0;

        for (int i = 0; i < threatCount; i++) {
            int feature = threatUpdates[i];
            int index = ThreatFeature.getIndex(feature, whitePerspective, kingSquare);
            if (index == ThreatFeature.EXCLUDED_VALUE) {
                continue;
            }
            boolean add = ThreatFeature.isAdd(feature);
            if (add) {
                adds[addCount++] = index;
            } else {
                subs[subCount++] = index;
            }
        }

        for (int i = 0; i < pawnPairCount; i++) {
            int feature = pawnPairUpdates[i];
            int index = PawnPairFeature.getIndex(feature, whitePerspective, kingSquare);
            boolean add = PawnPairFeature.isAdd(feature);
            if (add) {
                adds[addCount++] = index;
            } else {
                subs[subCount++] = index;
            }
        }

        short[] prevFeatures = parent.getFeatures(whitePerspective);
        short[] currFeatures = getFeatures(whitePerspective);
        accumulate(prevFeatures, currFeatures, adds, addCount, subs, subCount);
        this.computed[Colour.index(whitePerspective)] = true;
    }

    public void clearUpdates() {
        this.threatCount = 0;
        this.pawnPairCount = 0;
    }

    public void pushPieceCreate(Board board, Piece piece, boolean white, int sq) {
        long occupied = board.getOccupied();
        pushPiece(board, occupied, piece, white, sq, true);
        if (piece == Piece.PAWN) {
            long otherPawns = board.getPawns() & ~Bits.of(sq);
            pushPawnPairs(board, white, sq, otherPawns, true);
        }
    }

    public void pushPieceDestroy(Board board, Piece piece, boolean white, int sq) {
        long occupied = board.getOccupied();
        pushPiece(board, occupied, piece, white, sq, false);
        if (piece == Piece.PAWN) {
            long otherPawns = board.getPawns() & ~Bits.of(sq);
            pushPawnPairs(board, white, sq, otherPawns, false);
        }
    }

    public void pushPieceTeleport(Board board, Piece piece, boolean white, int from, int to) {
        long occupied = board.getOccupied() & ~Bits.of(to);
        pushPiece(board, occupied, piece, white, from, false);
        pushPiece(board, occupied, piece, white, to, true);
        if (piece == Piece.PAWN) {
            long otherPawns = board.getPawns() & ~Bits.of(to);
            pushPawnPairs(board, white, from, otherPawns, false);
            pushPawnPairs(board, white, to, otherPawns, true);
        }
    }

    public void pushPieceTransform(Board board,
                                   Piece oldPiece,
                                   boolean oldWhite,
                                   Piece newPiece,
                                   boolean newWhite,
                                   int sq) {
        long occupied = board.getOccupied();
        pushThreatsFrom(board, occupied, oldPiece, oldWhite, sq, false);
        pushThreatsFrom(board, occupied, newPiece, newWhite, sq, true);

        long attackers = attackingSliders(board, sq, occupied) | attackingLeapers(board, sq);
        while (attackers != 0) {
            int from = Bits.next(attackers);
            Piece attacker = board.pieceAt(from);
            boolean whiteAttacker = board.isWhite(from);
            pushThreat(attacker, whiteAttacker, from, oldPiece, oldWhite, sq, false);
            pushThreat(attacker, whiteAttacker, from, newPiece, newWhite, sq, true);
            attackers = Bits.pop(attackers);
        }

        long otherPawns = board.getPawns() & ~Bits.of(sq);
        if (oldPiece == Piece.PAWN) {
            pushPawnPairs(board, oldWhite, sq, otherPawns, false);
        }
        if (newPiece == Piece.PAWN) {
            pushPawnPairs(board, newWhite, sq, otherPawns, true);
        }
    }

    private void pushPiece(Board board, long occupied, Piece piece, boolean white, int sq, boolean add) {
        pushThreatsFrom(board, occupied, piece, white, sq, add);

        long sliders = attackingSliders(board, sq, occupied) & occupied;
        while (sliders != 0) {
            int from = Bits.next(sliders);
            Piece slider = board.pieceAt(from);
            boolean whiteSlider = board.isWhite(from);
            long rayBeyond = Ray.beyond(from, sq);
            long queenAttacks = Attacks.queenAttacks(sq, occupied);
            long revealed = rayBeyond & occupied & queenAttacks;
            if (revealed != 0) {
                int to = Bits.next(revealed);
                pushThreat(slider, whiteSlider, from, board.pieceAt(to), board.isWhite(to), to, !add);
            }
            pushThreat(slider, whiteSlider, from, piece, white, sq, add);
            sliders = Bits.pop(sliders);
        }

        long leapers = attackingLeapers(board, sq) & occupied;
        while (leapers != 0) {
            int from = Bits.next(leapers);
            pushThreat(board.pieceAt(from), board.isWhite(from), from, piece, white, sq, add);
            leapers = Bits.pop(leapers);
        }
    }

    private void pushThreatsFrom(Board board, long occupied, Piece piece, boolean white, int sq, boolean add) {
        long victims = Attacks.attacks(sq, piece, occupied, white) & occupied;
        while (victims != 0) {
            int to = Bits.next(victims);
            pushThreat(piece, white, sq, board.pieceAt(to), board.isWhite(to), to, add);
            victims = Bits.pop(victims);
        }
    }

    private void pushPawnPairs(Board board, boolean white, int sq, long otherPawns, boolean add) {
        long partners = otherPawns & PawnPairFeature.PP_BANDS[sq];
        while (partners != 0) {
            int partner = Bits.next(partners);
            boolean whitePartner = board.isWhite(partner);
            int feature = PawnPairFeature.create(sq, white, partner, whitePartner, add);
            pawnPairUpdates[pawnPairCount++] = feature;
            partners = Bits.pop(partners);
        }
    }

    private void pushThreat(Piece attacker,
                            boolean whiteAttacker,
                            int from,
                            Piece victim,
                            boolean whiteVictim,
                            int to,
                            boolean add) {
        // Threats from/to the king are always excluded
        if (attacker == Piece.KING || victim == Piece.KING) {
            return;
        }
        int feature = ThreatFeature.create(attacker, whiteAttacker, from, victim, whiteVictim, to, add);
        threatUpdates[threatCount++] = feature;
    }

    private static long attackingSliders(Board board, int sq, long occ) {
        long bishops = board.getBishops();
        long rooks = board.getRooks();
        long queens = board.getQueens();
        long diagAttacks = Attacks.bishopAttacks(sq, occ);
        long orthAttacks = Attacks.rookAttacks(sq, occ);
        long diagAttackers = diagAttacks & (bishops | queens);
        long orthAttackers = orthAttacks & (rooks | queens);
        return diagAttackers | orthAttackers;
    }

    private static long attackingLeapers(Board board, int sq) {
        long square = Bits.of(sq);
        long whitePawns = board.getPawns(true);
        long blackPawns = board.getPawns(false);
        long knights = board.getKnights();
        long blackPawnAttacks = Attacks.pawnAttacks(square, false);
        long whitePawnAttacks = Attacks.pawnAttacks(square, true);
        long knightAttacks = Attacks.knightAttacks(sq);
        long pawnAttackers = (blackPawnAttacks & whitePawns) | (whitePawnAttacks & blackPawns);
        long knightAttackers = (knightAttacks & knights);
        return pawnAttackers | knightAttackers;
    }

    private static int collectThreatIndices(Board board, boolean whitePerspective, int[] output, int count) {
        long occ = board.getOccupied();
        int kingSquare = board.kingSquare(whitePerspective);

        long attackers = occ;
        while (attackers != 0) {
            int from = Bits.next(attackers);
            Piece attackerPiece = board.pieceAt(from);
            boolean isWhiteAttacker = board.isWhite(from);

            long victimBB = Attacks.attacks(from, attackerPiece, occ, isWhiteAttacker) & occ;
            while (victimBB != 0) {
                int to = Bits.next(victimBB);
                Piece victimPiece = board.pieceAt(to);
                boolean isWhiteVictim = board.isWhite(to);

                int feature = ThreatFeature.create(
                        attackerPiece, isWhiteAttacker, from, victimPiece, isWhiteVictim, to, true);
                int index = ThreatFeature.getIndex(feature, whitePerspective, kingSquare);
                if (index != ThreatFeature.EXCLUDED_VALUE) {
                    output[count++] = index;
                }
                victimBB = Bits.pop(victimBB);
            }
            attackers = Bits.pop(attackers);
        }
        return count;
    }

    private static int collectPawnPairIndices(Board board, boolean whitePerspective, int[] output, int count) {
        int kingSquare = board.kingSquare(whitePerspective);
        boolean mirror = NNUE.shouldMirror(kingSquare);
        long whitePawns = board.getPawns(true);
        long blackPawns = board.getPawns(false);

        count = collectPawnPairIndices(whitePawns, true, whitePawns, true, whitePerspective, mirror, output, count);
        count = collectPawnPairIndices(whitePawns, true, blackPawns, false, whitePerspective, mirror, output, count);
        count = collectPawnPairIndices(blackPawns, false, blackPawns, false, whitePerspective, mirror, output, count);
        return count;
    }

    private static int collectPawnPairIndices(long pawns1,
                                              boolean isSide1White,
                                              long pawns2,
                                              boolean isSide2White,
                                              boolean whitePerspective,
                                              boolean mirror,
                                              int[] output,
                                              int count) {
        while (pawns1 != 0) {
            int square1 = Bits.next(pawns1);
            int id1 = PawnPairFeature.pawnId(square1, isSide1White, whitePerspective, mirror);
            long partners = pawns2 & PawnPairFeature.PP_BANDS[square1];
            if (isSide1White == isSide2White) {
                // Only pair the first pawn with pawns on lower squares, ensuring each pair is counted only once
                partners &= Bits.belowSquare(square1);
            }
            while (partners != 0) {
                int square2 = Bits.next(partners);
                int id2 = PawnPairFeature.pawnId(square2, isSide2White, whitePerspective, mirror);
                output[count++] = PawnPairFeature.pawnPairIndex(id1, id2);
                partners = Bits.pop(partners);
            }
            pawns1 = Bits.pop(pawns1);
        }
        return count;
    }

    private static void accumulate(short[] input, short[] output, int[] adds, int addCount, int[] subs, int subCount) {

        if (input == null) {
            // If no input is provided, we start from zero.
            Arrays.fill(output, (short) 0);
            input = output;
        } else if (addCount == 0 && subCount == 0) {
            // If nothing to do, bail out early.
            System.arraycopy(input, 0, output, 0, Network.L1_SIZE);
            return;
        }

        byte[] weights = NNUE.NETWORK.l0ThreatWeights();
        int added = 0, subbed = 0;

        while (added + 1 < addCount && subbed + 1 < subCount) {
            add2sub2(input, output, weights, adds[added++], adds[added++], subs[subbed++], subs[subbed++]);
            input = output;
        }
        while (added < addCount && subbed < subCount) {
            addSub(input, output, weights, adds[added++], subs[subbed++]);
            input = output;
        }
        while (added + 1 < addCount) {
            addAdd(input, output, weights, adds[added++], adds[added++]);
            input = output;
        }
        while (added < addCount) {
            add(input, output, weights, adds[added++]);
            input = output;
        }
        while (subbed < subCount) {
            sub(input, output, weights, subs[subbed++]);
            input = output;
        }
    }

    private static void add2sub2(short[] input, short[] output, byte[] weights, int add1, int add2, int sub1, int sub2) {
        int offset1 = add1 * Network.L1_SIZE;
        int offset2 = add2 * Network.L1_SIZE;
        int offset3 = sub1 * Network.L1_SIZE;
        int offset4 = sub2 * Network.L1_SIZE;
        for (int i = 0; i < LOOP_LENGTH; i += SHORT_SPECIES.length()) {
            ShortVector.fromArray(SHORT_SPECIES, input, i)
                    .add(loadAndWidenWeights(weights, i + offset1))
                    .add(loadAndWidenWeights(weights, i + offset2))
                    .sub(loadAndWidenWeights(weights, i + offset3))
                    .sub(loadAndWidenWeights(weights, i + offset4))
                    .intoArray(output, i);
        }
    }

    private static void addSub(short[] input, short[] output, byte[] weights, int add, int sub) {
        int offset1 = add * Network.L1_SIZE;
        int offset2 = sub * Network.L1_SIZE;
        for (int i = 0; i < LOOP_LENGTH; i += SHORT_SPECIES.length()) {
            ShortVector.fromArray(SHORT_SPECIES, input, i)
                    .add(loadAndWidenWeights(weights, i + offset1))
                    .sub(loadAndWidenWeights(weights, i + offset2))
                    .intoArray(output, i);
        }
    }

    private static void addAdd(short[] input, short[] output, byte[] weights, int add1, int add2) {
        int offset1 = add1 * Network.L1_SIZE;
        int offset2 = add2 * Network.L1_SIZE;
        for (int i = 0; i < LOOP_LENGTH; i += SHORT_SPECIES.length()) {
            ShortVector.fromArray(SHORT_SPECIES, input, i)
                    .add(loadAndWidenWeights(weights, i + offset1))
                    .add(loadAndWidenWeights(weights, i + offset2))
                    .intoArray(output, i);
        }
    }

    private static void add(short[] input, short[] output, byte[] weights, int add) {
        int offset = add * Network.L1_SIZE;
        for (int i = 0; i < LOOP_LENGTH; i += SHORT_SPECIES.length()) {
            ShortVector.fromArray(SHORT_SPECIES, input, i)
                    .add(loadAndWidenWeights(weights, i + offset))
                    .intoArray(output, i);
        }
    }

    private static void sub(short[] input, short[] output, byte[] weights, int sub) {
        int offset = sub * Network.L1_SIZE;
        for (int i = 0; i < LOOP_LENGTH; i += SHORT_SPECIES.length()) {
            ShortVector.fromArray(SHORT_SPECIES, input, i)
                    .sub(loadAndWidenWeights(weights, i + offset))
                    .intoArray(output, i);
        }
    }

    // Load a vector of weights, widened from i8s to i16s.
    private static ShortVector loadAndWidenWeights(byte[] weights, int offset) {
        return (ShortVector) ByteVector.fromArray(WEIGHT_SPECIES, weights, offset)
                .convertShape(VectorOperators.B2S, SHORT_SPECIES, 0);
    }

}
