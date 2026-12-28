package vn.netgt.camera;

import static android.hardware.camera2.CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AVAILABLE_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_MAX_REGIONS_AE;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_MAX_REGIONS_AF;
import static android.hardware.camera2.CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE;
import static android.hardware.camera2.CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES;
import static android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE;
import static android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES;
import static android.hardware.camera2.CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION;
import static android.hardware.camera2.CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES;
import static android.hardware.camera2.CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES;
import static android.hardware.camera2.CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP;
import static android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE;
import static android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE;
import static android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_MAX_FRAME_DURATION;
import static android.hardware.camera2.CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE;
import static android.hardware.camera2.CameraCharacteristics.SENSOR_ORIENTATION;
import static android.hardware.camera2.CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES;
import static android.hardware.camera2.CameraMetadata.*;
import static android.hardware.camera2.CaptureRequest.CONTROL_AE_ANTIBANDING_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION;
import static android.hardware.camera2.CaptureRequest.CONTROL_AE_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_AE_REGIONS;
import static android.hardware.camera2.CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE;
import static android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_AF_REGIONS;
import static android.hardware.camera2.CaptureRequest.CONTROL_AF_TRIGGER;
import static android.hardware.camera2.CaptureRequest.CONTROL_AWB_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_SCENE_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE;
import static android.hardware.camera2.CaptureRequest.CONTROL_ZOOM_RATIO;
import static android.hardware.camera2.CaptureRequest.EDGE_MODE;
import static android.hardware.camera2.CaptureRequest.FLASH_MODE;
import static android.hardware.camera2.CaptureRequest.JPEG_ORIENTATION;
import static android.hardware.camera2.CaptureRequest.JPEG_QUALITY;
import static android.hardware.camera2.CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE;
import static android.hardware.camera2.CaptureRequest.NOISE_REDUCTION_MODE;
import static android.hardware.camera2.CaptureRequest.SENSOR_EXPOSURE_TIME;
import static android.hardware.camera2.CaptureRequest.SENSOR_FRAME_DURATION;
import static android.hardware.camera2.CaptureRequest.SENSOR_SENSITIVITY;
import static android.hardware.camera2.CaptureRequest.STATISTICS_FACE_DETECT_MODE;
import static vn.netgt.camera.Glyph.*;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

@SuppressWarnings("deprecation")
public final class MainActivity extends Activity implements TextureView.SurfaceTextureListener {
  static final String VERSION = "0.15.0";
  static final int NIGHT = 0, PHOTO = 1, PEOPLE = 2, PRO = 3, VIDEO = 4, GR = 5, XPAN = 6;
  static final int BG = 0xff000000, GRAY = 0xffacb3b8, PANEL = 0xff22262a;
  static final String[] MODES = {"Đêm", "Ảnh", "Chân dung", "Pro", "Video", "RICOH GR", "XPan"};
  final Map<String, CameraCharacteristics> modules = new HashMap<>();
  CaptureResult lastStats;
  Shot.Request request;
  Optics.Light adapt = Optics.Light.AUTO;
  boolean detail;
  FrameStyle printStyle;
  int lastGr;
  long lastGrTap = -1000;
  final Handler ui = new Handler(Looper.getMainLooper());
  final ExecutorService io = Executors.newSingleThreadExecutor();
  final ExecutorService diagnostics = Executors.newSingleThreadExecutor();
  final LinkedHashMap<String, CameraCharacteristics> available = new LinkedHashMap<>();
  CameraManager cm;
  CameraCharacteristics cc;
  StreamConfigurationMap streams;
  CameraDevice device;
  Vendor vendor;
  // One capability snapshot per opened camera. Never offer a mode until its
  // JPEG and preview sizes have been checked together.
  final Set<Integer> extensions = new HashSet<>();
  final Map<String, String> seenLenses = new LinkedHashMap<>();
  final PreviewTiming timing = new PreviewTiming();
  final ZoomFlow zoomFlow = new ZoomFlow();
  final ZoomPreview zoomPreview = new ZoomPreview(this);

  boolean hasExtension(int m) {
    return m == mode && vendor != null || extensions.contains(m);
  }

  void discoverExtensions(int ticket, String camera) {
    extensions.clear();
    diagnostics.execute(
        () -> {
          try {
            Set<Integer> found =
                Vendor.timed(
                    () -> {
                      Set<Integer> modes = new HashSet<>();
                      CameraExtensionCharacteristics ext =
                          cm.getCameraExtensionCharacteristics(camera);
                      for (int m : new int[] {PHOTO, NIGHT, PEOPLE}) {
                        try {
                          if (Vendor.query(ext, m) != null) modes.add(m);
                        } catch (Exception | LinkageError unsupported) {
                          /* This mode is optional. */
                        }
                      }
                      return modes;
                    },
                    4500);
            ui.post(
                () -> {
                  if (generation == ticket && camera.equals(id) && resumed)
                    extensions.addAll(found);
                });
          } catch (Exception unavailable) {
            /* Regular capture stays available. */
          }
        });
  }

  void toggleExtension() {
    if (blocked() || !ready) return;
    if (vendor != null) {
      stopVendor();
      configure();
    } else if (hasExtension(mode)) queryVendor();
  }

  boolean largerJpeg() {
    if (streams == null) return false;
    try {
      Size[] normal = streams.getOutputSizes(ImageFormat.JPEG);
      if (normal == null) return false;
      boolean regular = false, large = false;
      for (Size size : normal)
        if (area(size) > 16500000) large = true;
        else regular = true;
      return regular && large;
    } catch (RuntimeException unsupported) {
      return false;
    }
  }

  boolean canProtect() {
    if (cc == null || !can(CONTROL_AE_EXPOSURE_COMPENSATION) || evRange().getLower() >= 0)
      return false;
    Rational step = cc.get(CONTROL_AE_COMPENSATION_STEP);
    return step != null && step.floatValue() > 0 && step.floatValue() <= .51f;
  }

  void toggleProtect() {
    if (mode != PHOTO || !canProtect() || vendor != null || blocked()) return;
    boolean was = protect;
    int oldEv = ev;
    protect = !was;
    ev = 0;
    releaseGuard();
    if (!applyControl(
        () -> {
          protect = was;
          ev = oldEv;
        })) {
      showEV();
      return;
    }
    prefs.edit().putBoolean("protect", protect).apply();
    showEV();
    say(protect ? "Giữ vùng sáng khi cần · EV tự động" : "Đã tắt giữ vùng sáng");
  }

  CameraCaptureSession session;
  ImageReader reader;
  Surface screen;
  String id, lastEvent = "—";
  int autoEv, streak;
  boolean protect;
  long sampled;
  final int[] meterPixels = new int[48 * 64];
  int generation, sequence, mode = PHOTO, phoneDegrees, ev, iso, wb = CONTROL_AWB_MODE_AUTO;
  long timeNs, lastHud;
  boolean resumed, opening, ready, busy, requested, raw, torch, audio, recording, keepBoth, highRes;
  boolean clarity = true,
      steady = true,
      reduceEdges = true,
      reporting,
      uhd,
      fps60,
      nightTimer = true;
  Size preview, output;
  // zoom is always within the camera's advertised range, even during a 120x drag.
  float zoom = 1;
  float cropFactor = 1;

  float viewZoom() {
    return zoom * cropFactor;
  }

  float zoomMax() {
    return PhotoZoom.limit(
        zoomRange.getUpper(), mode == PHOTO && cc != null && Probe.back(cc) && canColor());
  }

  boolean countingDown;

  Range<Float> zoomRange = new Range<>(1f, 1f);
  MeteringRectangle[] point;
  int focusSerial;
  long triggerFrame = Long.MAX_VALUE;
  boolean tapAf;
  int timerSeconds;
  boolean awbLock, lockZoom;
  boolean automaticEdit = true;
  int bitrate;
  boolean tipEnabled = true;
  boolean squarePhoto, flexible, allowFocusRegion;
  boolean autoNight = true;
  long focusDeadline;
  final CaptureTrace trace = new CaptureTrace();
  final FocusPolicy.Stability sceneStable = new FocusPolicy.Stability();
  MeteringRectangle[] exposurePoint;
  long statsAt = -1;
  String physicalId;
  Float lensPosition;
  Integer liveAf;
  boolean focusMoving;
  FocusPolicy.Profile tappedProfile;
  Rect focusSensor;
  int focusX, focusY;
  boolean retried;
  int pendingFocus = -1;
  boolean passiveWait;
  Runnable focusTimeout;
  CaptureRequest.Builder warmStill;
  boolean zslDisabled;
  String status = "Đang mở camera…";
  SharedPreferences prefs;
  OrientationEventListener orientation;
  TextureView texture;
  FrameLayout stage, frame;
  TextView message, hud, quality, camName, evLabel, reportButton;
  TextView[] tabs = new TextView[MODES.length];
  ZoomRail zoomRow;
  SeekBar exposure;
  Glyph shutter, guide, grid, tune, flip, album;
  MediaFiles last;
  CameraRoll roll;
  MediaRecorder recorder;
  MediaFiles clip;
  ParcelFileDescriptor fd;
  long started;
  int captureIndex;
  TotalCaptureResult rawResult;
  Image rawImage;
  int shotRotation;
  boolean focusTap;
  String live = "";

  int dp(int i) {
    return Math.round(getResources().getDisplayMetrics().density * i);
  }

  String fmt(String f, Object... args) {
    return String.format(Locale.US, f, args);
  }

