package io.github.disbishxb.dshz;

/** GF(2^8) tables and GF(2^16) arithmetic compatible with reed-solomon-erasure. */
final class Galois16 {
    static final int[] LOG = new int[256];
    static final int[] EXP = new int[512];

    static {
        int b = 1;
        for (int i = 0; i < 255; i++) {
            LOG[b] = i;
            EXP[i] = b;
            EXP[i + 255] = b;
            b <<= 1;
            if ((b & 0x100) != 0) {
                b ^= 0x11D;
            }
        }
    }

    private Galois16() {}

    static int g8mul(int a, int b) {
        return a == 0 || b == 0 ? 0 : EXP[LOG[a] + LOG[b]];
    }

    static int g8div(int a, int b) {
        return a == 0 ? 0 : EXP[(LOG[a] - LOG[b] + 255) % 255];
    }

    static int g8exp(int a, int n) {
        if (n == 0) {
            return 1;
        }
        return a == 0 ? 0 : EXP[(LOG[a] * (n % 255)) % 255];
    }

    static int add(int a, int b) {
        return a ^ b;
    }

    static int mul(int a, int b) {
        int a0 = a >>> 8;
        int a1 = a & 0xFF;
        int b0 = b >>> 8;
        int b1 = b & 0xFF;
        int x0 = g8mul(a0, b0);
        int x1 = g8mul(a1, b0) ^ g8mul(a0, b1);
        int x2 = g8mul(a1, b1);
        x1 ^= g8mul(2, x0);
        x2 ^= g8mul(128, x0);
        return (x1 << 8) | x2;
    }

    static int inv(int a) {
        return exp(a, 65534);
    }

    static int div(int a, int b) {
        return mul(a, inv(b));
    }

    static int exp(int a, int n) {
        if (n == 0) {
            return 0x0001;
        }
        int result = 0x0001;
        int base = a;
        int e = n;
        while (e > 0) {
            if ((e & 1) != 0) {
                result = mul(result, base);
            }
            base = mul(base, base);
            e >>= 1;
        }
        return result;
    }

    static int nth(int n) {
        return ((n >> 8) & 0xFF) << 8 | (n & 0xFF);
    }
}
