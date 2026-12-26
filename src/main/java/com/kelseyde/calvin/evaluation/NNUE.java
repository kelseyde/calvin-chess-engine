package com.kelseyde.calvin.evaluation;

import com.kelseyde.calvin.board.*;
import com.kelseyde.calvin.board.Bits.File;
import com.kelseyde.calvin.board.Bits.Square;
import com.kelseyde.calvin.evaluation.Accumulator.AccumulatorUpdate;
import com.kelseyde.calvin.evaluation.InputBucketCache.BucketCacheEntry;
import com.kelseyde.calvin.evaluation.feature.PieceSquareFeature;
import com.kelseyde.calvin.search.Search;
import com.kelseyde.calvin.uci.UCI;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.ShortVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

import java.util.Arrays;

import static jdk.incubator.vector.VectorOperators.S2I;

/**
 * Calvin's evaluation function is an Efficiently Updatable Neural Network (NNUE).
 * <p>
 * The network has an input layer of 768 neurons, each representing the presence of a piece of each colour on a square
 * (64 squares * 6 pieces * 2 colours). Two versions of the hidden layer are accumulated: one from white's perspective
 * and one from black's. It is 'efficiently updatable' due to the fact that, on each move, only the features of the
 * relevant pieces need to be re-calculated, not the features of the entire board; this is a significant speed boost.
 * <p>
 * The network was trained on positions taken from a dataset of Leela Chess Zero, which were then re-scored with
 * Calvin's own search and evaluation.
 *
 * @see <a href="https://www.chessprogramming.org/NNUE">Chess Programming Wiki</a>
 */
public class NNUE {

    public static final Network NETWORK = Network.fromFile("calvin_multilayer.nnue");

    private static final int STACK_SIZE = Search.MAX_DEPTH + 1;
    static final VectorSpecies<Short> SHORT_SPECIES = ShortVector.SPECIES_PREFERRED.length() > Network.L2_SIZE
            ? ShortVector.SPECIES_256
            : ShortVector.SPECIES_PREFERRED;
    private static final VectorSpecies<Integer> INT_SPECIES = SHORT_SPECIES.withLanes(int.class);

    private final short[] l0Outputs = new short[Network.L1_SIZE];
    private final short[] nonZeroes = new short[Network.L1_SIZE];
    private final int[] l1Outputs = new int[Network.L2_SIZE * 2];
    private final int[] l2Outputs = new int[Network.L3_SIZE];

    private Accumulator[] accumulatorStack;
    private InputBucketCache bucketCache;
    private int current;
    private Board board;

    public NNUE() {
        this.current = 0;
        this.accumulatorStack = new Accumulator[STACK_SIZE];
        for (int i = 0; i < STACK_SIZE; i++) {
            this.accumulatorStack[i] = new Accumulator();
        }
        this.bucketCache = new InputBucketCache(NETWORK.inputBucketCount());
    }

    public NNUE(Board board) {
        this.board = board;
        this.current = 0;
        this.accumulatorStack = new Accumulator[STACK_SIZE];
        for (int i = 0; i < STACK_SIZE; i++) {
            this.accumulatorStack[i] = new Accumulator();
        }
        this.bucketCache = new InputBucketCache(NETWORK.inputBucketCount());
        fullRefresh(board);
    }

    // Evaluates the current position. Gets the 'us-perspective' and 'them-perspective' feature sets, based on
    // the side to move. Then, passes the features through the network to get the evaluation. Finally, scales
    // the evaluation based on the material and proximity to 50-move rule draw.
    public int evaluate() {

        boolean white = board.isWhite();
        Accumulator acc = accumulatorStack[current];

        short[] us = white ? acc.whiteFeatures : acc.blackFeatures;
        short[] them = white ? acc.blackFeatures : acc.whiteFeatures;

        int outputBucket = Network.getOutputBucket(board);

        activateL0(us, 0);
        activateL0(them, Network.L1_SIZE / 2);
        int nonZeroCount = Sparse.findNonZeroes(l0Outputs, nonZeroes);
        propagateL1(outputBucket, nonZeroCount);
        propagateL2(outputBucket);
        int raw = propagateL3(outputBucket);
        int quantised = (int) ((long) raw * Network.SCALE / Network.Q4);
        return scaleEvaluation(board, quantised);

    }

