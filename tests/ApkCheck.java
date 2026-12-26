package vn.netgt.camera;

public final class ApkCheck {
  public static void main(String[] args) throws Exception {
    int n = 0;
    for (String name :
        new String[] {
          "MainActivity", "Clarity", "MediaFiles", "Tone", "Vendor", "Glyph", "Probe"
        }) {
      Class<?> t = Class.forName("vn.netgt.camera." + name, false, ApkCheck.class.getClassLoader());
      n += t.getDeclaredMethods().length;
    }
    System.out.println("ART loaded 7 components, " + n + " declared methods");
    int[] offsets = Tone.offsets(14);
    int dark = Tone.adjust(0xff363636, offsets) & 255;
    if (dark != 40
        || Tone.adjust(0xfff2f2f2, offsets) != 0xfff2f2f2
        || Tone.orientation(90, 270, false) != 0) throw new AssertionError();
    System.out.println("ART/DEX PASS: dark=" + dark + " whites=242 rotation=0");
  }
}
