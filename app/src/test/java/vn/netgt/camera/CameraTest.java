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
    snapshot(a.getWindow().getDecorView(), tag);
  }

  void snapshot(View v, String tag) throws Exception {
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
    assertTrue(a.layout.sheets.sheet.isShowing());
    a.layout.sheets.advanced();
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
            Optics.Lens.MAIN,
            Optics.Light.DAY,
            false,
            false,
            false,
            true,
            50,
            500000L,
            a.printStyle.paper(0),
            1,
            23);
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
            a.printStyle.paper(0),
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
            .contains("0.15.0 H"));
    Shot digital =
        new Shot(
            Optics.Lens.TELE,
            Optics.Light.OFF,
            false,
            false,
            false,
            true,
            50,
            500000L,
            a.printStyle.paper(0),
            120,
            65);
    Clarity.Saved cropped = Clarity.save(a, jpeg, false, false, false, null, digital, Engine.GT, 6);
    assertTrue(cropped.status, cropped.file.filename.endsWith("_Z1200.jpg"));
    byte[] cropData = results.get(cropped.file.uri).toByteArray();
    Bitmap center = BitmapFactory.decodeByteArray(cropData, 0, cropData.length);
    assertEquals(213, center.getWidth());
    assertEquals(160, center.getHeight());
    assertEquals(116, Color.red(center.getPixel(20, 80)), 3);
    assertEquals(172, Color.red(center.getPixel(190, 80)), 3);
    assertEquals(
        6,
        new android.media.ExifInterface(new ByteArrayInputStream(cropData))
            .getAttributeInt("Orientation", 0));
    Bitmap quickCrop = CameraRoll.decodeDraft(jpeg, false, false, 6);
    assertEquals(120, quickCrop.getWidth());
    assertEquals(160, quickCrop.getHeight());
    Shot zoomStyled =
        new Shot(
            Optics.Lens.TELE,
            Optics.Light.DAY,
            false,
            true,
            false,
            true,
            260,
            500000L,
            a.printStyle.paper(0),
            60,
            65,
            true,
            true,
            false);
    Clarity.Saved sq = Clarity.save(a, jpeg, true, false, false, grade, zoomStyled, Engine.V, 3);
    assertTrue(sq.status, sq.file.filename.contains("_SQ_"));
    byte[] sqBytes = results.get(sq.file.uri).toByteArray();
    Bitmap sqBitmap = BitmapFactory.decodeByteArray(sqBytes, 0, sqBytes.length);
    assertEquals(sqBitmap.getWidth(), sqBitmap.getHeight());
    assertEquals(320, sqBitmap.getHeight());
    meta.setAttribute("Orientation", "1");
    meta.saveAttributes();
    byte[] face = java.nio.file.Files.readAllBytes(input.toPath());
    Clarity.Saved mirrored =
        Clarity.save(a, face, false, false, false, null, digital, Engine.GT, 1, true);
    assertTrue(mirrored.status, mirrored.file.filename.endsWith("_MIRROR.jpg"));
    byte[] mirroredData = results.get(mirrored.file.uri).toByteArray();
    Bitmap reflected = BitmapFactory.decodeByteArray(mirroredData, 0, mirroredData.length);
    assertEquals(242, Color.red(reflected.getPixel(65, 75)), 3);
    assertEquals(54, Color.red(reflected.getPixel(1120, 75)), 3);
    Bitmap draft = CameraRoll.decodeDraft(face, false, false, 1, true);
    assertEquals(242, Color.red(draft.getPixel(60, 55)), 3);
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
          CaptureRequest.CONTROL_AWB_MODE,
          CaptureRequest.CONTROL_AE_MODE,
          CaptureRequest.SENSOR_SENSITIVITY,
          CaptureRequest.SENSOR_EXPOSURE_TIME,
          CaptureRequest.FLASH_MODE,
          CaptureRequest.EDGE_MODE,
          CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
          CaptureRequest.CONTROL_AF_MODE,
          CaptureRequest.CONTROL_AF_TRIGGER,
          CaptureRequest.CONTROL_ENABLE_ZSL,
          CaptureRequest.CONTROL_AF_REGIONS,
          CaptureRequest.CONTROL_AE_REGIONS,
          new CaptureRequest.Key<Integer>("android.control.zoomMethod", Integer.TYPE),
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
    org.json.JSONObject report =
        new org.json.JSONObject(
            Probe.read(
                a.cm,
                "Live",
                "Event",
                java.util.Collections.emptyMap(),
                "preview",
                a.zoomFlow.summary(),
                java.util.Arrays.asList("3 -> 2")));
    assertEquals("3 -> 2", report.getJSONArray("zoomTransitions").getString(0));
    assertTrue(report.getString("zoomTiming").contains("physicalChanges=0"));
    assertTrue(report.getString("app").endsWith(MainActivity.VERSION));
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
    a.softLight = 1;
    a.commitLook(a.library.standard(a.engine, 23, -19));
    a.selectEngine(Engine.GR);
    Look style = a.library.get(6, 100, 2, 4);
    assertTrue("GPU preview failed", a.renderLook(style));
    a.commitLook(style);
    assertEquals(style.metadata(), a.applied().metadata());
    assertEquals("R02", a.readLook("normal.GR.", -1).code);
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
    assertEquals(style.metadata(), a.applied().metadata());
    a.highRes = true;
    assertNull(a.applied());
    a.highRes = false;
    a.protect = true;
    a.ev = 2;
    a.clarity = false;
    a.zoom = 3f;
    a.naturalBaseline();
    a.restoreProfile();
    assertEquals(0, a.softLight);
    assertNull(a.applied());
    assertTrue(a.clarity && a.keepBoth && a.reduceEdges && !a.protect);
    assertEquals(1f, a.zoom, .01f);
    assertEquals(0, a.ev);
  }

  void tapPhoto(Engine engine) {
    assertFalse(a.tabs[MainActivity.PHOTO].isLongClickable());
    if (a.layout.quick.open) assertTrue(a.layout.quick.title.performClick());
    else assertTrue(a.tabs[MainActivity.PHOTO].performClick());
    AlertDialog choice = ShadowAlertDialog.getLatestAlertDialog();
    assertNotNull(choice);
    assertTrue(choice.isShowing());
    choice.getListView().performItemClick(null, engine.ordinal(), engine.ordinal());
    assertEquals(engine, a.engine);
    assertTrue(a.layout.quick.open);
  }

  @Test
  public void tapOnceReturnsToPhotoThenOpensPicker() {
    profile();
    a.selectMode(MainActivity.VIDEO);
    a.tabs[MainActivity.PHOTO].performClick();
    assertEquals(MainActivity.PHOTO, a.mode);
    AlertDialog first = ShadowAlertDialog.getLatestAlertDialog();
    assertTrue(first == null || !first.isShowing());
    assertFalse(a.layout.quick.open);
    tapPhoto(Engine.GR);
    a.layout.quick.close();
    assertEquals(View.VISIBLE, a.layout.bar.getVisibility());
    assertEquals(View.GONE, a.layout.quick.metrics.getVisibility());
  }

  @Test
  public void printEditorAndPerEnginePersistence() {
    profile();
    a.prefs.edit().putInt("border", 3).apply();
    tapPhoto(Engine.V);
    assertEquals(3, a.printStyle.paper);
    FrameDialog editor = new FrameDialog(a, a.printStyle, a.applied(), a::setPrintStyle);
    editor.open();
    editor.papers[2].performClick();
    editor.layouts[1].performClick();
    editor.accents[2].performClick();
    editor.margin.setProgress(43);
    editor.exposure.performClick();
    editor.signature.setText("Huế");

    assertNotNull(editor.preview.print);
    assertNotNull(editor.detail.print);
    Bitmap proof = Bitmap.createBitmap(520, 260, Bitmap.Config.ARGB_8888);
    editor.preview.layout(0, 0, 520, 260);
    editor.preview.draw(new Canvas(proof));
    assertNotEquals(0, proof.getPixel(260, 130));
    editor.detail.layout(0, 0, 520, 60);
    editor.detail.draw(new Canvas(proof));
    assertEquals(0xff161715, proof.getPixel(4, 30));
    assertEquals(3, a.printStyle.paper);
    editor.save.performClick();
    Shot.Request request = new Shot.Request(a);
    tapPhoto(Engine.L);
    assertEquals(3, a.printStyle.paper);
    assertEquals("", a.printStyle.signature);
    FrameDialog other = new FrameDialog(a, a.printStyle, a.applied(), a::setPrintStyle);
    other.open();
    other.papers[0].performClick();
    other.sheet.dismiss();
    assertEquals(3, a.printStyle.paper);
    request.result.complete(null);
    Shot captured = request.resolve();
    assertEquals(Engine.V, captured.frame.engine);
    assertEquals(43, captured.frame.margin);
    assertFalse(captured.frame.exposure);
    tapPhoto(Engine.V);
    a.restoreProfile();
    assertEquals(2, a.printStyle.paper);
    assertEquals(1, a.printStyle.layout);
    assertEquals(2, a.printStyle.accent);
    assertEquals("Huế", a.printStyle.signature);
  }

  @Test
  public void borderOnlyKeepsImageAndNoCaption() {
    Bitmap image = Bitmap.createBitmap(1000, 600, Bitmap.Config.ARGB_8888);
    image.eraseColor(Color.BLUE);
    for (Engine e : Engine.values()) {
      FrameStyle f = new FrameStyle(e, 3, 2, 50, 0, true, true, true, true, "Tên");
      Shot shot =
          new Shot(Optics.Lens.MAIN, Optics.Light.OFF, false, false, false, true, 0, 0, f, 1, 0);
      Bitmap out = FilmPrint.compose(image, 1, shot, null, "Phone");
      assertEquals(1100, out.getWidth());
      assertEquals(700, out.getHeight());
      assertEquals(Color.BLUE, out.getPixel(50, 50));
      assertEquals(Color.BLUE, out.getPixel(1049, 649));
      assertEquals(out.getPixel(0, 0), out.getPixel(500, 675));
      out.recycle();
    }
  }

  @Test
  public void photoQuickPalette() throws Exception {
    profile();
    render("closed8");
    int height = a.stage.getHeight();
    assertEquals(4, a.layout.bar.getChildCount());
    tapPhoto(Engine.V);
    QuickPalette quick = a.layout.quick;
    assertEquals("V01", a.applied().code);
    quick.indicators.getChildAt(2).performClick();
    assertEquals("V02", a.applied().code);
    quick.drag(17, -26, true);
    render("vivo8");
    assertTrue(quick.metrics.isShown());
    assertFalse(a.layout.bar.isShown());
    assertEquals("100", quick.values[2].getText().toString());
    assertEquals("+17", quick.values[0].getText().toString());
    assertEquals("-26", quick.values[1].getText().toString());
    assertTrue(quick.pad.isShown());
    assertEquals(height, a.stage.getHeight());
    assertTrue(a.shutter.isShown());
    assertFalse(a.tabs[MainActivity.PHOTO].isShown());
    assertFalse(a.zoomRow.isShown());
    assertTrue(quick.badge.isShown());
    assertTrue(a.layout.dock.getBottom() <= quick.tray.getTop());
    assertEquals(quick.pad.getWidth(), quick.pad.getHeight());
    tapPhoto(Engine.L);
    assertEquals("L01", a.applied().code);
    quick.step(-1);
    assertEquals("L05", a.applied().code);
    tapPhoto(Engine.V);
    assertEquals("V02", a.applied().code);
    assertEquals(17, a.applied().tone);
    assertEquals(-26, a.applied().chroma);
    a.onBackPressed();
    assertFalse(quick.open);
    a.selectMode(MainActivity.XPAN);
    assertEquals(Engine.H, a.engine);
    assertEquals("H01", a.applied().code);
    a.selectMode(MainActivity.PHOTO);
    assertEquals(Engine.V, a.engine);
    assertEquals("V02", a.applied().code);
  }

  @Test
  public void standardToneDoesNotActivateFilm() throws Exception {
    profile();
    QuickPalette quick = a.layout.quick;
    a.layout.palette.performClick();
    quick.drag(15, -20, false);
    quick.drag(15, -20, true);
    a.restoreProfile();
    assertEquals(-1, quick.selectedId());
    assertEquals(0, a.applied().amount);
    assertEquals(15, a.applied().tone);
    assertEquals(-20, a.applied().chroma);
    assertEquals(View.INVISIBLE, quick.strength.getVisibility());
    assertEquals("Tiêu chuẩn", quick.title.getText().toString());
    quick.lightButton.performClick();
    quick.lights.tiles[1].performClick();
    assertEquals(24, a.applied().tone);
    assertEquals(1, a.applied().chroma);
    quick.back();
    quick.step(1);
    assertEquals("C01", a.selection().code);
    assertEquals(View.VISIBLE, quick.strength.getVisibility());
    quick.reset.performClick();
    assertNull(a.applied());
  }

  @Test
  public void softLightDraftSwitchAndBack() throws Exception {
    profile();
    QuickPalette quick = a.layout.quick;
    a.layout.palette.performClick();
    render("standard8");
    assertEquals("Tiêu chuẩn", quick.title.getText().toString());
    assertEquals(View.INVISIBLE, quick.strength.getVisibility());
    quick.lightButton.performClick();
    assertTrue(quick.lights.isShown());
    quick.lights.tiles[1].performClick();
    render("soft8");
    assertTrue(quick.lights.tiles[1].getHeight() > 0);
    assertTrue(quick.lights.tiles[1].getWidth() > 0);
    assertNull(a.selection());
    assertEquals(0, a.applied().amount);
    assertEquals(9, a.applied().tone);
    assertEquals(21, a.applied().chroma);
    a.onBackPressed();
    assertTrue(quick.open);
    assertTrue(quick.pad.isShown());
    quick.step(1);
    assertEquals("C01", a.applied().code);
    quick.drag(16, 22, true);
    assertEquals(25, a.applied().tone);
    assertEquals(16, a.selection().tone);
    Shot.Request capture = new Shot.Request(a);
    a.selectEngine(Engine.V);
    assertEquals(0, a.softLight);
    assertEquals(25, capture.look.tone);
    a.selectEngine(Engine.GT);
    assertEquals(1, a.softLight);
    assertEquals(16, a.selection().tone);
    quick.reset.performClick();
    assertNull(a.applied());
    assertEquals(0, a.softLight);
    quick.back();
    assertTrue(a.layout.palette.isShown());
    assertTrue(a.layout.strip.isShown());
  }

  @Test
  public void photoPaletteGesturesAndGuard() throws Exception {
    profile();
    tapPhoto(Engine.V);
    QuickPalette quick = a.layout.quick;
    render("vivoStart6");
    long t = android.os.SystemClock.uptimeMillis();
    for (View target : new View[] {a.texture, a.texture}) {
      for (int action :
          new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP}) {
        MotionEvent event =
            MotionEvent.obtain(
                t, t += 60, action, action == MotionEvent.ACTION_DOWN ? 425 : 245, 55, 0);
        target.dispatchTouchEvent(event);
        event.recycle();
      }
    }
    assertEquals(MainActivity.PHOTO, a.mode);
    assertEquals("V03", a.applied().code);
    quick.select(0);
    assertEquals("V03", a.applied().code);
    a.busy = true;
    quick.step(1);
    a.selectEngine(Engine.H);
    quick.drag(44, 22, true);
    assertEquals("V03", a.applied().code);
    assertEquals(0, a.applied().tone);
    a.busy = false;
    a.highRes = true;
    a.refresh();
    assertFalse(quick.open);
    assertFalse(a.layout.palette.isShown());
    assertNull(a.applied());
    a.highRes = false;
    a.refresh();
    assertEquals("V03", a.applied().code);
    a.selectMode(MainActivity.VIDEO);
    assertFalse(a.layout.palette.isShown());
  }

  @Test
  public void allGroupsAreIsolated() throws Exception {
    profile();
    QuickPalette quick = a.layout.quick;
    for (Engine e : Engine.values()) {
      tapPhoto(e);
      assertEquals(6, quick.indicators.getChildCount());
      for (int i = 0; i < 5; i++) {
        int expected = e.first() + i;
        assertEquals(
            a.library.labels[expected],
            quick.indicators.getChildAt(i + 1).getContentDescription().toString());
        assertEquals(expected, a.applied().id);
        quick.step(1);
      }
      assertEquals(e.first(), a.applied().id);
      quick.step(-1);
      assertEquals(e.first() + 4, a.applied().id);
      quick.select(-1);
      assertNull(a.applied());
      quick.step(1);
      assertEquals(e.first(), a.applied().id);
    }
  }

  @Test
  public void migrateMismatchedPalette() {
    profile();
    a.prefs.edit().putInt("engine", 3).putInt("normalId", 7).putInt("normalTone", 88).apply();
    a.restoreProfile();
    assertEquals(Engine.V, a.engine);
    assertEquals("V01", a.applied().code);
    assertEquals(0, a.applied().tone);
    a.commitLook(a.library.get(19, 65, -15, 25));
    a.selectEngine(Engine.GR);
    assertEquals("R03", a.applied().code);
    assertEquals(88, a.applied().tone);
    a.selectEngine(Engine.V);
    a.restoreProfile();
    assertEquals("V05", a.applied().code);
    assertEquals(65, a.applied().amount);
    a.naturalBaseline();
    a.restoreProfile();
    assertEquals(Engine.GT, a.engine);
    assertNull(a.applied());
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
    a.selectEngine(Engine.V);
    a.commitLook(null);
    PaletteDialog palette = new PaletteDialog(a);
    palette.open();
    palette.codes[1].performClick();
    assertEquals("V02", palette.draft().code);
    palette.sliders[0].setProgress(62);
    palette.sliders[1].setProgress(-23);
    assertEquals(62, palette.draft().amount);
    assertEquals(-23, palette.draft().tone);
    palette.printStyle = palette.printStyle.paper(1);
    palette.update();
    assertTrue(palette.frame.getText().toString().contains("ZEISS"));
    palette.sheet.dismiss();
    assertEquals(0, a.printStyle.paper);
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
    assertEquals("ZEISS", FilmPrint.BADGES[Engine.V.ordinal()]);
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
              FrameStyle.read(a.prefs, Engine.V).paper(f),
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
    assertEquals(.6f, a.zoomRow.target(), .001f);
    ShadowLooper.idleMainLooper(600, java.util.concurrent.TimeUnit.MILLISECONDS);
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
    a.printStyle = a.printStyle.paper(3);
    Shot.Request r = new Shot.Request(a);
    r.result.complete(null);
    a.zoom = .6f;
    a.adapt = Optics.Light.NIGHT;
    a.printStyle = a.printStyle.paper(0);
    Shot shot = r.resolve();
    assertEquals(3, shot.frame.paper);
    assertEquals(Optics.Lens.TELE, shot.lens);
    assertFalse(shot.physical);
    assertEquals(Optics.Light.DAY, shot.light);
  }

  @Test
  public void detailedPickerMatchesEngine() {
    profile();
    for (Engine e : Engine.values()) {
      a.selectEngine(e);
      assertTrue(a.renderLook(a.applied()));
      PaletteDialog palette = new PaletteDialog(a);
      palette.open();
      assertEquals(5, palette.codes.length);
      palette.codes[1].performClick();
      assertEquals(e.first() + 1, palette.draft().id);
      palette.select((e.first() + 5) % 25);
      assertEquals(e.first() + 1, palette.draft().id);
      palette.sheet.dismiss();
      assertEquals(e.first(), a.applied().id);
    }
  }

  @Test
  public void snapshotsAcrossEnginesAndZoom() throws Exception {
    profile();
    tapPhoto(Engine.V);
    QuickPalette quick = a.layout.quick;
    for (int i = 0; i < 15; i++) {
      Engine e = Engine.values()[i % 5];
      a.selectEngine(e);
      float zoom = new float[] {.6f, 1f, 3f}[i / 5];
      a.setZoom(zoom);
      quick.select(e.first() + i % 5);
      quick.drag(i * 3, -i * 4, true);
      Shot.Request before = new Shot.Request(a);
      a.selectEngine(Engine.values()[(i + 1) % 5]);
      assertEquals(e, before.engine);
      assertEquals(zoom, before.zoom, .001);
      assertTrue(before.engine.owns(before.look.id));
      assertEquals(i * 3, before.look.tone);
      assertEquals(-i * 4, before.look.chroma);
      assertEquals(MainActivity.PHOTO, a.mode);
    }
  }

  @Test
  public void inlinePadAndOriginalStayInFamily() throws Exception {
    profile();
    tapPhoto(Engine.V);
    QuickPalette quick = a.layout.quick;
    quick.select(-1);
    assertNull(a.applied());
    render("inlineOriginal");
    for (long start : new long[] {1000, 1200}) {
      for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
        MotionEvent event = MotionEvent.obtain(start, start + action * 35, action, 90, 60, 0);
        quick.pad.dispatchTouchEvent(event);
        event.recycle();
      }
      assertEquals(Engine.V, a.engine);
      assertEquals(-1, quick.selectedId());
      if (start == 1000) {
        assertEquals("STD", a.applied().code);
        assertEquals(0, a.applied().amount);
        assertTrue(a.applied().chroma < 0 && a.applied().tone > 0);
      }
    }
    assertNull(a.applied());
    assertEquals("00", quick.values[0].getText().toString());
    assertEquals("00", quick.values[1].getText().toString());
    a.selectMode(MainActivity.GR);
    assertEquals(Engine.GR, a.engine);
    assertEquals("R01", a.applied().code);
    a.selectMode(MainActivity.PHOTO);
    assertEquals(Engine.V, a.engine);
    assertNull(a.applied());
    assertEquals(-1, quick.selectedId());
    a.layout.palette.performClick();
    quick.step(1);
    assertEquals("V01", a.applied().code);
  }

  @Test
  public void rapidZoomAndCaptureReentry() throws Exception {
    setupCamera();
    for (float z : new float[] {.6f, 3f, 1f, 3f, .6f, 1f, 3f, Float.NaN}) {
      a.setZoom(z);
      assertTrue(Float.isFinite(a.zoom));
    }
    assertEquals(3f, a.zoom, .001f);
    a.selectEngine(Engine.H);
    a.shoot();
    assertTrue(a.busy);
    Shot.Request r = a.request;
    assertNotNull(r);
    a.setZoom(.6f);
    a.selectMode(MainActivity.XPAN);
    assertEquals(MainActivity.PHOTO, a.mode);
    assertSame(r, a.request);
    assertEquals(Engine.H, r.engine);
    assertEquals("H01", r.look.code);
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

  @Test
  public void guideIsNotTheGrid() throws Exception {
    profile();
    render("ready9");
    assertTrue(a.guide.isSelected());
    a.grid.performClick();
    assertNotNull(a.layout.framing.scan);
    assertTrue(a.prefs.getBoolean("grid", true));
    assertFalse(a.guide.isSelected());
    a.grid.performClick();
    assertNull(a.layout.framing.scan);
    assertTrue(a.guide.isSelected());
    a.grid.performClick();
    a.setZoom(3f);
    assertNull(a.layout.framing.scan);
    a.grid.performClick();
    a.layout.palette.performClick();
    assertNull(a.layout.framing.scan);
    assertTrue(a.layout.quick.open);
  }

  @Test
  public void settingsAndGrid() throws Exception {
    profile();
    CameraSheets menus = a.layout.sheets;
    menus.quick();
    snapshot(menus.sheet.getWindow().getDecorView(), "quick9");
    menus.close();
    menus.settings(0);
    snapshot(menus.sheet.getWindow().getDecorView(), "general9");
    assertTrue(menus.tabs[0].isSelected());
    LinearLayout general = (LinearLayout) menus.list.getChildAt(1);
    general.getChildAt(2).performClick();
    assertEquals(3, menus.page);
    LinearLayout composition = (LinearLayout) menus.list.getChildAt(1);
    composition.getChildAt(0).performClick();
    assertFalse(a.prefs.getBoolean("grid", true));
    assertFalse(a.guide.isSelected());
    menus.tabs[1].performClick();
    assertEquals(1, menus.page);
    snapshot(menus.sheet.getWindow().getDecorView(), "photo9");
    menus.tabs[2].performClick();
    assertEquals(2, menus.page);
    snapshot(menus.sheet.getWindow().getDecorView(), "video9");
    menus.close();
    a.grid.performClick();
    a.grid.performClick();
    assertFalse(a.guide.isSelected());
    menus.more();
    assertTrue(menus.sheet.isShowing());
    menus.close();
  }

  private FocusPolicy.Profile afProfile(boolean tele, boolean near, boolean dim) {
    return new FocusPolicy.Profile(
        tele ? Optics.Lens.TELE : Optics.Lens.MAIN,
        near ? FocusPolicy.Band.NEAR : FocusPolicy.Band.NORMAL,
        dim,
        true,
        true,
        true);
  }

  @Test
  public void focusDistanceAndWindows() {
    Rect sensor = new Rect(8, 12, 4008, 3012);
    for (int x : new int[] {8, 2000, 4008})
      for (int y : new int[] {12, 1500, 3012}) {
        Rect close = afProfile(false, true, false).focus(sensor, x, y, false);
        Rect tele = afProfile(true, false, false).focus(sensor, x, y, false);
        Rect bright = afProfile(false, false, false).focus(sensor, x, y, false);
        Rect night = afProfile(true, true, true).focus(sensor, x, y, false);
        assertTrue(
            sensor.contains(night)
                && sensor.contains(close)
                && sensor.contains(tele)
                && sensor.contains(bright));
        assertTrue(
            close.width() < bright.width()
                && tele.width() < bright.width()
                && night.width() > bright.width());
      }
    assertFalse(FocusPolicy.close(5f, null));
    assertFalse(FocusPolicy.close(0f, 0f));
    assertFalse(FocusPolicy.close(Float.NaN, 2f));
    assertTrue(FocusPolicy.close(8.5f, 10f));
    assertEquals(360, afProfile(false, false, false).budgetMs());
    assertEquals(720, afProfile(true, true, true).budgetMs());
  }

  @Test
  public void optionalSquarePhoto() throws Exception {
    profile();
    render("native9");
    assertFalse(a.square());
    a.layout.sheets.shortcut(0);
    render("square9");
    assertEquals(a.frame.getHeight(), a.frame.getWidth());
    Shot.Request pending = new Shot.Request(a);
    a.layout.sheets.shortcut(0);
    assertFalse(a.square());
    pending.result.complete(null);
    Shot snapshot = pending.resolve();
    assertTrue(snapshot.square);
    Bitmap input = Bitmap.createBitmap(480, 360, Bitmap.Config.ARGB_8888);
    input.eraseColor(Color.BLACK);
    input.setPixel(60, 0, Color.RED);
    Bitmap out = FilmPrint.compose(input, 1, snapshot, null, "RMX5200");
    assertEquals(360, out.getWidth());
    assertEquals(360, out.getHeight());
    assertEquals(Color.RED, out.getPixel(0, 0));
    out.recycle();
    input.recycle();
    a.squarePhoto = true;
    a.highRes = true;
    assertFalse(a.square());
  }

  @Test
  public void timerCannotShootAfterClose() throws Exception {
    setupCamera();
    a.timerSeconds = 3;
    a.shoot();
    assertTrue(a.busy);
    assertFalse(a.waiting);
    a.closeDevice();
    ShadowLooper.idleMainLooper(4, java.util.concurrent.TimeUnit.SECONDS);
    assertFalse(a.waiting);
    assertNull(a.request);
  }

  @Test
  public void triggerFocusAndRetap() throws Exception {
    setupCamera();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(
        CONTROL_AF_AVAILABLE_MODES,
        new int[] {
          CaptureRequest.CONTROL_AF_MODE_AUTO, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        });
    c.set(CONTROL_MAX_REGIONS_AF, 1);
    c.set(CONTROL_MAX_REGIONS_AE, 1);
    c.set(SENSOR_INFO_ACTIVE_ARRAY_SIZE, new Rect(0, 0, 4000, 3000));
    c.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, 8f);
    a.squarePhoto = true;
    render("focus9");
    a.fit();
    render("focusSquare9");
    assertTrue(a.texture.getWidth() > 0);
    a.focus(0, 0);
    assertNotNull(a.point);
    assertTrue(a.point[0].getRect().left > 120);
    assertTrue(a.tapAf);
    assertTrue(a.focusDeadline > 0);
    int token = a.focusSerial;
    a.focus(a.texture.getWidth() / 2f, a.texture.getHeight() / 2f);
    assertTrue(a.focusSerial > token);
    assertEquals(2000, a.point[0].getRect().centerX(), 1);
    assertEquals(1500, a.point[0].getRect().centerY(), 1);
    a.setZoom(3);
    assertNull(a.point);
    assertEquals(0, a.focusDeadline);
    a.closeDevice();
  }

  @Test
  public void fixedLensOnlyMetersExposure() throws Exception {
    setupCamera();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(CONTROL_AF_AVAILABLE_MODES, new int[] {CaptureRequest.CONTROL_AF_MODE_OFF});
    c.set(CONTROL_MAX_REGIONS_AE, 1);
    c.set(SENSOR_INFO_ACTIVE_ARRAY_SIZE, new Rect(0, 0, 4000, 3000));
    c.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, 0f);
    render("fixed9");
    a.focus(80, 50);
    assertNotNull(a.point);
    assertFalse(a.tapAf);
    assertFalse(a.allowFocusRegion);
    assertEquals(0, a.focusDeadline);
    a.closeDevice();
  }

  void touch(View v, int action, float x, float y) {
    long stamp = SystemClock.uptimeMillis();
    MotionEvent e = MotionEvent.obtain(stamp, stamp, action, x, y, 0);
    try {
      assertTrue(v.dispatchTouchEvent(e));
    } finally {
      e.recycle();
    }
  }

  @Test
  public void realmeRailAndDial() throws Exception {
    profile();
    a.zoomRange = new Range<>(.67f, 20f);
    a.zoomButtons();
    render("photo10");
    ZoomRail row = a.zoomRow;
    View first = row.getChildAt(0);
    assertEquals("0.67", ((TextView) first).getText().toString());
    first.performClick();
    assertEquals(.67f, a.zoom, .0001f);
    float x = row.getWidth() / 2f, y = row.getHeight() / 2f;
    touch(row, MotionEvent.ACTION_DOWN, x, y);
    touch(row, MotionEvent.ACTION_MOVE, x + a.dp(94), y);
    touch(row, MotionEvent.ACTION_UP, x + a.dp(94), y);
    assertEquals(1.34f, a.zoom, .002f);
    assertSame(first, row.getChildAt(0));
    assertEquals(View.VISIBLE, row.dial.getVisibility());
    ShadowLooper.idleMainLooper(220, java.util.concurrent.TimeUnit.MILLISECONDS);
    render("dial10");
    float mid = row.dial.getWidth() / 2f;
    touch(row.dial, 0, mid, a.dp(61));
    touch(row.dial, 2, mid + a.dp(72), a.dp(69));
    touch(row.dial, 1, mid + a.dp(72), a.dp(69));
    assertTrue(a.zoom > 1.9f);
    touch(row, 0, x, y);
    touch(row, 2, x, y + a.dp(300));
    touch(row, 1, x, y + a.dp(300));
    assertEquals(.67f, a.zoom, .0001f);
    touch(row, 0, x, y);
    touch(row, 2, x, y - a.dp(600));
    touch(row, 1, x, y - a.dp(600));
    assertEquals(20f, a.zoom, .0001f);
    assertSame(first, row.getChildAt(0));
  }

  @Test
  public void mergeZoomEventsAndCancel() throws Exception {
    profile();
    for (int i = 0; i < 200; i++) a.zoomRow.input(.67f + i * .03f);
    assertEquals(1f, a.zoom, .0001f);
    assertEquals(6.64f, a.zoomRow.target(), .0001f);
    a.zoomRow.finish();
    assertEquals(6.64f, a.zoom, .0001f);
    a.zoomRow.input(20);
    a.zoomRow.cancel();
    ShadowLooper.idleMainLooper();
    assertEquals(6.64f, a.zoom, .0001f);
    a.lockZoom = true;
    a.recording = true;
    a.zoomRow.input(7);
    a.zoomRow.finish();
    assertEquals(6.64f, a.zoom, .0001f);
    a.recording = false;
    a.zoomRow.input(10);
    a.selectMode(MainActivity.PEOPLE);
    a.zoomRow.finish();
    assertEquals(2, a.zoom, .0001f);
  }

  @Test
  public void jpegModeSwitchKeepsSession() throws Exception {
    setupCamera();
    CameraCaptureSession original = a.session;
    android.media.ImageReader stills = a.reader;
    int token = a.sequence;
    for (int k :
        new int[] {
          MainActivity.GR,
          MainActivity.PHOTO,
          MainActivity.PEOPLE,
          MainActivity.NIGHT,
          MainActivity.PHOTO
        }) {
      a.selectMode(k);
      assertSame(original, a.session);
      assertSame(stills, a.reader);
      assertEquals(token, a.sequence);
      assertTrue(a.ready);
    }
    a.zoomRow.input(3.4f);
    a.shoot();
    assertNotNull(a.request);
    assertEquals(3.4f, a.request.zoom, .002f);
    a.closeDevice();
    assertNull(a.reader);
  }

  @Test
  public void realmeCapabilitiesAndTiming() throws Exception {
    profile();
    a.streams =
        StreamConfigurationMapBuilder.newBuilder()
            .addOutputSize(new Size(1280, 960))
            .addOutputSize(0x21, new Size(4096, 3072))
            .addOutputSize(0x21, new Size(3840, 2160))
            .build();
    assertFalse(a.largerJpeg());
    assertTrue(a.canProtect());
    a.extensions.add(MainActivity.NIGHT);
    a.extensions.add(MainActivity.PEOPLE);
    assertFalse(a.hasExtension(MainActivity.PHOTO));
    assertTrue(a.hasExtension(MainActivity.PEOPLE));
    CameraSheets sheets = a.layout.sheets;
    sheets.quick();
    ViewGroup ui = (ViewGroup) sheets.sheet.getWindow().getDecorView();
    assertFalse(hasLabel(ui, "HDR"));
    assertTrue(hasLabel(ui, "Giữ sáng"));
    ShadowLooper.idleMainLooper(220, java.util.concurrent.TimeUnit.MILLISECONDS);
    snapshot(ui, "quick10");
    sheets.close();
    sheets.more();
    assertFalse(hasLabel(sheets.sheet.getWindow().getDecorView(), "Độ phân giải"));
    sheets.close();
    sheets.settings(1);
    LinearLayout settings = (LinearLayout) sheets.list.getChildAt(0);
    View lensRow = null;
    for (int i = 0; i < settings.getChildCount(); i++)
      if (hasLabel(settings.getChildAt(i), "Tiêu cự ống kính")) lensRow = settings.getChildAt(i);
    assertNotNull(lensRow);
    lensRow.performClick();
    assertFalse(sheets.sheet.isShowing());
    assertEquals(View.VISIBLE, a.zoomRow.dial.getVisibility());
    a.timing.frame(12);
    a.timing.frame(45);
    a.timing.frame(159);
    a.timing.breakStream();
    a.timing.frame(1000);
    assertTrue(a.timing.summary().contains("maxMs=114"));
    assertTrue(a.timing.summary().contains("gapsAtLeast100ms=1"));
  }

  boolean hasLabel(View v, String str) {
    if (str.contentEquals(String.valueOf(v.getContentDescription()))) return true;
    if (v instanceof TextView && str.contentEquals(((TextView) v).getText())) return true;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) if (hasLabel(g.getChildAt(i), str)) return true;
    }
    return false;
  }

  @Test
  public void backgroundJpegsAreBoundedAndIndependent() throws Exception {
    setupCamera();
    a.busy = true;
    a.queuedJpeg();
    assertFalse(a.busy);
    assertTrue(a.album.saving);
    a.setZoom(2.5f);
    assertEquals(2.5f, a.zoom, .001);
    a.queuedJpeg();
    assertEquals(2, a.pendingJpegs);
    int index = a.captureIndex;
    a.shoot();
    assertEquals(index, a.captureIndex);
    assertFalse(a.busy);
    a.finishJpeg();
    a.shoot();
    assertTrue(a.busy);
    assertTrue(a.waiting);
    a.finishJpeg();
    assertFalse(a.album.saving);
    assertTrue(a.busy);
    assertTrue(a.waiting);
    a.closeDevice();
  }

  @Test
  public void liveModuleLabelUsesPhysicalMetadata() {
    profile();
    assertNull(a.moduleLabel(null));
    assertNull(a.moduleLabel("3"));
    CameraCharacteristics ultra = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics u = org.robolectric.shadow.api.Shadow.extract(ultra);
    u.set(LENS_FACING, LENS_FACING_BACK);
    u.set(SENSOR_INFO_PHYSICAL_SIZE, new SizeF(5.013504f, 3.760128f));
    u.set(LENS_INFO_AVAILABLE_FOCAL_LENGTHS, new float[] {2.31f});
    u.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, 0f);
    a.modules.put("3", ultra);
    assertEquals("Siêu rộng · nét cố định", a.moduleLabel("3"));
    CameraCharacteristics tele = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics t = org.robolectric.shadow.api.Shadow.extract(tele);
    t.set(LENS_FACING, LENS_FACING_BACK);
    t.set(SENSOR_INFO_PHYSICAL_SIZE, new SizeF(8.192f, 6.144f));
    t.set(LENS_INFO_AVAILABLE_FOCAL_LENGTHS, new float[] {15.38f});
    t.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, 4f);
    a.modules.put("4", tele);
    assertEquals("Tele", a.moduleLabel("4"));
  }

  @Test
  public void zoomRampKeepsSessionAndHonorsDirection() throws Exception {
    setupCamera();
    CameraCaptureSession start = a.session;
    int token = a.sequence;
    ZoomRail rail = a.zoomRow;
    render("ramp11");
    rail.input(6f);
    rail.finish();
    assertTrue(rail.moving());
    // Advance at known sensor timestamps. Robolectric may drain nested
    // postOnAnimation callbacks before returning from idleMainLooper().
    long now = SystemClock.uptimeMillis();
    rail.step(now);
    float first = a.zoom;
    assertTrue(first > 1 && first < 1.17f);
    rail.step(now + 4);
    assertEquals(first, a.zoom, 0f);
    rail.step(now + 34);
    rail.step(now + 68);
    float mid = a.zoom;
    assertTrue("mid " + mid + " " + a.zoomFlow.summary(), mid > 1f && mid < 6f);
    assertEquals(mid, a.previewRequest().get(CaptureRequest.CONTROL_ZOOM_RATIO), .001f);
    assertEquals(6f, rail.target(), 0f);
    rail.scaleBy(.95f);
    assertEquals(mid * .95f, rail.target(), .0001f);
    rail.step(now + 102);
    assertTrue(a.zoom < mid);
    rail.input(.67f);
    rail.finish();
    for (long delta = 136; delta < 850 && rail.moving(); delta += 34) rail.step(now + delta);
    assertEquals(.67f, a.zoom, .0001f);
    assertFalse(rail.moving());
    assertFalse(a.zoomFlow.summary().contains("sent=0 "));
    assertSame(start, a.session);
    assertEquals(token, a.sequence);
    // Also exercise end-to-end scheduling without relying on its wall clock.
    rail.input(3);
    rail.finish();
    ShadowLooper.idleMainLooper(1600, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(3f, a.zoom, .0001f);
    assertFalse(rail.moving());
    rail.input(4);
    a.closeDevice();
    ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(rail.moving());
  }

  @Test
  public void nightTimerMenuMatchesCapture() throws Exception {
    setupCamera();
    a.selectMode(MainActivity.NIGHT);
    assertEquals(2, a.delaySeconds());
    CameraSheets menu = a.layout.sheets;
    for (int item : new int[] {2, 1, 3, 0}) {
      menu.timer();
      AlertDialog dlg = ShadowAlertDialog.getLatestAlertDialog();
      dlg.getListView().performItemClick(null, item, item);
      assertEquals(new int[] {0, 2, 3, 10}[item], a.delaySeconds());
      dlg.dismiss();
    }
    a.shoot();
    assertTrue(a.waiting);
    a.closeDevice();
  }

  @Test
  public void settingsFollowJpegAndVideo() throws Exception {
    profile();
    a.selectMode(MainActivity.PRO);
    CameraSheets menu = a.layout.sheets;
    menu.settings(1);
    assertFalse(hasLabel(menu.list, "Giảm màn trắng"));
    assertTrue(hasLabel(menu.list, "Chi tiết phong cảnh"));
    a.raw = true;
    menu.showTab(1);
    assertFalse(hasLabel(menu.list, "Chi tiết phong cảnh"));
    assertFalse(hasLabel(menu.list, "Cảnh đêm tự động"));
    a.raw = false;
    menu.showTab(2);
    LinearLayout video = (LinearLayout) menu.list.getChildAt(0);
    video.getChildAt(video.getChildCount() - 1).performClick();
    assertEquals(MainActivity.VIDEO, a.mode);
    assertFalse(a.canColor());
    assertFalse(a.can60());
    assertTrue(a.items.toString().contains("Thu âm"));
    ShadowAlertDialog.getLatestAlertDialog().dismiss();
    menu.settings(1);
    assertTrue(hasLabel(menu.list, "Mở tùy chỉnh Ảnh"));
    menu.advanced(MainActivity.PHOTO);
    assertEquals(MainActivity.PHOTO, a.mode);
    ShadowAlertDialog.getLatestAlertDialog().dismiss();
  }

  @Test
  public void unsupportedAndAppliedControls() throws Exception {
    setupCamera();
    CaptureRequest.Key<Integer> method =
        new CaptureRequest.Key<>("android.control.zoomMethod", Integer.TYPE);
    assertEquals(
        Build.VERSION.SDK_INT >= 36 ? Integer.valueOf(1) : null, a.previewRequest().get(method));
    assertTrue(a.canFlash());
    a.layout.lamp.performClick();
    assertTrue(a.torch);
    assertEquals(
        Integer.valueOf(CaptureRequest.FLASH_MODE_TORCH),
        a.previewRequest().get(CaptureRequest.FLASH_MODE));
    a.setEv(-2);
    assertEquals(
        Integer.valueOf(-2),
        a.previewRequest().get(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION));
    a.setEv(100);
    assertEquals(6, a.ev);
    a.layout.lamp.performClick();
    assertFalse(a.torch);
    a.closeDevice();
    a.ready = true;
    a.toggleLight();
    assertFalse(a.torch);
    CameraCharacteristics other = ShadowCameraCharacteristics.newCameraCharacteristics();
    a.cc = other;
    assertFalse(a.canFlash());
    assertFalse(a.canEv());
    a.ready = false;
  }

  @Test
  public void highResolutionDoesNotLeakBetweenModes() {
    profile();
    assertTrue(a.largerJpeg());
    a.selectMode(MainActivity.NIGHT);
    a.selectMode(MainActivity.PHOTO, true);
    assertTrue(a.highRes);
    assertEquals(MainActivity.PHOTO, a.mode);
    assertFalse(a.canColor());
    a.selectMode(MainActivity.PEOPLE);
    assertFalse(a.highRes);
    assertTrue(a.canColor());
    a.adapt = Optics.Light.OFF;
    a.options();
    assertFalse(a.items.toString().contains("Phong cảnh"));
    ShadowAlertDialog.getLatestAlertDialog().dismiss();
  }

  byte[] galleryJpeg(int color) throws Exception {
    Bitmap b = Bitmap.createBitmap(640, 900, Bitmap.Config.ARGB_8888);
    b.eraseColor(color);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    assertTrue(b.compress(Bitmap.CompressFormat.JPEG, 95, out));
    b.recycle();
    return out.toByteArray();
  }

  void galleryStorage() {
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
            return 1;
          }

          public int update(android.net.Uri u, ContentValues v, String where, String[] params) {
            return 1;
          }

          public android.net.Uri insert(android.net.Uri u, ContentValues v) {
            assertEquals("DCIM/NetGT", v.getAsString("relative_path"));
            return ContentUris.withAppendedId(u, ++n);
          }

          public ParcelFileDescriptor openFile(android.net.Uri uri, String mode)
              throws FileNotFoundException {
            File target = new File(a.getCacheDir(), "gallery-" + uri.getLastPathSegment() + ".jpg");
            return ParcelFileDescriptor.open(
                target,
                mode.contains("w")
                    ? ParcelFileDescriptor.MODE_CREATE
                        | ParcelFileDescriptor.MODE_READ_WRITE
                        | ParcelFileDescriptor.MODE_TRUNCATE
                    : ParcelFileDescriptor.MODE_READ_ONLY);
          }
        });
  }

  void galleryWait(java.util.function.BooleanSupplier condition) throws Exception {
    long until = System.nanoTime() + 5_000_000_000L;
    while (!condition.getAsBoolean() && System.nanoTime() < until) {
      Thread.sleep(15);
      ShadowLooper.idleMainLooper();
    }
    assertTrue("viewer callback missing", condition.getAsBoolean());
  }

  void galleryIdle() {
    ShadowLooper.idleMainLooper(410, java.util.concurrent.TimeUnit.MILLISECONDS);
  }

  @Test
  public void galleryImmediateDuringCapture() throws Exception {
    setupCamera();
    CameraCaptureSession original = a.session;
    a.shoot();
    CameraRoll.Item item = a.roll.latest();
    assertTrue(a.busy && item.pending());
    assertEquals(a.captureIndex, item.ticket);
    a.album.performClick();
    PhotoViewer viewer = a.roll.viewer;
    assertTrue(viewer.shown());
    assertSame(item, viewer.current);
    assertNull(item.image());
    assertFalse(viewer.share.isEnabled());
    int ticket = a.captureIndex;
    a.shoot();
    assertEquals(ticket, a.captureIndex);
    a.onBackPressed();
    galleryIdle();
    assertFalse(viewer.shown());
    assertSame(original, a.session);
    a.closeDevice();
    assertFalse(item.pending());
    assertNotNull(item.error);
  }

  @Test
  public void galleryPreviewAndCommitStayOnSameShot() throws Exception {
    profile();
    galleryStorage();
    byte[] red = galleryJpeg(Color.RED), blue = galleryJpeg(Color.BLUE);
    CameraRoll roll = a.roll;
    PhotoViewer v = roll.viewer;
    roll.begin(11);
    roll.processing(11, null, null);
    CameraRoll.Item older = roll.latest();
    roll.begin(12);
    CameraRoll.Item recent = roll.latest();
    a.album.performClick();
    assertSame(recent, v.current);
    assertNull(v.current.image());
    roll.processing(12, blue, null);
    CameraRoll.Item target = roll.latest();
    galleryWait(() -> target.preview != null);
    assertTrue(Color.blue(target.preview.getPixel(10, 10)) > 240);
    assertSame(recent.thumb, a.layout.panAlbum.thumb);
    assertSame(recent.thumb, a.album.thumb);
    MediaFiles first = MediaFiles.save(a, "jpg", out -> out.write(red));
    a.remember(11, first);
    assertSame(recent, v.current);
    assertTrue(recent.pending());
    assertFalse(v.share.isEnabled());
    MediaFiles second = MediaFiles.save(a, "jpg", out -> out.write(blue));
    a.remember(12, second);
    assertSame(recent, v.current);
    assertEquals(second.uri, v.current.uri);
    assertTrue(v.share.isEnabled());
    galleryWait(() -> recent.loaded > 0 && older.loaded > 0);
    assertTrue(Color.blue(recent.preview.getPixel(10, 10)) > 240);
    assertTrue(Color.red(older.preview.getPixel(10, 10)) > 240);
    roll.acceptDraft(recent, older.preview, older.thumb);
    assertTrue(Color.blue(recent.preview.getPixel(10, 10)) > 240);
    assertSame(second, a.last);
    v.share.performClick();
    ShadowActivity screen = org.robolectric.shadow.api.Shadow.extract(a);
    Intent chooser = screen.getNextStartedActivity();
    Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
    assertEquals(second.uri, send.getParcelableExtra(Intent.EXTRA_STREAM));
    assertTrue((send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    v.dismiss();
    galleryIdle();
    assertFalse(v.shown());
    assertNull(recent.preview);
    assertNotNull(recent.thumb);
  }

  @Test
  public void gallerySwipeZoomDismissAndOutOfOrder() throws Exception {
    profile();
    galleryStorage();
    CameraRoll roll = a.roll;
    PhotoViewer v = roll.viewer;
    byte[] data = galleryJpeg(Color.GREEN);
    for (int k = 1; k <= 3; k++) {
      roll.begin(k);
      roll.processing(k, null, null);
      Bitmap b = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888);
      b.eraseColor(k == 1 ? Color.RED : k == 2 ? Color.BLUE : Color.GREEN);
      roll.acceptDraft(roll.latest(), b, CameraRoll.small(b));
    }
    a.album.performClick();
    galleryIdle();
    render("viewerPending12");
    PhotoPager page = v.pager;
    float w = page.getWidth(), h = page.getHeight();
    assertTrue(w > 0 && h > 0);
    touch(page, 0, .28f * w, .48f * h);
    touch(page, 2, .83f * w, .48f * h);
    touch(page, 1, .83f * w, .48f * h);
    galleryIdle();
    assertEquals(2, v.current.ticket);
    MediaFiles newest = MediaFiles.save(a, "jpg", out -> out.write(data));
    a.remember(3, newest);
    assertEquals(2, v.current.ticket);
    a.remember(1, MediaFiles.save(a, "jpg", out -> out.write(data)));
    assertSame(newest, a.last);
    assertEquals(2, v.current.ticket);
    page.zoomAt(2.5f, w * .5f, h * .5f);
    galleryIdle();
    assertEquals(2.5f, page.zoom, .01);
    touch(page, 0, .65f * w, .45f * h);
    touch(page, 2, .15f * w, .45f * h);
    touch(page, 1, .15f * w, .45f * h);
    galleryIdle();
    assertEquals(2, v.current.ticket);
    a.onBackPressed();
    galleryIdle();
    assertEquals(1f, page.zoom, .01);
    touch(page, 0, .76f * w, .49f * h);
    touch(page, 2, .18f * w, .49f * h);
    touch(page, 1, .18f * w, .49f * h);
    galleryIdle();
    assertEquals(3, v.current.ticket);
    v.tiles[0].performClick();
    assertEquals(1, v.current.ticket);
    touch(page, 0, .5f * w, .38f * h);
    touch(page, 2, .5f * w, .7f * h);
    touch(page, 1, .5f * w, .7f * h);
    galleryIdle();
    assertFalse(v.shown());
  }

  @Test
  public void galleryCropsAndFailure() throws Exception {
    profile();
    byte[] image = galleryJpeg(Color.CYAN);
    Bitmap square = CameraRoll.decodeDraft(image, true, false);
    Bitmap xpan = CameraRoll.decodeDraft(image, false, true);
    assertEquals(square.getHeight(), square.getWidth());
    assertEquals(65f / 24, (float) xpan.getWidth() / xpan.getHeight(), .012);
    CameraRoll roll = a.roll;
    roll.begin(1);
    roll.processing(1, null, null);
    roll.interrupted(1);
    assertTrue(roll.latest().pending());
    roll.begin(2);
    a.openLast();
    roll.fail(2, "Ghi ảnh thất bại");
    CameraRoll.Item item = roll.viewer.current;
    assertEquals(2, item.ticket);
    assertTrue(item.error != null);
    assertFalse(roll.viewer.share.isEnabled());
    roll.acceptDraft(item, square, square);
    assertNull(item.image());
    roll.viewer.dismiss();
    galleryIdle();
    assertEquals(1, roll.latest().ticket);
    for (int i = 3; i < 100; i++) roll.begin(i);
    assertEquals(CameraRoll.LIMIT, roll.items.size());
    assertEquals(99, roll.latest().ticket);
  }

  @Test
  public void galleryRecentLayout() throws Exception {
    profile();
    galleryStorage();
    String path = System.getProperty("netgt.samples");
    for (String file : new String[] {"night", "smile", "coast"}) {
      byte[] bytes =
          path == null
              ? galleryJpeg(0xff1f5f78)
              : java.nio.file.Files.readAllBytes(new File(path, file + ".jpg").toPath());
      int ticket = a.roll.items.size() + 1;
      a.roll.begin(ticket);
      Bitmap photo = CameraRoll.decodeDraft(bytes, false, false);
      a.roll.acceptDraft(a.roll.latest(), photo, CameraRoll.small(photo));
      a.remember(ticket, MediaFiles.save(a, "jpg", out -> out.write(bytes)));
    }
    a.album.performClick();
    CameraRoll.Item now = a.roll.latest();
    galleryWait(() -> now.loaded > 0);
    galleryIdle();
    render("gallery12");
    assertTrue(a.roll.viewer.shown());
    assertEquals("3 / 3", a.roll.viewer.count.getText().toString());
    assertSame(now, a.roll.viewer.current);
    a.onBackPressed();
    galleryIdle();
    assertFalse(a.roll.viewer.shown());
  }

  @Test
  public void galleryExifAndCloseDuringWrite() throws Exception {
    profile();
    galleryStorage();
    File f = new File(a.getCacheDir(), "rotate12.jpg");
    java.nio.file.Files.write(f.toPath(), galleryJpeg(Color.MAGENTA));
    android.media.ExifInterface exif = new android.media.ExifInterface(f);
    exif.setAttribute("Orientation", "6");
    exif.saveAttributes();
    byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
    Bitmap upright = CameraRoll.decodeDraft(bytes, false, false);
    assertEquals(900, upright.getWidth());
    assertEquals(640, upright.getHeight());
    CameraRoll roll = a.roll;
    a.captureIndex = 4;
    roll.begin(4);
    roll.processing(4, bytes, null);
    a.layout.panAlbum.performClick();
    assertTrue(roll.viewer.shown());
    roll.viewer.dismiss();
    galleryIdle();
    a.releaseSession();
    assertTrue(roll.latest().pending());
    MediaFiles saved = MediaFiles.save(a, "jpg", out -> out.write(bytes));
    a.remember(4, saved);
    assertFalse(roll.latest().pending());
    a.album.performClick();
    galleryWait(() -> roll.latest().loaded > 0);
    assertEquals(900, roll.latest().preview.getWidth());
    assertSame(roll.latest(), roll.viewer.current);
  }

  private void afSetup() throws Exception {
    setupCamera();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(a.cc);
    c.set(
        CONTROL_AF_AVAILABLE_MODES,
        new int[] {CONTROL_AF_MODE_AUTO, CONTROL_AF_MODE_CONTINUOUS_PICTURE});
    c.set(CONTROL_MAX_REGIONS_AF, 1);
    c.set(CONTROL_MAX_REGIONS_AE, 1);
    c.set(SENSOR_INFO_ACTIVE_ARRAY_SIZE, new Rect(0, 0, 4000, 3000));
    c.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, 6.6667f);
    a.modules.put("2", module(5, 6.6667f, 8.192f));
    a.modules.put("3", module(2.31f, 0, 5.0135f));
    a.modules.put("4", module(15.38f, 4, 8.192f));
    render("af13");
  }

  private CameraCharacteristics module(float focal, float min, float width) {
    CameraCharacteristics info = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics c = org.robolectric.shadow.api.Shadow.extract(info);
    c.set(LENS_FACING, LENS_FACING_BACK);
    c.set(SENSOR_INFO_PHYSICAL_SIZE, new SizeF(width, width * .75f));
    c.set(LENS_INFO_AVAILABLE_FOCAL_LENGTHS, new float[] {focal});
    c.set(LENS_INFO_MINIMUM_FOCUS_DISTANCE, min);
    c.set(CONTROL_MAX_REGIONS_AF, min > 0 ? 1 : 0);
    c.set(CONTROL_MAX_REGIONS_AE, 1);
    return info;
  }

  @Test
  public void focusUsesActiveModuleAtSameZoom() throws Exception {
    afSetup();
    a.setZoom(3);
    a.physicalId = "2";
    a.lensPosition = 3.8f;
    assertEquals(Optics.Lens.MAIN, a.currentProfile().lens);
    assertEquals(FocusPolicy.Band.NORMAL, a.currentProfile().band);
    a.physicalId = "4";
    assertEquals(Optics.Lens.TELE, a.currentProfile().lens);
    assertEquals(FocusPolicy.Band.NEAR, a.currentProfile().band);
    a.lensPosition = .02f;
    assertEquals(FocusPolicy.Band.FAR, a.currentProfile().band);
    a.lensPosition = Float.NaN;
    assertEquals(FocusPolicy.Band.UNKNOWN, a.currentProfile().band);
    a.setZoom(.67f);
    assertNull(a.physicalId);
    assertEquals(FocusPolicy.Band.FIXED, a.currentProfile().band);
    a.physicalId = "3";
    a.focus(120, 240);
    assertFalse(a.tapAf);
    assertFalse(a.allowFocusRegion);
    assertNotNull(a.exposurePoint);
    assertEquals(0, a.focusDeadline);
    a.liveAf = CONTROL_AF_STATE_ACTIVE_SCAN;
    a.statsAt = SystemClock.elapsedRealtime();
    a.shoot();
    assertTrue(a.waiting);
    a.closeDevice();
  }

  @Test
  public void focusCallbackResumesOnceAndRejectsStaleLocks() throws Exception {
    afSetup();
    a.physicalId = "2";
    a.focus(100, 200);
    assertTrue(a.point[0].getRect().width() < a.exposurePoint[0].getRect().width());
    int token = a.focusSerial;
    a.triggerFrame = 55;
    a.shoot();
    assertFalse(a.waiting);
    int ticket = a.captureIndex;
    a.focusResult(token - 1, 56, CONTROL_AF_STATE_FOCUSED_LOCKED, false);
    a.focusResult(token, 54, CONTROL_AF_STATE_FOCUSED_LOCKED, false);
    a.focusResult(token, 57, CONTROL_AF_STATE_FOCUSED_LOCKED, true);
    assertFalse(a.waiting);
    assertEquals(ticket, a.pendingFocus);
    a.focusResult(token, 58, CONTROL_AF_STATE_FOCUSED_LOCKED, false);
    assertTrue(a.waiting);
    assertEquals(-1, a.pendingFocus);
    a.focusResult(token, 59, CONTROL_AF_STATE_NOT_FOCUSED_LOCKED, false);
    ShadowLooper.idleMainLooper(850, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket, a.captureIndex);
    assertTrue(a.tapAf);
    assertFalse(a.retried);
    assertEquals(
        "locked",
        new org.json.JSONObject(a.trace.snapshot())
            .getJSONArray("captureTiming")
            .getJSONObject(0)
            .getString("gate"));
    a.closeDevice();
  }

  @Test
  public void focusRetryIsBoundedAndPreservesMetering() throws Exception {
    afSetup();
    a.physicalId = "4";
    a.lensPosition = .01f;
    a.focus(150, 260);
    int token = a.focusSerial;
    a.triggerFrame = 1;
    long end = a.focusDeadline;
    int width = a.point[0].getRect().width();
    Rect metering = a.exposurePoint[0].getRect();
    a.shoot();
    a.focusResult(token, 2, CONTROL_AF_STATE_NOT_FOCUSED_LOCKED, false);
    assertTrue(a.retried);
    assertTrue(a.point[0].getRect().width() > width);
    assertEquals(metering, a.exposurePoint[0].getRect());
    assertTrue(a.focusSerial > token);
    assertEquals(end, a.focusDeadline);
    assertFalse(a.waiting);
    a.triggerFrame = 5;
    int second = a.focusSerial;
    a.focusResult(second, 6, CONTROL_AF_STATE_NOT_FOCUSED_LOCKED, false);
    assertEquals(second, a.focusSerial);
    assertTrue(a.waiting);
    assertFalse(a.tapAf);
    a.closeDevice();
  }

  @Test
  public void focusNearStopDoesNotGrabBackgroundOrSkipTimer() throws Exception {
    afSetup();
    a.physicalId = "4";
    a.lensPosition = 3.95f;
    a.focus(150, 230);
    a.triggerFrame = 1;
    a.timerSeconds = 2;
    a.shoot();
    a.focusResult(a.focusSerial, 2, CONTROL_AF_STATE_NOT_FOCUSED_LOCKED, false);
    assertFalse(a.retried);
    assertFalse(a.tapAf);
    assertFalse(a.waiting);
    ShadowLooper.idleMainLooper(1800, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(a.waiting);
    ShadowLooper.idleMainLooper(240, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertTrue(a.waiting);
    a.closeDevice();
  }

  @Test
  public void focusPassiveWaitAndSessionCancellation() throws Exception {
    afSetup();
    a.physicalId = "4";
    a.liveAf = CONTROL_AF_STATE_PASSIVE_SCAN;
    a.statsAt = SystemClock.elapsedRealtime();
    a.shoot();
    assertTrue(a.passiveWait);
    ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(a.waiting);
    a.closeDevice();
    ShadowLooper.idleMainLooper(800, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(a.waiting);
    assertNull(a.warmStill);
    assertEquals(-1, a.pendingFocus);
  }

  @Test
  public void focusStillTemplateIsSingleUseAndZslGated() throws Exception {
    setupCamera();
    ShadowLooper.idleMainLooper(650, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertNotNull(a.warmStill);
    long now = SystemClock.elapsedRealtime();
    assertFalse(a.allowZsl(now));
    for (int i = 12; i >= 0; i--) a.sceneStable.observe(now - i * 50, true);
    assertTrue(a.allowZsl(now));
    assertFalse(a.allowZsl(now + 150));
    a.timerSeconds = 2;
    assertFalse(a.allowZsl(now));
    a.timerSeconds = 0;
    a.mode = MainActivity.NIGHT;
    assertFalse(a.allowZsl(now));
    a.mode = MainActivity.PHOTO;
    a.torch = true;
    assertFalse(a.allowZsl(now));
    a.torch = false;
    a.setZoom(2);
    assertFalse(a.allowZsl(now));
    a.shoot();
    assertTrue(a.waiting);
    assertNull(a.warmStill);
    assertTrue(
        new org.json.JSONObject(a.trace.snapshot())
            .getJSONArray("captureTiming")
            .getJSONObject(0)
            .getBoolean("warm"));
    a.closeDevice();
  }

  @Test
  public void focusTimingExportIsBoundedAndCopied() throws Exception {
    setupCamera();
    CaptureTrace t = new CaptureTrace();
    for (int i = 0; i < 20; i++) {
      t.begin(i, 1000, "Ảnh", 3, 0);
      t.focus(1000, "4", afProfile(true, false, false), true);
      t.endFocus(1050, "locked");
    }
    t.started(19, 1075, 997000000L, true);
    t.started(18, 1076, 997000000L, false);
    java.util.Map<String, Object> snap = t.snapshot();
    t.phase(19, "savedMs", 1100);
    String data =
        Probe.read(
            a.cm,
            "preview",
            "event",
            new java.util.HashMap<>(),
            "timing",
            "zoom",
            new java.util.ArrayList<>(),
            snap);
    org.json.JSONObject root = new org.json.JSONObject(data);
    org.json.JSONArray shots = root.getJSONArray("captureTiming");
    assertEquals(16, shots.length());
    assertEquals(16, root.getJSONArray("focusTiming").length());
    assertEquals(50, root.getJSONArray("focusTiming").getJSONObject(15).getLong("endMs"));
    assertEquals(-3, shots.getJSONObject(15).getLong("sensorStartMs"));
    assertFalse(shots.getJSONObject(14).has("sensorStartMs"));
    assertFalse(shots.getJSONObject(15).has("savedMs"));
    assertEquals(75, shots.getJSONObject(15).getLong("startCallbackMs"));
    a.closeDevice();
  }

  @Test
  public void focusFilmCacheIsIsolatedByRecipe() throws Exception {
    profile();
    double[] recipe = a.library.get(6, 85, 6, 10).recipe.clone();
    FilmCube original = FilmCube.forRecipe(recipe);
    assertSame(original, FilmCube.forRecipe(recipe.clone()));
    assertArrayEquals(new FilmCube(recipe).data, original.data);
    recipe[0] += .1;
    assertNotSame(original, FilmCube.forRecipe(recipe));
    assertSame(FilmCube.render(Engine.V), FilmCube.render(Engine.V));
    assertNotSame(FilmCube.render(Engine.L), FilmCube.render(Engine.V));
  }

  @Test
  public void focusPhysicalMotorGatesShotAndProtectsDetail() throws Exception {
    afSetup();
    a.setZoom(3);
    TotalCaptureResult tele =
        TotalCaptureResultBuilder.newBuilder()
            .set(CaptureResult.LENS_STATE, LENS_STATE_MOVING)
            .set(CaptureResult.LENS_FOCUS_DISTANCE, 3.92f)
            .set(CaptureResult.SENSOR_EXPOSURE_TIME, 34000000L)
            .set(CaptureResult.SENSOR_SENSITIVITY, 1250)
            .build();
    TotalCaptureResult result =
        TotalCaptureResultBuilder.newBuilder()
            .set(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID, "4")
            .set(CaptureResult.CONTROL_ZOOM_RATIO, 3f)
            .set(CaptureResult.LENS_STATE, LENS_STATE_STATIONARY)
            .set(CaptureResult.LENS_FOCUS_DISTANCE, .3f)
            .set(CaptureResult.CONTROL_AF_STATE, CONTROL_AF_STATE_PASSIVE_FOCUSED)
            .set(CaptureResult.SENSOR_SENSITIVITY, 80)
            .addPhysicalCameraResult("4", tele)
            .build();
    a.stats.onCaptureCompleted(a.session, a.previewRequest().build(), result);
    assertTrue(a.focusMoving);
    assertEquals(1250, a.autoIso);
    assertEquals(FocusPolicy.Band.NEAR, a.currentProfile().band);
    assertTrue(a.currentProfile().dim);
    Shot.Request captured = new Shot.Request(a);
    captured.result.complete(result);
    Shot shot = captured.resolve();
    assertEquals(Optics.Lens.TELE, shot.lens);
    assertTrue(shot.uncertain);
    assertEquals(1250, shot.iso);
    assertEquals(34000000L, shot.exposure);
    a.shoot();
    assertTrue(a.passiveWait);
    TotalCaptureResult settled =
        TotalCaptureResultBuilder.newBuilder()
            .set(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID, "4")
            .set(CaptureResult.CONTROL_ZOOM_RATIO, 3f)
            .set(CaptureResult.LENS_STATE, LENS_STATE_STATIONARY)
            .set(CaptureResult.CONTROL_AF_STATE, CONTROL_AF_STATE_PASSIVE_FOCUSED)
            .build();
    a.stats.onCaptureCompleted(a.session, a.previewRequest().build(), settled);
    assertTrue(a.waiting);
    assertFalse(a.passiveWait);
    a.closeDevice();
  }

  @Test
  public void focusRestoreAfterImageAndIgnoreOldScan() throws Exception {
    afSetup();
    a.focus(100, 140);
    int token = a.focusSerial;
    a.triggerFrame = 3;
    a.shoot();
    a.focusResult(token, 4, CONTROL_AF_STATE_FOCUSED_LOCKED, false);
    assertTrue(a.waiting);
    assertTrue(a.tapAf);
    a.restoreContinuousFocus();
    assertNull(a.point);
    assertNull(a.exposurePoint);
    assertFalse(a.tapAf);
    assertEquals(
        Integer.valueOf(CONTROL_AF_MODE_CONTINUOUS_PICTURE),
        a.previewRequest().get(CaptureRequest.CONTROL_AF_MODE));
    a.focusResult(token, 5, CONTROL_AF_STATE_NOT_FOCUSED_LOCKED, false);
    assertFalse(a.retried);
    assertEquals(
        1,
        new org.json.JSONObject(a.trace.snapshot())
            .getJSONArray("captureTiming")
            .getJSONObject(0)
            .getInt("tapId"));
    a.closeDevice();
  }

  @Implements(
      className = "android.hardware.camera2.impl.CameraCaptureSessionImpl",
      isInAndroidSdk = false)
  public static class RejectZsl extends ShadowCameraCaptureSessionImpl {
    int rejected, accepted;

    @Implementation
    @Override
    protected int capture(
        CaptureRequest r, CameraCaptureSession.CaptureCallback callback, Handler h)
        throws CameraAccessException {
      if (Boolean.TRUE.equals(r.get(CaptureRequest.CONTROL_ENABLE_ZSL))) {
        rejected++;
        throw new IllegalArgumentException("ZSL unsupported on this stream");
      }
      accepted++;
      return super.capture(r, callback, h);
    }
  }

  @Test
  @org.robolectric.annotation.Config(shadows = {RejectZsl.class})
  public void focusRejectZslFallbackSubmitsExactlyOnce() throws Exception {
    setupCamera();
    RejectZsl session = org.robolectric.shadow.api.Shadow.extract(a.session);
    ShadowLooper.idleMainLooper(650, java.util.concurrent.TimeUnit.MILLISECONDS);
    long now = SystemClock.elapsedRealtime();
    for (int i = 12; i >= 0; i--) a.sceneStable.observe(now - i * 50, true);
    assertTrue(a.allowZsl(now));
    a.shoot();
    assertTrue(a.waiting);
    assertTrue(a.zslDisabled);
    assertEquals(1, session.rejected);
    assertEquals(1, session.accepted);
    a.closeDevice();
  }

  @Test
  public void zoomExtensionStaysInHardwareBounds() throws Exception {
    afSetup();
    a.zoomRow.openDial();
    render("digital14");
    ZoomRail.Dial dial = a.zoomRow.dial;
    float x = dial.xFor(3);
    touch(dial, 0, x, a.dp(20));
    touch(dial, 1, x, a.dp(20));
    assertEquals(120f, a.zoomRow.target(), .001f);
    a.zoomRow.flush();
    assertEquals(20f, a.zoom, .001f);
    assertEquals(6f, a.cropFactor, .001f);
    assertEquals(120f, a.viewZoom(), .001f);
    assertEquals(20f, (float) a.previewRequest().get(CaptureRequest.CONTROL_ZOOM_RATIO), .001f);
    String summary = a.zoomFlow.summary();
    a.setZoom(60);
    assertEquals(summary, a.zoomFlow.summary());
    a.setZoom(999);
    assertEquals(120f, a.viewZoom(), .01f);
    a.physicalId = "4";
    a.focus(0, 0);
    assertNotNull(a.point);
    Rect box = a.point[0].getRect();
    assertEquals(1667, box.centerX(), 3);
    assertEquals(1750, box.centerY(), 3);
    a.setZoom(1);
    assertEquals(1f, a.cropFactor, 0);
    assertTrue(a.texture.getTransform(new Matrix()).isIdentity());
    a.setZoom(120);
    a.selectMode(MainActivity.VIDEO);
    assertEquals(1f, a.cropFactor, 0);
    assertEquals(20f, a.zoomMax(), 0);
    a.closeDevice();
  }

  @Test
  public void zoomExtensionClearsForFullSizeJpeg() throws Exception {
    afSetup();
    a.setZoom(120);
    assertEquals(6f, a.cropFactor, 0);
    a.highRes = true;
    a.configure();
    ShadowLooper.idleMainLooper();
    assertEquals(1f, a.cropFactor, 0);
    assertEquals(20f, a.viewZoom(), 0);
    assertTrue(a.texture.getTransform(new Matrix()).isIdentity());
    a.closeDevice();
  }

  @Test
  public void zoomExtensionLocksAtShutter() throws Exception {
    setupCamera();
    a.zoomRow.input(120);
    a.shoot();
    assertTrue(a.waiting);
    assertEquals(120f, a.request.zoom, .01f);
    assertEquals(6f, a.request.cropFactor, .001f);
    assertEquals(20f, a.request.cameraZoom, .001f);
    a.setZoom(3);
    assertEquals(120f, a.viewZoom(), .01f);
    a.closeDevice();
  }

  @Test
  public void zoomExtensionBoundsAndGuards() throws Exception {
    profile();
    Rect c = PhotoZoom.center(4096, 3072, 6);
    assertEquals(683, c.width());
    assertEquals(512, c.height());
    assertEquals(2048, c.exactCenterX(), .5);
    assertEquals(1536, c.exactCenterY(), .5);
    assertEquals(10f, PhotoZoom.limit(10, true), 0);
    assertEquals(20f, PhotoZoom.limit(20, false), 0);
    for (int mode :
        new int[] {
          MainActivity.NIGHT,
          MainActivity.GR,
          MainActivity.XPAN,
          MainActivity.PRO,
          MainActivity.PEOPLE,
          MainActivity.VIDEO
        }) {
      a.mode = mode;
      assertEquals(20f, a.zoomMax(), 0);
    }
    a.mode = MainActivity.PHOTO;
    a.highRes = true;
    assertEquals(20f, a.zoomMax(), 0);
    a.highRes = false;
    a.cc = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics cfront = org.robolectric.shadow.api.Shadow.extract(a.cc);
    cfront.set(LENS_FACING, LENS_FACING_FRONT);
    assertEquals(20f, a.zoomMax(), 0);
  }

  @Test
  public void timerCancelKeepsPreviousAndNeverFires() throws Exception {
    setupCamera();
    a.timerSeconds = 2;
    CameraRoll.Item prior = a.roll.latest();
    a.shoot();
    assertTrue(a.countingDown);
    assertNotSame(prior, a.roll.latest());
    a.shutter.performClick();
    assertFalse(a.countingDown);
    assertFalse(a.busy);
    assertSame(prior, a.roll.latest());
    a.shoot();
    a.onBackPressed();
    ShadowLooper.idleMainLooper(2600, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertFalse(a.waiting);
    assertFalse(a.busy);
    assertSame(prior, a.roll.latest());
    a.timerSeconds = 0;
    a.shoot();
    assertTrue(a.waiting);
    assertFalse(a.cancelTimer());
    a.closeDevice();
  }

  @Test
  public void focusVerticalEvGesture() throws Exception {
    afSetup();
    a.focus(220, 360);
    int token = a.focusSerial;
    touch(a.texture, 0, 220, 360);
    touch(a.texture, 2, 222, 360 - a.dp(56));
    touch(a.texture, 1, 222, 360 - a.dp(56));
    assertEquals(2, a.ev);
    assertEquals(token, a.focusSerial);
    assertEquals(MainActivity.PHOTO, a.mode);
    assertEquals(
        Integer.valueOf(2),
        a.previewRequest().get(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION));
    a.closeDevice();
  }

  @Test
  public void burstHoldStartsOnceAndRespectsBackpressure() throws Exception {
    afSetup();
    a.prefs.edit().putBoolean("holdBurst", true).apply();
    int ticket = a.captureIndex;
    touch(a.shutter, 0, 22, 22);
    ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket + 1, a.captureIndex);
    assertTrue(a.waiting);
    assertEquals(1, a.shutter.burst);
    ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket + 1, a.captureIndex);
    a.waiting = false;
    a.queuedJpeg();
    ShadowLooper.idleMainLooper(230, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket + 2, a.captureIndex);
    assertTrue(a.waiting);
    a.waiting = false;
    a.queuedJpeg();
    ShadowLooper.idleMainLooper(440, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(2, a.pendingJpegs);
    assertEquals(ticket + 2, a.captureIndex);
    touch(a.shutter, 1, 22, 22);
    assertEquals(0, a.shutter.burst);
    a.finishJpeg();
    ShadowLooper.idleMainLooper(480, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket + 2, a.captureIndex);
    a.finishJpeg();
    a.closeDevice();
  }

  @Test
  public void burstCancelAndTimerCannotLeakIntoEachOther() throws Exception {
    afSetup();
    a.prefs.edit().putBoolean("holdBurst", true).apply();
    int ticket = a.captureIndex;
    touch(a.shutter, 0, 25, 30);
    touch(a.shutter, MotionEvent.ACTION_CANCEL, 25, 30);
    ShadowLooper.idleMainLooper(410, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket, a.captureIndex);
    a.timerSeconds = 3;
    touch(a.shutter, 0, 25, 30);
    ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS);
    assertEquals(ticket, a.captureIndex);
    touch(a.shutter, 1, 25, 30);
    assertTrue(a.countingDown);
    assertTrue(a.cancelTimer());
    a.closeDevice();
  }

  @Test
  public void tapShotWaitsForAutofocusOnlyOnIntentionalTap() throws Exception {
    afSetup();
    a.prefs.edit().putBoolean("tapShot", true).apply();
    int ticket = a.captureIndex;
    touch(a.texture, 0, 85, 60);
    touch(a.texture, 2, 85, 150);
    touch(a.texture, 1, 85, 150);
    assertEquals(ticket, a.captureIndex);
    touch(a.texture, 0, 85, 60);
    touch(a.texture, 1, 85, 60);
    assertEquals(ticket + 1, a.captureIndex);
    assertTrue(a.tapAf);
    assertFalse(a.waiting);
    a.triggerFrame = 80;
    a.focusResult(a.focusSerial, 81, CONTROL_AF_STATE_FOCUSED_LOCKED, false);
    assertTrue(a.waiting);
    a.closeDevice();
  }

  @Test
  public void levelAndPhotoPreferences() throws Exception {
    afSetup();
    a.guide.level(359);
    assertEquals(-1, a.guide.tilt);
    a.guide.level(92);
    assertEquals(2, a.guide.tilt);
    a.guide.level(-1);
    assertEquals(Integer.MIN_VALUE, a.guide.tilt);
    CameraSheets menu = a.layout.sheets;
    menu.settings(1);
    assertTrue(hasLabel(menu.list, "Giữ nút để chụp liên tiếp"));
    assertTrue(hasLabel(menu.list, "Chạm để chụp"));
    assertTrue(hasLabel(menu.list, "Làm mượt khung ngắm"));
    assertTrue(hasLabel(menu.list, "Rung khi đổi ống kính"));
    menu.showTab(0);
    assertTrue(hasLabel(menu.list, "Ảnh selfie chụp qua gương"));
    menu.close();
    a.closeDevice();
  }

  @Test
  public void previewReleasesTransformForFocusAndDisabledAnimation() throws Exception {
    afSetup();
    a.setZoom(2);
    a.zoomPreview.result(100000000L, 2f);
    a.zoomPreview.texture(100000000L);
    a.setZoom(1);
    a.zoomPreview.result(133000000L, 1.5f);
    a.zoomPreview.texture(133000000L);
    assertEquals(1.065f, a.texture.getScaleX(), .0001);
    a.focus(100, 150);
    assertEquals(1f, a.texture.getScaleX(), 0f);
    a.prefs.edit().putBoolean("smoothPreview", false).apply();
    a.setZoom(2);
    a.zoomPreview.result(200000000L, 2f);
    a.zoomPreview.texture(200000000L);
    a.setZoom(1);
    a.zoomPreview.result(233000000L, 1.5f);
    a.zoomPreview.texture(233000000L);
    assertEquals(1f, a.texture.getScaleX(), 0);
    a.closeDevice();
  }

  @Test
  public void selfieSettingFrozenAtPressAndFrontOnly() {
    profile();
    a.prefs.edit().putBoolean("mirror", true).apply();
    assertFalse(new Shot.Request(a).mirror);
    a.cc = ShadowCameraCharacteristics.newCameraCharacteristics();
    ShadowCameraCharacteristics front = org.robolectric.shadow.api.Shadow.extract(a.cc);
    front.set(LENS_FACING, LENS_FACING_FRONT);
    Shot.Request saved = new Shot.Request(a);
    a.prefs.edit().putBoolean("mirror", false).apply();
    assertTrue(saved.mirror);
    assertFalse(new Shot.Request(a).mirror);
    for (int ori = 1; ori <= 8; ori++)
      assertEquals(ori, FilmPrint.reflected(FilmPrint.reflected(ori)));
  }

  @Test
  public void resetRequiresConfirmationAndAnEmptyQueue() {
    profile();
    a.prefs.edit().putBoolean("tapShot", true).apply();
    CameraSheets menu = a.layout.sheets;
    menu.settings(0);
    assertTrue(hasLabel(menu.list, "Giới thiệu về Camera"));
    assertTrue(hasLabel(menu.list, "Khôi phục mặc định"));
    menu.confirmReset();
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
    ShadowLooper.idleMainLooper();
    assertTrue(a.prefs.getBoolean("tapShot", false));
    a.pendingJpegs = 1;
    menu.confirmReset();
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
    ShadowLooper.idleMainLooper();
    assertTrue(a.prefs.getBoolean("tapShot", false));
    a.pendingJpegs = 0;
    menu.confirmReset();
    ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
    ShadowLooper.idleMainLooper();
    assertFalse(a.prefs.contains("tapShot"));
  }
}
