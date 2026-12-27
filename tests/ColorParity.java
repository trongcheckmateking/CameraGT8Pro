package vn.netgt.camera;

import java.io.*;

/**
 * Read reference colors written by the web engine. Floating point rounding may differ by one level.
 */
public final class ColorParity {
  public static void main(String[] args) throws IOException {
    DataInputStream in = new DataInputStream(new BufferedInputStream(System.in));
    int count = in.readInt(), max = 0, compared = 0;
    for (int i = 0; i < count; i++) {
      double[] recipe = new double[9];
      for (int j = 0; j < 9; j++) recipe[j] = in.readDouble();
      int firstEngine = count - Engine.values().length;
      FilmCube cube =
          i < firstEngine ? new FilmCube(recipe) : FilmCube.render(Engine.at(i - firstEngine));
      if (i >= firstEngine) {
        int[] ramp = new int[256];
        for (int j = 0; j < 256; j++) ramp[j] = 0xff000000 | j * 0x010101;
        cube.apply(ramp, 256, 100, 0, 0);
        for (int j = 1; j < 255; j++) {
          int level = ramp[j] & 255;
          if (level == 0 || level == 255 || level < (ramp[j - 1] & 255))
            throw new AssertionError("Lost gray step on engine " + i + " at " + j);
        }
      }
      for (char ch : cube.data) {
        if (in.readUnsignedShort() != ch) throw new AssertionError("Node mismatch on look " + i);
      }
      int[] data = new int[4096];
      for (int j = 0; j < data.length; j++) data[j] = in.readInt();
      cube.apply(data, data.length, 78, -12, 8);
      for (int result : data) {
        int expected = in.readInt();
        for (int shift = 0; shift <= 24; shift += 8)
          max = Math.max(max, Math.abs((expected >>> shift & 255) - (result >>> shift & 255)));
        compared++;
      }
    }
    if (max > 1 || in.read() != -1) throw new AssertionError("Unexpected output " + max);
    System.out.println(
        count
            + " looks and engines, "
            + (count * 33 * 33 * 33)
            + " matching RGB nodes, "
            + compared
            + " interpolated pixels, max channel difference "
            + max
            + "/255.");
  }
}