    // Clip the features to [0, 255] space, multiply the left and right halves, and shift down to [0, 127] space.
    private void activateL0(short[] features, int offset) {

        for (int i = 0; i < Network.L1_SIZE / 2; i += SHORT_SPECIES.length()) {
            ShortVector leftVector = ShortVector.fromArray(SHORT_SPECIES, features, i);
            ShortVector leftClippedVector = leftVector.max((short) 0).min((short) Network.L0_QUANT);
            ShortVector rightVector = ShortVector.fromArray(SHORT_SPECIES, features, i + Network.L1_SIZE / 2);
            ShortVector rightClippedVector = rightVector.max((short) 0).min((short) Network.L0_QUANT);
            ShortVector mulVector = leftClippedVector.mul(rightClippedVector);
            ShortVector shiftVector = mulVector.lanewise(VectorOperators.LSHR, Network.L0_SHIFT);
            shiftVector.intoArray(l0Outputs, i + offset);
        }

    }

    // Java Vector API has no dpbusd equivalent, so we need to use shorts in place of bytes for the inputs and weights
    private void propagateL1(int outputBucket, int nonZeroCount) {

        short[] weights = NETWORK.l1Weights()[outputBucket];
        int[] biases = NETWORK.l1Biases()[outputBucket];
        for (int out = 0; out < Network.L2_SIZE; out += SHORT_SPECIES.length()) {
            IntVector sumLoVector = IntVector.fromArray(INT_SPECIES, biases, out);
            IntVector sumHiVector = IntVector.fromArray(INT_SPECIES, biases, out + INT_SPECIES.length());

            int i = 0;
            while (i + 1 < nonZeroCount) {
                short nnz1 = nonZeroes[i];
                short nnz2 = nonZeroes[i + 1];
                int offset1 = nnz1 * Network.L2_SIZE + out;
                int offset2 = nnz2 * Network.L2_SIZE + out;
                ShortVector weightVector1 = ShortVector.fromArray(SHORT_SPECIES, weights, offset1);
                ShortVector weightVector2 = ShortVector.fromArray(SHORT_SPECIES, weights, offset2);
                ShortVector productVector1 = weightVector1.mul(l0Outputs[nnz1]);
                ShortVector productVector2 = weightVector2.mul(l0Outputs[nnz2]);
                ShortVector sumVector = productVector1.add(productVector2);
                sumLoVector = sumLoVector.add(sumVector.convert(S2I, 0));
                sumHiVector = sumHiVector.add(sumVector.convert(S2I, 1));
                i += 2;
            }

            if (i < nonZeroCount) {
                short nnz = nonZeroes[i];
                int offset = nnz * Network.L2_SIZE + out;
                ShortVector weightVector = ShortVector.fromArray(SHORT_SPECIES, weights, offset);
                ShortVector productVector = weightVector.mul(l0Outputs[nnz]);
                sumLoVector = sumLoVector.add(productVector.convert(S2I, 0));
                sumHiVector = sumHiVector.add(productVector.convert(S2I, 1));
            }

            activateL1(sumLoVector, out);
            activateL1(sumHiVector, out + INT_SPECIES.length());
        }

    }

    // Dual activation: first half of outputs are activated with CReLU, second half with CSReLU.
    private void activateL1(IntVector sumVector, int offset) {
        IntVector shiftVector = sumVector.lanewise(VectorOperators.ASHR, Network.L1_SHIFT);
        IntVector clippedVector = shiftVector.max(-Network.Q).min(Network.Q);
        IntVector creluVector = clippedVector.max(0).lanewise(VectorOperators.LSHL, Network.Q_BITS);
        IntVector csreluVector = clippedVector.mul(clippedVector);
        creluVector.intoArray(l1Outputs, offset);
        csreluVector.intoArray(l1Outputs, offset + Network.L2_SIZE);
    }

