package com.kelseyde.calvin.evaluation;

import com.kelseyde.calvin.board.Bits;
import jdk.incubator.vector.ShortVector;
import jdk.incubator.vector.VectorOperators;

import static com.kelseyde.calvin.evaluation.NNUE.SHORT_SPECIES;

public class Sparse {

    // For every possible 8-bit mask, we store the indices of the set bits, and track the number of set bits.
    private static final short[] NNZ_MASK_INDICES = new short[8 * 256];
    private static final short[] NNZ_MASK_COUNTS = new short[256];

    static {
        for (int nnzMask = 0; nnzMask < 256; nnzMask++) {
            long remaining = nnzMask;
            short count = 0;
            while (remaining > 0) {
                int bit = Bits.next(remaining);
                NNZ_MASK_INDICES[nnzMask * 8 + count] = (short) bit;
                count++;
                remaining = Bits.pop(remaining);
            }
            NNZ_MASK_COUNTS[nnzMask] = count;
        }
    }

    public static int findNonZeroes(short[] l0Outputs, short[] nonZeroes) {
        int count = 0;
        for (int i = 0; i < l0Outputs.length; i += SHORT_SPECIES.length()) {
            ShortVector inputVector = ShortVector.fromArray(SHORT_SPECIES, l0Outputs, i);
            long nonZeroMask = getNonZeroMask(inputVector);
            for (int lane = 0; lane < SHORT_SPECIES.length(); lane += 8) {
                int mask = (int) (nonZeroMask >>> lane) & 0xFF;
                ShortVector nnzIndices = ShortVector.fromArray(ShortVector.SPECIES_128, NNZ_MASK_INDICES, mask * 8);
                nnzIndices.add((short) (i + lane)).intoArray(nonZeroes, count);
                count += NNZ_MASK_COUNTS[mask];
            }
        }
        return count;
    }

    private static long getNonZeroMask(ShortVector vector) {
        return vector.compare(VectorOperators.NE, (short) 0).toLong();
    }

}
