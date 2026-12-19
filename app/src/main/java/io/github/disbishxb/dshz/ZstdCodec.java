package io.github.disbishxb.dshz;

import com.github.luben.zstd.Zstd;

import java.io.IOException;

/**
 * zstd codec backed by zstd-jni, whose native library ships with the host
 * application. The pure-Java air compressor codec is not used here because it
 * relies on sun.misc.Unsafe fields that Android does not expose.
 */
final class ZstdCodec {

    private static final int DEFAULT_LEVEL = 12;

    private ZstdCodec() {}

    static byte[] compress(byte[] data) {
        return compress(data, DEFAULT_LEVEL);
    }

    static byte[] compress(byte[] data, int level) {
        int effective = level < 1 ? 1 : Math.min(level, 22);
        return Zstd.compress(data, effective);
    }

    static byte[] decompress(byte[] data, int rawLen) throws IOException {
        byte[] out;
        try {
            out = Zstd.decompress(data, rawLen);
        } catch (RuntimeException e) {
            throw DshzException.corrupt("zstd: " + e.getMessage());
        }
        if (out.length != rawLen) {
            throw DshzException.corrupt(
                    "decompressed chunk size " + out.length + " != expected " + rawLen);
        }
        return out;
    }
}