    private void propagateL2(int outputBucket) {

        int[] weights = NETWORK.l2Weights()[outputBucket];
        int[] biases = NETWORK.l2Biases()[outputBucket];
        for (int out = 0; out < Network.L3_SIZE; out += 2 * INT_SPECIES.length()) {

            IntVector sumVector1 = IntVector.fromArray(INT_SPECIES, biases, out);
            IntVector sumVector2 = IntVector.fromArray(INT_SPECIES, biases, out + INT_SPECIES.length());

            for (int in = 0; in < Network.L2_SIZE * 2; in++) {
                int offset = in * Network.L3_SIZE + out;
                IntVector inputVector = IntVector.broadcast(INT_SPECIES, l1Outputs[in]);
                IntVector weightVector1 = IntVector.fromArray(INT_SPECIES, weights, offset);
                IntVector weightVector2 = IntVector.fromArray(INT_SPECIES, weights, offset + INT_SPECIES.length());
                IntVector productVector1 = inputVector.mul(weightVector1);
                IntVector productVector2 = inputVector.mul(weightVector2);
                sumVector1 = sumVector1.add(productVector1);
                sumVector2 = sumVector2.add(productVector2);
            }

            IntVector clippedVector1 = sumVector1.max(0).min(Network.Q3);
            IntVector clippedVector2 = sumVector2.max(0).min(Network.Q3);
            clippedVector1.intoArray(l2Outputs, out);
            clippedVector2.intoArray(l2Outputs, out + INT_SPECIES.length());

        }

    }

    private int propagateL3(int outputBucket) {

        int[] weights = NETWORK.l3Weights()[outputBucket];
        int bias = NETWORK.l3Biases()[outputBucket];
        IntVector sumVector = IntVector.zero(INT_SPECIES);
        for (int i = 0; i < Network.L3_SIZE; i += INT_SPECIES.length()) {
            IntVector outVector = IntVector.fromArray(INT_SPECIES, l2Outputs, i);
            IntVector weightVector = IntVector.fromArray(INT_SPECIES, weights, i);
            sumVector = sumVector.add(outVector.mul(weightVector));
        }
        return sumVector.reduceLanes(VectorOperators.ADD) + bias;

    }

    // Fully refreshes the accumulator for both perspectives based on the current board state.
    private void fullRefresh(Board board) {

        Accumulator acc = accumulatorStack[current];
        boolean whiteMirror = shouldMirror(board.kingSquare(true));
        boolean blackMirror = shouldMirror(board.kingSquare(false));
        int whiteKingBucket = kingBucket(board.kingSquare(true), true);
        int blackKingBucket = kingBucket(board.kingSquare(false), false);
        fullRefresh(board, acc, true, whiteMirror, whiteKingBucket);
        fullRefresh(board, acc, false, blackMirror, blackKingBucket);

    }

