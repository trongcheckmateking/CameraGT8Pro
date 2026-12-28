package vn.netgt.camera;

import static vn.netgt.camera.Glyph.*;

import android.app.Dialog;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.function.Consumer;

/** Frame-only draft. The source is one small snapshot, never a new capture request. */
final class FrameDialog {
  final Dialog sheet;
  final MainActivity a;
  final Look look;
  final FrameStyle initial;
  final Proof preview, detail;
  final TextView[] papers = new TextView[5], layouts = new TextView[3], accents = new TextView[3];
  final TextView width, save;
  final CheckBox brand, device, exposure, style;
  final SeekBar margin;
  final EditText signature;
  private int paper, layout, accent;
  private Bitmap source;

  // Each redraw reuses the same small source. No bitmap is allocated by a slider event.
  static final class Proof extends View {
    final boolean footer;
    FilmPrint print;

    Proof(MainActivity a, boolean footer) {
      super(a);
      this.footer = footer;
    }

    void show(FilmPrint value) {
      print = value;
      invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
      if (print == null) return;
      int w = print.outerWidth(), h = footer ? print.foot : print.outerHeight();
      if (w <= 0 || h <= 0) return;
      float scale = Math.min(getWidth() / (float) w, getHeight() / (float) h);
      canvas.save();
      canvas.translate((getWidth() - w * scale) / 2, (getHeight() - h * scale) / 2);
      canvas.scale(scale, scale);
      canvas.clipRect(0, 0, w, h);
      if (footer) canvas.translate(0, h - print.outerHeight());
      print.draw(canvas, footer);
      canvas.restore();
    }
  }

  FrameDialog(MainActivity host, FrameStyle settings, Look current, Consumer<FrameStyle> apply) {
    a = host;
    initial = settings;
    look = current;
    paper = initial.paper == 0 ? 1 : initial.paper;
    layout = initial.layout;
    accent = initial.accent;
    sheet = new Dialog(a, android.R.style.Theme_Material_Dialog_NoActionBar);
    boolean wide =
        a.getResources().getConfiguration().screenWidthDp >= 640 && a.mode == MainActivity.XPAN;
    LinearLayout shell = a.line(true),
        content = a.line(!wide),
        proofs = a.line(true),
        body = a.line(true);
    shell.setPadding(a.dp(12), a.dp(4), a.dp(12), a.dp(12));
    LinearLayout header = a.line(false);
    TextView cancel = a.label("Hủy", 14, INK);
    cancel.setOnClickListener(v -> sheet.dismiss());
    header.addView(cancel, a.lp(55, 48, 0));
    header.addView(a.label("Khung · " + initial.engine.label, 16, INK), a.lp(0, 48, 1));
    save = a.label("Áp dụng", 14, LIME);
    header.addView(save, a.lp(76, 48, 0));
    shell.addView(header, a.lp(-1, 48, 0));
    preview = new Proof(a, false);
    preview.setContentDescription("Bố cục khung");
    preview.setBackground(a.bg(0xff0c0d0e, 12));
    proofs.addView(preview, a.lp(-1, wide ? 132 : 168, 0));
    detail = new Proof(a, true);
    detail.setContentDescription("Phóng to dòng chữ dưới ảnh");
    proofs.addView(detail, a.lp(-1, 45, 0));
    choices(body, papers, new String[] {"Tắt", "Trắng", "Đen", "Kem", "Theo ảnh"}, i -> paper = i);
    choices(body, layouts, FrameStyle.LAYOUTS, i -> layout = i);
    choices(body, accents, FrameStyle.ACCENTS, i -> accent = i);
    LinearLayout row = a.line(false);
    width = a.label("", 13, INK);
    row.addView(width, a.lp(88, 42, 0));
    margin = new SeekBar(a);
    margin.setContentDescription("Độ rộng viền");
    margin.setMin(5);
    margin.setMax(50);
    margin.setProgress(initial.margin);
    margin.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}

