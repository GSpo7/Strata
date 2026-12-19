package io.github.disbishxb.dshz;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Recovery volume creation (RAR-style `.revNN` parity volumes). */
final class Recovery {

    private Recovery() {}

    static List<Path> buildVolumes(List<Path> dataVols, int parity, int slice,
                                   byte[] uuid, ProgressListener listener)
            throws IOException {
        int v = dataVols.size();
        if (parity <= 0 || v == 0) {
            return new ArrayList<>();
        }
        if (v + parity > 65535) {
            throw new DshzException("too many volumes for RS(2^16)");
        }
        ReedSolomon rs = new ReedSolomon(v, parity);
        List<Fmt.VolumeHeader> heads = new ArrayList<>();
        for (Path p : dataVols) {
            byte[] hb = new byte[Fmt.VOLUME_HEADER_SIZE];
            try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(p.toFile(), "r")) {
                f.readFully(hb);
            }
            heads.add(Fmt.VolumeHeader.parse(hb, 0));
        }
        long maxProt = 0;
        for (Fmt.VolumeHeader h : heads) {
            maxProt = Math.max(maxProt, Fmt.VOLUME_HEADER_SIZE + h.payloadLen);
        }
        int slices = (int) ((maxProt + slice - 1) / slice);
        long protectedLen = (long) slices * slice;

        Path first = dataVols.get(0);
        String name = first.getFileName().toString();
        int cut = name.lastIndexOf(".dshz.");
        String prefix = (cut >= 0 ? name.substring(0, cut) : name) + ".rev";
        File parent = first.getParent() != null ? first.getParent().toFile() : new File(".");
        List<Path> out = new ArrayList<>();
        List<OutputStream> sinks = new ArrayList<>();
        for (int q = 0; q < parity; q++) {
            Path p = new File(parent, prefix + String.format("%02d", q + 1)).toPath();
            OutputStream sink = new java.io.FileOutputStream(p.toFile());
            sink.write(new byte[Fmt.RECOVERY_HEADER_SIZE]);
            out.add(p);
            sinks.add(sink);
        }
        byte[] buf = new byte[(v + parity) * slice];
        int elems = slice / 2;
        try {
            for (int j = 0; j < slices; j++) {
                java.util.Arrays.fill(buf, (byte) 0);
                long fileOff = (long) j * slice;
                for (int i = 0; i < v; i++) {
                    long protLen = Fmt.VOLUME_HEADER_SIZE + heads.get(i).payloadLen;
                    int have = (int) Math.min(slice, protLen - fileOff);
                    if (have > 0) {
                        try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(dataVols.get(i).toFile(), "r")) {
                            in.seek(fileOff);
                            in.readFully(buf, i * slice, have);
                        }
                    }
                }
                int[][] shards = new int[v + parity][elems];
                for (int i = 0; i < v; i++) {
                    for (int e = 0; e < elems; e++) {
                        int b0 = buf[i * slice + 2 * e] & 0xFF;
                        int b1 = buf[i * slice + 2 * e + 1] & 0xFF;
                        shards[i][e] = (b0 << 8) | b1;
                    }
                }
                rs.encode(shards);
                for (int q = 0; q < parity; q++) {
                    byte[] seg = new byte[slice];
                    for (int e = 0; e < elems; e++) {
                        seg[2 * e] = (byte) (shards[v + q][e] >>> 8);
                        seg[2 * e + 1] = (byte) shards[v + q][e];
                    }
                    sinks.get(q).write(seg);
                }
                if (listener != null && (j & 0x1ff) == 0) {
                    listener.onMessage("recovery volumes " + (j + 1) + "/" + slices);
                }
            }
        } finally {
            for (OutputStream s : sinks) {
                s.close();
            }
        }
        for (int q = 0; q < parity; q++) {
            byte[] payload = java.nio.file.Files.readAllBytes(out.get(q));
            byte[] body = new byte[payload.length - Fmt.RECOVERY_HEADER_SIZE];
            System.arraycopy(payload, Fmt.RECOVERY_HEADER_SIZE, body, 0, body.length);
            Fmt.RecoveryHeader h = new Fmt.RecoveryHeader();
            h.dataVols = v;
            h.parityVols = parity;
            h.parityIndex = q;
            h.sliceSize = slice;
            h.protectedLen = protectedLen;
            h.uuid = uuid.clone();
            h.payloadLen = (long) slices * slice;
            h.payloadXxh3 = Xxh3.hash(body);
            byte[] hb = h.encode();
            try (java.io.RandomAccessFile f = new java.io.RandomAccessFile(out.get(q).toFile(), "rw")) {
                f.seek(0);
                f.write(hb);
            }
        }
        return out;
    }
}