    // Fully refreshes the accumulator for one perspective, using the features of all pieces on the board.
    // Uses the cached features for the current bucket if available; otherwise initializes the accumulator
    // with the initial bias values and updates it from scratch.
    private void fullRefresh(Board board, Accumulator acc, boolean whitePerspective, boolean mirror, int bucket) {

        acc.mirrored[Colour.index(whitePerspective)] = mirror;

        BucketCacheEntry cacheEntry = bucketCache.get(whitePerspective, mirror, bucket);
        short[] cachedFeatures = cacheEntry.features;

        if (cachedFeatures == null) {
            // If there is no cached accumulator for this bucket, then we will need to
            // reset every feature in the accumulator to the initial bias value.
            cachedFeatures = Arrays.copyOf(NETWORK.l0Biases(), NETWORK.l0Biases().length);
        }
        acc.copyFrom(cachedFeatures, whitePerspective);

        short[] weights = NETWORK.l0Weights()[bucket];

        int addIndex = 0, subIndex = 0;
        PieceSquareFeature[] adds = new PieceSquareFeature[32];
        PieceSquareFeature[] subs = new PieceSquareFeature[32];

        // Loop over each colour and piece type
        for (int colourIndex = 0; colourIndex < 2; colourIndex++) {
            boolean white = colourIndex == 0;
            for (int pieceIndex = 0; pieceIndex < Piece.COUNT; pieceIndex++) {

                Piece piece = Piece.values()[pieceIndex];
                long pieces = board.getPieces(piece, white);
                long cachedPieces = cacheEntry.bitboards[pieceIndex] & cacheEntry.bitboards[Piece.COUNT + colourIndex];

                // Calculate which pieces need to be added and removed from the accumulator.
                long added = pieces & ~cachedPieces;
                while (added != 0) {
                    int square = Bits.next(added);
                    adds[addIndex++] = new PieceSquareFeature(piece, square, white);
                    added = Bits.pop(added);
                }

                long removed = cachedPieces & ~pieces;
                while (removed != 0) {
                    int square = Bits.next(removed);
                    subs[subIndex++] = new PieceSquareFeature(piece, square, white);
                    removed = Bits.pop(removed);
                }

            }
        }

        // Fuse together updates to the accumulator for efficiency.
        while (addIndex >= 4)
            acc.addAddAddAdd(weights, adds[--addIndex], adds[--addIndex], adds[--addIndex], adds[--addIndex], whitePerspective);
        while (addIndex > 0)
            acc.add(weights, adds[--addIndex], whitePerspective);

        while (subIndex >= 4)
            acc.subSubSubSub(weights, subs[--subIndex], subs[--subIndex], subs[--subIndex], subs[--subIndex], whitePerspective);
        while (subIndex > 0)
            acc.sub(weights, subs[--subIndex], whitePerspective);


        // Finally, update the cache entry with the new board state and accumulated features.
        cacheEntry.bitboards = Arrays.copyOf(board.getBitboards(), Piece.COUNT + 2);
        if (cacheEntry.features == null)
            cacheEntry.features = new short[Network.L1_SIZE];
        Accumulator.vectorCopy(whitePerspective ? acc.whiteFeatures : acc.blackFeatures, cacheEntry.features, Network.L1_SIZE);

    }


    // Efficiently update the accumulator after a move has been made, based on the type of move (standard, capture,
    // or castle). Only updates the features of the pieces that have changed, rather than recalculating the entire
    // board state. If the move causes the king to cross into a new bucket - or cross the horizontal axis - then
    // a full refresh of the accumulator is required.
    public void makeMove(Board board, Move move) {

        Accumulator prev = accumulatorStack[current];
        Accumulator curr = accumulatorStack[++current];

        curr.mirrored[Colour.WHITE] = prev.mirrored[Colour.WHITE];
        curr.mirrored[Colour.BLACK] = prev.mirrored[Colour.BLACK];

        boolean white = board.isWhite();
        Piece piece = board.pieceAt(move.from());

        int whiteKingSquare = kingSquare(board, move, piece, true);
        int blackKingSquare = kingSquare(board, move, piece, false);

        int whiteKingBucket = kingBucket(whiteKingSquare, true);
        int blackKingBucket = kingBucket(blackKingSquare, false);

        short[] whiteWeights = NETWORK.l0Weights()[whiteKingBucket];
        short[] blackWeights = NETWORK.l0Weights()[blackKingBucket];

        // Determine which features need to be updated based on the move type (standard, capture, or castle).
        AccumulatorUpdate update = switch (moveType(board, move)) {
            case STANDARD -> handleStandardMove(board, move, white);
            case CASTLE -> handleCastleMove(move, white);
            case CAPTURE -> handleCapture(board, move, white);
        };

        // We must do a full accumulator refresh if either a) the network is horizontally mirrored, and the king has just
        // crossed the central axis, or b) the network has input buckets, and the king has just moved to a different bucket.
        boolean mirrorChanged = mirrorChanged(board, move, piece);
        boolean bucketChanged = bucketChanged(board, move, piece, white);
        boolean refreshRequired = mirrorChanged || bucketChanged;

        if (refreshRequired) {
            boolean mirror = shouldMirror(board.kingSquare(white));
            if (mirrorChanged) {
                mirror = !mirror;
            }
            int bucket = white ? whiteKingBucket : blackKingBucket;
            curr.copyFrom(white ? prev.blackFeatures : prev.whiteFeatures, !white);
            fullRefresh(board, curr, white, mirror, bucket);
            curr.apply(curr, update, whiteWeights, blackWeights);
        } else {
            curr.apply(prev, update, whiteWeights, blackWeights);
        }

    }

