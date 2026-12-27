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
  private boolean unavailable;
  private Look last;
  private Engine lastEngine;
  // Retain at most the active five 33³ film atlases (about 702 KiB) and one engine.
  private final Layer rendering = new Layer(1), color = new Layer(Engine.STYLES);

  boolean attach(TextureView texture, Look style, Engine engine) {
    boolean active = style != null && style.active();
    if (!active && engine == Engine.GT) {
      texture.setRenderEffect(null);
      last = null;
      lastEngine = null;
      return true;
    }
    if (Build.VERSION.SDK_INT < 33 || unavailable) return false;
    if (engine == lastEngine
        && (style == last
            || style != null
                && last != null
                && style.id == last.id
                && style.amount == last.amount
                && style.tone == last.tone
                && style.chroma == last.chroma)) return true;
    try {
      RenderEffect base = engine == Engine.GT ? null : rendering.effect(null, engine);
      RenderEffect film = active ? color.effect(style, null) : null;
      texture.setRenderEffect(
          film == null ? base : base == null ? film : RenderEffect.createChainEffect(film, base));
      last = style;
      lastEngine = engine;
      return true;
    } catch (RuntimeException | LinkageError | OutOfMemoryError e) {
      unavailable = true;
      texture.setRenderEffect(null);
      Log.w("NetGT", "Using JPEG-only color", e);
      return false;
    }
  }

  private static final class Layer {
    int cached = -1;
    RuntimeShader shader;
    private final android.util.LruCache<Integer, BitmapShader> atlases;
    private RenderEffect base;

    Layer(int capacity) {
      atlases = new android.util.LruCache<>(capacity);
    }

    RenderEffect effect(Look style, Engine engine) {
      int id = style == null ? engine.ordinal() : style.id;
      if (style == null && id == cached && base != null) return base;
      if (id != cached) {
        BitmapShader sampler = atlases.get(id);
        if (sampler == null) {
          int n = FilmCube.N;
          int[] pixels = new int[n * n * n];
          char[] t = (style == null ? FilmCube.render(engine) : new FilmCube(style.recipe)).data;
          int k = 0;
          for (int z = 0; z < n; z++)
            for (int y = 0; y < n; y++)
              for (int x = 0; x < n; x++) {
                pixels[(y * n + z) * n + x] =
                    Color.rgb((t[k] + 128) / 257, (t[k + 1] + 128) / 257, (t[k + 2] + 128) / 257);
                k += 3;
              }
          Bitmap lut = Bitmap.createBitmap(pixels, n * n, n, Bitmap.Config.ARGB_8888);

          sampler = new BitmapShader(lut, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
          sampler.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
          atlases.put(id, sampler);
        }
        if (shader == null) shader = new RuntimeShader(SOURCE);
        shader.setInputShader("atlas", sampler);

        cached = id;
      }
      if (style == null) shader.setFloatUniform("adjust", 1f, 0f, 0f);
      else
        shader.setFloatUniform(
            "adjust", style.amount * .01f, style.tone * 1.52f / 255f, style.chroma * .006f);
      RenderEffect result = RenderEffect.createRuntimeShaderEffect(shader, "frame");
      if (style == null) base = result;
      return result;
    }
  }
}
