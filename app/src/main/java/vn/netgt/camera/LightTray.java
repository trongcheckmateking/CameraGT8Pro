package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Snap to a light sample. Take one small sample only when the tray opens. */
final class LightTray extends LinearLayout {
  final MainActivity a;
  final QuickPalette palette;
  final LinearLayout[] tiles = new LinearLayout[4];
  private final ImageView[] swatches = new ImageView[tiles.length];
  private final TextView[] captions = new TextView[tiles.length];
  final HorizontalScrollView scroll;
  private boolean tracking;
  private final int cell;
  private final Runnable snap = this::finishScroll;

  private void finishScroll() {
    if (!tracking) return;
    tracking = false;
    choose(Math.min(tiles.length - 1, Math.max(0, Math.round(scroll.getScrollX() / (float) cell))));
  }

  LightTray(MainActivity host, QuickPalette parent, int height) {
    super(host);
    a = host;
    palette = parent;
    setOrientation(VERTICAL);
    setGravity(Gravity.CENTER);
    TextView label = a.chip("Ánh sáng mềm mại", INK, 0xff202020);
    label.setOnClickListener(v -> parent.showLights(false));
    addView(label, a.lp(-2, 28, 0));
    cell = a.dp(68);
    scroll =
        new HorizontalScrollView(a) {
          @Override
          protected void onScrollChanged(int x, int y, int ox, int oy) {
            super.onScrollChanged(x, y, ox, oy);
            if (tracking) later();
          }

          @Override
          public boolean dispatchTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
              tracking = false;
              removeCallbacks(snap);
            }
            if (action == MotionEvent.ACTION_UP) {
              tracking = true;
              later();
            }
            return super.dispatchTouchEvent(e);
          }

          @Override
          protected void onMeasure(int ws, int hs) {
            int pad = Math.max(0, (MeasureSpec.getSize(ws) - cell) / 2);
            getChildAt(0).setPadding(pad, 0, pad, 0);
            super.onMeasure(ws, hs);
          }

          @Override
          protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            post(() -> scrollTo(a.softLight * cell, 0));
          }
        };
    scroll.setHorizontalScrollBarEnabled(false);
    scroll.setBackground(a.bg(0xff171717, 30));
    LinearLayout row = a.line(false);
    int tileHeight = Math.min(108, height - 36);
    int side = height < 152 ? 50 : 60;
    scroll.addView(row, new FrameLayout.LayoutParams(-2, a.dp(tileHeight)));
    for (int i = 0; i < tiles.length; i++) {
      int id = i;
      LinearLayout tile = tiles[i] = a.line(true);
      tile.setOnClickListener(v -> choose(id));
      ImageView image = swatches[i] = new ImageView(a);
      image.setScaleType(ImageView.ScaleType.FIT_XY);
      int inset = a.dp(4);
      image.setPadding(inset, inset, inset, inset);
      image.setBackground(a.bg(0xff202020, 12));
      image.setClipToOutline(true);
      tile.addView(image, a.lp(side, side, 0));
      captions[i] = a.label("", 11, INK);
      tile.addView(captions[i], a.lp(-1, 22, 0));
      row.addView(tile, a.lp(68, tileHeight, 0));
    }
    LinearLayout.LayoutParams params = a.lp(-1, tileHeight, 0);
    params.topMargin = a.dp(6);
    params.leftMargin = params.rightMargin = a.dp(13);
    addView(scroll, params);
    setVisibility(GONE);
  }

  private void later() {
    scroll.removeCallbacks(snap);
    scroll.postDelayed(snap, 110);
  }

  void choose(int n) {
    if (!palette.editable() || getVisibility() != VISIBLE) return;
    tracking = false;
    scroll.removeCallbacks(snap);
    a.softLight = n;
    a.commitLook(a.selection());
    scroll.smoothScrollTo(n * cell, 0);
  }

  void mark() {
    for (int i = 0; i < tiles.length; i++) {
      boolean selected = a.softLight == i;
      if (tiles[i].isSelected() != selected) {
        tiles[i].setSelected(selected);
        android.graphics.drawable.GradientDrawable bg = a.bg(Color.TRANSPARENT, 12);
        if (selected) bg.setStroke(a.dp(2), LIME);
        swatches[i].setForeground(selected ? bg : null);
      }
      captions[i].setTextColor(i == a.softLight ? LIME : INK);
    }
  }

  void open(boolean show) {
    tracking = false;
    scroll.removeCallbacks(snap);
    setVisibility(show ? VISIBLE : GONE);
    if (!show) return;
    int[] sample = FilmCards.samplePreview(a);
    int side = a.dp(palette.height < 152 ? 42 : 52);
    for (int i = 0; i < tiles.length; i++) {
      captions[i].setText(a.library.lights[i]);
      android.graphics.drawable.Drawable swatch;
      if (i == 0) {
        android.graphics.drawable.ShapeDrawable off =
            new android.graphics.drawable.ShapeDrawable(
                new android.graphics.drawable.shapes.Shape() {
                  public void draw(Canvas c, Paint p) {
                    float r = getWidth() * .18f;
                    c.translate(getWidth() * .5f, getHeight() * .5f);
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(INK);
                    p.setStrokeWidth(a.dp(2));
                    c.drawCircle(0, 0, r, p);
                    c.drawLine(-r * .7f, -r * .7f, r * .7f, r * .7f, p);
                  }
                });
        off.setIntrinsicWidth(side);
        off.setIntrinsicHeight(side);
        swatch = off;
      } else if (sample == null) {
        swatch = a.bg(new int[] {0, 0xffce8a52, 0xffacbccb, 0xffd6b698}[i], 10);
      } else {
        int[] colors = sample.clone();
        float mix = a.library.lightChroma[i] * .006f;
        for (int k = 0; k < colors.length; k++) {
          int c = colors[k], y = Tone.luma(c);
          float offset = a.library.lightTone[i] * .38f * y * (255 - y) / 16256.25f - y * mix;
          colors[k] =
              Color.rgb(
                  FilmCube.clip(Color.red(c) * (1 + mix) + offset),
                  FilmCube.clip(Color.green(c) * (1 + mix) + offset),
                  FilmCube.clip(Color.blue(c) * (1 + mix) + offset));
        }
        Bitmap b = Bitmap.createBitmap(colors, 64, 48, Bitmap.Config.ARGB_8888);
        swatch =
            new android.graphics.drawable.BitmapDrawable(
                getResources(), Bitmap.createBitmap(b, 8, 0, 48, 48));
      }
      swatch.setBounds(0, 0, side, side);
      swatches[i].setImageDrawable(swatch);
    }
    mark();
    scroll.post(() -> scroll.scrollTo(a.softLight * cell, 0));
  }
}