    // For standard moves we simply need to remove the piece from the 'from' square and add it to the 'to' square.
    private AccumulatorUpdate handleStandardMove(Board board, Move move, boolean white) {

        Piece piece = board.pieceAt(move.from());
        Piece newPiece = move.isPromotion() ? move.promoPiece() : piece;

        AccumulatorUpdate update = new AccumulatorUpdate();
        update.pushAdd(new PieceSquareFeature(newPiece, move.to(), white));
        update.pushSub(new PieceSquareFeature(piece, move.from(), white));
        return update;

    }

    // For castling moves we need to move both the king and the rook, with some special handling for Chess960.
    private AccumulatorUpdate handleCastleMove(Move move, boolean white) {

        AccumulatorUpdate update = new AccumulatorUpdate();
        boolean kingside = Castling.isKingside(move.from(), move.to());

        // In Chess960, castling is encoded as 'king captures rook'.
        int kingFrom = move.from();
        int kingTo = UCI.Options.chess960 ? Castling.kingTo(kingside, white) : move.to();
        int rookFrom = UCI.Options.chess960 ? move.to() : Castling.rookFrom(kingside, white);
        int rookTo = Castling.rookTo(kingside, white);

        update.pushSub(new PieceSquareFeature(Piece.KING, kingFrom, white));
        update.pushSub(new PieceSquareFeature(Piece.ROOK, rookFrom, white));
        update.pushAdd(new PieceSquareFeature(Piece.KING, kingTo, white));
        update.pushAdd(new PieceSquareFeature(Piece.ROOK, rookTo, white));

        return update;

    }

    // For captures, we need to remove the captured piece as well as updating the capturing piece.
    private AccumulatorUpdate handleCapture(Board board, Move move, boolean white) {

        Piece piece = board.pieceAt(move.from());
        Piece newPiece = move.isPromotion() ? move.promoPiece() : piece;
        Piece captured = move.isEnPassant() ? Piece.PAWN : board.pieceAt(move.to());

        AccumulatorUpdate update = new AccumulatorUpdate();
        int captureSquare = move.to();
        if (move.isEnPassant()) {
            captureSquare = white ? move.to() - 8 : move.to() + 8;
        }
        update.pushSub(new PieceSquareFeature(piece, move.from(), white));
        update.pushAdd(new PieceSquareFeature(newPiece, move.to(), white));
        update.pushSub(new PieceSquareFeature(captured, captureSquare, !white));
        return update;

    }

    // 'Unmake' the last move by decrementing the current accumulator index, resetting the head to the accumulator
    // from before the move was played.
    public void unmakeMove() {

        current--;

    }

    // Set the position of the board and clear the history. This is used to reset the evaluation when a new
    // position command is received from UCI.
    public void setPosition(Board board) {

        clearHistory();
        this.board = board;
        fullRefresh(board);

    }

