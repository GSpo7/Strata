package io.github.disbishxb.gshz.internal.zstd;

/** Little-endian array access for the bundled Zstd implementation. */
final class ArrayIO {
  static final ArrayIO ACCESS = new ArrayIO();
  static final int ARRAY_BYTE_BASE_OFFSET = 0;

  private static int index(long off) {
    if (off < 0 || off > Integer.MAX_VALUE) throw new IndexOutOfBoundsException();
    return (int) off;
  }

  byte getByte(Object a, long p) {
    return ((byte[]) a)[index(p)];
  }

  void putByte(Object a, long p, byte x) {
    ((byte[]) a)[index(p)] = x;
  }

  short getShort(Object a, long p) {
    byte[] b = (byte[]) a;
    int i = index(p);
    return (short) ((b[i] & 255) | (b[i + 1] << 8));
  }

  void putShort(Object a, long p, short x) {
    byte[] b = (byte[]) a;
    int i = index(p);
    b[i] = (byte) x;
    b[i + 1] = (byte) (x >>> 8);
  }

  int getInt(Object a, long p) {
    byte[] b = (byte[]) a;
    int i = index(p);
    return (b[i] & 255) | ((b[i + 1] & 255) << 8) | ((b[i + 2] & 255) << 16) | (b[i + 3] << 24);
  }

  void putInt(Object a, long p, int x) {
    byte[] b = (byte[]) a;
    int i = index(p);
    b[i] = (byte) x;
    b[i + 1] = (byte) (x >>> 8);
    b[i + 2] = (byte) (x >>> 16);
    b[i + 3] = (byte) (x >>> 24);
  }

  long getLong(Object a, long p) {
    return (getInt(a, p) & 0xffffffffL) | ((long) getInt(a, p + 4) << 32);
  }

  void putLong(Object a, long p, long x) {
    putInt(a, p, (int) x);
    putInt(a, p + 4, (int) (x >>> 32));
  }

  void copyMemory(Object src, long from, Object dst, long to, long n) {
    System.arraycopy(src, index(from), dst, index(to), index(n));
  }
}
