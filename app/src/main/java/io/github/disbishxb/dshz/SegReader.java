package io.github.disbishxb.dshz;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

/** Random access over the concatenated payloads of a set of volumes. */
final class SegReader implements Closeable {

    private final List<RandomAccessFile> files = new ArrayList<>();
    private final long[] starts;
    private final long[] lens;
    private final long total;
    private int cur;

    private SegReader(List<File> paths, List<Long> lengths) throws IOException {
        int n = paths.size();
        starts = new long[n];
        lens = new long[n];
        long off = 0;
        for (int i = 0; i < n; i++) {
            files.add(new RandomAccessFile(paths.get(i), "r"));
            starts[i] = off;
            lens[i] = lengths.get(i);
            off += lengths.get(i);
        }
        total = off;
    }

    static SegReader ofVolumes(List<File> paths, List<Long> lengths) throws IOException {
        return new SegReader(paths, lengths);
    }

    long total() {
        return total;
    }

    void seek(long off) throws IOException {
        if (off > total) {
            throw DshzException.corrupt("seek " + off + " beyond " + total);
        }
        int c = 0;
        while (c + 1 < files.size() && starts[c + 1] <= off) {
            c++;
        }
        cur = c;
        files.get(c).seek(Fmt.VOLUME_HEADER_SIZE + (off - starts[c]));
    }

    void readFully(byte[] buf, int off, int len) throws IOException {
        int filled = 0;
        while (filled < len) {
            if (cur >= files.size()) {
                throw DshzException.corrupt("unexpected end of stream");
            }
            long volEnd = starts[cur] + lens[cur];
            long posInVol = files.get(cur).getFilePointer() - Fmt.VOLUME_HEADER_SIZE;
            long pos = starts[cur] + posInVol;
            if (pos >= volEnd) {
                cur++;
                if (cur >= files.size()) {
                    throw DshzException.corrupt("unexpected end of stream");
                }
                files.get(cur).seek(Fmt.VOLUME_HEADER_SIZE);
                continue;
            }
            int avail = (int) Math.min(volEnd - pos, len - filled);
            files.get(cur).readFully(buf, off + filled, avail);
            filled += avail;
        }
    }

    @Override
    public void close() throws IOException {
        for (RandomAccessFile f : files) {
            f.close();
        }
    }
}