    // Scale the evaluation based on the material left on the board and the proximity to the 50-move rule draw.
    // Scaling by material creates an incentive to keep pieces on the board when we have winning chances, and
    // trade them off when we're under pressure. Scaling by the 50-move rule draw gives the engine an understanding
    // of when no progress is being made in the position.
    private int scaleEvaluation(Board board, int eval) {

        eval = eval * (22400 + materialPhase(board)) / 32768;
        eval = eval * (200 - board.getState().getHalfMoveClock()) / 200;
        return eval;

    }

    // Calculate the current material phase, which is a weighted sum of the pieces on the board.
    private int materialPhase(Board board) {

        int knights = Bits.count(board.getKnights());
        int bishops = Bits.count(board.getBishops());
        int rooks = Bits.count(board.getRooks());
        int queens = Bits.count(board.getQueens());
        return 3 * knights + 3 * bishops + 5 * rooks + 10 * queens;

    }

    // Check if the horizontal mirror has changed based on the move made. If the king has crossed the central
    // axis, then we need to fully refresh the accumulator.
    private boolean mirrorChanged(Board board, Move move, Piece piece) {

        if (piece != Piece.KING) {
            return false;
        }
        int prevKingSquare = move.from();
        int currKingSquare = move.to();
        if (move.isCastling() && UCI.Options.chess960) {
            boolean kingside = Castling.isKingside(move.from(), move.to());
            currKingSquare = Castling.kingTo(kingside, board.isWhite());
        }
        return shouldMirror(prevKingSquare) != shouldMirror(currKingSquare);

    }

    // Check if the king has moved to a different input bucket based on the move made. If it has, we need to
    // fully refresh the accumulator with the weights from the new bucket.
    private boolean bucketChanged(Board board, Move move, Piece piece, boolean white) {

        if (piece != Piece.KING) {
            return false;
        }
        int prevKingSquare = move.from();
        int currKingSquare = move.to();
        if (move.isCastling() && UCI.Options.chess960) {
            boolean kingside = Castling.isKingside(move.from(), move.to());
            currKingSquare = Castling.kingTo(kingside, board.isWhite());
        }
        return kingBucket(prevKingSquare, white) != kingBucket(currKingSquare, white);

    }

    // Check if the king is on the horizontally mirrored side of the board. If it is, then all features should
    // be flipped across the central axis.
    private boolean shouldMirror(int kingSquare) {

        return File.of(kingSquare) > 3;

    }

    // Get the king square after a given move is played. If the king square to retrieve is for the opposite side,
    // or if the move played is not a king move, we simply return the current position of the king. If the move
    // is a castling move, we return the castling destination square, which is handled d differently in Chess960.
    private int kingSquare(Board board, Move move, Piece piece, boolean white) {
        if (white != board.isWhite() || piece != Piece.KING) {
            return board.kingSquare(white);
        }
        if (move.isCastling()) {
            boolean kingside = Castling.isKingside(move.from(), move.to());
            return UCI.Options.chess960 ? Castling.kingTo(kingside, white) : move.to();
        } else {
            return move.to();
        }
    }

    // Get the input bucket for the current king square.
    private int kingBucket(int kingSquare, boolean white) {

        kingSquare = white ? kingSquare : Square.flipRank(kingSquare);
        return Network.INPUT_BUCKETS[kingSquare];

    }

    // Determine the type of move being made based on whether it is a castling, capture, or standard move.
    private MoveType moveType(Board board, Move move) {

        if (move.isCastling())
            return MoveType.CASTLE;
        else if (board.isCapture(move))
            return MoveType.CAPTURE;
        else
            return MoveType.STANDARD;

    }

    // Clear the history of the accumulator stack and reset the current index to 0.
    public void clearHistory() {

        this.current = 0;
        this.accumulatorStack = new Accumulator[STACK_SIZE];
        for (int i = 0; i < STACK_SIZE; i++) {
            this.accumulatorStack[i] = new Accumulator();
        }
        this.bucketCache = new InputBucketCache(NETWORK.inputBucketCount());

    }

    private enum MoveType {
        STANDARD,
        CAPTURE,
        CASTLE
    }


}
