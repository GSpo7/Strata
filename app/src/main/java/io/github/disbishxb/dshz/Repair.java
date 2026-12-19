package io.github.disbishxb.dshz;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Damage detection and repair: recovery-volume rebuild plus recovery-record repair. */
final class Repair {

    static final class Result {
        int volumesRebuilt;
        int symbolsRepaired;
        boolean eccUsed;
    }

    private Repair() {}

    static Result run(File archive, ProgressListener listener) throws IOException {
        ProgressListener pl = listener == null ? ProgressListener.NONE : listener;
        Result result = new Result();
        VolSet set = VolSet.discover(archive);
        int declared = set.declaredVolumes();
        if (declared <= 0) {
            throw new DshzException("no volumes found");
        }
        boolean[] present = verify(set);
        List<Integer> missing = missing(present);
        if (!missing.isEmpty()) {
            if (set.recovery.isEmpty()) {
                pl.onMessage("volumes " + missing + " corrupt and no recovery volumes; trying recovery record");
            } else {
                pl.onMessage("rebuilding volumes " + missing);
                result.volumesRebuilt = rebuild(set, missing, present, pl);
                set = VolSet.discover(archive);
                present = verify(set);
                if (!missing(present).isEmpty()) {
                    throw new DshzException("volumes still damaged: " + missing(present));
                }
            }
        }
        SegReader stream = set.stream();
        try {
            long total = stream.total();
            Fmt.Footer footer = locateFooter(stream, total);
            result.eccUsed = repairRecord(set, stream, footer, pl);
            if (!result.eccUsed) {
                pl.onMessage("no damage detected in the protected region");
            }
        } finally {
            stream.close();
        }
        pl.onMessage("no damage detected");
        return result;
    }

