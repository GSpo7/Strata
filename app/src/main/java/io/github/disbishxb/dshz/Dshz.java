package io.github.disbishxb.dshz;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * DSHZ archive facade: open / list / extract / test / create.
 *
 * This library is pure Java (no native code): zstd via aircompressor,
 * Argon2id via Bouncy Castle, XChaCha20-Poly1305 and xxh3-64 implemented
 * here from the public specifications. It is intended to be vendored as a
 * git submodule into Android/desktop projects.
 */
public final class Dshz {

    public static final int METHOD_STORE = 0;
    public static final int METHOD_ZSTD = 1;

    private static final long DEFAULT_KDF_M_KIB = 65536;
    private static final long DEFAULT_KDF_ITERS = 3;
    private static final long DEFAULT_KDF_PAR = 1;

    private Dshz() {}

    // ---------------- reading ----------------

    public static Archive open(File archive, String password) throws IOException {
        return Archive.open(archive, password);
    }

    public static Archive open(File archive) throws IOException {
        return Archive.open(archive, null);
    }

    public static void extract(File archive, String password, File dest, ProgressListener listener)
            throws IOException {
        try (Archive a = open(archive, password)) {
            a.extractAll(dest, listener == null ? ProgressListener.NONE : listener);
        }
    }

    public static Archive.TestResult test(File archive, String password, ProgressListener listener)
            throws IOException {
        try (Archive a = open(archive, password)) {
            return a.test(listener == null ? ProgressListener.NONE : listener);
        }
    }

    /**
     * Repairs a damaged archive using its recovery volumes and recovery record.
     */
    public static void repair(File archive, ProgressListener listener) throws IOException {
        Repair.run(archive, listener);
    }

    // ---------------- writing ----------------

    public static final class CreateOptions {
        public int method = METHOD_ZSTD;
        public int level = 12;      // zstd level (informational for the Java compressor)
        public int blockExp = 2;    // block = 1 MiB << exp (default 4 MiB)
        public char[] password;     // may be null
        public boolean encryptNames = true;
        public long volumeSize;     // 0 = single volume
        public boolean stream;      // stream-mode flag (no recovery possible)
        public int recoveryPct;     // recovery record percentage, 0 = none
        public int recoveryVols;    // recovery volume count, 0 = none

        public CreateOptions() {}
    }

    public static void create(File archive, Collection<File> inputs,
                              CreateOptions opts, ProgressListener listener) throws IOException {
        if (opts.stream && opts.volumeSize > 0) {
            throw new DshzException("stream mode does not support volumes");
        }
        if (opts.stream && opts.recoveryPct > 0) {
            throw new DshzException("stream mode does not support recovery records");
        }
        byte[] uuid = Crypto.random(16);
        VolWriter w = VolWriter.file(archive, opts.volumeSize, uuid);
        List<Path> vols;
        try {
            writeCore(w, inputs, opts, listener);
            vols = w.finish();
        } finally {
            w.close();
        }
        if (opts.recoveryVols > 0 && !vols.isEmpty()) {
            Recovery.buildVolumes(vols, opts.recoveryVols, Ecc.DEFAULT_SYMBOL, uuid, listener);
        }
    }

    /** Stream-mode creation on a non-seekable output (pipe). */
    public static void create(OutputStream out, Collection<File> inputs,
                              CreateOptions opts, ProgressListener listener) throws IOException {
        if (opts.volumeSize > 0) {
            throw new DshzException("stream mode does not support volumes");
        }
        byte[] uuid = Crypto.random(16);
        VolWriter w = VolWriter.stream(out, uuid);
        CreateOptions copy = optsCopy(opts);
        copy.stream = true;
        writeCore(w, inputs, copy, listener);
        w.close();
    }

    private static CreateOptions optsCopy(CreateOptions o) {
        CreateOptions c = new CreateOptions();
        c.method = o.method;
        c.level = o.level;
        c.blockExp = o.blockExp;
        c.password = o.password;
        c.encryptNames = o.encryptNames;
        c.volumeSize = o.volumeSize;
        c.stream = o.stream;
        return c;
    }

    private static final class Rec {
        final Entry entry;
        final Path fs;

