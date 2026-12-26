package vn.netgt.camera;

import android.graphics.*;
import android.os.Build;
import android.util.Log;
import android.view.TextureView;

/** GPU preview on Android 13+. JPEG processing works independently of shader support. */
final class FilmPreview {
  private static final String SOURCE =
      "uniform shader frame; uniform shader atlas; uniform float3 adjust;half4 main(float2 xy) {"
          + " half4 src=frame.eval(xy); float3 c=clamp(float3(src.rgb),0.0,1.0); float3 v=c*32.0;"
          + " float z=min(31.0,floor(v.b)); float2 uv=float2(v.r+z*33.0,v.g)+float2(0.5); float3"
          + " rgb=mix(float3(atlas.eval(uv).rgb),float3(atlas.eval(uv+float2(33.0,0.0)).rgb),v.b-z);"
          + " rgb=mix(c,rgb,adjust.x); float y=dot(rgb,float3(0.2126,0.7152,0.0722));"
          + " rgb=rgb+adjust.y*y*(1.0-y)+(rgb-y)*adjust.z; return"
          + " half4(half3(clamp(rgb,0.0,1.0)),src.a);}";
  private int cached = -1;
  private RuntimeShader shader;
  private boolean unavailable;
  private Look last;

  boolean attach(TextureView texture, Look style) {
    if (style == null || !style.active()) {
      texture.setRenderEffect(null);
      last = null;
      return true;
    }
    if (Build.VERSION.SDK_INT < 33 || unavailable) return false;
    if (style == last) return true;
    try {
      if (style.id != cached) {
        int n = FilmCube.N;
        int[] pixels = new int[n * n * n];
        char[] t = new FilmCube(style.recipe).data;
        int k = 0;
        for (int z = 0; z < n; z++)
          for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
              pixels[(y * n + z) * n + x] =
                  Color.rgb((t[k] + 128) / 257, (t[k + 1] + 128) / 257, (t[k + 2] + 128) / 257);
              k += 3;
            }
        Bitmap lut = Bitmap.createBitmap(pixels, n * n, n, Bitmap.Config.ARGB_8888);

        BitmapShader sampler = new BitmapShader(lut, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        sampler.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        if (shader == null) shader = new RuntimeShader(SOURCE);
        shader.setInputShader("atlas", sampler);
        cached = style.id;
      }
      shader.setFloatUniform(
          "adjust", style.amount * .01f, style.tone * 1.52f / 255f, style.chroma * .006f);
      texture.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "frame"));
      last = style;
      return true;
    } catch (RuntimeException | LinkageError e) {
      unavailable = true;
      texture.setRenderEffect(null);
      Log.w("NetGT", "Using JPEG-only color", e);
      return false;
    }
  }
}