    private static List<Integer> missing(boolean[] present) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < present.length; i++) {
            if (!present[i]) {
                out.add(i);
            }
        }
        return out;
    }

    private static boolean[] verify(VolSet set) throws IOException {
        boolean[] present = new boolean[set.declaredVolumes()];
        for (VolSet.DataVolume v : set.data) {
            if (v.index < 0 || v.index >= present.length) {
                continue;
            }
            present[v.index] = v.hashMatches();
        }
        return present;
    }

    private static int rebuild(VolSet set, List<Integer> missing, boolean[] present, ProgressListener pl)
            throws IOException {
        if (set.recovery.isEmpty()) {
            throw new DshzException("no recovery volumes");
        }
        Fmt.RecoveryHeader r0 = set.recovery.get(0).header;
        int v = r0.dataVols;
        int p = r0.parityVols;
        int slice = r0.sliceSize;
        if (slice <= 0 || (slice & 1) != 0) {
            throw new DshzException("bad recovery slice size " + slice);
        }
        int slices = (int) (r0.protectedLen / slice);
        ReedSolomon rs = new ReedSolomon(v, p);
        File[] outs = new File[v];
        List<Fmt.RecoveryHeader> heads = new ArrayList<>();
        List<File> recv = new ArrayList<>();
        for (VolSet.RecoveryVolume rv : set.recovery) {
            if (rv.header.parityIndex < p) {
                recv.add(rv.path);
                heads.add(rv.header);
            }
        }
        String revName = set.recovery.get(0).path.getName();
        int cut = revName.lastIndexOf(".rev");
        String base = cut >= 0 ? revName.substring(0, cut) : revName;
        File parent = set.recovery.get(0).path.getParentFile();
        for (int mi : missing) {
            File f = base.endsWith(".dshz")
                    ? new File(parent, base)
                    : new File(parent, base + ".dshz." + String.format("%03d", mi + 1));
            try (RandomAccessFile ignored = new RandomAccessFile(f, "rw")) {
                ignored.setLength(0);
            }
            outs[mi] = f;
        }
        byte[] buf = new byte[(v + p) * slice];
        int elems = slice / 2;
        try {
            for (int j = 0; j < slices; j++) {
                Arrays.fill(buf, (byte) 0);
                long fileOff = (long) j * slice;
                for (VolSet.DataVolume dv : set.data) {
                    if (dv.index < 0 || dv.index >= v || !present[dv.index]) {
                        continue;
                    }
                    int have = (int) Math.min(slice, dv.protectedLen() - fileOff);
                    if (have > 0) {
                        try (RandomAccessFile in = new RandomAccessFile(dv.path, "r")) {
                            in.seek(fileOff);
                            in.readFully(buf, dv.index * slice, have);
                        }
                    }
                }
                for (int q = 0; q < p; q++) {
                    int have = (int) Math.min(slice, heads.get(q).payloadLen - fileOff);
                    if (have > 0) {
                        try (RandomAccessFile in = new RandomAccessFile(recv.get(q), "r")) {
                            in.seek(Fmt.RECOVERY_HEADER_SIZE + fileOff);
                            in.readFully(buf, (v + q) * slice, have);
                        }
                    }
                }
                int[][] shards = new int[v + p][elems];
                boolean[] shardPresent = new boolean[v + p];
                for (int i = 0; i < v + p; i++) {
                    shardPresent[i] = i >= v || present[i];
                    for (int e = 0; e < elems; e++) {
                        int b0 = buf[i * slice + 2 * e] & 0xFF;
                        int b1 = buf[i * slice + 2 * e + 1] & 0xFF;
                        shards[i][e] = (b0 << 8) | b1;
                    }
                }
                rs.decode(shards, shardPresent);
                for (int mi : missing) {
                    for (int e = 0; e < elems; e++) {
                        buf[mi * slice + 2 * e] = (byte) (shards[mi][e] >>> 8);
                        buf[mi * slice + 2 * e + 1] = (byte) shards[mi][e];
                    }
                }
                for (int mi : missing) {
                    try (RandomAccessFile out = new RandomAccessFile(outs[mi], "rw")) {
                        out.seek(fileOff);
                        out.write(buf, mi * slice, slice);
                    }
                }
                if ((j & 0xff) == 0) {
                    pl.onMessage("rebuild slice " + (j + 1) + "/" + slices);
                }
            }
        } finally {
            for (File f : outs) {
                if (f != null) {
                    try {
                        RandomAccessFile raf = new RandomAccessFile(f, "rw");
                        byte[] hb = new byte[Fmt.VOLUME_HEADER_SIZE];
                        raf.readFully(hb);
                        Fmt.VolumeHeader h = Fmt.VolumeHeader.parse(hb, 0);
                        raf.setLength(Fmt.VOLUME_HEADER_SIZE + h.payloadLen);
                        raf.close();
                    } catch (IOException ignored) {
                        // leave the volume as written
                    }
                }
            }
        }
        return missing.size();
    }

    private static boolean repairRecord(VolSet set, SegReader stream, Fmt.Footer footer,
                                        ProgressListener pl) throws IOException {
        if (!footer.hasEcc || footer.eccSize <= 0) {
            return false;
        }
        byte[] shBytes = new byte[Fmt.STREAM_HEADER_SIZE];
        stream.seek(0);
        stream.readFully(shBytes, 0, shBytes.length);
        Fmt.StreamHeader sh;
        try {
            sh = Fmt.StreamHeader.parse(shBytes, 0);
        } catch (DshzException e) {
            throw new DshzException("stream header damaged; cannot locate the recovery record");
        }
        if (sh.recoveryPct <= 0) {
            throw new DshzException("recovery record percentage missing");
        }
        Ecc lay = Ecc.layout(footer.eccOffset, sh.recoveryPct, Ecc.DEFAULT_SYMBOL);
        if (footer.eccSize != lay.size()) {
            throw new DshzException("recovery record size mismatch");
        }
        if (footer.eccSize > Integer.MAX_VALUE) {
            throw new DshzException("recovery record too large");
        }
        byte[] ecc = new byte[(int) footer.eccSize];
        stream.seek(footer.eccOffset);
        stream.readFully(ecc, 0, ecc.length);
        if (Xxh3.hash(ecc) != footer.eccXxh3) {
            throw new DshzException("recovery record damaged");
        }
        long cdEnd = footer.cdOffset + footer.cdSize;
        List<long[]> bad = new ArrayList<>();
        long pos = Fmt.STREAM_HEADER_SIZE;
        boolean headerOk;
        try {
            Fmt.StreamHeader.parse(shBytes, 0);
            headerOk = true;
        } catch (DshzException e) {
            headerOk = false;
        }
        if (!headerOk) {
            bad.add(new long[]{0, Fmt.STREAM_HEADER_SIZE});
        }
        while (pos + Fmt.FRAME_HEADER_SIZE <= footer.cdOffset) {
            byte[] fh = new byte[Fmt.FRAME_HEADER_SIZE];
            stream.seek(pos);
            stream.readFully(fh, 0, fh.length);
            int type = fh[0] & 0xFF;
            if (type != Fmt.FRAME_DATA && type != Fmt.FRAME_END && type != Fmt.FRAME_PAD) {
                bad.add(new long[]{pos, Math.min(pos + Fmt.FRAME_HEADER_SIZE, footer.cdOffset)});
                pos += Fmt.FRAME_HEADER_SIZE;
                continue;
            }
            long stored = LE.u32(fh, 4) & 0xFFFFFFFFL;
            long payloadXxh3 = LE.u64(fh, 12);
            long payloadStart = pos + Fmt.FRAME_HEADER_SIZE;
            if (payloadStart + stored > footer.cdOffset) {
                bad.add(new long[]{pos, footer.cdOffset});
                break;
            }
            if (stored > 0) {
                if (stored > Integer.MAX_VALUE) {
                    throw new DshzException("frame too large to repair");
                }
                byte[] payload = new byte[(int) stored];
                stream.seek(payloadStart);
                stream.readFully(payload, 0, payload.length);
                if (Xxh3.hash(payload) != payloadXxh3) {
                    bad.add(new long[]{payloadStart, payloadStart + stored});
                }
            }
            pos = payloadStart + stored;
            if (type == Fmt.FRAME_END) {
                pos = footer.cdOffset;
                break;
            }
        }
        if (footer.cdSize > 0 && footer.cdSize <= Integer.MAX_VALUE) {
            byte[] cd = new byte[(int) footer.cdSize];
            stream.seek(footer.cdOffset);
            stream.readFully(cd, 0, cd.length);
            boolean cdOk;
            try {
                Fmt.Cd.parse(cd);
                cdOk = true;
            } catch (DshzException e) {
                cdOk = false;
            }
            if (!cdOk || Xxh3.hash(cd) != footer.cdXxh3) {
                bad.add(new long[]{footer.cdOffset, cdEnd});
            }
        }
        if (bad.isEmpty()) {
            return false;
        }
        int k = lay.k;
        int p = lay.p;
        int sym = lay.symbol;
        int elems = sym / 2;
        ReedSolomon rs = new ReedSolomon(k, p);
        int repaired = 0;
        for (int row = 0; row < lay.rows; row++) {
            long rowStart = (long) row * k * sym;
            long rowEnd = Math.min(footer.eccOffset, rowStart + (long) k * sym);
            if (rowStart >= rowEnd) {
                break;
            }
            boolean[] badCol = new boolean[k];
            boolean any = false;
            for (long[] range : bad) {
                long s = Math.max(range[0], rowStart);
                long e = Math.min(range[1], rowEnd);
                if (s >= e) {
                    continue;
                }
                int c0 = (int) ((s - rowStart) / sym);
                int c1 = (int) ((e - rowStart - 1) / sym);
                for (int c = Math.max(0, c0); c <= c1 && c < k; c++) {
                    badCol[c] = true;
                    any = true;
                }
            }
            if (!any) {
                continue;
            }
            boolean[] present = new boolean[k + p];
            for (int c = 0; c < k; c++) {
                present[c] = !badCol[c];
            }
            for (int q = 0; q < p; q++) {
                present[k + q] = true;
            }
            int[] pick = rs.picks(present);
            int[][] inv = rs.decoder(pick);
            int chunkElems = 8192;
            for (int startE = 0; startE < elems; startE += chunkElems) {
                int n = Math.min(chunkElems, elems - startE);
                int[][] y = new int[k][n];
                for (int t = 0; t < k; t++) {
                    int idx = pick[t];
                    if (idx < k) {
                        long shardBase = rowStart + (long) idx * sym;
                        long shardLen = Math.max(0, Math.min(rowEnd, shardBase + sym) - shardBase);
                        int byteStart = 2 * startE;
                        if (byteStart < shardLen) {
                            int bytes = (int) Math.min(2L * n, shardLen - byteStart);
                            byte[] buf = new byte[bytes];
                            stream.seek(shardBase + byteStart);
                            stream.readFully(buf, 0, bytes);
                            for (int e2 = 0; e2 < bytes / 2; e2++) {
                                y[t][e2] = ((buf[2 * e2] & 0xFF) << 8) | (buf[2 * e2 + 1] & 0xFF);
                            }
                        }
                    } else {
                        int q = idx - k;
                        int base = (row * p + q) * sym + 2 * startE;
                        for (int e2 = 0; e2 < n; e2++) {
                            y[t][e2] = ((ecc[base + 2 * e2] & 0xFF) << 8) | (ecc[base + 2 * e2 + 1] & 0xFF);
                        }
                    }
                }
                for (int c = 0; c < k; c++) {
                    if (!badCol[c]) {
                        continue;
                    }
                    int[] rowv = inv[c];
                    int[] x = new int[n];
                    for (int e2 = 0; e2 < n; e2++) {
                        int v = 0;
                        for (int t = 0; t < k; t++) {
                            v ^= Galois16.mul(rowv[t], y[t][e2]);
                        }
                        x[e2] = v;
                    }
                    long symBase = rowStart + (long) c * sym;
                    for (long[] range : bad) {
                        long s = Math.max(range[0], symBase + 2L * startE);
                        long e = Math.min(range[1], symBase + 2L * (startE + n));
                        if (s >= e) {
                            continue;
                        }
                        int firstElem = (int) ((s - symBase) / 2);
                        int lastElem = (int) ((e - symBase - 1) / 2);
                        if (lastElem < firstElem) {
                            continue;
                        }
                        int count = lastElem - firstElem + 1;
                        byte[] patch = new byte[count * 2];
                        for (int k2 = 0; k2 < count; k2++) {
                            int elem = firstElem + k2 - startE;
                            if (elem < 0 || elem >= n) {
                                continue;
                            }
                            patch[2 * k2] = (byte) (x[elem] >>> 8);
                            patch[2 * k2 + 1] = (byte) x[elem];
                        }
                        writeStream(set, symBase + 2L * firstElem, patch);
                    }
                }
            }
            repaired++;
            pl.onMessage("repaired row " + (row + 1));
        }
        return repaired > 0;
    }

    private static void writeStream(VolSet set, long off, byte[] data) throws IOException {
        long cursor = 0;
        for (VolSet.DataVolume dv : set.data) {
            long start = cursor;
            long end = cursor + dv.header.payloadLen;
            if (off < end && off + data.length > start) {
                long s = Math.max(off, start);
                long e = Math.min(off + data.length, end);
                int srcOff = (int) (s - off);
                int n = (int) (e - s);
                try (RandomAccessFile f = new RandomAccessFile(dv.path, "rw")) {
                    f.seek(Fmt.VOLUME_HEADER_SIZE + (s - start));
                    f.write(data, srcOff, n);
                }
            }
            cursor = end;
        }
    }

    static Fmt.Footer locateFooter(SegReader r, long total) throws IOException {
        if (total < Fmt.STREAM_HEADER_SIZE + Fmt.FOOTER_SIZE + 12) {
            throw new DshzException("archive too small");
        }
        r.seek(total - 12);
        byte[] tail = new byte[12];
        r.readFully(tail, 0, 12);
        if (Fmt.matches(tail, 4, Fmt.MAGIC_END)) {
            long flen = LE.u32(tail, 0);
            if (flen == Fmt.FOOTER_SIZE) {
                r.seek(total - flen);
                byte[] fb = new byte[(int) flen];
                r.readFully(fb, 0, fb.length);
                try {
                    return Fmt.Footer.parse(fb, 0);
                } catch (DshzException ignored) {
                    // fall through to backward scan
                }
            }
        }
        int window = (int) Math.min(1 << 20, total);
        r.seek(total - window);
        byte[] buf = new byte[window];
        r.readFully(buf, 0, window);
        for (int i = buf.length - Fmt.FOOTER_SIZE; i >= 0; i--) {
            if (Fmt.matches(buf, i, Fmt.MAGIC_FOOTER)) {
                try {
                    return Fmt.Footer.parse(buf, i);
                } catch (DshzException ignored) {
                    // keep scanning
                }
            }
        }
        throw new DshzException("corrupt archive: footer not found");
    }

    static final class VolSet {
        final List<DataVolume> data = new ArrayList<>();
        final List<RecoveryVolume> recovery = new ArrayList<>();

        static final class DataVolume {
            File path;
            int index;
            Fmt.VolumeHeader header;
            long protectedLen;

            long protectedLen() {
                return Fmt.VOLUME_HEADER_SIZE + header.payloadLen;
            }

            boolean hashMatches() throws IOException {
                Xxh3State state = new Xxh3State();
                byte[] buf = new byte[1 << 16];
                try (RandomAccessFile f = new RandomAccessFile(path, "r")) {
                    long left = header.payloadLen;
                    f.seek(Fmt.VOLUME_HEADER_SIZE);
                    while (left > 0) {
                        int n = (int) Math.min(buf.length, left);
                        f.readFully(buf, 0, n);
                        state.update(buf, 0, n);
                        left -= n;
                    }
                }
                return state.digest() == header.payloadXxh3;
            }
        }

        static final class RecoveryVolume {
            File path;
            Fmt.RecoveryHeader header;
        }

        int declaredVolumes() {
            if (!data.isEmpty()) {
                return Math.max(1, data.get(0).header.volCount);
            }
            if (!recovery.isEmpty()) {
                return Math.max(1, recovery.get(0).header.dataVols);
            }
            return 0;
        }

        SegReader stream() throws IOException {
            List<File> paths = new ArrayList<>();
            List<Long> lens = new ArrayList<>();
            for (int i = 0; i < declaredVolumes(); i++) {
                DataVolume found = null;
                for (DataVolume dv : data) {
                    if (dv.index == i) {
                        found = dv;
                        break;
                    }
                }
                if (found == null) {
                    throw new DshzException("volume " + (i + 1) + " missing");
                }
                paths.add(found.path);
                lens.add(found.header.payloadLen);
            }
            return SegReader.ofVolumes(paths, lens);
        }

        static VolSet discover(File arg) throws IOException {
            VolSet set = new VolSet();
            String name = arg.getName();
            File parent = arg.getParentFile() != null ? arg.getParentFile() : new File(".");
            int i = name.lastIndexOf(".dshz.");
            String base = null;
            if (i >= 0) {
                String digits = name.substring(i + 6);
                if (digits.length() >= 3 && digits.chars().allMatch(Character::isDigit)) {
                    base = name.substring(0, i);
                }
            }
            if (base == null && new File(parent, name + ".001").isFile()) {
                base = name.endsWith(".dshz") ? name.substring(0, name.length() - 5) : name;
            }
            if (base == null) {
                DataVolume dv = readData(arg, -2);
                dv.index = 0;
                set.data.add(dv);
                set.scanRecovery(parent, name + ".rev");
            } else {
                File[] files = parent.listFiles();
                if (files != null) {
                    for (File f : files) {
                        String fn = f.getName();
                        String prefix = base + ".dshz.";
                        if (!fn.startsWith(prefix)) {
                            continue;
                        }
                        String digits = fn.substring(prefix.length());
                        if (digits.length() < 3 || !digits.chars().allMatch(Character::isDigit)) {
                            continue;
                        }
                        int idx = Integer.parseInt(digits);
                        if (idx < 1 || idx > 65535) {
                            continue;
                        }
                        DataVolume dv = readData(f, idx - 1);
                        dv.index = idx - 1;
                        set.data.add(dv);
                    }
                }
                set.scanRecovery(parent, base + ".rev");
            }
            return set;
        }

        private void scanRecovery(File parent, String prefix) throws IOException {
            File[] files = parent.listFiles();
            if (files == null) {
                return;
            }
            for (File f : files) {
                String fn = f.getName();
                if (!fn.startsWith(prefix)) {
                    continue;
                }
                String digits = fn.substring(prefix.length());
                if (digits.length() < 2 || !digits.chars().allMatch(Character::isDigit)) {
                    continue;
                }
                byte[] hb = new byte[Fmt.RECOVERY_HEADER_SIZE];
                try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
                    raf.readFully(hb);
                }
                RecoveryVolume rv = new RecoveryVolume();
                rv.path = f;
                rv.header = Fmt.RecoveryHeader.parse(hb, 0);
                recovery.add(rv);
            }
        }

        private static DataVolume readData(File f, int expectIndex) throws IOException {
            DataVolume dv = new DataVolume();
            dv.path = f;
            byte[] hb = new byte[Fmt.VOLUME_HEADER_SIZE];
            try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
                raf.readFully(hb);
            }
            dv.header = Fmt.VolumeHeader.parse(hb, 0);
            dv.protectedLen = Fmt.VOLUME_HEADER_SIZE + dv.header.payloadLen;
            return dv;
        }
    }
}
