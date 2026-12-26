package vn.netgt.camera;

import static android.hardware.camera2.CameraCharacteristics.*;
import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.camera2.*;
import android.os.*;
import android.util.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(
    sdk = {35, 36, 37},
    shadows = {CameraTest.FakeInfo.class, CameraTest.FakeExtension.class},
    qualifiers = "w390dp-h840dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CameraTest {
  ActivityController<MainActivity> scenario;
  MainActivity a;

  @Before
  public void init() {
    scenario = Robolectric.buildActivity(MainActivity.class).setup();
    a = scenario.get();
  }

  void render(String tag) throws Exception {
    View v = a.getWindow().getDecorView();
    v.measure(
        View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1680, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, 780, 1680);
    Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    try (OutputStream out = new FileOutputStream(tag + ".png")) {
      assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, out));
    }
  }

  void profile() {
    CameraCharacteristics cc = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(cc);
    c.set(LENS_FACING, LENS_FACING_BACK);
    c.set(CONTROL_ZOOM_RATIO_RANGE, new Range<Float>(.6f, 20f));
    c.set(CONTROL_AE_COMPENSATION_RANGE, new Range<Integer>(-6, 6));
    c.set(CONTROL_AE_COMPENSATION_STEP, new Rational(1, 3));
    c.set(SENSOR_ORIENTATION, 90);
    c.set(FLASH_INFO_AVAILABLE, true);
    c.set(
        REQUEST_AVAILABLE_CAPABILITIES,
        new int[] {
          REQUEST_AVAILABLE_CAPABILITIES_RAW, REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        });
    c.set(SENSOR_INFO_SENSITIVITY_RANGE, new Range<Integer>(50, 6400));
    c.set(SENSOR_INFO_EXPOSURE_TIME_RANGE, new Range<Long>(100000L, 1000000000L));
    c.set(CONTROL_AWB_AVAILABLE_MODES, new int[] {1, 2, 3});
    c.set(EDGE_AVAILABLE_EDGE_MODES, new int[] {0, 1, 2});
    c.set(
        CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES,
        new Range[] {new Range<Integer>(30, 30), new Range<Integer>(30, 60)});
    a.streams =
        StreamConfigurationMapBuilder.newBuilder()
            .addOutputSize(new Size(1920, 1080))
            .addOutputSize(new Size(1280, 960))
            .addOutputSize(new Size(3840, 2160))
            .addOutputSize(0x21, new Size(4096, 3072))
            .addOutputSize(0x21, new Size(8192, 6144))
            .addOutputSize(ImageFormat.RAW_SENSOR, new Size(4096, 3072))
            .build();
    c.set(SCALER_STREAM_CONFIGURATION_MAP, a.streams);
    a.id = "0";
    a.cc = cc;
    a.zoomRange = new Range<Float>(0.6f, 20f);
    a.available.put(a.id, cc);
    a.preview = new Size(1280, 960);
    a.hud.setText("ISO 100   1/120   · 1");
    a.ready = true;
    a.banner("");
    a.refresh();
  }

  @After
  public void cleanup() {
    if (scenario != null) scenario.pause().stop().destroy();
  }

  @Test
  public void permissionDeniedAndRetry() throws Exception {
    a.open();
    assertTrue(a.message.getText().toString().contains("quyền"));
    a.shoot();
    assertFalse(a.busy);
    render("denied");
  }

  @Test
  public void controls() throws Exception {
    profile();
    render("photo");
    assertEquals(1f, a.zoom, .01f);
    a.setZoom(80);
    assertEquals(20f, a.zoom, .01f);
    a.setZoom(0);
    assertEquals(.6f, a.zoom, .01f);
    a.tabs[2].performClick();
    assertEquals(2f, a.zoom, .01f);
    render("portrait");
    a.tabs[4].performClick();
    assertEquals(1f, a.zoom, .01f);
    assertTrue(a.shutter.movie);
    assertFalse(a.audio);
    render("video");
    a.recording = true;
    a.tabs[0].performClick();
    assertEquals(4, a.mode);
    a.recording = false;
    a.tabs[3].performClick();
    assertEquals(3, a.mode);
    assertFalse(a.process());
    a.raw = true;
    assertTrue(a.dng());
    a.iso = 200;
    a.refresh();
    assertFalse(a.exposure.isEnabled());
    a.tabs[0].performClick();
    assertFalse(a.dng());
    assertFalse(a.manual());
    assertFalse(a.process());
    a.tabs[1].performClick();
    assertTrue(a.process());
    a.tune.performClick();
    assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
    ShadowAlertDialog.getLatestAlertDialog().dismiss();
  }

  @Test
  public void jpegAndVideoSize() {
    profile();
    assertEquals("4096x3072", a.stillSize().toString());
    a.highRes = true;
    assertEquals("8192x6144", a.stillSize().toString());
    assertEquals("1920x1080", a.videoSize(false).toString());
    assertEquals("3840x2160", a.videoSize(true).toString());
    assertEquals("1280x960", a.previewSize(a.stillSize()).toString());
    assertTrue(Probe.raw(a.cc));
  }

  void setupProvider(ContentProvider provider) {
    android.content.pm.ProviderInfo pi = new android.content.pm.ProviderInfo();
    pi.authority = "media";
    pi.exported = true;
    provider.attachInfo(a, pi);
    ShadowContentResolver.registerProviderInternal("media", provider);
  }

  @Test
  public void jpegPairAndExif() throws Exception {
    java.util.Map<android.net.Uri, ByteArrayOutputStream> results = new java.util.LinkedHashMap<>();
    ShadowContentResolver resolver =
        org.robolectric.shadow.api.Shadow.extract(a.getContentResolver());
    setupProvider(
        new ContentProvider() {
          int n;

          public boolean onCreate() {
            return true;
          }

          public String getType(android.net.Uri u) {
            return "image/jpeg";
          }

          public android.database.Cursor query(
              android.net.Uri u, String[] cols, String where, String[] params, String order) {
            return null;
          }

          public int delete(android.net.Uri u, String where, String[] params) {
            results.remove(u);
            return 1;
          }

          public int update(android.net.Uri u, ContentValues v, String where, String[] params) {
            return 1;
          }

          public android.net.Uri insert(android.net.Uri u, ContentValues v) {
            android.net.Uri result = ContentUris.withAppendedId(u, ++n);
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            resolver.registerOutputStream(result, stream);
            results.put(result, stream);
            return result;
          }
        });
    Bitmap b = Bitmap.createBitmap(1280, 960, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(b);
    Paint paint = new Paint();
    for (int j = 0; j < 4; j++) {
      int y = new int[] {54, 116, 172, 242}[j];
      paint.setColor(Color.rgb(y, y, y));
      canvas.drawRect(320 * j, 0, 320 * (j + 1), 960, paint);
    }
    File input = new File(a.getCacheDir(), "ramp.jpg");
    try (FileOutputStream stream = new FileOutputStream(input)) {
      assertTrue(b.compress(Bitmap.CompressFormat.JPEG, 97, stream));
    }
    android.media.ExifInterface meta = new android.media.ExifInterface(input);
    meta.setAttribute("Orientation", "6");
    meta.setAttribute("Model", "SYNTH");
    meta.setAttribute(android.media.ExifInterface.TAG_EXPOSURE_TIME, "0.008");
    meta.setAttribute(android.media.ExifInterface.TAG_ISO_SPEED_RATINGS, "160");
    meta.saveAttributes();
    byte[] jpeg = java.nio.file.Files.readAllBytes(input.toPath());
    Clarity.Saved enhanced = Clarity.save(a, jpeg, true, false, true);
    System.out.println("Saved: " + enhanced.status);
    assertTrue(enhanced.file.filename.endsWith("_TRONG.jpg"));
    assertEquals(2, results.size());
    assertArrayEquals(jpeg, results.values().iterator().next().toByteArray());
    byte[] bytes = results.get(enhanced.file.uri).toByteArray();
    android.media.ExifInterface ex =
        new android.media.ExifInterface(new ByteArrayInputStream(bytes));
    assertEquals(6, ex.getAttributeInt("Orientation", 0));
    assertEquals("SYNTH", ex.getAttribute("Model"));
    Bitmap actual = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    int dark = Color.red(actual.getPixel(80, 80)), light = Color.red(actual.getPixel(1100, 80));
    System.out.println("Dark/light patches after JPEG: " + dark + ", " + light);
    assertTrue(dark < 50 && dark >= 37);
    assertTrue(Math.abs(light - 242) <= 2);
    Clarity.Saved untouched = Clarity.save(a, jpeg, false, false, false);
    assertArrayEquals(jpeg, results.get(untouched.file.uri).toByteArray());
    Shot day =
        new Shot(
            Optics.Lens.MAIN, Optics.Light.DAY, false, false, false, true, 50, 500000L, 0, 1, 23);
    Shot fromFile = day.withExif(new android.media.ExifInterface(new ByteArrayInputStream(jpeg)));
    assertEquals(160, fromFile.iso);
    assertEquals(8000000L, fromFile.exposure);
    Clarity.Saved unchanged = Clarity.save(a, jpeg, false, true, false, null, day);
    assertArrayEquals(jpeg, results.get(unchanged.file.uri).toByteArray());
    Look grade = a.library.get(6, 85, 6, 10);
    Clarity.Saved colored = Clarity.save(a, jpeg, false, false, true, grade);
    assertTrue(colored.status, colored.file.filename.endsWith("_R02.jpg"));
    byte[] styled = results.get(colored.file.uri).toByteArray();
    android.media.ExifInterface styledMeta =
        new android.media.ExifInterface(new ByteArrayInputStream(styled));
    assertTrue(styledMeta.getAttribute("Software").contains("R02 A85 T6 C10"));
    assertEquals(6, styledMeta.getAttributeInt("Orientation", 0));
    Bitmap styledBitmap = BitmapFactory.decodeByteArray(styled, 0, styled.length);
    int[] ref = {Color.rgb(54, 54, 54)};
    new FilmCube(grade.recipe).apply(ref, 1, 85, 6, 10);
    int actualPixel = styledBitmap.getPixel(80, 80);
    for (int i = 0; i < 24; i += 8)
      assertTrue(Math.abs(((ref[0] >> i) & 255) - ((actualPixel >> i) & 255)) <= 3);
    Shot shot =
        new Shot(
            Optics.Lens.TELE,
            Optics.Light.AUTO,
            true,
            false,
            true,
            true,
            1600,
            25000000L,
            0,
            3f,
            65);
    Clarity.Saved pano = Clarity.save(a, jpeg, true, false, true, grade, shot);
    assertTrue(pano.status, pano.file.filename.endsWith("_XPAN_R02.jpg"));
    byte[] pan = results.get(pano.file.uri).toByteArray();
    android.media.ExifInterface pm = new android.media.ExifInterface(new ByteArrayInputStream(pan));
    assertEquals(1, pm.getAttributeInt("Orientation", 0));
    assertTrue(pm.getAttribute("Software").contains("TELE N100"));
    Bitmap panorama = BitmapFactory.decodeByteArray(pan, 0, pan.length);
    assertEquals(910, panorama.getWidth());
    assertEquals(panorama.getWidth() * 24, panorama.getHeight() * 65);
    Clarity.Saved baseOnly = Clarity.save(a, jpeg, false, false, false, null, null, Engine.H);
    byte[] engineBytes = results.get(baseOnly.file.uri).toByteArray();
    assertFalse(java.util.Arrays.equals(engineBytes, jpeg));
    assertTrue(
        new android.media.ExifInterface(new ByteArrayInputStream(engineBytes))
            .getAttribute("Software")
            .contains("0.5.0 H"));
    MediaFiles report = MediaFiles.save(a, "json", out -> out.write("{}".getBytes()));
    assertEquals("{}", results.get(report.uri).toString());
    int n = results.size();
    try {
      MediaFiles.save(
          a,
          "jpg",
          out -> {
            throw new IOException("expected");
          });
      fail();
    } catch (IOException expected) {
    }
    assertEquals(n, results.size());
  }

  @Implements(CameraExtensionCharacteristics.class)
  public static class FakeExtension {
    @Implementation
    public java.util.List<Integer> getSupportedExtensions() {
      return java.util.Collections.emptyList();
    }
  }

  @Test
  public void optionalTimeout() throws Exception {
    try {
      Vendor.timed(
          () -> {
            Thread.sleep(2000);
            return true;
          },
          50);
      fail();
    } catch (java.util.concurrent.TimeoutException expected) {
    }
    assertTrue(Vendor.timed(() -> true, 1500));
  }

  @Implements(CameraCharacteristics.class)
  public static class FakeInfo extends ShadowCameraCharacteristics {
    @Implementation
    public java.util.List<CaptureRequest.Key<?>> getAvailableCaptureRequestKeys() {
      return java.util.Arrays.asList(
          CaptureRequest.CONTROL_ZOOM_RATIO,
          CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,
          CaptureRequest.NOISE_REDUCTION_MODE);
    }

    @Implementation
    public java.util.List<CameraCharacteristics.Key<?>> getKeys() {
      return java.util.Arrays.asList(
          CameraCharacteristics.LENS_FACING, CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
    }

    @Implementation
    public java.util.Set<String> getPhysicalCameraIds() {
      return java.util.Collections.emptySet();
    }
  }

  void setupCamera() throws Exception {
    profile();
    a.ready = false;
    ShadowApplication app = org.robolectric.shadow.api.Shadow.extract(a.getApplication());
    app.grantPermissions(android.Manifest.permission.CAMERA);
    ShadowCameraManager m = org.robolectric.shadow.api.Shadow.extract(a.cm);
    m.addCamera("0", a.cc);
    a.texture.setSurfaceTexture(new SurfaceTexture(false));
    a.open();
    ShadowLooper.idleMainLooper();
    assertNotNull(a.lastEvent + " " + a.message.getText(), a.device);
    assertTrue(a.lastEvent + " " + a.message.getText(), a.ready);
    assertNotNull(a.session);
    assertNotNull(a.reader);
  }

  @Test
  public void cameraFlow() throws Exception {
    setupCamera();
    a.setZoom(3);
    assertEquals(3f, a.zoom, .01f);
    a.shoot();
    assertTrue(a.busy);
    assertTrue(a.waiting);
    a.closeDevice();
    assertFalse(a.busy);
    assertFalse(a.ready);
    assertNull(a.reader);
    assertNull(a.session);
  }

  @Test
  public void extensionSelection() {
    java.util.List<Size> pv = java.util.Arrays.asList(new Size(1280, 960), new Size(1920, 1080));
    java.util.List<Size> sizes =
        java.util.Arrays.asList(new Size(1920, 1080), new Size(4000, 3000), new Size(8192, 8192));
    Vendor opt = Vendor.pair(MainActivity.PEOPLE, pv, sizes);
    assertEquals(2, opt.code);
    assertEquals(new Size(4000, 3000), opt.photo);
    assertEquals(new Size(1280, 960), opt.preview);
    assertNull(
        Vendor.pair(
            MainActivity.NIGHT, pv, java.util.Collections.singletonList(new Size(2000, 2000))));
    assertEquals(4, Vendor.type(MainActivity.NIGHT));
    assertEquals(3, Vendor.type(MainActivity.PHOTO));
    profile();
    a.vendor = opt;
    a.refresh();
    assertFalse(a.exposure.isEnabled());
    assertEquals(View.GONE, a.zoomRow.getVisibility());
    assertFalse(a.process());
    a.tabs[4].performClick();
    assertNull(a.vendor);
  }

  @Test
  public void report() throws Exception {
    profile();
    ShadowCameraManager m = org.robolectric.shadow.api.Shadow.extract(a.cm);
    m.addCamera("0", a.cc);
    String info = Probe.read(a.cm, "Test Camera", "Test");
    org.json.JSONObject camera =
        new org.json.JSONObject(info).getJSONArray("cameras").getJSONObject(0);
    assertTrue(info, camera.getBoolean("rawNormal"));
    assertTrue(info, camera.getBoolean("manual"));
    assertTrue(info, camera.has("extensionJpeg"));
    assertTrue(info, camera.has("outputs"));
    assertTrue(info, camera.getJSONObject("outputs").has("JPEG"));
  }

  @Test
  public void videoConfiguration() throws Exception {
    setupCamera();
    File sink = new File(a.getCacheDir(), "fake.mp4");
    setupProvider(
        new ContentProvider() {
          public boolean onCreate() {
            return true;
          }

          public String getType(android.net.Uri u) {
            return "video/mp4";
          }

          public android.database.Cursor query(
              android.net.Uri u, String[] cols, String where, String[] params, String order) {
            return null;
          }

          public int delete(android.net.Uri u, String where, String[] params) {
            return 1;
          }

          public int update(android.net.Uri u, ContentValues v, String where, String[] params) {
            return 1;
          }

          public android.net.Uri insert(android.net.Uri u, ContentValues v) {
            return ContentUris.withAppendedId(u, 1);
          }

          public ParcelFileDescriptor openFile(android.net.Uri uri, String mode)
              throws FileNotFoundException {
            return ParcelFileDescriptor.open(
                sink, ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_READ_WRITE);
          }
        });
    a.selectMode(MainActivity.VIDEO);
    ShadowLooper.idleMainLooper();
    assertTrue(a.lastEvent, a.ready);
    assertFalse(a.recording);
    assertFalse(a.audio);
    a.shoot();
    ShadowLooper.idleMainLooper();
    assertTrue(a.lastEvent, a.recording);
    ShadowMediaRecorder r = org.robolectric.shadow.api.Shadow.extract(a.recorder);
    assertEquals(30, r.getVideoFrameRate());
    assertEquals(1920, r.getVideoWidth());
    assertEquals(1080, r.getVideoHeight());
    a.shoot();
    ShadowLooper.idleMainLooper();
    assertFalse(a.recording);
    assertNull(a.recorder);
    assertNull(a.fd);
    assertNotNull(a.last);
    assertTrue(a.last.filename.endsWith(".mp4"));
  }

  @Test
  public void cancelNightAndRecover() throws Exception {
    setupCamera();
    a.selectMode(MainActivity.NIGHT);
    ShadowLooper.idleMainLooper();
    a.shoot();
    assertTrue(a.busy);
    a.closeDevice();
    ShadowLooper.idleMainLooper(2300, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(a.busy);
    assertFalse(a.waiting);
    assertNull(a.device);
  }

  @Test
  public void manualAndRawSwitch() throws Exception {
    setupCamera();
    a.selectMode(MainActivity.PRO);
    ShadowLooper.idleMainLooper();
    a.iso = 200;
    a.timeNs = 8000000;
    a.wb = 3;
    CaptureRequest.Builder b = a.previewRequest();
    assertEquals(Integer.valueOf(200), b.get(CaptureRequest.SENSOR_SENSITIVITY));
    assertEquals(Long.valueOf(8000000L), b.get(CaptureRequest.SENSOR_EXPOSURE_TIME));
    assertEquals(Integer.valueOf(3), b.get(CaptureRequest.CONTROL_AWB_MODE));
    a.raw = true;
    a.configure();
    ShadowLooper.idleMainLooper();
    assertTrue(a.lastEvent, a.ready);
    assertEquals(ImageFormat.RAW_SENSOR, a.reader.getImageFormat());
    a.selectMode(MainActivity.PHOTO);
    ShadowLooper.idleMainLooper();
    assertEquals(ImageFormat.JPEG, a.reader.getImageFormat());
    assertFalse(a.manual());
  }

  @Test
  public void focusTimeoutAndDoubleTap() throws Exception {
    setupCamera();
    a.focusDeadline = SystemClock.elapsedRealtime() + 380;
    a.shoot();
    assertTrue(a.busy);
    assertFalse(a.waiting);
    int job = a.captureIndex;
    a.shoot();
    assertEquals(job, a.captureIndex);
    ShadowLooper.idleMainLooper(430, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertTrue(a.waiting);
    assertEquals(job, a.captureIndex);
  }

  @Test
  public void profiles() throws Exception {
    profile();
    assertNotNull(a.library);
    assertEquals(25, a.library.codes.length);
    Look style = a.library.get(6, 100, 2, 4);
    assertTrue("GPU preview failed", a.renderLook(style));
    a.commitLook(style);
    assertSame(style, a.applied());
    assertEquals("R02", a.readLook("normal", -1).code);
    a.selectMode(MainActivity.GR);
    assertEquals("R01", a.applied().code);
    render("ricoh");
    a.selectMode(MainActivity.VIDEO);
    assertNull(a.applied());
    a.selectMode(MainActivity.PRO);
    a.raw = true;
    assertNull(a.applied());
    a.raw = false;
    a.selectMode(MainActivity.PHOTO);
    assertSame(style, a.applied());
    a.highRes = true;
    assertNull(a.applied());
    a.highRes = false;
    a.protect = true;
    a.ev = 2;
    a.clarity = false;
    a.zoom = 3f;
    a.naturalBaseline();
    assertNull(a.applied());
    assertTrue(a.clarity && a.keepBoth && a.reduceEdges && !a.protect);
    assertEquals(1f, a.zoom, .01f);
    assertEquals(0, a.ev);
  }

  @Test
  public void photoQuickPalette() throws Exception {
    profile();
    render("mainclosed");
    int height = a.stage.getHeight();
    assertSame(a.layout.bar, a.layout.engineButton.getParent());
    a.layout.exposureButton.performClick();
    assertTrue(a.layout.engineButton.isShown());
    a.layout.exposureButton.performClick();
    a.layout.palette.performClick();
    QuickPalette quick = a.layout.quick;
    assertTrue(quick.open);
    render("maincolors");
    assertEquals(height, a.stage.getHeight());
    assertTrue(a.shutter.isShown());
    assertTrue(a.zoomRow.isShown());
    assertTrue(a.zoomRow.getBottom() <= quick.tray.getTop());
    assertTrue(a.zoomRow.getRight() <= a.layout.palette.getLeft());
    assertEquals(5, quick.cards.strip.current);
    quick.step(-1);
    assertEquals("L05", a.applied().code);
    quick.step(1);
    assertNull(a.applied());
    quick.step(1);
    assertEquals("C01", a.readLook("normal", -1).code);
    a.commitLook(a.library.get(0, 63, 11, -20));
    a.layout.engineButton.performClick();
    AlertDialog choice = ShadowAlertDialog.getLatestAlertDialog();
    assertNotNull(choice);
    choice.getListView().performItemClick(null, 3, 3);
    assertEquals(Engine.V, a.engine);
    assertEquals(63, a.applied().amount);
    assertEquals(11, a.applied().tone);
    assertEquals(-20, a.applied().chroma);
    assertTrue(quick.open);
    quick.cards.codes[17].performClick();
    assertEquals("V02", a.applied().code);
    assertEquals(0, a.applied().tone);
    assertEquals(100, a.applied().amount);
    assertEquals(Engine.V, a.engine);
    quick.cards.strip.center(quick.cards.slot(16), false);
    render("mainvivo");
    a.onBackPressed();
    assertFalse(quick.open);
    assertEquals("V02", a.applied().code);
    assertEquals(MainActivity.PHOTO, a.mode);
    assertTrue(a.layout.strip.isShown());
    a.layout.palette.performClick();
    a.selectMode(MainActivity.XPAN);
    assertFalse(quick.open);
    assertSame(a.stage, a.layout.engineButton.getParent());
    a.selectMode(MainActivity.PHOTO);
    assertSame(a.layout.bar, a.layout.engineButton.getParent());
    assertEquals("V02", a.applied().code);
  }

  @Test
  public void photoPaletteGesturesAndGuard() throws Exception {
    profile();
    a.layout.palette.performClick();
    QuickPalette quick = a.layout.quick;
    render("maingestures");
    long t = android.os.SystemClock.uptimeMillis();
    for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
      MotionEvent event =
          MotionEvent.obtain(t, t + action * 100, action, 420 - 180 * action, 300, 0);
      a.texture.dispatchTouchEvent(event);
      event.recycle();
    }
    assertEquals(MainActivity.PHOTO, a.mode);
    assertEquals("C01", a.applied().code);
    CardStrip scroller = quick.cards.strip;
    scroller.settling = true;
    scroller.scrollTo(quick.cards.slot(10) * scroller.pitch, 0);
    scroller.finishScroll();
    assertEquals("H01", a.applied().code);
    a.busy = true;
    quick.step(1);
    assertEquals("H01", a.applied().code);
    a.busy = false;
    a.highRes = true;
    a.refresh();
    assertFalse(quick.open);
    assertFalse(a.layout.engineButton.isShown());
    assertFalse(a.layout.palette.isShown());
    assertNull(a.applied());
    a.highRes = false;
    a.refresh();
    assertEquals("H01", a.applied().code);
    a.selectMode(MainActivity.VIDEO);
    assertFalse(a.layout.engineButton.isShown());
    assertFalse(a.layout.palette.isShown());
  }

  @Test
  public void paletteGroupShortcutAndAllLooks() throws Exception {
    profile();
    QuickPalette quick = a.layout.quick;
    quick.toggle();
    quick.title.performClick();
    AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
    dialog.getListView().performItemClick(null, 2, 2);
    assertEquals("H01", a.applied().code);
    assertSame(Engine.GT, a.engine);
    assertEquals(MainActivity.PHOTO, a.mode);
    for (int i = 0; i < a.library.codes.length; i++) {
      assertEquals(i, quick.cards.id(quick.cards.slot(i)));
      quick.cards.codes[i + 1].performClick();
      assertEquals(a.library.codes[i], a.applied().code);
      assertEquals(i, a.readLook("normal", -1).id);
    }
    assertEquals(25, a.library.codes.length);
    quick.select(-1);
    assertNull(a.applied());
    assertNull(a.readLook("normal", -1));
    assertTrue(quick.open);
  }

  @Test
  public void palettePadDoubleTapOnlyResetsAxes() {
    profile();
    a.commitLook(a.library.get(3, 67, 18, 24));
    PaletteDialog dialog = new PaletteDialog(a);
    dialog.pad.layout(0, 0, 600, 300);
    for (long start : new long[] {1000, 1200}) {
      for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
        MotionEvent event = MotionEvent.obtain(start, start + action * 30, action, 142, 82, 0);
        dialog.pad.onTouchEvent(event);
        event.recycle();
      }
      if (start == 1000) assertTrue(dialog.draft().tone > 0 && dialog.draft().chroma < 0);
    }
    assertEquals("C04", dialog.draft().code);
    assertEquals(67, dialog.draft().amount);
    assertEquals(0, dialog.draft().tone);
    assertEquals(0, dialog.draft().chroma);
  }

  @Test
  public void palettePanel() throws Exception {
    profile();
    PaletteDialog palette = new PaletteDialog(a);
    palette.open();
    palette.codes[17].performClick();
    assertEquals("V02", palette.draft().code);
    palette.sliders[0].setProgress(62);
    palette.sliders[1].setProgress(-23);
    assertEquals(62, palette.draft().amount);
    assertEquals(-23, palette.draft().tone);
    palette.paper = 1;
    palette.update();
    assertTrue(palette.frame.getText().toString().contains("ZEISS"));
    palette.sheet.dismiss();
    assertEquals(0, a.border);
    assertNull(a.applied());
  }

  @Test
  public void grZoomUsesCameraMetadata() throws Exception {
    profile();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(SENSOR_INFO_PHYSICAL_SIZE, new SizeF(8.16f, 6.12f));
    c.set(LENS_INFO_AVAILABLE_FOCAL_LENGTHS, new float[] {5.35f});
    a.selectMode(MainActivity.GR);
    assertEquals(28f, a.zoom * a.equivalent(), .1f);
    assertEquals(2, a.zoomRow.getChildCount());
    a.zoomRow.getChildAt(1).performClick();
    assertEquals(40f, a.zoom * a.equivalent(), .1f);
    a.lastGrTap = -1000;
    for (int base : new int[] {28, 40}) {
      a.grTap(base, 2000);
      a.grTap(base, 2150);
      assertEquals(base == 28 ? 35 : 50, a.zoom * a.equivalent(), .01);
      a.grTap(base, 2500);
      assertEquals(base, a.zoom * a.equivalent(), .01);
      a.grTap(base, 3350);
      assertEquals(base, a.zoom * a.equivalent(), .01);
    }
    render("grlens");
    assertTrue(
        Math.abs(
                a.tabs[a.mode].getLeft()
                    + a.tabs[a.mode].getWidth() / 2
                    - a.layout.strip.getScrollX()
                    - a.layout.strip.getWidth() / 2)
            <= 2);
    a.selectMode(MainActivity.PHOTO);
    assertEquals(1f, a.zoom, .001f);
  }

  @Test
  public void landscapeLayout() throws Exception {
    profile();
    a.selectMode(MainActivity.XPAN);
    assertEquals("H01", a.applied().code);
    assertEquals(
        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
        a.getRequestedOrientation());
    assertEquals(0, a.rotation());
    View v = a.getWindow().getDecorView();
    for (int i = 0; i < 2; i++) {
      v.measure(
          View.MeasureSpec.makeMeasureSpec(1680, View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY));
      v.layout(0, 0, 1680, 780);
    }
    assertEquals(View.VISIBLE, a.layout.rail.getVisibility());
    assertEquals(View.GONE, a.layout.strip.getVisibility());
    assertEquals(65 / 24., (double) a.frame.getWidth() / a.frame.getHeight(), .02);
    Bitmap b = Bitmap.createBitmap(1680, 780, Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    try (OutputStream out = new FileOutputStream("xpan.png")) {
      assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, out));
    }
    a.selectMode(MainActivity.PHOTO);
    assertEquals(View.GONE, a.layout.rail.getVisibility());
    assertEquals(
        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, a.getRequestedOrientation());
  }

  @Test
  public void frameOutsideUprightImage() {
    Bitmap image = Bitmap.createBitmap(780, 520, Bitmap.Config.ARGB_8888);
    image.eraseColor(Color.RED);
    Paint paint = new Paint();
    paint.setColor(Color.BLUE);
    new Canvas(image).drawRect(0, 0, 390, 520, paint);
    Look style = a.library.get(15, 100, 0, 0);
    assertEquals("ZEISS", FilmPrint.BADGES[FilmPrint.family(style)]);
    for (int f = 1; f <= 4; f++) {
      Shot shot =
          new Shot(
              Optics.Lens.MAIN,
              Optics.Light.DAY,
              false,
              true,
              false,
              true,
              100,
              500000L,
              f,
              1f,
              23);
      Bitmap out = FilmPrint.compose(image, 6, shot, style, "RMX5200");
      assertEquals(542, out.getWidth());
      assertEquals(846, out.getHeight());
      assertEquals(Color.BLUE, out.getPixel(100, 100));
      assertEquals(Color.RED, out.getPixel(100, 650));
      assertNotEquals(Color.RED, out.getPixel(0, 0));
      out.recycle();
    }
  }

  @Test
  public void captureProfileFollowsRequest() throws Exception {
    setupCamera();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES, new int[] {1, 2});
    CaptureRequest.Builder b = a.previewRequest();
    a.zoomRange = new Range<Float>(.5f, 20f);
    a.zoomButtons();
    a.zoomRow.getChildAt(0).performClick();
    assertEquals(.6f, a.zoom, .001f);
    a.autoIso = 1500;
    a.controls(b, true);
    assertEquals(
        Integer.valueOf(CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY),
        b.get(CaptureRequest.NOISE_REDUCTION_MODE));
    a.adapt = Optics.Light.DAY;
    a.controls(b, true);
    assertEquals(
        Integer.valueOf(CaptureRequest.NOISE_REDUCTION_MODE_FAST),
        b.get(CaptureRequest.NOISE_REDUCTION_MODE));
    a.zoom = 3f;
    a.border = 3;
    Shot.Request r = new Shot.Request(a);
    r.result.complete(null);
    a.zoom = .6f;
    a.adapt = Optics.Light.NIGHT;
    a.border = 0;
    Shot shot = r.resolve();
    assertEquals(3, shot.frame);
    assertEquals(Optics.Lens.TELE, shot.lens);
    assertFalse(shot.physical);
    assertEquals(Optics.Light.DAY, shot.light);
  }

  @Test
  public void renderingAndFilmAreIndependent() throws Exception {
    profile();
    a.commitLook(a.library.get(12, 80, 0, 0));
    for (Engine engine : Engine.values()) {
      a.engine = engine;
      a.refresh();
      assertTrue(a.renderLook(a.applied()));
      assertEquals("H03", a.applied().code);
      assertTrue(a.layout.engineButton.getText().toString().contains(engine.label));
    }
    a.engine = Engine.V;
    PaletteDialog palette = new PaletteDialog(a);
    palette.open();
    palette.strip.settling = true;
    palette.strip.measure(
        View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(220, View.MeasureSpec.EXACTLY));
    palette.strip.layout(0, 0, 600, 220);
    palette.strip.scrollTo(palette.strip.pitch * palette.cards.slot(16), 0);
    palette.strip.finishScroll();
    assertEquals("V02", palette.draft().code);
    assertEquals(Engine.V, a.engine);
    palette.sheet.dismiss();
    assertEquals("H03", a.applied().code);
    a.selectMode(MainActivity.VIDEO);
    assertEquals(View.GONE, a.layout.engineButton.getVisibility());
    a.selectMode(MainActivity.PHOTO);
    assertEquals(Engine.V, a.engine);
  }

  @Test
  public void rapidZoomAndCaptureReentry() throws Exception {
    setupCamera();
    for (float z : new float[] {.6f, 3f, 1f, 3f, .6f, 1f, 3f, Float.NaN}) {
      a.setZoom(z);
      assertTrue(Float.isFinite(a.zoom));
    }
    assertEquals(3f, a.zoom, .001f);
    a.engine = Engine.H;
    a.shoot();
    assertTrue(a.busy);
    Shot.Request r = a.request;
    assertNotNull(r);
    a.setZoom(.6f);
    a.selectMode(MainActivity.XPAN);
    assertEquals(MainActivity.PHOTO, a.mode);
    assertSame(r, a.request);
    assertEquals(Engine.H, r.engine);
    assertEquals(3f, r.zoom, .001f);
    a.closeDevice();
    assertNull(a.request);
    assertFalse(a.waiting);
    assertFalse(a.busy);
  }

  @Test
  public void missingSensorInfoIsSafe() {
    profile();
    a.cc = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(LENS_FACING, LENS_FACING_BACK);
    assertEquals(90, a.sensorDegrees());
    assertEquals(0, Shot.focal(a.cc, null), .01);
    a.zoom = .6f;
    Shot.Request r = new Shot.Request(a);
    r.result.complete(null);
    Shot fallback = r.resolve();
    assertFalse(fallback.physical);
    assertEquals(Optics.Lens.ULTRA, fallback.lens);
  }

  @Test
  public void largeJpegStreamPreservesBytes() throws Exception {
    byte[] bytes = new byte[5 * 65536 + 219];
    new java.util.Random(5200).nextBytes(bytes);
    java.nio.ByteBuffer direct = java.nio.ByteBuffer.allocateDirect(bytes.length + 3);
    direct.position(3);
    direct.put(bytes);
    direct.flip();
    direct.position(3);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    MainActivity.writeJpeg(direct.asReadOnlyBuffer(), out);
    assertArrayEquals(bytes, out.toByteArray());
  }

  @Test
  public void staleVideoOptionsDoNotRestartFailedStillSession() {
    profile();
    a.uhd = true;
    a.fps60 = true;
    a.configError();
    assertFalse(a.ready);
    assertTrue(a.message.getText().toString().contains("Chạm thử lại"));
    assertEquals(MainActivity.PHOTO, a.mode);
  }
}