          public void onProgressChanged(SeekBar b, int v, boolean user) {
            update();
          }
        });
    row.addView(margin, a.lp(0, 42, 1));
    body.addView(row, a.lp(-1, 42, 0));
    LinearLayout first = a.line(false), second = a.line(false);
    brand = check(first, "Tên hãng", initial.brand);
    device = check(first, "Tên máy", initial.device);
    exposure = check(second, "Thông số chụp", initial.exposure);
    style = check(second, "Phong cách", initial.style);
    body.addView(first, a.lp(-1, 42, 0));
    body.addView(second, a.lp(-1, 42, 0));
    signature = new EditText(a);
    signature.setSingleLine(true);
    signature.setHint("Chữ ký riêng · tối đa 28 ký tự");
    signature.setTextSize(14);
    signature.setFilters(new InputFilter[] {new InputFilter.LengthFilter(FrameStyle.LIMIT)});
    signature.setText(initial.signature);
    signature.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          public void afterTextChanged(Editable text) {
            update();
          }
        });
    body.addView(signature, a.lp(-1, 50, 0));
    save.setOnClickListener(
        v -> {
          apply.accept(draft());
          sheet.dismiss();
        });
    ScrollView scroll = new ScrollView(a);
    if (wide) {
      content.addView(proofs, a.lp(0, -2, 1));
      scroll.addView(body);
      content.addView(scroll, a.lp(0, -2, 1.25f));
      shell.addView(content, a.lp(-1, -2, 0));
    } else {
      content.addView(proofs, a.lp(-1, -2, 0));
      content.addView(body, a.lp(-1, -2, 0));
      scroll.addView(content);
      shell.addView(scroll, a.lp(-1, -2, 0));
    }
    sheet.setContentView(shell);
    sheet.setOnDismissListener(
        d -> {
          preview.show(null);
          detail.show(null);
          source = null;
        });
    Window window = sheet.getWindow();
    window.setBackgroundDrawable(a.bg(0xff18191b, 22));
    window.setGravity(Gravity.BOTTOM);
    window.setSoftInputMode(
        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    window.setLayout(-1, -2);
  }

  private CheckBox check(LinearLayout row, String name, boolean checked) {
    CheckBox box = new CheckBox(a);
    box.setText(name);
    box.setTextColor(INK);
    box.setTextSize(13);
    box.setChecked(checked);
    box.setOnCheckedChangeListener((v, on) -> update());
    row.addView(box, a.lp(0, -1, 1));
    return box;
  }

  private void choices(
      LinearLayout body, TextView[] views, String[] labels, java.util.function.IntConsumer set) {
    LinearLayout row = a.line(false);
    for (int i = 0; i < labels.length; i++) {
      final int n = i;
      TextView option = views[i] = a.label(labels[i], 13, INK);
      option.setOnClickListener(
          v -> {
            set.accept(n);
            update();
          });
      row.addView(option, a.lp(0, 38, 1));
    }
    body.addView(row, a.lp(-1, 46, 0));
  }

  private void mark(TextView[] choices, int index, boolean enabled) {
    for (int i = 0; i < choices.length; i++) {
      TextView v = choices[i];
      v.setEnabled(enabled);
      v.setAlpha(enabled ? 1f : .4f);
      if (v.isSelected() == (i == index) && v.getBackground() != null) continue;
      v.setSelected(i == index);
      v.setBackground(a.bg(i == index ? LIME : 0x00000000, 20));
      v.setTextColor(i == index ? Color.BLACK : INK);
    }
  }

  FrameStyle draft() {
    return new FrameStyle(
        initial.engine,
        paper,
        layout,
        margin.getProgress(),
        accent,
        brand.isChecked(),
        device.isChecked(),
        exposure.isChecked(),
        style.isChecked(),
        signature.getText().toString());
  }

  void update() {
    boolean text = paper != 0 && layout != 2;
    mark(papers, paper, true);
    mark(layouts, layout, paper != 0);
    mark(accents, accent, text);
    margin.setEnabled(paper != 0);
    for (View v : new View[] {brand, device, exposure, style, signature}) v.setEnabled(text);
    width.setText(String.format(Locale.US, "Viền  %.1f%%", margin.getProgress() / 10f));

    if (source == null) return;
    FrameStyle f = draft();
    Shot sample =
        new Shot(
            Optics.Lens.MAIN,
            Optics.Light.OFF,
            false,
            false,
            a.mode == MainActivity.XPAN,
            false,
            0,
            0,
            f,
            a.viewZoom(),
            0);
    FilmPrint print = new FilmPrint(source, 1, sample, look, android.os.Build.MODEL);
    preview.show(print);
    detail.show(f.hasFooter() ? print : null);
  }

  void open() {
    sheet.show();
    int w = 520, h = a.mode == MainActivity.XPAN ? 192 : 650;
    if (a.mode != MainActivity.XPAN && a.texture.getWidth() > 0 && a.texture.getHeight() > 0) {
      h =
          Math.max(
              1,
              Math.min(960, Math.round(w * a.texture.getHeight() / (float) a.texture.getWidth())));
    }
    try {
      if (a.texture.isAvailable()) source = a.texture.getBitmap(w, h);
      if (source == null) {
        source = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Paint brush = new Paint();
        brush.setShader(
            new LinearGradient(
                0,
                0,
                w,
                h,
                new int[] {0xff366478, 0xffe2cdac, 0xffab604e},
                null,
                Shader.TileMode.CLAMP));
        new Canvas(source).drawPaint(brush);
      }
    } catch (RuntimeException | OutOfMemoryError ignored) {
    }
    update();
  }
}
