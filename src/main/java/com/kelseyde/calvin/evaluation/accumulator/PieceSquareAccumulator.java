package com.kelseyde.calvin.evaluation.accumulator;

import com.kelseyde.calvin.board.Colour;
import com.kelseyde.calvin.evaluation.Network;
import com.kelseyde.calvin.evaluation.feature.PieceSquareFeature;
import jdk.incubator.vector.ShortVector;
import jdk.incubator.vector.VectorSpecies;

/**
 * The accumulator keeps track of the activations of the hidden layer of the neural network. It is incrementally updated
 * during search to avoid recomputing the entire network each time evaluation is called. The activations are accumulated
 * from both white's and black's perspective, so that during evaluation the 'side to move' and 'not side to move' can be
 * easily flipped.
 * </p>
 * The Java Vector API is used to give the accumulator updates a performance boost via SIMD instructions.
 */
public class PieceSquareAccumulator {

    private static final VectorSpecies<Short> SPECIES = ShortVector.SPECIES_PREFERRED;
    private static final int LOOP_LENGTH = SPECIES.loopBound(Network.L1_SIZE);

    public short[][] features;

    // The update to apply to this accumulator
    public final AccumulatorUpdate update;
    // Whether the update has already been applied to this accumulator
    public final boolean[] computed;
    // Whether the update contains a king move that changes bucket/crosses the central axis,
    // meaning a full refresh is required.
    public final boolean[] needsRefresh;

    public PieceSquareAccumulator() {
        this.features = new short[2][Network.L1_SIZE];
        this.update = new AccumulatorUpdate();
        this.computed = new boolean[2];
        this.needsRefresh = new boolean[2];
    }

    public short[] getFeatures(boolean whitePerspective) {
        return features[Colour.index(whitePerspective)];
    }

    public void add(short[] weights, PieceSquareFeature feature, boolean whitePerspective, boolean mirror) {
        // Add a single feature to the accumulator.
        int offset = feature.index(whitePerspective, mirror) * Network.L1_SIZE;
        short[] features = getFeatures(whitePerspective);

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, features, i)
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset))
                    .intoArray(features, i);

        }
    }

    public void sub(short[] weights, PieceSquareFeature feature, boolean whitePerspective, boolean mirror) {
        // Subtract a single feature from the accumulator.
        int offset = feature.index(whitePerspective, mirror) * Network.L1_SIZE;
        short[] features = getFeatures(whitePerspective);

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, features, i)
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset))
                    .intoArray(features, i);

        }
    }

    public void addAddAddAdd(short[] weights,
                             PieceSquareFeature feat1,
                             PieceSquareFeature feat2,
                             PieceSquareFeature feat3,
                             PieceSquareFeature feat4,
                             boolean whitePerspective,
                             boolean mirror) {
        // Add a quartet of features to the accumulator.
        int offset1 = feat1.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset2 = feat2.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset3 = feat3.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset4 = feat4.index(whitePerspective, mirror) * Network.L1_SIZE;
        short[] features = getFeatures(whitePerspective);

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, features, i)
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset1))
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset2))
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset3))
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset4))
                    .intoArray(features, i);

        }
    }

    public void subSubSubSub(short[] weights,
                             PieceSquareFeature feat1,
                             PieceSquareFeature feat2,
                             PieceSquareFeature feat3,
                             PieceSquareFeature feat4,
                             boolean whitePerspective,
                             boolean mirror) {
        // Subtract a quartet of features from the accumulator.
        int offset1 = feat1.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset2 = feat2.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset3 = feat3.index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset4 = feat4.index(whitePerspective, mirror) * Network.L1_SIZE;
        short[] features = getFeatures(whitePerspective);

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, features, i)
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset1))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset2))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset3))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset4))
                    .intoArray(features, i);

        }
    }

    public void apply(PieceSquareAccumulator parent, short[] weights, boolean whitePerspective, boolean mirror) {
        // Accumulator updates are 'fused' together, so that multiple feature updates can be applied in a single pass.
        short[] prev = parent.getFeatures(whitePerspective);
        short[] curr = getFeatures(whitePerspective);
        switch (update.getUpdateType()) {
            case ADD_SUB -> addSub(prev, curr, weights, whitePerspective, mirror);
            case ADD_SUB_SUB -> addSubSub(prev, curr, weights, whitePerspective, mirror);
            case ADD_ADD_SUB_SUB -> addAddSubSub(prev, curr, weights, whitePerspective, mirror);
        }
        computed[Colour.index(whitePerspective)] = true;
    }

    private void addSub(short[] prev, short[] curr, short[] weights, boolean whitePerspective, boolean mirror) {

        int offset1 = update.adds[0].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset2 = update.subs[0].index(whitePerspective, mirror) * Network.L1_SIZE;

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, prev, i)
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset1))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset2))
                    .intoArray(curr, i);

        }
    }

    private void addSubSub(short[] prev, short[] curr, short[] weights, boolean whitePerspective, boolean mirror) {

        int offset1 = update.adds[0].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset2 = update.subs[0].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset3 = update.subs[1].index(whitePerspective, mirror) * Network.L1_SIZE;

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, prev, i)
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset1))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset2))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset3))
                    .intoArray(curr, i);

        }
    }

    private void addAddSubSub(short[] prev, short[] curr, short[] weights, boolean whitePerspective, boolean mirror) {

        int offset1 = update.adds[0].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset2 = update.adds[1].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset3 = update.subs[0].index(whitePerspective, mirror) * Network.L1_SIZE;
        int offset4 = update.subs[1].index(whitePerspective, mirror) * Network.L1_SIZE;

        for (int i = 0; i < LOOP_LENGTH; i += SPECIES.length()) {

            ShortVector.fromArray(SPECIES, prev, i)
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset1))
                    .add(ShortVector.fromArray(SPECIES, weights, i + offset2))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset3))
                    .sub(ShortVector.fromArray(SPECIES, weights, i + offset4))
                    .intoArray(curr, i);

        }
    }

    public void copyFrom(short[] prevFeatures, boolean whitePerspective) {
        short[] currFeatures = getFeatures(whitePerspective);
        vectorCopy(prevFeatures, currFeatures, prevFeatures.length);
    }

    public static void vectorCopy(short[] src, short[] dest, int length) {
        for (int i = 0; i <= length - SPECIES.length(); i += SPECIES.length()) {
            ShortVector.fromArray(SPECIES, src, i).intoArray(dest, i);
        }
    }

    public static class AccumulatorUpdate {

        public final PieceSquareFeature[] adds = new PieceSquareFeature[2];
        public final PieceSquareFeature[] subs = new PieceSquareFeature[2];

        public int addCount = 0;
        public int subCount = 0;

        public void clear() {
            addCount = 0;
            subCount = 0;
        }

        public void pushAdd(PieceSquareFeature add) {
            adds[addCount++] = add;
        }

        public void pushSub(PieceSquareFeature sub) {
            subs[subCount++] = sub;
        }

        public UpdateType getUpdateType() {
            if (addCount == 1 && subCount == 1) {
                return UpdateType.ADD_SUB;
            }
            else if (addCount == 1 && subCount == 2) {
                return UpdateType.ADD_SUB_SUB;
            }
            else if (addCount == 2 && subCount == 2) {
                return UpdateType.ADD_ADD_SUB_SUB;
            }
            else {
                throw new IllegalStateException("Unexpected update type");
            }
        }

    }

    public enum UpdateType {
        ADD_SUB,
        ADD_SUB_SUB,
        ADD_ADD_SUB_SUB
    }

}