package io.github.disbishxb.gshz;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Legacy prototype. Callers own all streams. */
public final class Gshz {
  private Gshz() {}

  private static final byte[] MAGIC = {'G', 'S', 'H', 'Z', 1, 13, 10, 26};
  private static final int BLOCK = 65536;

  private static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("Invalid GSHZ data or limit exceeded");
  }

  static void register(Map<String, Boolean> names, String name, boolean dir)
      throws IOException {
    int i = name.lastIndexOf('/');
    check(
        !names.containsKey(name)
            && (i < 0 || Boolean.TRUE.equals(names.get(name.substring(0, i)))));
    for (String part : name.split("/", -1)) {
      check(!part.isEmpty() && !part.endsWith(".") && !part.endsWith(" "));
      for (char c : part.toCharArray()) check(c >= 32 && "\\:*\"?<>|".indexOf(c) < 0);
      String base = part.split("\\.", 2)[0].replaceFirst(" +$", "").toUpperCase(Locale.ROOT);
      check(!base.matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]"));
    }
    names.put(name, dir);
  }

  public static final class Writer implements AutoCloseable {
    private final OutputStream raw;
    private final CRC32 crc = new CRC32();
    private final DataOutputStream out;
    private final Map<String, Boolean> names = new HashMap<>();
    private boolean stopped;

    public Writer(OutputStream stream) throws IOException {
      raw = stream;
      out = new DataOutputStream(new CheckedOutputStream(stream, crc));
      out.write(MAGIC);
    }

    private void header(String name, boolean dir) throws IOException {
      check(!stopped);
      byte[] b = name.getBytes(StandardCharsets.UTF_8);
      check(b.length <= 4096 && name.equals(new String(b, StandardCharsets.UTF_8)));
      register(names, name, dir);
      stopped = true;
      out.writeByte(dir ? 2 : 1);
      out.writeShort(b.length);
      out.write(b);
    }

    public void directory(String name) throws IOException {
      header(name, true);
      stopped = false;
    }

    /** Consumes exactly size bytes. */
    public void file(String name, long size, InputStream source) throws IOException {
      check(size >= 0);
      header(name, false);
      out.writeLong(size);
      DataInputStream in = new DataInputStream(source);
      Deflater z = new Deflater();
      try {
        byte[] prev = null, compressed = new byte[BLOCK];
        while (size > 0) {
          int n = (int) Math.min(size, BLOCK);
          byte[] b = new byte[n];
          in.readFully(b);
          boolean zero = true;
          for (byte x : b)
            if (x != 0) {
              zero = false;
              break;
            }
          if (Arrays.equals(prev, b)) out.writeByte(2);
          else if (zero) out.writeByte(3);
          else {
            z.reset();
            z.setInput(b);
            z.finish();
            int k = z.deflate(compressed);
            if (z.finished() && k + 2 < n) {
              out.writeByte(1);
              out.writeShort(k);
              out.write(compressed, 0, k);
            } else {
              out.writeByte(0);
              out.write(b);
            }
          }
          prev = b;
          size -= n;
        }
        stopped = false;
      } finally {
        z.end();
      }
    }

    /** Finishes the archive without closing the underlying stream. */
    public void close() throws IOException {
      if (stopped) return;
      stopped = true;
      out.writeByte(0);
      new DataOutputStream(raw).writeInt((int) crc.getValue());
      out.flush();
    }
  }

  /**
   * Directories have size -1. The returned file stream is closed by read. Return null to discard.
   */
  public interface Sink {
    OutputStream open(String name, long size) throws IOException;
  }

  /** Only commit output after successful return. */
  public static void read(InputStream source, long maxBytes, int maxEntries, Sink sink)
      throws IOException {
    CRC32 crc = new CRC32();
    DataInputStream in = new DataInputStream(new CheckedInputStream(source, crc));
    byte[] magic = new byte[8];
    in.readFully(magic);
    check(Arrays.equals(magic, MAGIC));
    Map<String, Boolean> names = new HashMap<>();
    for (int kind; (kind = in.readUnsignedByte()) != 0; ) {
      int len = in.readUnsignedShort();
      check((kind == 1 || kind == 2) && len > 0 && len <= 4096 && names.size() < maxEntries);
      byte[] path = new byte[len];
      in.readFully(path);
      String name = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(path)).toString();
      register(names, name, kind == 2);
      long size = kind == 2 ? -1 : in.readLong();
      check(kind == 2 || (size >= 0 && size <= maxBytes));
      try (OutputStream target = sink.open(name, size)) {
        if (kind == 2) continue;
        maxBytes -= size;
        byte[] prev = null;
        while (size > 0) {
          int n = (int) Math.min(size, BLOCK);
          byte[] b = new byte[n];
          switch (in.readUnsignedByte()) {
            case 0:
              in.readFully(b);
              break;
            case 1:
              int k = in.readUnsignedShort();
              check(k > 0 && k + 2 < n);
              byte[] c = new byte[k];
              in.readFully(c);
              Inflater z = new Inflater();
              try {
                z.setInput(c);
                byte[] tmp = new byte[n + 1];
                int count = 0;
                while (!z.finished()) {
                  int got = z.inflate(tmp, count, tmp.length - count);
                  check(got > 0 || z.finished());
                  count += got;
                  check(count <= n);
                }
                check(count == n && z.getRemaining() == 0);
                System.arraycopy(tmp, 0, b, 0, n);
              } catch (DataFormatException e) {
                throw new IOException(e);
              } finally {
                z.end();
              }
              break;
            case 2:
              check(prev != null && prev.length == n);
              b = prev;
              break;
            case 3:
              break;
            default:
              throw new IOException("Unknown block");
          }
          if (target != null) target.write(b);
          prev = b;
          size -= n;
        }
      }
    }
    check(new DataInputStream(source).readInt() == (int) crc.getValue() && source.read() == -1);
  }
}