  void say(String s) {
    if (resumed) Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  void event(String s) {
    lastEvent = s;
    Log.i("NetGT", s);
  }

  void failure(String what, Exception e) {
    event(what + " · " + e.getClass().getSimpleName());
    Log.w("NetGT", what, e);
    say(what);
  }

  boolean hasPermission(String p) {
    return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
  }

  boolean blocked() {
    return busy || recording;
  }

  LinearLayout line(boolean vertical) {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    l.setGravity(Gravity.CENTER);
    return l;
  }

  LinearLayout.LayoutParams lp(int w, int h, float weight) {
    return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h), weight);
  }

  TextView label(String s, int size, int color) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(color);
    v.setGravity(Gravity.CENTER);
    v.setIncludeFontPadding(false);
    v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    return v;
  }

  GradientDrawable bg(int color, int radius) {
    GradientDrawable b = new GradientDrawable();
    b.setColor(color);
    b.setCornerRadius(dp(radius));
    return b;
  }

  TextView chip(String s, int color, int back) {
    TextView t = label(s, 13, color);
    t.setPadding(dp(11), 0, dp(11), 0);
    t.setBackground(bg(back, 22));
    return t;
  }

  FrameLayout.LayoutParams overlay(int w, int h, int gravity, int margin) {
    FrameLayout.LayoutParams p =
        new FrameLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h), gravity);
    p.setMargins(dp(margin), dp(margin), dp(margin), dp(margin));
    return p;
  }

  final CameraUi layout = new CameraUi(this);
  final FilmPreview previewEffect = new FilmPreview();
  Look.Library library;
  Look chosen;
  int softLight;
  Engine engine = Engine.GT;

  void chooseEngine() {
    if (!canColor() || blocked()) return;
    Engine[] engines = Engine.values();
    ArrayAdapter<Engine> labels =
        new ArrayAdapter<Engine>(
            this, android.R.layout.simple_list_item_2, android.R.id.text1, engines) {
          @Override
          public View getView(int position, View recycled, ViewGroup parent) {
            View row = super.getView(position, recycled, parent);
            Engine item = engines[position];
            TextView title = row.findViewById(android.R.id.text1),
                note = row.findViewById(android.R.id.text2);
            title.setText((engine == item ? "✓   " : "") + item.label);
            title.setTextColor(engine == item ? LIME : INK);
            title.setTextSize(16);
            note.setText(item.description);
            note.setTextColor(0xffbcbcbc);
            note.setTextSize(13);
            return row;
          }
        };
    new AlertDialog.Builder(this)
        .setTitle("Xử lý ảnh · Nét GT")
        .setSingleChoiceItems(
            labels,
            engine.ordinal(),
            (dialog, n) -> {
              if (!blocked() && canColor()) {
                selectEngine(engines[n]);
                if (mode == PHOTO && !layout.quick.open) layout.quick.toggle();
              }
              dialog.dismiss();
            })
        .setNegativeButton("Đóng", null)
        .show();
  }

  void makeUI() {
    try {
      printStyle = FrameStyle.read(prefs, Engine.GT);
      library = new Look.Library(this);
      restoreProfile();
      detail = prefs.getBoolean("detail", false);
      adapt = Optics.Light.values()[Math.max(0, Math.min(3, prefs.getInt("adapt", 0)))];
    } catch (Exception err) {
      failure("Không tải được bảng màu", err);
    }
    layout.install();
  }

  Look readLook(String key, int def) {
    int id = prefs.getInt(key + "Id", def);
    if (id == -1 && key.equals(colorKey()))
      return library.standard(
          engine, prefs.getInt(key + "Tone", 0), prefs.getInt(key + "Chroma", 0));
    if (id < 0 || id >= library.codes.length) return null;
    return library.get(
        id,
        prefs.getInt(key + "Mix", 100),
        prefs.getInt(key + "Tone", 0),
        prefs.getInt(key + "Chroma", 0));
  }

  private String profileKey() {
    return mode == GR ? "gr" : mode == XPAN ? "pan" : "normal";
  }

  private String colorKey() {
    return profileKey() + "." + engine.name() + ".";
  }

  // A legacy 0.5 selection is usable only if its style belongs to this engine.
  private Look savedStyle(boolean entering) {
    String key = colorKey();
    if (!prefs.contains(key + "Id")) key = profileKey();
    Look saved = readLook(key, -1);
    if (saved != null && engine.owns(saved.id)) return saved;
    if (!entering && saved == null && (engine == Engine.GT || prefs.contains(colorKey() + "Id")))
      return null;
    return library.get(engine.first(), 100, 0, 0);
  }

  void restoreProfile() {
    if (library == null) return;
    int baseline =
        mode == GR
            ? Engine.GR.ordinal()
            : mode == XPAN ? Engine.H.ordinal() : prefs.getInt("engine", 0);
    engine = Engine.at(prefs.getInt(profileKey() + ".engine", baseline));
    printStyle = FrameStyle.read(prefs, engine);
    softLight =
        Math.max(0, Math.min(library.lights.length - 1, prefs.getInt(colorKey() + "Light", 0)));
    chosen = savedStyle(false);
  }

  void selectEngine(Engine next) {
    if (!canColor() || blocked()) return;
    if (engine == next && chosen != null) return;
    engine = next;
    printStyle = FrameStyle.read(prefs, engine);
    softLight =
        Math.max(0, Math.min(library.lights.length - 1, prefs.getInt(colorKey() + "Light", 0)));
    commitLook(savedStyle(true));
  }

  void stageLook(Look next) {
    if (next == null || engine.owns(next.id)) chosen = next;
  }

  void commitLook(Look next) {
    if (next != null && !engine.owns(next.id)) return;
    stageLook(next);
    String key = colorKey();
    prefs
        .edit()
        .putInt(profileKey() + ".engine", engine.ordinal())
        .putInt(key + "Id", Look.styleId(next))
        .putInt(key + "Light", softLight)
        .putInt(key + "Mix", next == null ? 100 : next.amount)
        .putInt(key + "Tone", next == null ? 0 : next.tone)
        .putInt(key + "Chroma", next == null ? 0 : next.chroma)
        .apply();
    refresh();
  }

  boolean canColor() {
    return library != null && vendor == null && mode != VIDEO && !highRes && !dng();
  }

  Look selection() {
    return chosen;
  }

  Look applied() {
    if (!canColor()) return null;
    Look l = library.illuminated(selection(), engine, softLight);
    return l != null && l.active() ? l : null;
  }

  boolean renderLook(Look look) {
    return previewEffect.attach(texture, look, canColor() ? engine : Engine.GT);
  }

  void showLooks() {
    if (blocked() || !canColor()) return;
    if (mode == XPAN) new PaletteDialog(this).open();
    else layout.quick.toggle();
  }

  /**
   * A reproducible, restrained baseline for comparison with launch-era samples. Does not load
   * manufacturer tuning. The device keeps control of the ISP.
   */
  void naturalBaseline() {
    if (blocked() || cc == null) return;
    layout.quick.close();
    stopVendor();
    mode = PHOTO;
    squarePhoto = false;
    prefs.edit().putBoolean("square", false).apply();
    highRes = false;
    torch = false;
    chosen = null;
    softLight = 0;
    engine = Engine.GT;
    adapt = Optics.Light.AUTO;
    detail = false;
    setPrintStyle(FrameStyle.read(prefs, engine).paper(0));
    prefs.edit().putInt("adapt", 0).putBoolean("detail", false).apply();
    layout.orientation(false);
    protect = false;
    ev = 0;
    releaseGuard();
    cropFactor = 1;
    zoom = zoomRange.clamp(1f);
    clarity = true;
    keepBoth = true;
    reduceEdges = true;
    prefs
        .edit()
        .putInt("normalId", -1)
        .putBoolean("tone", true)
        .putBoolean("protect", false)
        .putBoolean("both", true)
        .putBoolean("edges", true)
        .apply();
    commitLook(null);
    configure();
    say("GT tự nhiên · 1×, EV 0 · Giữ thêm ảnh gốc khi chỉnh");
  }

  boolean canFlash() {
    return vendor == null && can(FLASH_MODE) && Boolean.TRUE.equals(cc.get(FLASH_INFO_AVAILABLE));
  }

  boolean canEv() {
    return vendor == null
        && !manual()
        && can(CONTROL_AE_EXPOSURE_COMPENSATION)
        && evRange().getUpper() > evRange().getLower();
  }

  void setEv(int amount) {
    if (!ready || busy || !canEv()) return;
    int previous = ev;
    releaseGuard();
    ev = evRange().clamp(amount);
    applyControl(() -> ev = previous);
    showEV();
  }

  // A failed repeat must not leave the view reporting an unapplied setting.
  boolean applyControl(Runnable undo) {
    if (ready && session != null && repeat()) return true;
    undo.run();
    if (ready && session != null && !repeat()) configError();
    else say("Chưa áp dụng được thiết lập · Đã giữ mức cũ");
    return false;
  }

  void toggleLight() {
    if (blocked() || cc == null) return;
    if (!canFlash()) {
      say("Không có đèn trong chế độ này");
      return;
    }
    torch = !torch;
    releaseGuard();
    applyControl(() -> torch = !torch);
    refresh();
  }

  /** Estimate equivalent focal length at 1x. The active physical lens remains up to the HAL. */
  float equivalent() {
    if (cc == null || !Probe.back(cc)) return 0;
    SizeF sensor = cc.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
    float[] lengths = cc.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
    float guess =
        "RMX5200".equalsIgnoreCase(android.os.Build.MODEL) && zoomRange.getLower() < 1f ? 23 : 0;
    if (sensor == null || lengths == null || lengths.length == 0) return guess;
    float best = 0;
    for (float f : lengths) {
      float mm = Optics.equivalent(f, sensor.getWidth(), sensor.getHeight());
      if (mm >= 18 && mm <= 28 && Math.abs(mm - 23) < Math.abs(best - 23)) best = mm;
    }
    return best > 0 ? best : guess;
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    cm = getSystemService(CameraManager.class);
    prefs = getSharedPreferences("net", MODE_PRIVATE);
    lockZoom = prefs.getBoolean("lockZoom", false);
    awbLock = prefs.getBoolean("wbLock", false);
    flexible = prefs.getBoolean("adaptiveFps", false);
    squarePhoto = prefs.getBoolean("square", false);
    automaticEdit = prefs.getBoolean("smartEdit", true);
    tipEnabled = prefs.getBoolean("suggest", true);
    autoNight = prefs.getBoolean("autoNight", true);
    bitrate = prefs.getInt("bitrate", 0);
    protect = prefs.getBoolean("protect", false);
    clarity = prefs.getBoolean("tone", true);
    reduceEdges = prefs.getBoolean("edges", true);
    keepBoth = prefs.getBoolean("both", false);
    orientation =
        new OrientationEventListener(this) {
          @Override
          public void onOrientationChanged(int degrees) {
            if (guide != null && prefs.getBoolean("level", false)) guide.level(degrees);
            if (degrees != ORIENTATION_UNKNOWN) phoneDegrees = (((degrees + 45) / 90) * 90) % 360;
          }
        };
    makeUI();
  }

  @Override
  public void onConfigurationChanged(android.content.res.Configuration config) {
    super.onConfigurationChanged(config);
    layout.sync();
    zoomButtons();
    stage.post(this::fit);
  }

  @Override
  public void onBackPressed() {
    if (roll.viewer.shown()) {
      roll.viewer.back();
      return;
    }
    if (cancelTimer()) return;
    if (layout.quick.open) {
      layout.quick.back();
      return;
    }
    if (mode == XPAN) {
      selectMode(PHOTO);
      return;
    }
    super.onBackPressed();
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    orientation.enable();
    layout.actions.prepareSound();
    if (!hasPermission(Manifest.permission.CAMERA) && !requested) {
      requested = true;
      requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
    } else open();
  }

  @Override
  protected void onPause() {
    resumed = false;
    layout.quick.close();
    layout.sheets.close();
    orientation.disable();
    layout.actions.releaseSound();
    closeDevice();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    roll.destroy();
    previewEffect.close();
    io.shutdown();
    diagnostics.shutdownNow();
    super.onDestroy();
  }

  @Override
  public void onRequestPermissionsResult(int code, String[] p, int[] results) {
    super.onRequestPermissionsResult(code, p, results);
    if (code == 2) {
      audio = hasPermission(Manifest.permission.RECORD_AUDIO);
      say(audio ? "Đã bật mic" : "Quay không tiếng");
    }
    open();
    refresh();
  }

  @Override
  public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
    open();
  }

  @Override
  public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
    closeDevice();
    return true;
  }

  @Override
  public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) {
    fit();
  }

  @Override
  public void onSurfaceTextureUpdated(SurfaceTexture t) {
    if (roll.viewer.shown()) {
      timing.breakStream();
      return;
    }
    long stamp = SystemClock.elapsedRealtime();
    if (resumed && ready && !busy) timing.frame(stamp);
    else timing.breakStream();
    zoomPreview.texture(t.getTimestamp());
    layout.framing.update(stamp);
    // Reverse landscape can change without a configuration or size change.
    if (mode == XPAN && layout.lastDegrees != layout.degrees()) layout.fitPan();
    if (vendor != null
        || !protect
        || !ready
        || busy
        || ev != 0
        || mode != PHOTO
        || point != null
        || torch
        || !resumed) return;
    long now = SystemClock.elapsedRealtime();
    if (now - sampled < 750
        || zoomRow.moving()
        || zoomRow.dial.isShown()
        || layout.framing.scan != null
        || !canProtect()) return;
    sampled = now;
    Rational step = cc.get(CONTROL_AE_COMPENSATION_STEP);
    if (step == null
        || step.floatValue() <= 0
        || step.floatValue() > .51f
        || evRange().getLower() >= 0) return;
    try {
      if (meterBitmap == null) meterBitmap = Bitmap.createBitmap(48, 64, Bitmap.Config.ARGB_8888);
      Bitmap tiny = texture.getBitmap(meterBitmap);
      if (tiny == null) return;
      tiny.getPixels(meterPixels, 0, 48, 0, 0, 48, 64);
      int direction = Tone.meter(meterPixels);
      if (direction == 0) {
        streak = 0;
        return;
      }
      streak = streak * direction > 0 ? streak + direction : direction;
      if (streak >= 2 && autoEv == 0) {
        autoEv = evRange().clamp(-Math.max(1, Math.round(.33f / step.floatValue())));
        if (!applyControl(this::releaseGuard)) protect = false;
        showEV();
        streak = 0;
      } else if (streak <= -3 && autoEv != 0) {
        int previous = autoEv;
        releaseGuard();
        applyControl(() -> autoEv = previous);
        showEV();
      }
    } catch (RuntimeException e) {
      protect = false;
      releaseGuard();
      showEV();
      repeat();
    }
  }

  Bitmap meterBitmap;

  void releaseGuard() {
    autoEv = 0;
    streak = 0;
  }

  void retry() {
    if (blocked()) return;
    if (!hasPermission(Manifest.permission.CAMERA)) {
      if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA))
        requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
      else
        startActivity(
            new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
    } else {
      closeDevice();
      open();
    }
  }

  void banner(String s) {
    status = s;
    message.setText(s);
    message.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
  }

  void open() {
    if (!resumed || device != null || opening || roll.viewer.shown()) return;
    if (!hasPermission(Manifest.permission.CAMERA)) {
      banner("Chạm để cấp quyền Camera");
      return;
    }
    if (!texture.isAvailable()) return;
    try {
      available.clear();
      for (String key : cm.getCameraIdList()) {
        try {
          CameraCharacteristics c = cm.getCameraCharacteristics(key);
          StreamConfigurationMap m = c.get(SCALER_STREAM_CONFIGURATION_MAP);
          if (m != null
              && m.getOutputSizes(ImageFormat.JPEG) != null
              && m.getOutputSizes(SurfaceTexture.class) != null) available.put(key, c);
        } catch (CameraAccessException | RuntimeException rejected) {
          Log.w("NetGT", "Camera " + key + " unavailable", rejected);
        }
      }
      if (available.isEmpty()) {
        banner("Không có camera JPEG · Thử lại");
        return;
      }
      if (!available.containsKey(id)) {
        id = available.keySet().iterator().next();
        for (String key : available.keySet())
          if (Probe.back(available.get(key))) {
            id = key;
            break;
          }
      }
      cc = available.get(id);
      streams = cc.get(SCALER_STREAM_CONFIGURATION_MAP);
      zoomRange = cc.get(CONTROL_ZOOM_RATIO_RANGE);
      if (zoomRange == null
          || !Float.isFinite(zoomRange.getLower())
          || zoomRange.getLower() <= 0
          || !Float.isFinite(zoomRange.getUpper())
          || !can(CONTROL_ZOOM_RATIO)) zoomRange = new Range<>(1f, 1f);
      modules.clear();
      Set<String> physicalIds;
      try {
        physicalIds = cc.getPhysicalCameraIds();
      } catch (RuntimeException unavailable) {
        physicalIds = Collections.emptySet();
      }
      for (String physicalId : physicalIds) {
        try {
          modules.put(physicalId, cm.getCameraCharacteristics(physicalId));
        } catch (CameraAccessException | RuntimeException unavailable) {
          event("Lens metadata unavailable");
        }
      }
      zoom = zoomRange.clamp(zoom);
      cropFactor = 1;
      if (raw && !Probe.raw(cc)) raw = false;
      ev = evRange().clamp(ev);
      opening = true;
      int ticket = ++generation;
      discoverExtensions(ticket, id);
      banner("Đang mở camera…");
      refresh();
      cm.openCamera(
          id,
          new CameraDevice.StateCallback() {
            public void onOpened(CameraDevice cam) {
              if (generation != ticket || !resumed) {
                cam.close();
                return;
              }
              device = cam;
              opening = false;
              configure();
            }

            public void onDisconnected(CameraDevice cam) {
              lost(cam, "Mất kết nối");
            }

            public void onError(CameraDevice cam, int code) {
              lost(cam, "Lỗi camera " + code);
            }

            void lost(CameraDevice cam, String why) {
              cam.close();
              if (generation != ticket) return;
              closeDevice();
              event(why);
              banner(why + " · Chạm thử lại");
            }
          },
          ui);
      ui.postDelayed(
          () -> {
            if (ticket == generation && opening) {
              closeDevice();
              banner("Camera chưa phản hồi · Chạm thử lại");
            }
          },
          10000);
    } catch (Exception e) {
      opening = false;
      failure("Không mở được camera", e);
      banner("Chạm để thử lại");
    }
  }

  void closeDevice() {
    generation++;
    opening = false;
    torch = false;
    stopVendor();
    if (recorder != null) finishVideo(false);
    releaseSession();
    if (device != null) {
      device.close();
      device = null;
    }
    busy = false;
    refresh();
  }

  void releaseSession() {
    layout.actions.stop();
    countingDown = false;
    zoomFlow.newStream();
    timing.breakStream();
    zoomRow.cancel();
    fastPreview = null;
    layout.framing.stop();
    releaseGuard();
    ++sequence;
    roll.interrupted(captureIndex);
    captureIndex++;
    waiting = false;
    request = null;
    warmStill = null;
    clearObservation();
    clearWait();
    autoIso = 100;
    autoTime = 10000000L;
    ready = false;
    clearPoint("session");
    if (vendor != null) vendor.close();
    if (session != null) {
      session.close();
      session = null;
    }
    if (rawImage != null) {
      rawImage.close();
      rawImage = null;
    }
    rawResult = null;
    if (reader != null) {
      reader.close();
      reader = null;
    }
    if (screen != null) {
      screen.release();
      screen = null;
    }
  }

  void selectMode(int pos) {
    if (pos == mode) return;
    selectMode(pos, false);
  }

  void selectMode(int pos, boolean maxSize) {
    if (blocked() || maxSize && (pos != PHOTO || !largerJpeg())) return;
    if (mode == pos && highRes == maxSize) return;
    // A change of photo processing does not by itself require new output surfaces.
    boolean reuse =
        ready
            && session != null
            && reader != null
            && vendor == null
            && mode != VIDEO
            && pos != VIDEO
            && !dng()
            && !highRes
            && output != null
            && !waiting;
    zoomRow.cancel();
    layout.framing.stop();
    layout.quick.close();
    stopVendor();
    layout.actions.stop();
    int before = mode;
    cropFactor = 1;
    highRes = maxSize;
    mode = pos;
    if (before == GR || before == XPAN || mode == GR || mode == XPAN) restoreProfile();
    if (before == XPAN || pos == XPAN) layout.orientation(pos == XPAN);
    if (pos == XPAN) {
      highRes = false;
      zoom = zoomRange.clamp(1f);
    }
    lastGrTap = -1000;
    if (pos == PEOPLE && cc != null && Probe.back(cc) && zoomRange.contains(2f)) zoom = 2;
    else if (pos == GR) {
      highRes = false;
      float mm = equivalent();
      zoom = zoomRange.clamp(mm > 0 ? 28f / mm : 1f);
    } else if (before == PEOPLE || before == GR) zoom = zoomRange.clamp(1f);
    ev = 0;
    if (reuse && !highRes && !dng() && output.equals(stillSize())) {
      releaseGuard();
      clearPoint("mode");
      clearObservation();
      autoIso = 100;
      autoTime = 10000000L;
      if (repeat()) {
        fit();
        refresh();
        layout.modeMotion(before);
        return;
      }
    }
    refresh();
    layout.modeMotion(before);
    configure();
  }

  void changeCamera(String key) {
    if (blocked() || key.equals(id)) return;
    layout.quick.close();
    closeDevice();
    id = key;
    cc = null;
    zoom = 1;
    cropFactor = 1;
    ev = iso = 0;
    wb = CONTROL_AWB_MODE_AUTO;
    raw = highRes = uhd = fps60 = false;
    open();
  }

  void reverse() {
    if (blocked() || cc == null) return;
    for (String k : available.keySet())
      if (Probe.back(available.get(k)) != Probe.back(cc)) {
        changeCamera(k);
        return;
      }
    chooseCamera();
  }

  void chooseCamera() {
    if (blocked() || available.isEmpty()) return;
    List<String> keys = new ArrayList<>(available.keySet());
    String[] names = new String[keys.size()];
    for (int i = 0; i < names.length; i++)
      names[i] = Probe.name(available.get(keys.get(i)), keys.get(i));
    new AlertDialog.Builder(this)
        .setTitle("Camera ROM cho mở")
        .setItems(names, (d, i) -> changeCamera(keys.get(i)))
        .setNegativeButton("Đóng", null)
        .show();
  }

  boolean dng() {
    return mode == PRO && raw;
  }

  boolean manual() {
    return mode == PRO && iso > 0;
  }

  boolean process() {
    return vendor == null && (mode == PHOTO || mode == PEOPLE) && clarity && !highRes;
  }

  private CameraCharacteristics keyOwner;
  private Set<CaptureRequest.Key<?>> supportedKeys;
  // Public Android 16 key. Resolve from this camera's advertised keys so SDK 35
  // builds and older devices can still use the default method.
  private CaptureRequest.Key<Integer> zoomMethod;
  private static final int METHOD_ZOOM_RATIO = 1;

  @SuppressWarnings("unchecked")
  private CaptureRequest.Key<Integer> findZoomMethod() {
    if (Build.VERSION.SDK_INT >= 36 && supportedKeys.contains(CONTROL_ZOOM_RATIO))
      for (CaptureRequest.Key<?> key : supportedKeys)
        if ("android.control.zoomMethod".equals(key.getName()))
          return (CaptureRequest.Key<Integer>) key;
    return null;
  }

  boolean can(CaptureRequest.Key<?> key) {
    if (cc == null) return false;
    try {
      if (keyOwner != cc) {
        supportedKeys = new HashSet<>(cc.getAvailableCaptureRequestKeys());
        zoomMethod = findZoomMethod();
        keyOwner = cc;
      }
      return supportedKeys.contains(key);
    } catch (RuntimeException e) {
      return false;
    }
  }

  Range<Integer> evRange() {
    Range<Integer> r = cc.get(CONTROL_AE_COMPENSATION_RANGE);
    return r == null ? new Range<>(0, 0) : r;
  }

  void showEV() {
    if (cc == null) return;
    Range<Integer> r = evRange();
    Rational step = cc.get(CONTROL_AE_COMPENSATION_STEP);
    exposure.setMax(r.getUpper() - r.getLower());
    exposure.setProgress(ev - r.getLower());
    exposure.setEnabled(canEv() && !busy && ready);
    layout.exposureButton.setText(
        manual()
            ? "M"
            : "EV  " + (step == null || ev == 0 ? "0.0" : fmt("%+.1f", ev * step.floatValue())));
    evLabel.setText(
        autoEv != 0 && step != null
            ? fmt("A %+.1f", autoEv * step.floatValue())
            : manual()
                ? "M"
                : step == null || ev == 0 ? "EV 0" : fmt("%+.1f", ev * step.floatValue()));
  }

  void refresh() {
    for (int i = 0; i < tabs.length; i++) {
      tabs[i].setTextColor(i == mode ? LIME : GRAY);
      tabs[i].setTypeface(null, i == mode ? Typeface.BOLD : Typeface.NORMAL);
      tabs[i].setEnabled(!blocked());
    }
    if (cc != null) {
      camName.setText(Probe.idName(cc, id));
      showEV();
    } else exposure.setEnabled(false);
    String tag =
        vendor != null
            ? ("ROM  ·  " + vendor.label)
            : mode == VIDEO
                ? videoLabel() + "  " + (fps60 ? "60" : "30") + (audio ? "  MIC" : "  TẮT MIC")
                : dng()
                    ? "RAW  DNG"
                    : process()
                        ? "TRONG" + (keepBoth ? "  + JPG" : "")
                        : highRes
                            ? "JPEG  MAX"
                            : mode == NIGHT
                                ? "ĐÊM" + (delaySeconds() > 0 ? "  " + delaySeconds() + " s" : "")
                                : mode == PRO ? "PRO  JPEG" : "JPEG";
    quality.setText(tag + (torch ? "  • Đèn" : ""));
    quality.setTextColor(process() ? LIME : INK);
    layout.sync();
    shutter.movie = mode == VIDEO;
    shutter.recording = recording;
    shutter.setContentDescription(
        countingDown
            ? "Hủy hẹn giờ"
            : recording ? "Dừng quay" : mode == VIDEO ? "Quay video" : "Chụp ảnh");
    shutter.invalidate();
    shutter.setAlpha(ready && (!busy || countingDown) ? 1 : .48f);
    album.setAlpha(recording ? .4f : 1f);
    for (View v : new View[] {flip, tune, camName, reportButton}) v.setAlpha(blocked() ? .4f : 1);
    zoomButtons();
  }

  String ratio(float f) {
    int unit = Math.round(f * 100);
    if (unit % 100 == 0) return (unit / 100) + "×";
    if (unit % 10 != 0 && f < 1)
      return (unit / 100) + "." + (unit % 100 < 10 ? "0" : "") + (unit % 100) + "×";
    int tenth = Math.round(f * 10);
    return (tenth / 10) + "." + (tenth % 10) + "×";
  }

  void zoomButtons() {
    zoomRow.sync();
  }

  void grTap(int focal, long now) {
    float mm = equivalent();
    if (mode != GR || mm <= 0 || blocked() || !ready) return;
    int alt = focal == 28 ? 35 : 50;
    float goal = zoomRow.target();
    boolean cropped = Math.abs(goal - alt / mm) < .02f;
    boolean current = Math.abs(goal - focal / mm) < .02f;
    boolean twice =
        lastGr == focal
            && now >= lastGrTap
            && now - lastGrTap <= ViewConfiguration.getDoubleTapTimeout();
    if (twice && current && zoomRange.contains(alt / mm)) {
      zoomRow.glide(alt / mm);
      lastGrTap = -1000;
      return;
    }
    if (cropped || !current) zoomRow.glide(focal / mm);
    lastGr = focal;
    lastGrTap = cropped ? -1000 : now;
  }

  void setZoom(float z) {
    if (vendor != null || busy || !ready) return;
    if (!Float.isFinite(z)) return;
    if (recording && lockZoom) return;
    float wanted = Math.max(zoomRange.getLower(), Math.min(z, zoomMax()));
    z = zoomRange.clamp(wanted);
    float extra = wanted / z;
    boolean sensorChanged = Math.abs(z - zoom) >= .0001f;
    boolean cropChanged = Math.abs(extra - cropFactor) > .000001f;
    if (!sensorChanged && !cropChanged) return;
    boolean reset = point != null || autoEv != 0;
    layout.framing.stop();
    float previousZoom = zoom;
    if (sensorChanged) clearObservation();
    else sceneStable.reset();
    zoom = z;
    cropFactor = extra;
    if (cropChanged) {
      zoomPreview.stop();
      applyCrop(texture.getWidth(), texture.getHeight());
    }
    if (reset) fastPreview = null;
    boolean changedEv = autoEv != 0;
    releaseGuard();
    if (changedEv) showEV();
    if (point != null || guide.fx >= 0) clearPoint("zoom");
    zoomRow.update(viewZoom());
    if (session != null && (sensorChanged || reset) && !repeatZoom()) {
      rejectZoom(previousZoom);
    }
  }

  void rejectZoom(float previous) {
    zoomFlow.rejected();
    zoomRow.cancel();
    zoom = zoomRange.clamp(zoomFlow.fallback(previous));
    cropFactor = 1;
    applyCrop(texture.getWidth(), texture.getHeight());
    zoomButtons();
    if (!repeat()) configError();
    else say("ROM từ chối mức zoom · Đã quay về " + ratio(zoom));
  }

  void openLast() {
    layout.actions.stop();
    roll.open();
  }

  final ArrayList<String> items = new ArrayList<>();
  final ArrayList<Runnable> actions = new ArrayList<>();

  void option(String title, Runnable f) {
    items.add(title);
    actions.add(f);
  }

  String check(boolean yes) {
    return yes ? "✓   " : "○   ";
  }

  void setPrintStyle(FrameStyle next) {
    if (engine != next.engine) return;
    printStyle = next;
    next.save(prefs);
  }

  void chooseBorder() {
    if (blocked() || !canColor()) return;
    new FrameDialog(
            this,
            printStyle,
            applied(),
            next -> {
              if (blocked() || !canColor()) return;
              setPrintStyle(next);
              refresh();
            })
        .open();
  }

  void options() {
    if (cc == null || blocked()) return;
    items.clear();
    actions.clear();
    option("GT tự nhiên · 1×, EV 0, lưu cả gốc khi chỉnh", this::naturalBaseline);
    if (canColor()) {
      option(
          "Hồ sơ ống kính · " + Optics.LIGHT_NAMES[adapt.ordinal()],
          () ->
              new AlertDialog.Builder(this)
                  .setTitle("Ánh sáng")
                  .setItems(
                      Optics.LIGHT_NAMES,
                      (dialog, i) -> {
                        adapt = Optics.Light.values()[i];
                        prefs.edit().putInt("adapt", i).apply();
                        refresh();
                      })
                  .show());
      if (adapt != Optics.Light.OFF)
        option(
            check(detail) + "Phong cảnh · chi tiết và sắc trời nhẹ",
            () -> {
              detail = !detail;
              prefs.edit().putBoolean("detail", detail).apply();
            });
      option("Khung ảnh · " + FilmPrint.PAPERS[printStyle.paper], this::chooseBorder);
      if (mode != XPAN) option("XPan · khung ngang 65:24", () -> selectMode(XPAN));
    }
    if (hasExtension(mode)) {
      option(
          check(vendor != null) + Vendor.title(mode) + " từ ROM · thử Camera2",
          this::toggleExtension);
    }
    if (vendor == null) {
      if (mode == VIDEO) {
        option(
            check(audio) + "Thu âm bằng mic",
            () -> {
              if (!audio && !hasPermission(Manifest.permission.RECORD_AUDIO))
                requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 2);
              else audio = !audio;
            });
        if (videoSize(true) != null)
          option(
              check(uhd) + "Thử 4K UHD",
              () -> {
                uhd = !uhd;
                fps60 = false;
                configure();
              });
        if (can60())
          option(
              check(fps60) + "Thử 60 hình/giây",
              () -> {
                fps60 = !fps60;
                configure();
              });
        if (can(CONTROL_VIDEO_STABILIZATION_MODE)
            && Probe.has(
                cc.get(CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES),
                CONTROL_VIDEO_STABILIZATION_MODE_ON))
          option(
              check(steady) + "Chống rung điện tử",
              () -> {
                steady = !steady;
                applyControl(() -> steady = !steady);
              });
      } else {
        if (mode == PRO) {
          if (Probe.raw(cc))
            option(
                check(raw) + "RAW · chỉ lưu DNG",
                () -> {
                  raw = !raw;
                  configure();
                });
          if (Probe.has(
                  cc.get(REQUEST_AVAILABLE_CAPABILITIES),
                  REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
              && can(CONTROL_AE_MODE)
              && can(SENSOR_SENSITIVITY)
              && can(SENSOR_EXPOSURE_TIME)
              && cc.get(SENSOR_INFO_SENSITIVITY_RANGE) != null
              && cc.get(SENSOR_INFO_EXPOSURE_TIME_RANGE) != null) {
            option("ISO    " + (iso == 0 ? "Tự động" : iso), () -> manualMenu(true));
            option("Tốc độ    " + (iso == 0 ? "Tự động" : speed(timeNs)), () -> manualMenu(false));
          }
          if (can(CONTROL_AWB_MODE)
              && cc.get(CONTROL_AWB_AVAILABLE_MODES) != null
              && cc.get(CONTROL_AWB_AVAILABLE_MODES).length > 1)
            option("Cân bằng trắng    " + wbName(wb), () -> whiteMenu());
          option(
              "Đặt lại Pro",
              () -> {
                iso = 0;
                ev = 0;
                raw = false;
                wb = CONTROL_AWB_MODE_AUTO;
                configure();
              });
        }
        if (mode == NIGHT) option("Hẹn giờ · " + delaySeconds() + " s", layout.sheets::timer);
        if (mode == PHOTO && canProtect())
          option(check(protect) + "Giữ vùng sáng · EV tự động", this::toggleProtect);
        if (mode == PHOTO || mode == PEOPLE) {
          option(
              check(clarity && !highRes) + "Trong · giảm màn xám nhẹ",
              () -> {
                clarity = !process();
                if (clarity && highRes) {
                  highRes = false;
                  configure();
                }
              });
          option(check(keepBoth) + "Lưu thêm JPEG gốc khi có chỉnh", () -> keepBoth = !keepBoth);
        }
        if (!dng() && mode != XPAN) {
          if (largerJpeg())
            option(
                check(highRes) + "JPEG lớn nhất ở chế độ thường",
                () -> {
                  highRes = !highRes;
                  configure();
                });
          if (can(EDGE_MODE) && Probe.has(cc.get(EDGE_AVAILABLE_EDGE_MODES), EDGE_MODE_OFF))
            option(
                check(reduceEdges) + "Giảm tăng nét của máy",
                () -> {
                  reduceEdges = !reduceEdges;
                  applyControl(() -> reduceEdges = !reduceEdges);
                });
        }
      }
      if (canFlash()) option(check(torch) + "Đèn liên tục", this::toggleLight);
    } else if (mode == NIGHT) option("Hẹn giờ · " + delaySeconds() + " s", layout.sheets::timer);
    if (canColor()) option("Xử lý ảnh · " + engine.label, this::chooseEngine);
    if (canColor())
      option("Bảng màu · " + (applied() == null ? "Gốc" : applied().name), this::showLooks);
    if (canColor() && mode != PHOTO && mode != PEOPLE)
      option(check(keepBoth) + "Lưu thêm JPEG gốc khi có chỉnh", () -> keepBoth = !keepBoth);
    option("Camera ROM cho mở", this::chooseCamera);
    option("Xuất báo cáo Camera2", this::report);
    option("Thông số camera đang dùng", () -> details());
    new AlertDialog.Builder(this)
        .setTitle(MODES[mode] + "   /   Tùy chỉnh")
        .setItems(
            items.toArray(new String[0]),
            (d, i) -> {
              actions.get(i).run();
              prefs
                  .edit()
                  .putBoolean("protect", protect)
                  .putBoolean("tone", clarity)
                  .putBoolean("both", keepBoth)
                  .putBoolean("edges", reduceEdges)
                  .apply();
              refresh();
            })
        .setNegativeButton("Đóng", null)
        .show();
  }

  void stopVendor() {
    if (vendor != null) {
      vendor.close();
      vendor = null;
    }
  }

  void queryVendor() {
    if (!ready || busy || recording) return;
    busy = true;
    refresh();
    banner("Đang kiểm tra Camera2…");
    int job = ++captureIndex;
    final int token = sequence, selected = mode;
    final String key = id;
    diagnostics.execute(
        () -> {
          Vendor test = null;
          try {
            test = Vendor.timed(() -> Vendor.query(cm, key, selected), 6500);
          } catch (Exception ignored) {
          }
          Vendor result = test;
          ui.post(
              () -> {
                if (sequence != token || !resumed || !busy || job != captureIndex) return;
                ++captureIndex;
                busy = false;
                banner("");
                if (result == null) {
                  extensions.remove(selected);
                  say("ROM chưa cung cấp chế độ này cho camera " + key);
                  refresh();
                  return;
                }
                vendor = result;
                torch = false;
                highRes = false;
                ev = 0;
                zoom = zoomRange.clamp(1f);
                live = result.label + " · ROM";
                hud.setText("Camera2  ·  ROM");
                configure();
              });
        });
    ui.postDelayed(
        () -> {
          if (sequence == token && captureIndex == job && busy) {
            busy = false;
            banner("");
            refresh();
            say("Dịch vụ mở rộng chưa phản hồi");
          }
        },
        10000);
  }

  void details() {
    String s =
        Probe.name(cc, id)
            + "\n"
            + (output == null ? "" : output.toString())
            + "   ·   "
            + ratio(zoom)
            + "\n"
            + live
            + "\n\nISO  "
            + cc.get(SENSOR_INFO_SENSITIVITY_RANGE)
            + "\nZoom  "
            + zoomRange
            + "\nKhẩu độ  "
            + Arrays.toString(cc.get(LENS_INFO_AVAILABLE_APERTURES))
            + "\nID vật lý  "
            + cc.getPhysicalCameraIds()
            + "\n\n"
            + Build.MODEL
            + "  ·  Android "
            + Build.VERSION.RELEASE
            + "\n"
            + Build.DISPLAY
            + "\n\nNét GT Lab   "
            + VERSION;
    new AlertDialog.Builder(this)
        .setTitle("Camera2")
        .setMessage(s)
        .setPositiveButton("Đóng", null)
        .show();
  }

  int autoIso = 100;
  long autoTime = 10000000L;

  String speed(long n) {
    return n <= 0 ? "—" : n >= 1000000000L ? fmt("%.1f s", n / 1e9) : "1/" + Math.round(1e9 / n);
  }

  void manualMenu(boolean sensitivity) {
    Range<Integer> sr = cc.get(SENSOR_INFO_SENSITIVITY_RANGE);
    Range<Long> tr = cc.get(SENSOR_INFO_EXPOSURE_TIME_RANGE);
    List<Long> vals = new ArrayList<>();
    List<String> names = new ArrayList<>();
    names.add("Tự động cả ISO và tốc độ");
    long[] vs =
        sensitivity
            ? new long[] {25, 50, 64, 100, 125, 200, 400, 800, 1600, 3200, 6400, 12800, 25600}
            : new long[] {
              125000,
              250000,
              500000,
              1000000,
              2000000,
              4000000,
              8000000,
              10000000,
              16666667,
              20000000,
              33333333,
              66666667,
              125000000,
              250000000,
              500000000,
              1000000000L,
              2000000000L
            };
    for (long v : vs)
      if (sensitivity ? sr.contains((int) v) : tr.contains(v)) {
        vals.add(v);
        names.add(sensitivity ? "ISO " + v : speed(v));
      }
    new AlertDialog.Builder(this)
        .setTitle(sensitivity ? "ISO · khóa tốc độ" : "Tốc độ · khóa ISO")
        .setItems(
            names.toArray(new String[0]),
            (d, i) -> {
              int oldIso = iso;
              long oldTime = timeNs;
              if (i == 0) iso = 0;
              else {
                if (iso == 0) {
                  iso = sr.clamp(autoIso);
                  timeNs = tr.clamp(autoTime);
                }
                if (sensitivity) iso = vals.get(i - 1).intValue();
                else timeNs = vals.get(i - 1);
              }
              applyControl(
                  () -> {
                    iso = oldIso;
                    timeNs = oldTime;
                  });
              refresh();
            })
        .show();
  }

  String wbName(int n) {
    String[] names = {
      "Tắt",
      "Tự động",
      "Đèn sợi đốt",
      "Huỳnh quang",
      "Huỳnh quang ấm",
      "Nắng",
      "Nhiều mây",
      "Chạng vạng",
      "Bóng râm"
    };
    return n >= 0 && n < names.length ? names[n] : "WB " + n;
  }

  void whiteMenu() {
    List<Integer> vals = new ArrayList<>();
    List<String> names = new ArrayList<>();
    int[] modes = cc.get(CONTROL_AWB_AVAILABLE_MODES);
    if (modes != null)
      for (int n : modes)
        if (n > 0) {
          vals.add(n);
          names.add(wbName(n));
        }
    new AlertDialog.Builder(this)
        .setTitle("Cân bằng trắng")
        .setItems(
            names.toArray(new String[0]),
            (d, i) -> {
              int previous = wb;
              wb = vals.get(i);
              applyControl(() -> wb = previous);
            })
        .show();
  }

  void report() {
    if (blocked() || reporting) return;
    if (!hasPermission(Manifest.permission.CAMERA)) {
      retry();
      return;
    }
    String sample =
        "camera="
            + id
            + " | "
            + live
            + " | "
            + MODES[mode]
            + " | "
            + output
            + " | "
            + ratio(viewZoom())
            + " | cameraZoom="
            + zoom
            + " | crop="
            + cropFactor;
    String note = lastEvent + (applied() == null ? "" : " | " + applied().metadata());
    Map<String, String> observations = new LinkedHashMap<>(seenLenses);
    String pacing = timing.summary();
    String zoomSummary =
        zoomFlow.summary()
            + " | "
            + zoomPreview.frames.summary()
            + " | method="
            + (zoomMethod != null ? "ZOOM_RATIO" : "AUTO");
    List<String> switches = zoomFlow.transitions();
    Map<String, Object> capture = trace.snapshot();
    reporting = true;
    reportButton.setText("Đang đọc");
    diagnostics.execute(
        () -> {
          try {
            String data =
                Probe.read(cm, sample, note, observations, pacing, zoomSummary, switches, capture);
            MediaFiles out =
                MediaFiles.save(this, "json", s -> s.write(data.getBytes(StandardCharsets.UTF_8)));
            ui.post(
                () -> {
                  if (!resumed || isFinishing() || isDestroyed()) return;
                  new AlertDialog.Builder(this)
                      .setTitle("Đã lưu báo cáo Camera2")
                      .setMessage(
                          "Download/NetGT/"
                              + out.filename
                              + "\n\n"
                              + "Gồm mẫu máy, bản dựng Android, thông số Camera2 và trạng thái"
                              + " chụp. Không kèm ảnh, vị trí hay IMEI.")
                      .setNegativeButton("Đóng", null)
                      .setPositiveButton(
                          "Chia sẻ…",
                          (d, i) -> {
                            Intent share =
                                new Intent(Intent.ACTION_SEND)
                                    .setType("application/json")
                                    .putExtra(Intent.EXTRA_STREAM, out.uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(share, "Chia sẻ báo cáo"));
                          })
                      .show();
                });
          } catch (Exception e) {
            ui.post(() -> failure("Không xuất được báo cáo", e));
          } finally {
            ui.post(
                () -> {
                  reporting = false;
                  reportButton.setText("Báo cáo");
                });
          }
        });
  }

  // All camera/session state lives on the main looper. Generation checks reject stale callbacks.
  static long area(Size s) {
    return (long) s.getWidth() * s.getHeight();
  }

  static double aspect(Size s) {
    return (double) s.getWidth() / s.getHeight();
  }

  Size stillSize() {
    Size[] sizes = streams.getOutputSizes(dng() ? ImageFormat.RAW_SENSOR : ImageFormat.JPEG);
    if (sizes == null || sizes.length == 0) return null;
    Size best = null, small = sizes[0];
    for (Size s : sizes) {
      if (area(s) < area(small)) small = s;
      if (!highRes && !dng() && area(s) > 16500000) continue;
      if (best == null || area(s) > area(best)) best = s;
    }
    return best == null ? small : best;
  }

  String videoLabel() {
    if (output == null || !ready) return uhd ? "4K" : "Video";
    if (output.getWidth() == 3840 && output.getHeight() == 2160) return "4K";
    if (output.getWidth() == 1920 && output.getHeight() == 1080) return "FHD";
    return output.toString();
  }

  Size videoSize(boolean ask4k) {
    Size[] list = streams.getOutputSizes(MediaRecorder.class);
    Size best = null;
    if (list != null)
      for (Size s : list) {
        if (ask4k) {
          if (s.getWidth() == 3840 && s.getHeight() == 2160) return s;
          continue;
        }
        if (s.getWidth() > 1920 || s.getHeight() > 1080) continue;
        if (best == null || area(s) > area(best)) best = s;
      }
    return best;
  }

  Size previewSize(Size target) {
    Size[] list = streams.getOutputSizes(SurfaceTexture.class);
    Size best = null;
    double min = Double.MAX_VALUE;
    for (Size s : list) {
      double v =
          Math.abs(aspect(s) - aspect(target)) * 10000
              + Math.abs(s.getWidth() - 1280)
              + (s.getWidth() > 1920 || s.getHeight() > 1080 ? 5000 : 0);
      if (v < min) {
        best = s;
        min = v;
      }
    }
    return best;
  }

  Range<Integer> flexibleRate() {
    if (cc == null || !can(CONTROL_AE_TARGET_FPS_RANGE)) return null;
    Range<Integer>[] list = cc.get(CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
    Range<Integer> pick = null;
    if (list != null)
      for (Range<Integer> r : list)
        if (r.getUpper() == 30
            && r.getLower() >= 10
            && r.getLower() < 30
            && (pick == null || r.getLower() > pick.getLower())) pick = r;
    return pick;
  }

  Range<Integer> rate(int n) {
    if (n == 30 && flexible) {
      Range<Integer> r = flexibleRate();
      if (r != null) return r;
    }
    Range<Integer>[] list = cc.get(CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
    Range<Integer> best = null;
    if (list != null)
      for (Range<Integer> r : list)
        if (r.getUpper() == n && (best == null || r.getLower() > best.getLower())) best = r;
    return best;
  }

  boolean can60() {
    if (!can(CONTROL_AE_TARGET_FPS_RANGE) || rate(60) == null || videoSize(uhd) == null)
      return false;
    try {
      long duration = streams.getOutputMinFrameDuration(MediaRecorder.class, videoSize(uhd));
      return duration > 0 && duration <= 16800000;
    } catch (Exception ex) {
      return false;
    }
  }

  boolean square() {
    return squarePhoto && mode == PHOTO && canColor();
  }

  void fit() {
    if (preview == null || stage.getWidth() == 0 || stage.getHeight() == 0 || cc == null) return;
    if (mode == XPAN) {
      layout.fitPan();
      return;
    }
    boolean swap = sensorDegrees() % 180 == 90;
    double ratio = swap ? 1.0 / aspect(preview) : aspect(preview);
    if (square()) ratio = 1;
    int w = Math.min(stage.getWidth(), (int) Math.round(stage.getHeight() * ratio));
    int h = Math.min(stage.getHeight(), (int) Math.round(w / ratio));
    applyCrop(w, h);
    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) frame.getLayoutParams();
    if (p.width != w || p.height != h) {
      p.width = w;
      p.height = h;
      frame.setLayoutParams(p);
    }
  }

  void applyCrop(int w, int h) {
    if (mode == XPAN) return;
    if (w <= 0 || h <= 0 || preview == null || (!square() && cropFactor == 1)) {
      texture.setTransform(null);
      return;
    }
    float ratio =
        square()
            ? (float) (sensorDegrees() % 180 == 90 ? 1.0 / aspect(preview) : aspect(preview))
            : 1;
    Matrix transform = new Matrix();
    transform.setScale(
        cropFactor * Math.max(1, ratio), cropFactor * Math.max(1, 1 / ratio), w * .5f, h * .5f);
    texture.setTransform(transform);
  }

  Surface recordSurface;

  void configure() {
    // Photo settings can change output format without going through selectMode.
    if (cropFactor > 1 && zoomMax() <= zoomRange.getUpper()) cropFactor = 1;
    if (device == null || !resumed || recording || !texture.isAvailable()) return;
    releaseSession();
    int ticket = sequence;
    try {
      boolean video = mode == VIDEO;
      if (video && uhd && videoSize(true) == null) uhd = false;
      if (video && fps60 && !can60()) fps60 = false;
      output = vendor != null ? vendor.photo : video ? videoSize(uhd) : stillSize();
      if (output == null) throw new IllegalStateException("output");
      preview = vendor != null ? vendor.preview : previewSize(output);
      fit();
      SurfaceTexture st = texture.getSurfaceTexture();
      st.setDefaultBufferSize(preview.getWidth(), preview.getHeight());
      screen = new Surface(st);
      List<Surface> list = new ArrayList<>();
      list.add(screen);
      if (!video) {
        reader =
            ImageReader.newInstance(
                output.getWidth(),
                output.getHeight(),
                dng() ? ImageFormat.RAW_SENSOR : ImageFormat.JPEG,
                2);
        reader.setOnImageAvailableListener(
            r -> {
              if (ticket == sequence && reader == r) image(r);
            },
            ui);
        list.add(reader.getSurface());
      }
      if (recorder != null) list.add(recordSurface);
      banner(recorder == null ? "Đang mở camera…" : "Đang bắt đầu quay…");
      refresh();
      if (vendor != null) {
        Vendor opt = vendor;
        List<OutputConfiguration> configs = new ArrayList<>();
        for (Surface out : list) configs.add(new OutputConfiguration(out));
        opt.open(
            device,
            configs,
            getMainExecutor(),
            new CameraExtensionSession.StateCallback() {
              @Override
              public void onConfigured(CameraExtensionSession s) {
                if (sequence != ticket || vendor != opt || device == null) {
                  Vendor.close(s);
                  return;
                }
                opt.session = s;
                try {
                  CaptureRequest.Builder b =
                      device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                  b.addTarget(screen);
                  s.setRepeatingRequest(
                      b.build(),
                      getMainExecutor(),
                      new CameraExtensionSession.ExtensionCaptureCallback() {});
                  ready = true;
                  banner("");
                  refresh();
                } catch (Exception e) {
                  configError();
                }
              }

              @Override
              public void onConfigureFailed(CameraExtensionSession s) {
                Vendor.close(s);
                if (ticket == sequence && opt == vendor) configError();
              }
            });
        ui.postDelayed(
            () -> {
              if (ticket == sequence && opt == vendor && !ready) configError();
            },
            12000);
        return;
      }
      device.createCaptureSession(
          list,
          new CameraCaptureSession.StateCallback() {
            public void onConfigured(CameraCaptureSession s) {
              if (ticket != sequence || device == null) {
                s.close();
                return;
              }
              session = s;
              ready = true;
              if (!repeat()) {
                configError();
                return;
              }
              if (recorder == null) prepareStill();
              if (recorder != null) {
                try {
                  recorder.start();
                  recording = true;
                  busy = false;
                  started = SystemClock.elapsedRealtime();
                  event("VIDEO " + output + " " + (fps60 ? 60 : 30) + "fps");
                  elapsed();
                } catch (Exception e) {
                  failure("Không bắt đầu được video", e);
                  configError();
                  return;
                }
              }
              banner("");
              refresh();
              Log.i("NetGT", "ready " + id + " " + MODES[mode] + " " + output + " " + preview);
            }

            public void onConfigureFailed(CameraCaptureSession s) {
              s.close();
              if (ticket == sequence) configError();
            }
          },
          ui);
      ui.postDelayed(
          () -> {
            if (sequence == ticket && !ready && resumed) configError();
          },
          12000);
    } catch (Exception e) {
      failure("Lỗi cấu hình camera", e);
      configError();
    }
  }

  void configError() {
    if (vendor != null) {
      extensions.remove(mode);
      stopVendor();
      busy = false;
      releaseSession();
      say("Không mở được tiện ích ROM · dùng Camera2 thường");
      ui.post(this::configure);
      return;
    }
    boolean active = recorder != null;
    if (active) finishVideo(false);
    releaseSession();
    busy = false;
    if (active || dng() || highRes || mode == VIDEO) {
      if (active || mode == VIDEO) {
        uhd = false;
        fps60 = false;
        if (!active) mode = PHOTO;
      } else {
        raw = false;
        highRes = false;
      }
      say("Máy từ chối cấu hình này. Đã về chế độ cơ bản.");
      refresh();
      ui.post(this::configure);
    } else {
      banner("Camera chưa sẵn sàng · Chạm thử lại");
      refresh();
    }
  }

  int sensorDegrees() {
    Integer value = cc == null ? null : cc.get(SENSOR_ORIENTATION);
    if (value != null && value >= 0 && value < 360 && value % 90 == 0) return value;
    return cc != null && !Probe.back(cc) ? 270 : 90;
  }

  int rotation() {
    int degrees = mode == XPAN ? layout.degrees() : phoneDegrees;
    return Tone.orientation(sensorDegrees(), degrees, !Probe.back(cc));
  }

  void controls(CaptureRequest.Builder b, boolean photo) {
    boolean video = mode == VIDEO;
    int[] af = cc.get(CONTROL_AF_AVAILABLE_MODES);
    int focus = video ? CONTROL_AF_MODE_CONTINUOUS_VIDEO : CONTROL_AF_MODE_CONTINUOUS_PICTURE;
    if (point != null && tapAf) focus = CONTROL_AF_MODE_AUTO;
    if (Probe.has(af, focus) && can(CONTROL_AF_MODE)) b.set(CONTROL_AF_MODE, focus);
    if (video
        && awbLock
        && recorder != null
        && can(CaptureRequest.CONTROL_AWB_LOCK)
        && Boolean.TRUE.equals(cc.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))
      b.set(CaptureRequest.CONTROL_AWB_LOCK, true);
    if (point != null) {
      if (allowFocusRegion && region(CONTROL_MAX_REGIONS_AF) && can(CONTROL_AF_REGIONS))
        b.set(CONTROL_AF_REGIONS, point);
      if (exposurePoint != null
          && region(CONTROL_MAX_REGIONS_AE)
          && can(CONTROL_AE_REGIONS)
          && !manual()) b.set(CONTROL_AE_REGIONS, exposurePoint);
    }
    if (can(CONTROL_ZOOM_RATIO)) {
      b.set(CONTROL_ZOOM_RATIO, zoom);
      if (zoomMethod != null) {
        try {
          b.set(zoomMethod, METHOD_ZOOM_RATIO);
        } catch (IllegalArgumentException | UnsupportedOperationException unsupported) {
          zoomMethod = null;
        }
      }
    }
    if (manual()) {
      b.set(CONTROL_AE_MODE, CONTROL_AE_MODE_OFF);
      b.set(SENSOR_SENSITIVITY, iso);
      b.set(SENSOR_EXPOSURE_TIME, timeNs);
      Long max = cc.get(SENSOR_INFO_MAX_FRAME_DURATION);
      if (max != null && can(SENSOR_FRAME_DURATION))
        b.set(SENSOR_FRAME_DURATION, Math.min(max, Math.max(33333333L, timeNs)));
    } else {
      if (can(CONTROL_AE_EXPOSURE_COMPENSATION))
        b.set(CONTROL_AE_EXPOSURE_COMPENSATION, ev + autoEv);
      if (can(CONTROL_AE_ANTIBANDING_MODE)
          && Probe.has(
              cc.get(CONTROL_AE_AVAILABLE_ANTIBANDING_MODES), CONTROL_AE_ANTIBANDING_MODE_AUTO))
        b.set(CONTROL_AE_ANTIBANDING_MODE, CONTROL_AE_ANTIBANDING_MODE_AUTO);
    }
    if (mode == PRO && can(CONTROL_AWB_MODE) && Probe.has(cc.get(CONTROL_AWB_AVAILABLE_MODES), wb))
      b.set(CONTROL_AWB_MODE, wb);
    if (mode == NIGHT || mode == PEOPLE) {
      int scene = mode == NIGHT ? CONTROL_SCENE_MODE_NIGHT : CONTROL_SCENE_MODE_FACE_PRIORITY;
      if (!tapAf
          && can(CONTROL_MODE)
          && can(CONTROL_SCENE_MODE)
          && Probe.has(cc.get(CONTROL_AVAILABLE_SCENE_MODES), scene)
          && Probe.has(cc.get(CONTROL_AVAILABLE_MODES), CONTROL_MODE_USE_SCENE_MODE)) {
        b.set(CONTROL_MODE, CONTROL_MODE_USE_SCENE_MODE);
        b.set(CONTROL_SCENE_MODE, scene);
      }
      if (mode == PEOPLE
          && can(STATISTICS_FACE_DETECT_MODE)
          && Probe.has(
              cc.get(STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES),
              STATISTICS_FACE_DETECT_MODE_SIMPLE))
        b.set(STATISTICS_FACE_DETECT_MODE, STATISTICS_FACE_DETECT_MODE_SIMPLE);
    }
    if (torch && canFlash()) b.set(FLASH_MODE, FLASH_MODE_TORCH);
    boolean eis =
        video
            && steady
            && can(CONTROL_VIDEO_STABILIZATION_MODE)
            && Probe.has(
                cc.get(CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES),
                CONTROL_VIDEO_STABILIZATION_MODE_ON);
    if (video) {
      Range<Integer> r = rate(fps60 ? 60 : 30);
      if (r != null && can(CONTROL_AE_TARGET_FPS_RANGE)) b.set(CONTROL_AE_TARGET_FPS_RANGE, r);
      if (can(CONTROL_VIDEO_STABILIZATION_MODE))
        b.set(
            CONTROL_VIDEO_STABILIZATION_MODE,
            eis ? CONTROL_VIDEO_STABILIZATION_MODE_ON : CONTROL_VIDEO_STABILIZATION_MODE_OFF);
    }
    if (can(LENS_OPTICAL_STABILIZATION_MODE)
        && Probe.has(
            cc.get(LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION), LENS_OPTICAL_STABILIZATION_MODE_ON))
      b.set(
          LENS_OPTICAL_STABILIZATION_MODE,
          eis ? LENS_OPTICAL_STABILIZATION_MODE_OFF : LENS_OPTICAL_STABILIZATION_MODE_ON);
    if (!video && !dng()) {
      if (reduceEdges
          && can(EDGE_MODE)
          && Probe.has(cc.get(EDGE_AVAILABLE_EDGE_MODES), EDGE_MODE_OFF))
        b.set(EDGE_MODE, EDGE_MODE_OFF);
      int[] supported =
          can(NOISE_REDUCTION_MODE)
              ? cc.get(NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES)
              : null;
      boolean lowLight = mode == NIGHT;
      if (photo && canColor() && adapt != Optics.Light.OFF) {
        int sensitivity = manual() ? iso : autoIso;
        long ns = manual() ? timeNs : autoTime;
        lowLight =
            Optics.darkness(
                    adapt == Optics.Light.AUTO && !autoNight && mode != NIGHT
                        ? Optics.Light.DAY
                        : adapt,
                    mode == NIGHT,
                    sensitivity,
                    ns,
                    110)
                >= .78f;
      }
      if (photo && lowLight && Probe.has(supported, NOISE_REDUCTION_MODE_HIGH_QUALITY))
        b.set(NOISE_REDUCTION_MODE, NOISE_REDUCTION_MODE_HIGH_QUALITY);
      else if (Probe.has(supported, NOISE_REDUCTION_MODE_FAST))
        b.set(NOISE_REDUCTION_MODE, NOISE_REDUCTION_MODE_FAST);
    }
  }

  boolean region(CameraCharacteristics.Key<Integer> key) {
    Integer n = cc.get(key);
    return n != null && n > 0;
  }

  CaptureRequest.Builder previewRequest() throws CameraAccessException {
    CaptureRequest.Builder b =
        device.createCaptureRequest(
            recorder == null ? CameraDevice.TEMPLATE_PREVIEW : CameraDevice.TEMPLATE_RECORD);
    b.addTarget(screen);
    if (recorder != null) b.addTarget(recordSurface);
    controls(b, false);
    if (point != null) b.setTag(focusSerial);
    return b;
  }

  // A built CaptureRequest is immutable. Reuse only its builder for consecutive zoom updates.
  private CaptureRequest.Builder fastPreview;

  private boolean repeatZoom() {
    return can(CONTROL_ZOOM_RATIO) && submitPreview(true);
  }

  boolean repeat() {
    sceneStable.reset();
    zoomFlow.supersede();
    fastPreview = null;
    return submitPreview(false);
  }

  private boolean submitPreview(boolean zoomOnly) {
    if (!ready || session == null) return false;
    for (int attempt = 0; attempt < 2; attempt++) {
      try {
        CaptureRequest.Builder b;
        if (zoomOnly) {
          if (fastPreview == null) fastPreview = previewRequest();
          b = fastPreview;
          b.set(CONTROL_ZOOM_RATIO, zoom);
          b.setTag(zoomFlow.command(SystemClock.elapsedRealtime(), zoom));
        } else b = previewRequest();
        session.setRepeatingRequest(b.build(), stats, ui);
        if (zoomOnly) {
          zoomFlow.sent();
          zoomPreview.submitted();
        }
        return true;
      } catch (Exception e) {
        fastPreview = null;
        if (zoomMethod != null && attempt == 0) {
          zoomMethod = null;
          continue;
        }
        if (!zoomOnly) failure("ROM từ chối thiết lập", e);
        return false;
      }
    }
    return false;
  }

  final CameraCaptureSession.CaptureCallback stats =
      new CameraCaptureSession.CaptureCallback() {
        @Override
        public void onCaptureFailed(
            CameraCaptureSession s, CaptureRequest r, CaptureFailure error) {
          if (s != session || !ready || busy || error.getReason() == CaptureFailure.REASON_FLUSHED)
            return;
          Object tag = r.getTag();
          if (tag instanceof ZoomFlow.Command && !zoomFlow.current((ZoomFlow.Command) tag)) return;
          if (zoomMethod != null && r.get(zoomMethod) != null) {
            zoomMethod = null;
            fastPreview = null;
            if (tag instanceof ZoomFlow.Command ? repeatZoom() : repeat()) return;
          }
          if (tag instanceof ZoomFlow.Command) rejectZoom(1f);
        }

        @Override
        public void onCaptureCompleted(
            CameraCaptureSession s, CaptureRequest r, TotalCaptureResult result) {
          long now = SystemClock.elapsedRealtime();
          if (s != session) return;
          Float actualZoom = result.get(CaptureResult.CONTROL_ZOOM_RATIO);
          String lens = result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
          ZoomFlow.Command cmd =
              r.getTag() instanceof ZoomFlow.Command ? (ZoomFlow.Command) r.getTag() : null;
          zoomPreview.result(result.get(CaptureResult.SENSOR_TIMESTAMP), actualZoom);
          boolean changed =
              zoomFlow.observe(
                  result.getFrameNumber(),
                  now,
                  cmd,
                  id,
                  lens,
                  actualZoom,
                  result.get(CaptureResult.SENSOR_FRAME_DURATION));
          if (ready && !busy && !zoomRow.moving() && zoomFlow.clamped(cmd)) {
            rejectZoom(zoom);
            return;
          }
          if (changed && zoomFlow.physicalSwitch()) zoomRow.switched(lens, now);
          if ((changed || lens == null && zoomRow.dial.lensName != null)
              && zoomRow.dial.isShown()) {
            zoomRow.dial.lensName = moduleLabel(lens);
            zoomRow.dial.invalidate();
          }
          if (changed && lens != null)
            seenLenses.put(
                id + "/" + lens,
                "lens="
                    + lens
                    + " | zoom="
                    + actualZoom
                    + " | mm="
                    + result.get(CaptureResult.LENS_FOCAL_LENGTH));
          if (actualZoom != null && Math.abs(actualZoom - zoom) > .04f) return;
          Float requestedZoom = r.get(CONTROL_ZOOM_RATIO);
          if (requestedZoom != null && Math.abs(requestedZoom - zoom) > .005f) return;
          if (cmd != null && !zoomFlow.current(cmd)) return;
          if (r.getTag() instanceof Integer && !Integer.valueOf(focusSerial).equals(r.getTag()))
            return;
          if (point != null && !Integer.valueOf(focusSerial).equals(r.getTag())) return;
          CaptureResult local = FocusPolicy.physical(result, lens);
          Integer sens = FocusPolicy.read(local, result, CaptureResult.SENSOR_SENSITIVITY);
          Long t = FocusPolicy.read(local, result, CaptureResult.SENSOR_EXPOSURE_TIME);
          if (sens != null) autoIso = sens;
          if (t != null) autoTime = t;
          lastStats = result;
          statsAt = now;
          boolean switched = physicalId != null && lens != null && !physicalId.equals(lens);
          physicalId = lens;
          lensPosition = FocusPolicy.read(local, result, CaptureResult.LENS_FOCUS_DISTANCE);
          focusMoving =
              Integer.valueOf(LENS_STATE_MOVING)
                  .equals(FocusPolicy.read(local, result, CaptureResult.LENS_STATE));
          liveAf = result.get(CaptureResult.CONTROL_AF_STATE);
          Integer ae = result.get(CaptureResult.CONTROL_AE_STATE);
          if (changed || switched) sceneStable.reset();
          sceneStable.observe(
              now,
              !busy
                  && point == null
                  && !focusMoving
                  && !zoomRow.moving()
                  && (modules.isEmpty() || lens != null)
                  && Integer.valueOf(CONTROL_AF_STATE_PASSIVE_FOCUSED).equals(liveAf)
                  && ae != null
                  && (ae == CONTROL_AE_STATE_CONVERGED || ae == CONTROL_AE_STATE_LOCKED)
                  && sens != null
                  && t != null
                  && !FocusPolicy.dim(sens, t));
          if (point != null
              && !waiting
              && (switched
                  || (changed && tapAf && currentProfile().band == FocusPolicy.Band.FIXED))) {
            clearPoint("lensChanged");
            repeat();
            resumePending("lensChanged");
          } else if (tapAf && focusDeadline != 0) {
            focusResult(focusSerial, result.getFrameNumber(), liveAf, focusMoving);
          } else if (passiveWait && !FocusPolicy.scanning(liveAf, focusMoving)) {
            resumePending("settled");
          }
          if (!changed && now - lastHud < 260) return;
          lastHud = now;
          String caption = "ISO " + (sens == null ? "—" : sens) + "   " + speed(t == null ? 0 : t);
          live =
              caption
                  + " | lens="
                  + (lens == null ? id : lens)
                  + " | AF="
                  + result.get(CaptureResult.CONTROL_AF_STATE)
                  + " | focusDiopters="
                  + lensPosition
                  + " | mm="
                  + result.get(CaptureResult.LENS_FOCAL_LENGTH)
                  + " | EVsteps="
                  + result.get(CaptureResult.CONTROL_AE_EXPOSURE_COMPENSATION)
                  + " | EIS="
                  + result.get(CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE)
                  + " | OIS="
                  + result.get(CaptureResult.LENS_OPTICAL_STABILIZATION_MODE)
                  + " | edge="
                  + result.get(CaptureResult.EDGE_MODE)
                  + " | NR="
                  + result.get(CaptureResult.NOISE_REDUCTION_MODE);
          if (zoomRow.dial.isShown()) {
            zoomRow.dial.lensName = moduleLabel(lens);
            zoomRow.dial.invalidate();
          }
          if (lens != null || modules.isEmpty()) {
            String physical = lens == null ? id : lens;
            seenLenses.put(
                id + "/" + physical,
                live + " | zoom=" + (actualZoom == null ? "≈" + ratio(zoom) : ratio(actualZoom)));
          }
          if (!recording && hud.isShown())
            hud.setText(caption + (lens != null ? "   · " + lens : ""));
        }
      };

  String moduleLabel(String physicalId) {
    if (physicalId == null) return null;
    CameraCharacteristics info = modules.get(physicalId);
    if (info == null) return null;
    try {
      float equiv = Shot.focal(info, null);
      if (equiv <= 0) return null;
      Optics.Lens lens = Optics.lens(Probe.back(info), equiv, zoom);
      Float min = info.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
      return Shot.label(lens) + (min != null && min == 0 ? " · nét cố định" : "");
    } catch (RuntimeException incomplete) {
      return null;
    }
  }

  void clearObservation() {
    sceneStable.reset();
    statsAt = -1;
    lastStats = null;
    physicalId = null;
    lensPosition = null;
    liveAf = null;
    focusMoving = false;
  }

  FocusPolicy.Profile currentProfile() {
    CameraCharacteristics active = modules.get(physicalId);
    if (active == null && !modules.isEmpty() && Probe.back(cc)) {
      // While a switch settles, use only an unambiguous module match. Never invent an ID.
      Optics.Lens fallback = null;
      if (lastStats != null && "RMX5200".equalsIgnoreCase(Build.MODEL)) {
        Float f = lastStats.get(CaptureResult.LENS_FOCAL_LENGTH),
            aperture = lastStats.get(CaptureResult.LENS_APERTURE);
        if (f != null && aperture != null) fallback = Optics.gtLens(f, aperture);
      }
      if (fallback == null && zoom < .91f) fallback = Optics.Lens.ULTRA;
      if (fallback != null)
        for (CameraCharacteristics info : modules.values()) {
          float mm = Shot.focal(info, null);
          if (mm > 0 && Optics.lens(true, mm, zoom) == fallback) {
            if (active != null) {
              active = null;
              break;
            }
            active = info;
          }
        }
    }
    return FocusPolicy.profile(
        cc,
        active,
        !modules.isEmpty(),
        zoom,
        lensPosition,
        FocusPolicy.dim(autoIso, autoTime) || mode == NIGHT);
  }

  void clearPoint(String reason) {
    trace.endFocus(SystemClock.elapsedRealtime(), reason);
    ++focusSerial;
    triggerFrame = Long.MAX_VALUE;
    tapAf = allowFocusRegion = false;
    point = exposurePoint = null;
    tappedProfile = null;
    focusDeadline = 0;
    guide.fx = -1;
    guide.invalidate();
  }

  void focus(float x, float y) {
    zoomRow.flush();
    if (vendor != null
        || !ready
        || busy
        || cc == null
        || session == null
        || preview == null
        || texture.getWidth() < 1
        || texture.getHeight() < 1
        || !Float.isFinite(x)
        || !Float.isFinite(y)) return;
    FocusPolicy.Profile profile = currentProfile();
    boolean afRegion = profile.afArea && region(CONTROL_MAX_REGIONS_AF) && can(CONTROL_AF_REGIONS);
    boolean aeRegion =
        profile.aeArea && region(CONTROL_MAX_REGIONS_AE) && can(CONTROL_AE_REGIONS) && !manual();
    // A center-only AF trigger would not focus the point the user actually touched.
    boolean trigger =
        afRegion && profile.autofocus && can(CONTROL_AF_MODE) && can(CONTROL_AF_TRIGGER);
    if (!afRegion && !aeRegion) {
      if (tipEnabled) say("Ống kính không hỗ trợ chạm lấy nét");
      return;
    }
    Rect a = cc.get(SENSOR_INFO_ACTIVE_ARRAY_SIZE);
    if (a == null || a.isEmpty()) return;
    // CONTROL_ZOOM_RATIO uses the field of view after zoom, in active-array coordinates.
    float u = x / texture.getWidth(), v = y / texture.getHeight();
    if (mode == XPAN || square() || cropFactor > 1) {
      Matrix inverse = new Matrix();
      if (!texture.getTransform(new Matrix()).invert(inverse)) return;
      float[] xy = {x, y};
      inverse.mapPoints(xy);
      u = xy[0] / texture.getWidth();
      v = xy[1] / texture.getHeight();
    }
    if (!Probe.back(cc)) u = 1 - u;
    float px = u, py = v;
    switch (sensorDegrees()) {
      case 90:
        px = v;
        py = 1 - u;
        break;
      case 180:
        px = 1 - u;
        py = 1 - v;
        break;
      case 270:
        px = 1 - v;
        py = u;
        break;
    }
    float w = Math.min(a.width(), (float) (a.height() * aspect(preview))),
        h = Math.min(a.height(), (float) (a.width() / aspect(preview)));
    int cx = Math.round(a.exactCenterX() + (px - .5f) * w),
        cy = Math.round(a.exactCenterY() + (py - .5f) * h);
    long now = SystemClock.elapsedRealtime();
    boolean cancel = tapAf;
    trace.focus(now, physicalId, profile, trigger);
    focusSensor = a;
    focusX = cx;
    focusY = cy;
    tappedProfile = profile;
    retried = false;
    exposurePoint = aeRegion ? regionAt(profile.meter(a, cx, cy)) : null;
    point = afRegion ? regionAt(profile.focus(a, cx, cy, false)) : exposurePoint;
    zoomRow.cancel();
    guide.fx = x;
    guide.fy = y;
    guide.focusStarted = SystemClock.uptimeMillis();
    guide.focusColor = Glyph.LIME;
    guide.invalidate();
    tapAf = trigger;
    allowFocusRegion = afRegion;
    focusDeadline = trigger ? now + profile.budgetMs() : 0;
    startFocus(cancel);
  }

  private MeteringRectangle[] regionAt(Rect rect) {
    return new MeteringRectangle[] {
      new MeteringRectangle(PhotoZoom.meter(rect, focusSensor, focusX, focusY, cropFactor), 900)
    };
  }

  void startFocus(boolean cancel) {
    int token = ++focusSerial;
    triggerFrame = Long.MAX_VALUE;
    try {
      if (!repeat()) throw new IllegalStateException("AF request");
      if (tapAf) {
        CaptureRequest.Builder b = previewRequest();
        // Switching continuous AF to AUTO already resets the first scan.
        if (cancel) {
          b.set(CONTROL_AF_TRIGGER, CONTROL_AF_TRIGGER_CANCEL);
          session.capture(b.build(), null, ui);
        }
        b.set(CONTROL_AF_TRIGGER, CONTROL_AF_TRIGGER_START);
        session.capture(
            b.build(),
            new CameraCaptureSession.CaptureCallback() {
              @Override
              public void onCaptureStarted(
                  CameraCaptureSession s, CaptureRequest r, long timestamp, long frame) {
                if (s == session && token == focusSerial) triggerFrame = frame;
              }

              @Override
              public void onCaptureCompleted(
                  CameraCaptureSession s, CaptureRequest r, TotalCaptureResult result) {
                if (s != session || token != focusSerial) return;
                long frame = result.getFrameNumber();
                if (triggerFrame == Long.MAX_VALUE) triggerFrame = frame;
                CaptureResult local =
                    FocusPolicy.physical(
                        result, result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID));
                focusResult(
                    token,
                    frame,
                    result.get(CaptureResult.CONTROL_AF_STATE),
                    Integer.valueOf(LENS_STATE_MOVING)
                        .equals(FocusPolicy.read(local, result, CaptureResult.LENS_STATE)));
              }

              @Override
              public void onCaptureFailed(
                  CameraCaptureSession s, CaptureRequest r, CaptureFailure failure) {
                if (s == session && token == focusSerial && focusDeadline != 0)
                  finishFocus("failed", false);
              }
            },
            ui);
        ui.postDelayed(
            () -> {
              if (token == focusSerial && focusDeadline != 0) finishFocus("timeout", false);
            },
            Math.max(0, focusDeadline - SystemClock.elapsedRealtime()));
      } else {
        trace.endFocus(
            SystemClock.elapsedRealtime(), allowFocusRegion ? "continuousRegion" : "meter");
        if (tipEnabled && !allowFocusRegion) say("Đã đo sáng tại điểm chạm");
      }
      ui.postDelayed(
          () -> {
            if (token == focusSerial && !waiting) {
              clearPoint("expired");
              repeat();
            }
          },
          3000);
    } catch (Exception e) {
      clearPoint("error");
      repeat();
      resumePending("error");
      failure("Chưa lấy được nét", e);
    }
  }

  void focusResult(int token, long frame, Integer state, boolean moving) {
    if (token != focusSerial
        || frame < triggerFrame
        || focusDeadline == 0
        || moving
        || !FocusPolicy.locked(state)) return;
    long now = SystemClock.elapsedRealtime();
    if (state == CONTROL_AF_STATE_FOCUSED_LOCKED) {
      finishFocus("locked", true);
      return;
    }
    // At the near stop, a wider area tends to lock onto the background.
    if (!retried
        && allowFocusRegion
        && tappedProfile.retry(focusDeadline - now)
        && currentProfile().band != FocusPolicy.Band.NEAR) {
      retried = true;
      trace.retried(now);
      point = regionAt(tappedProfile.focus(focusSensor, focusX, focusY, true));
      startFocus(true);
      return;
    }
    finishFocus("miss", false);
  }

  void finishFocus(String reason, boolean sharp) {
    focusDeadline = 0;
    trace.endFocus(SystemClock.elapsedRealtime(), reason);
    guide.focusColor = sharp ? 0xff71e2a4 : Glyph.RED;
    guide.invalidate();
    if (!sharp) {
      tapAf = false;
      if (tipEnabled && !busy) {
        FocusPolicy.Profile p = currentProfile();
        say(
            p.band == FocusPolicy.Band.NEAR
                ? (p.lens == Optics.Lens.TELE
                    ? "Lùi máy ra xa hoặc chuyển về 1×"
                    : "Lùi máy ra xa một chút rồi chạm lấy nét")
                : "Chưa khóa được nét · Chạm vào vùng có chi tiết");
      }
      if (pendingFocus < 0) repeat();
    }
    resumePending(reason);
  }

  @Override
  public boolean onKeyDown(int key, KeyEvent e) {
    if (roll.viewer.shown()) return super.onKeyDown(key, e);
    if (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) {
      int action = prefs.getInt("volume", 0);
      if (action == 2) return super.onKeyDown(key, e);
      if (action == 1) {
        zoomRow.scaleBy(key == KeyEvent.KEYCODE_VOLUME_UP ? 1.1f : 1 / 1.1f);
        zoomRow.finish();
      } else if (e.getRepeatCount() == 0) shoot();
      return true;
    }
    return super.onKeyDown(key, e);
  }

  void shoot() {
    if (countingDown && !roll.viewer.shown() && cancelTimer()) return;
    if (!ready || busy || roll.viewer.shown()) return;
    long pressed = SystemClock.elapsedRealtime();
    zoomRow.flush();
    zoomRow.cancel();
    if (!ready || busy) return;
    if (recording) {
      finishVideo(true);
      return;
    }
    if (mode == VIDEO) {
      startVideo();
      return;
    }
    if (pendingJpegs >= 2) {
      say("Đang lưu hai ảnh · Đợi một chút");
      return;
    }
    busy = true;
    int ticket = ++captureIndex;
    trace.begin(ticket, pressed, MODES[mode], viewZoom(), delaySeconds());
    trace.note(ticket, "cameraZoom", zoom);
    trace.note(ticket, "cropFactor", cropFactor);
    if (point != null) trace.linkTap(ticket);
    roll.begin(ticket);
    countdown(ticket, delaySeconds());
    refresh();
  }

  int delaySeconds() {
    return timerSeconds > 0 ? timerSeconds : mode == NIGHT && nightTimer ? 2 : 0;
  }

  void countdown(int ticket, int left) {
    if (ticket != captureIndex || !busy || !ready) return;
    countingDown = left > 0;
    if (left == 0) {
      afterFocus(ticket);
      return;
    }
    banner(String.valueOf(left));
    ui.postDelayed(() -> countdown(ticket, left - 1), 1000);
  }

  boolean cancelTimer() {
    if (!countingDown || !busy || waiting) return false;
    countingDown = false;
    trace.note(captureIndex, "gate", "cancelled");
    roll.cancelPending(captureIndex);
    ++captureIndex;
    busy = false;
    banner("");
    refresh();
    say("Đã hủy hẹn giờ");
    return true;
  }

  void clearWait() {
    if (focusTimeout != null) ui.removeCallbacks(focusTimeout);
    focusTimeout = null;
    pendingFocus = -1;
    passiveWait = false;
  }

  void afterFocus(int ticket) {
    if (ticket != captureIndex || !ready || !busy || waiting || pendingFocus >= 0) return;
    long now = SystemClock.elapsedRealtime();
    trace.phase(ticket, "readyMs", now);
    trace.note(ticket, "previewPhysicalId", physicalId);
    trace.note(ticket, "previewAfState", liveAf);
    long remaining = focusDeadline - now;
    if (focusDeadline != 0 && remaining <= 0 && tapAf) finishFocus("timeout", false);
    if (remaining <= 0
        && point == null
        && vendor == null
        && !manual()
        && statsAt >= 0
        && now - statsAt <= 160
        && FocusPolicy.scanning(liveAf, focusMoving)) {
      remaining = currentProfile().settleMs();
      passiveWait = remaining > 0;
    }
    pendingFocus = ticket;
    if (remaining <= 0) {
      resumePending("immediate");
      return;
    }
    trace.note(ticket, "waitLimitMs", remaining);
    focusTimeout =
        () -> {
          if (pendingFocus != ticket) return;
          if (tapAf && focusDeadline != 0) finishFocus("timeout", false);
          else resumePending(passiveWait ? "settleLimit" : "timeout");
        };
    ui.postDelayed(focusTimeout, remaining);
  }

  void resumePending(String reason) {
    int ticket = pendingFocus;
    if (ticket < 0) return;
    clearWait();
    if (ticket != captureIndex || waiting || !busy || !ready) return;
    trace.note(ticket, "gate", reason);
    trace.phase(ticket, "gateMs", SystemClock.elapsedRealtime());
    still(ticket);
  }

  private CaptureRequest.Builder newStill() throws CameraAccessException {
    CaptureRequest.Builder b = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
    b.addTarget(reader.getSurface());
    return b;
  }

  // Warm only the template and the output target. Controls are sampled at shutter time.
  void prepareStill() {
    int generation = sequence;
    ui.postDelayed(
        () -> {
          if (generation != sequence
              || !ready
              || busy
              || recording
              || session == null
              || reader == null
              || vendor != null
              || dng()
              || mode == VIDEO
              || zoomRow.moving()
              || warmStill != null) return;
          try {
            warmStill = newStill();
          } catch (CameraAccessException | RuntimeException ignored) {
          }
        },
        180);
  }

  boolean allowZsl(long now) {
    return !zslDisabled
        && vendor == null
        && !highRes
        && adapt != Optics.Light.NIGHT
        && !torch
        && point == null
        && !dng()
        && delaySeconds() == 0
        && (mode == PHOTO || mode == GR || mode == XPAN || mode == PEOPLE)
        && sceneStable.eligible(now)
        && can(CaptureRequest.CONTROL_ENABLE_ZSL);
  }

  void submitStill(
      int ticket, CaptureRequest.Builder b, CameraCaptureSession.CaptureCallback callback)
      throws CameraAccessException {
    boolean requestZsl = allowZsl(SystemClock.elapsedRealtime());
    sceneStable.reset();
    trace.note(ticket, "zslRequested", requestZsl);
    if (requestZsl) {
      boolean set = false;
      try {
        b.set(CaptureRequest.CONTROL_ENABLE_ZSL, true);
        set = true;
        trace.phase(ticket, "submittedMs", SystemClock.elapsedRealtime());
        session.capture(b.build(), callback, ui);
        return;
      } catch (IllegalArgumentException | UnsupportedOperationException rejected) {
        // The session did not accept this request. Retry only a synchronous rejection.
        zslDisabled = true;
        trace.note(ticket, "zslRejected", true);
        if (set) b.set(CaptureRequest.CONTROL_ENABLE_ZSL, null);
      }
    }
    trace.phase(ticket, "submittedMs", SystemClock.elapsedRealtime());
    session.capture(b.build(), callback, ui);
  }

  void still(int ticket) {
    try {
      shotRotation = rotation();
      final Shot.Request metadata = canColor() ? new Shot.Request(this) : null;
      request = metadata;
      banner("Đang chụp…");
      trace.note(ticket, "warm", warmStill != null);
      CaptureRequest.Builder b = warmStill == null ? newStill() : warmStill;
      warmStill = null;
      if (vendor != null) {
        b.set(JPEG_ORIENTATION, shotRotation);
        b.set(JPEG_QUALITY, (byte) 97);
        waiting = true;
        trace.phase(ticket, "submittedMs", SystemClock.elapsedRealtime());
        vendor.session.capture(
            b.build(),
            getMainExecutor(),
            new CameraExtensionSession.ExtensionCaptureCallback() {
              @Override
              public void onCaptureStarted(
                  CameraExtensionSession s, CaptureRequest r, long timestamp) {
                trace.started(ticket, SystemClock.elapsedRealtime(), timestamp, false);
                if (ticket == captureIndex) layout.exposureStarted(ticket);
              }

              @Override
              public void onCaptureFailed(CameraExtensionSession s, CaptureRequest req) {
                if (captureIndex == ticket && waiting)
                  photoError("Tiện ích không chụp được", new IOException("extension"));
              }

              @Override
              public void onCaptureFailed(CameraExtensionSession s, CaptureRequest req, int code) {
                onCaptureFailed(s, req);
              }
            });
        ui.postDelayed(
            () -> {
              if (ticket == captureIndex && waiting)
                photoError("Tiện ích hết thời gian", new IOException("timeout"));
            },
            30000);
        return;
      }
      controls(b, true);
      if (!dng()) {
        b.set(JPEG_ORIENTATION, shotRotation);
        b.set(JPEG_QUALITY, (byte) 97);
      }
      final boolean realtime =
          Integer.valueOf(SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME)
              .equals(cc.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE));
      submitStill(
          ticket,
          b,
          new CameraCaptureSession.CaptureCallback() {
            @Override
            public void onCaptureStarted(
                CameraCaptureSession s, CaptureRequest r, long timestamp, long number) {
              trace.started(ticket, SystemClock.elapsedRealtime(), timestamp, realtime);
              if (ticket == captureIndex) layout.exposureStarted(ticket);
            }

            @Override
            public void onCaptureCompleted(
                CameraCaptureSession s, CaptureRequest req, TotalCaptureResult r) {
              if (metadata != null) metadata.result.complete(r);
              String active = r.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID);
              CaptureResult local = FocusPolicy.physical(r, active);
              trace.note(ticket, "physicalId", active);
              trace.note(ticket, "afState", r.get(CaptureResult.CONTROL_AF_STATE));
              trace.note(
                  ticket,
                  "focusDiopters",
                  FocusPolicy.read(local, r, CaptureResult.LENS_FOCUS_DISTANCE));
              trace.note(ticket, "lensState", FocusPolicy.read(local, r, CaptureResult.LENS_STATE));
              trace.note(
                  ticket, "iso", FocusPolicy.read(local, r, CaptureResult.SENSOR_SENSITIVITY));
              trace.note(
                  ticket,
                  "exposureNs",
                  FocusPolicy.read(local, r, CaptureResult.SENSOR_EXPOSURE_TIME));
              trace.note(ticket, "zslReported", r.get(CaptureResult.CONTROL_ENABLE_ZSL));
              if (captureIndex != ticket) return;
              if (dng()) {
                rawResult = r;
                writeDng();
              }
            }

            @Override
            public void onCaptureFailed(
                CameraCaptureSession s, CaptureRequest req, CaptureFailure error) {
              if (Boolean.TRUE.equals(req.get(CaptureRequest.CONTROL_ENABLE_ZSL)))
                zslDisabled = true;
              if (ticket == captureIndex && (waiting || dng()))
                photoError("Máy từ chối chụp", new IOException("capture " + error.getReason()));
            }
          });
      ui.postDelayed(
          () -> {
            if (ticket == captureIndex && waiting)
              photoError("Camera phản hồi chậm", new IOException("timeout"));
          },
          14000);
      waiting = true;
    } catch (Exception e) {
      photoError("Không thể chụp", e);
    }
  }

  boolean waiting;
  // Only compressed JPEGs with owned bytes are queued. Keep DNG, extensions
  // and full-resolution streams exclusive until the ImageReader can be released.
  int pendingJpegs;
  int latestMediaTicket = -1;

  void queuedJpeg() {
    pendingJpegs++;
    busy = false;
    prepareStill();
    roll.syncButton();
    banner("");
    refresh();
  }

  void finishJpeg() {
    pendingJpegs--;
    roll.syncButton();
  }

  void remember(int ticket, MediaFiles f) {
    trace.phase(ticket, "savedMs", SystemClock.elapsedRealtime());
    if (ticket >= latestMediaTicket) {
      latestMediaTicket = ticket;
      last = f;
    }
    roll.committed(ticket, f);
  }

  void photoError(String msg, Exception e) {
    trace.note(captureIndex, "error", msg);
    layout.actions.stop();
    roll.fail(captureIndex, msg);
    waiting = false;
    stopVendor();
    failure(msg, e);
    busy = false;
    banner("");
    refresh();
    configure();
  }

  void restoreContinuousFocus() {
    if (point == null) return;
    clearPoint("captured");
    clearObservation();
    repeat();
  }

  void image(ImageReader r) {
    Image image = null;
    try {
      image = r.acquireNextImage();
      if (image == null || !waiting || r != reader) return;
      trace.phase(captureIndex, "imageReadyMs", SystemClock.elapsedRealtime());
      restoreContinuousFocus();
      if (dng()) {
        if (rawImage != null) rawImage.close();
        rawImage = image;
        image = null;
        writeDng();
        return;
      }
      ByteBuffer buffer = image.getPlanes()[0].getBuffer();
      // A full-resolution compressed JPEG can itself be too large for a single heap allocation.
      // Transfer ownership to the writer before returning to the UI.
      Runtime runtime = Runtime.getRuntime();
      long free = runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
      if (highRes || buffer.remaining() > (32 << 20) || free - buffer.remaining() < (24L << 20)) {
        streamOriginal(image, r);
        image = null;
        return;
      }
      byte[] bytes;
      try {
        bytes = new byte[buffer.remaining()];
      } catch (OutOfMemoryError pressure) {
        streamOriginal(image, r);
        image = null;
        return;
      }
      buffer.get(bytes);
      waiting = false;
      int ticket = captureIndex;
      banner("Đang lưu…");
      final Shot.Request shot = request;
      roll.processing(ticket, bytes, shot);
      final Look look = shot == null ? null : shot.look;
      request = null;
      boolean edit = process(), portrait = mode == PEOPLE, both = keepBoth;
      boolean background =
          vendor == null
              && !highRes
              && bytes.length <= (16 << 20)
              && free - bytes.length >= (96L << 20);
      io.execute(
          () -> {
            try {
              Clarity.Saved saved =
                  Clarity.save(
                      this,
                      bytes,
                      edit,
                      portrait,
                      both,
                      look,
                      shot == null ? null : shot.resolve(),
                      shot == null ? Engine.GT : shot.engine,
                      shot == null ? 1 : shot.cropFactor,
                      shot != null && shot.mirror);
              ui.post(
                  () -> {
                    if (background) {
                      finishJpeg();
                      remember(ticket, saved.file);
                      event(saved.status + " · " + saved.file.filename);
                      if (ticket == captureIndex && !busy && !recording)
                        say("Đã lưu · " + saved.status);
                    } else saved(ticket, saved.file, saved.status);
                  });
            } catch (Exception e) {
              ui.post(
                  () -> {
                    layout.actions.stop();
                    roll.fail(ticket, "Không lưu được ảnh");
                    if (background) {
                      finishJpeg();
                      trace.note(ticket, "error", "Không lưu được ảnh");
                      failure("Không lưu được ảnh", e);
                    } else if (ticket == captureIndex) photoError("Không lưu được ảnh", e);
                  });
            }
          });
      if (background) queuedJpeg();
    } catch (Exception e) {
      photoError("Lỗi đọc ảnh", e);
    } finally {
      if (image != null) image.close();
    }
  }

  static void writeJpeg(ByteBuffer src, OutputStream out) throws IOException {
    byte[] chunk = new byte[64 * 1024];
    while (src.hasRemaining()) {
      int size = Math.min(src.remaining(), chunk.length);
      src.get(chunk, 0, size);
      out.write(chunk, 0, size);
    }
  }

  private void streamOriginal(Image image, ImageReader owner) {
    final boolean uncropped = cropFactor > 1;
    int ticket = captureIndex;
    waiting = false;
    request = null;
    roll.processing(ticket, null, null);
    banner("Đang lưu JPEG gốc…");
    io.execute(
        () -> {
          try (Image source = image) {
            MediaFiles f =
                MediaFiles.save(
                    this, "jpg", out -> writeJpeg(source.getPlanes()[0].getBuffer(), out));
            ui.post(
                () -> {
                  saved(
                      ticket,
                      f,
                      uncropped ? "Bộ nhớ thấp · Chỉ lưu JPEG gốc, chưa cắt zoom" : "JPEG gốc");
                  if (ticket == captureIndex) configure();
                });
          } catch (Exception error) {
            ui.post(
                () -> {
                  roll.fail(ticket, "Không lưu được JPEG");
                  if (ticket == captureIndex) photoError("Không lưu được JPEG", error);
                });
          } finally {
            owner.close();
          }
        });
    reader = null;
  }

  void writeDng() {
    if (rawImage == null || rawResult == null) return;
    Long ts = rawResult.get(CaptureResult.SENSOR_TIMESTAMP);
    if (ts != null && ts != rawImage.getTimestamp()) {
      rawImage.close();
      rawImage = null;
      return;
    }
    int ticket = captureIndex, rotation = shotRotation;
    Image image = rawImage;
    rawImage = null;
    TotalCaptureResult meta = rawResult;
    rawResult = null;
    // Keep the reader alive if the activity pauses while DngCreator still owns its buffer.
    ImageReader owner = reader;
    reader = null;
    CameraCharacteristics c = cc;
    waiting = false;
    roll.processing(ticket, null, null);
    banner("Đang lưu DNG…");
    io.execute(
        () -> {
          try (Image source = image;
              DngCreator d = new DngCreator(c, meta)) {
            d.setOrientation(
                rotation == 90
                    ? ExifInterface.ORIENTATION_ROTATE_90
                    : rotation == 180
                        ? ExifInterface.ORIENTATION_ROTATE_180
                        : rotation == 270
                            ? ExifInterface.ORIENTATION_ROTATE_270
                            : ExifInterface.ORIENTATION_NORMAL);
            MediaFiles file = MediaFiles.save(this, "dng", out -> d.writeImage(out, source));
            ui.post(
                () -> {
                  saved(ticket, file, "RAW · DNG");
                  if (ticket == captureIndex) configure();
                });
          } catch (Exception e) {
            ui.post(
                () -> {
                  roll.fail(ticket, "Không lưu được RAW");
                  if (ticket == captureIndex) photoError("Không lưu được RAW", e);
                });
          } finally {
            owner.close();
          }
        });
  }

  void saved(int ticket, MediaFiles f, String text) {
    remember(ticket, f);
    event(text + " · " + f.filename);
    if (ticket != captureIndex) return;
    busy = false;
    prepareStill();
    banner("");
    refresh();
    say("Đã lưu  ·  " + text);
  }

  void startVideo() {
    if (audio && !hasPermission(Manifest.permission.RECORD_AUDIO)) audio = false;
    busy = true;
    refresh();
    try {
      clip = new MediaFiles(this, "mp4");
      fd = Objects.requireNonNull(getContentResolver().openFileDescriptor(clip.uri, "rw"));
      recorder = new MediaRecorder(this);
      if (audio) recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
      recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
      recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
      recorder.setOutputFile(fd.getFileDescriptor());
      int base = (uhd ? 48000000 : 14000000) * (fps60 ? 3 : 2) / 2;
      recorder.setVideoEncodingBitRate(bitrate == 1 ? base * 3 / 4 : base);
      recorder.setVideoFrameRate(fps60 ? 60 : 30);
      recorder.setVideoSize(output.getWidth(), output.getHeight());
      recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
      if (audio) {
        recorder.setAudioEncodingBitRate(128000);
        recorder.setAudioSamplingRate(48000);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
      }
      recorder.setOrientationHint(rotation());
      recorder.setOnErrorListener(
          (r, what, extra) -> {
            if (r == recorder) {
              say("Video bị gián đoạn");
              finishVideo(true);
            }
          });
      recorder.setOnInfoListener(
          (r, what, extra) -> {
            if (r == recorder
                && (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED
                    || what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED))
              finishVideo(true);
          });
      recorder.prepare();
      recordSurface = recorder.getSurface();
      configure();
    } catch (Exception e) {
      failure("Không tạo được video · thử FHD 30", e);
      uhd = false;
      fps60 = false;
      finishVideo(true);
    }
  }

  void elapsed() {
    if (!recording) return;
    long n = (SystemClock.elapsedRealtime() - started) / 1000;
    hud.setTextColor(RED);
    hud.setText(fmt("●  %02d : %02d", n / 60, n % 60));
    ui.postDelayed(tick, 500);
  }

  void finishVideo(boolean reopen) {
    boolean save = recording;
    recording = false;
    ui.removeCallbacks(tick);
    if (session != null)
      try {
        session.stopRepeating();
      } catch (Exception ignored) {
      }
    releaseSession();
    if (recorder != null) {
      if (save)
        try {
          recorder.stop();
        } catch (Exception e) {
          save = false;
          failure("Video quá ngắn hoặc bị lỗi", e);
        }
      recorder.release();
      recorder = null;
    }
    if (recordSurface != null) {
      recordSurface.release();
      recordSurface = null;
    }
    if (fd != null) {
      try {
        fd.close();
      } catch (Exception ignored) {
      }
      fd = null;
    }
    if (clip != null) {
      if (save)
        try {
          clip.commit();
          remember(captureIndex, clip);
          event("MP4 " + clip.filename);
          say("Đã lưu video");
        } catch (Exception e) {
          clip.discard();
          failure("Lỗi lưu video", e);
        }
      else clip.discard();
      clip = null;
    }
    busy = false;
    hud.setTextColor(GRAY);
    hud.setText("ISO —   ·   —");
    if (reopen && resumed) configure();
  }

  final Runnable tick = this::elapsed;
}
