package io.github.disbishxb.dshz;

/** Reed-Solomon over GF(2^16) with the same systematic matrix as reed-solomon-erasure. */
final class ReedSolomon {
    final int k;
    final int p;
    private final int[][] matrix; // (k+p) x k

    ReedSolomon(int k, int p) {
        this.k = k;
        this.p = p;
        int total = k + p;
        int[][] v = new int[total][k];
        for (int r = 0; r < total; r++) {
            int ra = Galois16.nth(r);
            for (int c = 0; c < k; c++) {
                v[r][c] = Galois16.exp(ra, c);
            }
        }
        int[][] top = new int[k][];
        for (int r = 0; r < k; r++) {
            top[r] = v[r].clone();
        }
        int[][] inv = invert(top);
        matrix = new int[total][k];
        for (int r = 0; r < total; r++) {
            for (int c = 0; c < k; c++) {
                int acc = 0;
                for (int t = 0; t < k; t++) {
                    acc ^= Galois16.mul(v[r][t], inv[t][c]);
                }
                matrix[r][c] = acc;
            }
        }
    }

    static int[][] invert(int[][] m) {
        int n = m.length;
        int[][] a = new int[n][2 * n];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                a[r][c] = m[r][c];
            }
            a[r][n + r] = 0x0001;
        }
        for (int col = 0; col < n; col++) {
            int pivot = -1;
            for (int r = col; r < n; r++) {
                if (a[r][col] != 0) {
                    pivot = r;
                    break;
                }
            }
            if (pivot < 0) {
                throw new IllegalArgumentException("singular matrix");
            }
            if (pivot != col) {
                int[] t = a[pivot];
                a[pivot] = a[col];
                a[col] = t;
            }
            int inv = Galois16.inv(a[col][col]);
            for (int c = 0; c < 2 * n; c++) {
                a[col][c] = Galois16.mul(a[col][c], inv);
            }
            for (int r = 0; r < n; r++) {
                if (r == col) {
                    continue;
                }
                int f = a[r][col];
                if (f == 0) {
                    continue;
                }
                for (int c = 0; c < 2 * n; c++) {
                    a[r][c] ^= Galois16.mul(f, a[col][c]);
                }
            }
        }
        int[][] out = new int[n][n];
        for (int r = 0; r < n; r++) {
            System.arraycopy(a[r], n, out[r], 0, n);
        }
        return out;
    }

    int[][] matrix() {
        return matrix;
    }

    /** Encodes in place; shards is (k+p) x elems. */
    void encode(int[][] shards) {
        encode(shards, null);
    }

    /** Encodes in place, skipping data shards flagged as absent (zero). */
    void encode(int[][] shards, boolean[] dataPresent) {
        int elems = shards[0].length;
        for (int j = 0; j < p; j++) {
            int[] out = shards[k + j];
            int[] row = matrix[k + j];
            for (int e = 0; e < elems; e++) {
                out[e] = 0;
            }
            for (int i = 0; i < k; i++) {
                if (dataPresent != null && !dataPresent[i]) {
                    continue;
                }
                int factor = row[i];
                int[] data = shards[i];
                for (int e = 0; e < elems; e++) {
                    out[e] ^= Galois16.mul(factor, data[e]);
                }
            }
        }
    }

    /** Selects the k present shard rows used for erasure decoding. */
    int[] picks(boolean[] present) {
        int[] pick = new int[k];
        int n = 0;
        for (int i = 0; i < k; i++) {
            if (present[i]) {
                pick[n++] = i;
            }
        }
        for (int i = 0; i < p && n < k; i++) {
            if (present[k + i]) {
                pick[n++] = k + i;
            }
        }
        if (n < k) {
            throw new IllegalArgumentException("not enough shards");
        }
        return pick;
    }

    /** Inverse of the decode matrix; row c recovers data shard c from the picked shards. */
    int[][] decoder(int[] pick) {
        int[][] square = new int[k][k];
        for (int r = 0; r < k; r++) {
            for (int c = 0; c < k; c++) {
                square[r][c] = matrix[pick[r]][c];
            }
        }
        return invert(square);
    }

    /** Reconstructs missing data shards from any k present shards (erasure decoding). */
    void decode(int[][] shards, boolean[] present) {
        int missing = 0;
        for (int i = 0; i < k; i++) {
            if (!present[i]) {
                missing++;
            }
        }
        if (missing == 0) {
            return;
        }
        if (missing > p) {
            throw new IllegalArgumentException("too many missing shards");
        }
        int elems = shards[0].length;
        int[] pick = picks(present);
        int[][] inv = decoder(pick);
        for (int c = 0; c < k; c++) {
            if (present[c]) {
                continue;
            }
            int[] row = inv[c];
            for (int e = 0; e < elems; e++) {
                int v = 0;
                for (int t = 0; t < k; t++) {
                    v ^= Galois16.mul(row[t], shards[pick[t]][e]);
                }
                shards[c][e] = v;
            }
        }
    }
}