        Rec(Entry entry, Path fs) {
            this.entry = entry;
            this.fs = fs;
        }
    }

    private static void writeCore(VolWriter w, Collection<File> inputs,
                                  CreateOptions opts, ProgressListener listener) throws IOException {
        if (opts.method != METHOD_STORE && opts.method != METHOD_ZSTD) {
            throw new DshzException("bad method " + opts.method);
        }
        if (opts.blockExp > 6) {
            throw new DshzException("block size max 64 MiB");
        }
        ProgressListener pl = listener == null ? ProgressListener.NONE : listener;

        byte[] uuid = w.uuidCopy();
        byte[] salt = opts.password != null ? Crypto.random(16) : new byte[16];
        byte[] key = opts.password != null
                ? Crypto.deriveKey(opts.password, salt, DEFAULT_KDF_M_KIB, DEFAULT_KDF_ITERS, DEFAULT_KDF_PAR)
                : null;
        boolean namesEnc = opts.encryptNames && key != null;
        int flags = 0;
        if (namesEnc) {
            flags |= Fmt.FLAG_NAMES_ENCRYPTED;
        }
        if (opts.stream) {
            flags |= Fmt.FLAG_STREAM_MODE;
        }
        if (opts.recoveryPct > 0) {
            flags |= Fmt.FLAG_HAS_ECC;
        }

        Fmt.StreamHeader sh = new Fmt.StreamHeader();
        sh.flags = flags;
        sh.method = opts.method;
        sh.level = opts.level;
        sh.kdf = key != null ? Fmt.KDF_ARGON2ID : Fmt.KDF_NONE;
        sh.blockExp = opts.blockExp;
        sh.uuid = uuid.clone();
        sh.salt = salt;
        sh.kdfMKib = DEFAULT_KDF_M_KIB;
        sh.kdfIters = DEFAULT_KDF_ITERS;
        sh.kdfPar = DEFAULT_KDF_PAR;
        sh.recoveryPct = opts.recoveryPct;
        sh.recoveryVols = opts.recoveryVols;
        w.writeAll(sh.encode());

        List<Rec> recs = collect(inputs);
        long block = Fmt.blockSize(opts.blockExp);
        byte[] chunk = new byte[(int) block];
        long rawTotal = 0;
        long storedTotal = 0;

        for (Rec r : recs) {
            Entry e = r.entry;
            if (e.isDir() || e.isSymlink()) {
                continue;
            }
            e.method = opts.method;
            e.level = opts.level;
            e.dataOffset = w.streamLen();
            long stored = 0;
            try (InputStream in = new FileInputStream(r.fs.toFile())) {
                int n;
                while ((n = in.read(chunk)) > 0) {
                    byte[] data = Arrays.copyOf(chunk, n);
                    byte[] compressed = opts.method == METHOD_ZSTD
                            ? ZstdCodec.compress(data, opts.level)
                            : data;
                    byte[] nonce = key != null ? Crypto.random(Crypto.NONCE_LEN) : new byte[Crypto.NONCE_LEN];
                    byte[] payload = key != null ? Crypto.encrypt(key, nonce, compressed) : compressed;
                    Fmt.FrameHeader fh = new Fmt.FrameHeader();
                    fh.type = Fmt.FRAME_DATA;
                    fh.encrypted = key != null;
                    fh.storedLen = payload.length;
                    fh.rawLen = n;
                    fh.payloadXxh3 = Xxh3.hash(payload);
                    fh.nonce = nonce;
                    w.writeAll(fh.encode());
                    w.writeAll(payload);
                    stored += payload.length;
                }
            }
            e.storedSize = stored;
            rawTotal += e.rawSize;
            storedTotal += stored;
            pl.onMessage("added " + e.path + " (" + e.rawSize + " bytes)");
        }

        // END frame
        Fmt.FrameHeader end = new Fmt.FrameHeader();
        end.type = Fmt.FRAME_END;
        end.payloadXxh3 = Xxh3.hash(new byte[0]);
        w.writeAll(end.encode());

        // central directory
        long cdOffset = w.streamLen();
        List<Entry> entries = new ArrayList<>(recs.size());
        for (Rec r : recs) {
            entries.add(r.entry);
        }
        Fmt.Cd cd = (key != null && namesEnc)
                ? Fmt.Cd.encrypted(entries, key)
                : Fmt.Cd.plain(entries);
        byte[] cdBytes = cd.encode();
        w.writeAll(cdBytes);
        long cdEnd = w.streamLen();

        byte[] eccBytes = null;
        long eccXxh3 = 0L;
        if (opts.recoveryPct > 0) {
            SegReader region = w.segReader();
            try {
                eccBytes = Ecc.build(region, cdEnd, opts.recoveryPct, Ecc.DEFAULT_SYMBOL);
            } finally {
                region.close();
            }
            eccXxh3 = Xxh3.hash(eccBytes);
            w.writeAll(eccBytes);
        }

        // footer, twice
        Fmt.Footer footer = new Fmt.Footer();
        footer.namesEncrypted = namesEnc;
        footer.cdOffset = cdOffset;
        footer.cdSize = cdBytes.length;
        footer.cdXxh3 = cd.xxh3;
        footer.hasEcc = eccBytes != null;
        footer.eccOffset = eccBytes != null ? cdEnd : 0L;
        footer.eccSize = eccBytes != null ? eccBytes.length : 0L;
        footer.eccXxh3 = eccXxh3;
        footer.uuid = uuid.clone();
        footer.payloadLen = w.streamLen() + 2L * Fmt.FOOTER_SIZE;
        byte[] fb = footer.encode();
        w.writeAll(fb);
        w.writeAll(fb);
        pl.onMessage("created " + entries.size() + " entries, " + rawTotal + " -> " + storedTotal + " bytes");
    }

