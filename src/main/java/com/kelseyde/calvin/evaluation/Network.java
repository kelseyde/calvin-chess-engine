package com.kelseyde.calvin.evaluation;

import com.kelseyde.calvin.board.Bits;
import com.kelseyde.calvin.board.Board;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Represents the neural network used by the engine in its evaluation function.
 * The network is loaded from the configured file on startup.
 */
public record Network(short[][] l0PsqWeights,
                      byte[] l0ThreatWeights,
                      short[] l0Biases,
                      short[][] l1Weights,
                      int[][] l1Biases,
                      int[][] l2Weights,
                      int[][] l2Biases,
                      int[][] l3Weights,
                      int[] l3Biases) {

    public static final int L0_PSQ_FEATURES = 768;
    public static final int L0_THREAT_FEATURES = 59808;
    public static final int L0_PAWN_PAIR_FEATURES = 4560;
    public static final int L0_THREAT_PP_COMBINED_FEATURES = L0_THREAT_FEATURES + L0_PAWN_PAIR_FEATURES;

    public static final int L0_SIZE = 768;
    public static final int L1_SIZE = 1024;
    public static final int L2_SIZE = 16;
    public static final int L3_SIZE = 32;

    public static final int[] INPUT_BUCKETS = new int[] {
            0,  1,  2,  3, 3, 2, 1,  0,
            4,  5,  6,  7, 7, 6, 5,  4,
            8,  8,  9,  9, 9, 9, 8,  8,
            10, 10, 11, 11, 11, 11, 10, 10,
            12, 12, 13, 13, 13, 13, 12, 12,
            12, 12, 13, 13, 13, 13, 12, 12,
            14, 14, 15, 15, 15, 15, 14, 14,
            14, 14, 15, 15, 15, 15, 14, 14
    };
    public static final int OUTPUT_BUCKETS = 8;

    public static final int L0_QUANT = 255;
    public static final int L0_SHIFT = 9;
    public static final int L1_SHIFT = 8;
    public static final int Q = 64;
    public static final int Q3 = Q * Q * Q;
    public static final int Q4 = Q * Q * Q * Q;
    public static final int Q_BITS = Integer.numberOfTrailingZeros(Q);
    public static final int SCALE = 154;

    public static Network fromFile(String fileName) {
        try (InputStream inputStream = Network.class.getClassLoader().getResourceAsStream(fileName)) {
            if (inputStream == null) {
                throw new FileNotFoundException("Network file not found: " + fileName);
            }
            byte[] bytes = inputStream.readAllBytes();
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            return load(buffer);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load network from file " + fileName, e);
        }
    }

    public int inputBucketCount() {
        return (int) Arrays.stream(INPUT_BUCKETS).distinct().count();
    }

    public static int getOutputBucket(Board board) {
        int pieceCount = Bits.count(board.getOccupied());
        int divisor = 32 / OUTPUT_BUCKETS;
        return (pieceCount - 2) / divisor;
    }

    private static Network load(ByteBuffer buffer) {

        int inputBucketCount = (int) Arrays.stream(INPUT_BUCKETS).distinct().count();

        short[][] l0PsqWeights = new short[inputBucketCount][L0_SIZE * L1_SIZE];
        Arrays.stream(l0PsqWeights).forEach(weights -> loadI16s(buffer, weights));

        byte[] l0ThreatWeights = new byte[L0_THREAT_PP_COMBINED_FEATURES * L1_SIZE];
        loadI8s(buffer, l0ThreatWeights);

        short[] l0Biases = new short[L1_SIZE];
        loadI16s(buffer, l0Biases);

        short[][] l1Weights = new short[OUTPUT_BUCKETS][L1_SIZE * L2_SIZE];
        for (int in = 0; in < L1_SIZE; in++) {
            for (int bucket = 0; bucket < OUTPUT_BUCKETS; bucket++) {
                for (int out = 0; out < L2_SIZE; out++) {
                    l1Weights[bucket][in * L2_SIZE + out] = buffer.get();
                }
            }
        }
        int[][] l1Biases = loadI32s(buffer, 1, L2_SIZE);
        int[][] l2Weights = loadI32s(buffer, L2_SIZE * 2, L3_SIZE);
        int[][] l2Biases = loadI32s(buffer, 1, L3_SIZE);

        int[][] l3Weights = loadI32s(buffer, L3_SIZE, 1);
        int[] l3Biases = new int[OUTPUT_BUCKETS];
        for (int bucket = 0; bucket < OUTPUT_BUCKETS; bucket++) {
            l3Biases[bucket] = buffer.getInt();
        }

        return new Network(
                l0PsqWeights,
                l0ThreatWeights,
                l0Biases,
                l1Weights,
                l1Biases,
                l2Weights,
                l2Biases,
                l3Weights,
                l3Biases
        );
    }

    private static void loadI8s(ByteBuffer buffer, byte[] output) {
        buffer.get(output);
    }

    private static void loadI16s(ByteBuffer buffer, short[] output) {
        buffer.asShortBuffer().get(output);
        buffer.position(buffer.position() + output.length * Short.BYTES);
    }

    private static int[][] loadI32s(ByteBuffer buffer, int inputSize, int outputSize) {
        int[][] dest = new int[OUTPUT_BUCKETS][inputSize * outputSize];
        for (int in = 0; in < inputSize; in++) {
            for (int bucket = 0; bucket < OUTPUT_BUCKETS; bucket++) {
                for (int out = 0; out < outputSize; out++) {
                    dest[bucket][in * outputSize + out] = buffer.getInt();
                }
            }
        }
        return dest;
    }

}
