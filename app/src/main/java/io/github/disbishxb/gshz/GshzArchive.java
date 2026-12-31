package io.github.disbishxb.gshz;

import io.github.disbishxb.gshz.internal.zstd.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.CRC32;

/** GSHZ 1.0 indexed archives. Instances are single-threaded. */
public final class GshzArchive {
  private GshzArchive() {}

  static final byte[] MAGIC = "GSHZ1IDX".getBytes(StandardCharsets.US_ASCII);
  static final int MAX = 4 << 20, INDEX = 16 << 20;

  static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("Invalid archive or limit exceeded");
  }

  static void register(Map<String, Boolean> names, String name, boolean dir) throws IOException {
    String[] parts = name.split("/", -1);
    check(parts.length <= 128);
    for (String p : parts) {
      String base = p.split("\\.", 2)[0].replaceFirst(" +$", "").toUpperCase(Locale.ROOT);
      check(!base.equals("CONIN$") && !base.equals("CONOUT$") && !base.matches("(COM|LPT)[¹²³]"));
    }
    Gshz.register(names, name, dir);
  }

  static byte[] take(DataInput in, int n) throws IOException {
    byte[] b = new byte[n];
    in.readFully(b);
    return b;
  }

  static int crc(byte[] b) {
    CRC32 c = new CRC32();
    c.update(b);
    return (int) c.getValue();
  }

  static void xor(byte[] b, int off, int n, byte[] p) {
    for (int i = 0; i < n; i++) b[i + off] ^= p[i];
  }

  static byte[] parity(byte[] b, int n) {
    int width = (n + 15) / 16;
    byte[] p = new byte[width];
    for (int off = 0; off < n; off += width)
      for (int i = 0; i < Math.min(n - off, width); i++) p[i] ^= b[off + i];
    return p;
  }

  static final class Block {
    long pos;
    int raw, len, sum;

    Block(long p, int r, int l, int s) {
      pos = p;
      raw = r;
      len = l;
      sum = s;
    }

    byte[] load(RandomAccessFile f, boolean protect) throws IOException {
      f.seek(pos);
      int width = (len + 15) / 16;
      byte[] b = take(f, len + (protect ? width : 0));
      if (crc(b) != sum) {
        check(protect);
        byte[] delta = parity(b, len);
        for (int i = 0; i < width; i++) delta[i] ^= b[len + i];
        boolean fixed = false;
        for (int off = 0; off <= len; off += Math.min(width, len - off)) {
          int count = off == len ? width : Math.min(width, len - off);
          xor(b, off, count, delta);
          if (crc(b) == sum) {
            fixed = true;
            break;
          }
          xor(b, off, count, delta);
          if (off == len) break;
        }
        check(fixed);
      }
      if (len == 1) {
        byte[] fill = new byte[raw];
        Arrays.fill(fill, b[0]);
        return fill;
      }
      if (raw == len) return Arrays.copyOf(b, len);
      byte[] out = new byte[raw];
      try {
        check(new ZstdDecompressor().decompress(b, 0, len, out, 0, raw) == raw);
      } catch (RuntimeException e) {
        throw new IOException("Invalid Zstd frame", e);
      }
      return out;
    }
  }

  public static final class Reader implements Closeable {
    final RandomAccessFile f;
    final List<Block> blocks = new ArrayList<>();
    final Map<String, int[]> files = new LinkedHashMap<>();
    boolean protect;
    private long remaining;
    private boolean degraded;

    public boolean hasIndexDamage() {
      return degraded;
    }

    private byte[] load(Block b) throws IOException {
      check(remaining >= b.raw);
      remaining -= b.raw;
      return b.load(f, protect);
    }

    public Reader(File file) throws IOException {
      this(file, 64L << 30);
    }

    public Reader(File file, long workLimit) throws IOException {
      remaining = workLimit;
      f = new RandomAccessFile(file, "r");
      try {
        parse();
      } catch (IOException | RuntimeException e) {
        f.close();
        throw e;
      }
    }

    void parse() throws IOException {
      check(Arrays.equals(take(f, 8), MAGIC));
      long end = f.length() - 20;
      f.seek(end);
      int size = f.readInt(), sum = f.readInt(), flag = f.readInt();
      check(
          size >= 8
              && size <= INDEX
              && (flag == 0 || flag == 1)
              && Arrays.equals(take(f, 8), MAGIC));
      protect = flag == 1;
      long start = end - size * (1 + flag);
      f.seek(start);
      byte[] idx = take(f, size);
      if (protect) {
        byte[] backup = take(f, size);
        degraded = !Arrays.equals(idx, backup);
        if (crc(idx) != sum) idx = backup;
      }
      check(crc(idx) == sum);
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(idx));
      int count = in.readInt();
      check(count >= 0 && count <= 100000 && count <= in.available() / 12);
      long pos = 8;
      for (int i = 0; i < count; i++) {
        int raw = in.readInt(), len = in.readInt();
        check(len > 0 && len <= raw && raw <= MAX);
        blocks.add(new Block(pos, raw, len, in.readInt()));
        pos += len + (protect ? (len + 15) / 16 : 0);
      }
      check(pos == start);
      int total = in.readInt();
      check(total >= 0 && total <= 100000);
      Map<String, Boolean> names = new HashMap<>();
      for (int i = 0; i < total; i++) {
        int n = in.readInt();
        check(n > 0 && n <= 4096);
        String name =
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(take(in, n))).toString();
        int k = in.readInt();
        register(names, name, k == -1);
        if (k == -1) {
          files.put(name, null);
          continue;
        }
        check(k >= 0 && k <= in.available() / 12);
        int[] refs = new int[k * 3];
        for (int j = 0; j < refs.length; j += 3) {
          int id = refs[j] = in.readInt(),
              o = refs[j + 1] = in.readInt(),
              l = refs[j + 2] = in.readInt();
          check(
              id >= 0
                  && id < blocks.size()
                  && o >= 0
                  && l > 0
                  && (long) o + l <= blocks.get(id).raw);
        }
        files.put(name, refs);
      }
      while (in.available() > 0) {
        int type = in.readInt(), len = in.readInt();
        check(type > 0 && len >= 0 && len <= in.available() && in.skipBytes(len) == len);
      }
    }

    public Set<String> names() {
      return Collections.unmodifiableSet(files.keySet());
    }

    public long size(String name) throws IOException {
      check(files.containsKey(name));
      int[] r = files.get(name);
      if (r == null) return -1;
      long n = 0;
      for (int i = 2; i < r.length; i += 3) n += r[i];
      return n;
    }

    int cached = -1;
    byte[] data;

    public void extract(String name, OutputStream out, long limit) throws IOException {
      long n = size(name);
      check(n >= 0 && n <= limit);
      int[] refs = files.get(name);
      for (int j = 0; j < refs.length; j += 3) {
        int id = refs[j];
        if (cached != id) {
          data = load(blocks.get(id));
          cached = id;
        }
        out.write(data, refs[j + 1], refs[j + 2]);
      }
    }

    public void verify() throws IOException {
      for (Block b : blocks) load(b);
    }

    public void close() throws IOException {
      f.close();
    }
  }

  public static final class Writer implements Closeable {
    final DataOutputStream out;
    final ByteArrayOutputStream body = new ByteArrayOutputStream();
    final DataOutputStream entries = new DataOutputStream(body);
    final Map<String, Boolean> names = new HashMap<>();
    final List<Block> blocks = new ArrayList<>();
    final boolean protect;
    final ByteArrayOutputStream group = new ByteArrayOutputStream();
    final Map<ByteBuffer, int[]> seen = new HashMap<>();
    boolean stopped;

    public Writer(OutputStream dest, boolean protect) throws IOException {
      out = new DataOutputStream(dest);
      this.protect = protect;
      out.write(MAGIC);
    }

    void flushBlock() throws IOException {
      if (group.size() == 0) return;
      byte[] raw = group.toByteArray();
      group.reset();
      ZstdCompressor z = new ZstdCompressor();
      byte[] tmp = new byte[z.maxCompressedLength(raw.length)];
      boolean uniform = true;
      for (byte x : raw)
        if (x != raw[0]) {
          uniform = false;
          break;
        }
      tmp[0] = raw[0];
      int k = uniform ? 1 : z.compress(raw, 0, raw.length, tmp, 0, tmp.length);
      int len = Math.min(raw.length, k);
      byte[] b = Arrays.copyOf(k >= raw.length ? raw : tmp, len + (protect ? (len + 15) / 16 : 0));
      if (protect) {
        byte[] p = parity(b, len);
        System.arraycopy(p, 0, b, len, p.length);
      }
      check(blocks.size() < 100000);
      blocks.add(new Block(0, raw.length, len, crc(b)));
      out.write(b);
      if (seen.size() > 65536 || blocks.size() % 4 == 0) seen.clear();
    }

    void header(String name, boolean dir) throws IOException {
      check(!stopped && names.size() < 100000);
      stopped = true;
      byte[] b = name.getBytes(StandardCharsets.UTF_8);
      check(b.length <= 4096 && name.equals(new String(b, StandardCharsets.UTF_8)));
      register(names, name, dir);
      entries.writeInt(b.length);
      entries.write(b);
      check(body.size() + 4 <= INDEX);
    }

    public void directory(String name) throws IOException {
      header(name, true);
      entries.writeInt(-1);
      stopped = false;
    }

    public void file(String name, long size, InputStream src) throws IOException {
      header(name, false);
      check(size >= 0);
      DataInputStream input = new DataInputStream(src);
      ByteArrayOutputStream refs = new ByteArrayOutputStream();
      DataOutputStream r = new DataOutputStream(refs);
      byte[] buf = new byte[(int) Math.min(524288, size)];
      int kept = 0;
      while (size > 0) {
        int n = (int) Math.min(size, buf.length);
        input.readFully(buf, kept, n - kept);
        int k = n;
        long h = 0;
        for (int i = 65535; i < n; i++) {
          h = (h << 1) + Long.rotateLeft(((buf[i] & 255) + 1) * 0x9e3779b97f4a7c15L, 23);
          if ((h & 0x1ffff) == 0) {
            k = i + 1;
            break;
          }
        }
        ByteBuffer key = ByteBuffer.wrap(Arrays.copyOf(buf, k));
        int[] ref = seen.get(key);
        if (ref == null) {
          if (group.size() + k > MAX) flushBlock();
          ref = new int[] {blocks.size(), group.size(), k};
          seen.put(key, ref);
          group.write(buf, 0, k);
        }
        for (int x : ref) r.writeInt(x);
        check(refs.size() <= INDEX);
        size -= k;
        kept = n - k;
        System.arraycopy(buf, k, buf, 0, kept);
      }
      entries.writeInt(refs.size() / 12);
      refs.writeTo(entries);
      check(body.size() <= INDEX);
      stopped = false;
    }

    public void close() throws IOException {
      if (stopped) return;
      stopped = true;
      flushBlock();
      ByteArrayOutputStream buf = new ByteArrayOutputStream();
      DataOutputStream idx = new DataOutputStream(buf);
      idx.writeInt(blocks.size());
      for (Block b : blocks) {
        idx.writeInt(b.raw);
        idx.writeInt(b.len);
        idx.writeInt(b.sum);
      }
      idx.writeInt(names.size());
      body.writeTo(idx);
      check(buf.size() <= INDEX);
      byte[] b = buf.toByteArray();
      out.write(b);
      if (protect) out.write(b);
      out.writeInt(b.length);
      out.writeInt(crc(b));
      out.writeInt(protect ? 1 : 0);
      out.write(MAGIC);
      out.flush();
    }
  }
}