    static List<Rec> collect(Collection<File> inputs) throws IOException {
        List<Rec> out = new ArrayList<>();
        for (File f : inputs) {
            String root = f.getPath().equals(".") ? "" : f.getName();
            walk(f, root, out);
        }
        out.sort(Comparator.comparing(a -> a.entry.path));
        return out;
    }

    private static void walk(File p, String rel, List<Rec> out) throws IOException {
        Path pp = p.toPath();
        if (Files.isSymbolicLink(pp)) {
            try {
                String target = Files.readSymbolicLink(pp).toString();
                out.add(new Rec(
                        new Entry(rel, Fmt.ENTRY_SYMLINK, 0777, mtime(p), 0, 0, 0, METHOD_STORE, 0, target),
                        pp));
                return;
            } catch (IOException ignored) {
                // treat as a regular file below
            }
        }
        if (p.isDirectory()) {
            if (!rel.isEmpty()) {
                out.add(new Rec(
                        new Entry(rel, Fmt.ENTRY_DIR, mode(p), mtime(p), 0, 0, 0, METHOD_STORE, 0, null),
                        pp));
            }
            File[] kids = p.listFiles();
            if (kids != null) {
                Arrays.sort(kids, Comparator.comparing(File::getName));
                for (File k : kids) {
                    String cr = rel.isEmpty() ? k.getName() : rel + "/" + k.getName();
                    walk(k, cr, out);
                }
            }
            return;
        }
        if (p.isFile()) {
            out.add(new Rec(
                    new Entry(rel, 0, mode(p), mtime(p), 0, p.length(), 0, METHOD_STORE, 0, null),
                    pp));
        }
    }

    private static long mtime(File f) {
        try {
            return Files.getLastModifiedTime(f.toPath()).to(TimeUnit.SECONDS);
        } catch (IOException e) {
            return 0;
        }
    }

    private static int mode(File f) {
        try {
            return Files.getPosixFilePermissions(f.toPath())
                    .stream().mapToInt(Dshz::permBit).sum();
        } catch (Exception e) {
            return 0;
        }
    }

    private static int permBit(PosixFilePermission p) {
        switch (p) {
            case OWNER_READ: return 0400;
            case OWNER_WRITE: return 0200;
            case OWNER_EXECUTE: return 0100;
            case GROUP_READ: return 0040;
            case GROUP_WRITE: return 0020;
            case GROUP_EXECUTE: return 0010;
            case OTHERS_READ: return 0004;
            case OTHERS_WRITE: return 0002;
            case OTHERS_EXECUTE: return 0001;
            default: return 0;
        }
    }
}
