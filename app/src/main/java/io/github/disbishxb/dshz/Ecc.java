package io.github.disbishxb.dshz;

import java.io.IOException;

/** Reed-Solomon recovery record: layout and parity generation. */
final class Ecc {

    static final int DEFAULT_SYMBOL = 512 * 1024;

    final int k;
    final int p;
    final int dataSymbols;
    final int rows;
    final int symbol;

    private Ecc(int k, int p, int dataSymbols, int rows, int symbol) {
        this.k = k;
        this.p = p;
        this.dataSymbols = dataSymbols;
        this.rows = rows;
        this.symbol = symbol;
    }

    long size() {
        return (long) rows * p * symbol;
    }

    static Ecc layout(long regionLen, int pct, int symbol) throws DshzException {
        if (pct <= 0 || pct > 100) {
            throw new DshzException("bad recovery pct " + pct);
        }
        if (symbol <= 0 || (symbol & 1) != 0) {
            throw new DshzException("bad symbol size " + symbol);
        }
        int k = (int) Math.floor(255.0 / (1.0 + pct / 100.0));
        if (k < 1) {
            k = 1;
        }
        if (k > 254) {
            k = 254;
        }
        int p = 255 - k;
        int dataSymbols = (int) Math.max(1, (regionLen + symbol - 1) / symbol);
        int rows = (dataSymbols + k - 1) / k;
        return new Ecc(k, p, dataSymbols, rows, symbol);
    }

    static byte[] build(SegReader region, long regionLen, int pct, int symbol) throws IOException {
        Ecc lay = layout(regionLen, pct, symbol);
        ReedSolomon rs = new ReedSolomon(lay.k, lay.p);
        long eccSize = lay.size();
        if (eccSize > Integer.MAX_VALUE) {
            throw new DshzException("recovery record too large");
        }
        byte[] parity = new byte[(int) eccSize];
        int elems = lay.symbol / 2;
        int[][] acc = new int[lay.p][elems];
        byte[] symbolBytes = new byte[lay.symbol];
        for (int r = 0; r < lay.rows; r++) {
            for (int[] row : acc) {
                java.util.Arrays.fill(row, 0);
            }
            long start = (long) r * lay.k * lay.symbol;
            for (int c = 0; c < lay.k; c++) {
                long off = start + (long) c * lay.symbol;
                if (off >= regionLen) {
                    break;
                }
                java.util.Arrays.fill(symbolBytes, (byte) 0);
                int have = (int) Math.min((long) lay.symbol, regionLen - off);
                region.seek(off);
                region.readFully(symbolBytes, 0, have);
                int[] shard = new int[elems];
                for (int e = 0; e < elems; e++) {
                    int b0 = symbolBytes[2 * e] & 0xFF;
                    int b1 = symbolBytes[2 * e + 1] & 0xFF;
                    shard[e] = (b0 << 8) | b1;
                }
                int[][] matrix = rs.matrix();
                for (int q = 0; q < lay.p; q++) {
                    int factor = matrix[lay.k + q][c];
                    int[] out = acc[q];
                    for (int e = 0; e < elems; e++) {
                        out[e] ^= Galois16.mul(factor, shard[e]);
                    }
                }
            }
            for (int q = 0; q < lay.p; q++) {
                int base = (r * lay.p + q) * lay.symbol;
                int[] row = acc[q];
                for (int e = 0; e < elems; e++) {
                    parity[base + 2 * e] = (byte) (row[e] >>> 8);
                    parity[base + 2 * e + 1] = (byte) row[e];
                }
            }
        }
        return parity;
    }
}
