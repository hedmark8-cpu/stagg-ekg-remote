package app.stagg;

import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.UUID;

/**
 * Experimental zero-dependency BLE client for Fellow Stagg EKG Pro kettles
 * (validated against firmware 1.2.26 and 1.1.x specs from stagg-ekg-plus-ha).
 *
 * Uses exact GATT characteristics B1/B4/B5/B6/B7 under 2291c4bX-5d7f-4477-a88b-b266edb97142.
 * All writes—especially B6 power toggles—are single-shot and never retried automatically.
 */
public class KettleBle {
  public static final UUID SVC_UUID = UUID.fromString("2291c4b0-5d7f-4477-a88b-b266edb97142");
  public static final UUID B1_STATUS   = UUID.fromString("2291c4b1-5d7f-4477-a88b-b266edb97142");
  public static final UUID B4_CONTROL  = UUID.fromString("2291c4b4-5d7f-4477-a88b-b266edb97142");
  public static final UUID B5_SETTINGS = UUID.fromString("2291c4b5-5d7f-4477-a88b-b266edb97142");
  public static final UUID B6_COMMAND  = UUID.fromString("2291c4b6-5d7f-4477-a88b-b266edb97142");
  public static final UUID B7_VERSION  = UUID.fromString("2291c4b7-5d7f-4477-a88b-b266edb97142");
  private static final UUID CCCD       = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

  private static final int STATUS_INTERVAL_MS = 500;
  private static final long FRESH_MS = 5000L;
  private static final long SCAN_TIMEOUT_MS = 10000L;

  public interface Listener {
    void onStatus(double tempC, double targetC, String state, boolean lifted);
    void onSettings(double targetC, boolean celsius, int holdMinutes);
    void onSchedule(boolean enabled, int hour, int minute, double tempC);
    void onClockMode(int mode);
    void onState(String message);
  }

  private final Context ctx;
  private final Listener listener;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final SecureRandom rng = new SecureRandom();

  private BluetoothGatt gatt;
  private BluetoothGattCharacteristic cB1, cB4, cB5, cB6, cB7;
  private BluetoothLeScanner scanner;
  private ScanCallback scanCb;
  private int initStep;
  private boolean scanning;
  private final java.util.ArrayDeque<Runnable> writeQueue = new java.util.ArrayDeque<Runnable>();
  private boolean writeInFlight;
  private volatile boolean connected;
  private volatile boolean servicesReady;
  private volatile long lastFreshMs;
  private volatile int lastSeq = -1;
  private volatile int lastSettingsRev = -1;

  public volatile String firmware = "";
  public volatile String deviceName = "";
  public volatile String deviceAddress = "";
  public volatile String mode = "";
  public volatile double tempC = Double.NaN;
  public volatile double targetC = Double.NaN;
  public volatile boolean celsius = true;
  public volatile int holdMinutes = -1;
  public volatile int clockMode = -1;
  public volatile int lastStateCode = -1;

  public KettleBle(Context c, Listener l) {
    this.ctx = c.getApplicationContext();
    this.listener = l;
  }

  public boolean isConnected() { return connected && servicesReady; }
  public boolean isFresh() { return connected && (System.currentTimeMillis() - lastFreshMs) <= FRESH_MS; }

  public static String stateName(int code) {
    switch (code) {
      case 0: return "S_Off";
      case 1: return "S_StartupToTempr";
      case 5: return "S_Heat";
      case 7: return "S_Hold";
      case 8: return "S_NoWater";
      default: return "UNKNOWN_" + code;
    }
  }

  public static double decodeTemperature(int raw) {
    return (raw & 0x8000) != 0 ? (raw & 0x7fff) / 2.0 : (raw - 32) / 1.8;
  }

  public static byte[] targetPayloadC(double c) {
    double clamped = Math.max(40.0, Math.min(100.0, c));
    ByteBuffer bb = ByteBuffer.allocate(17).order(ByteOrder.LITTLE_ENDIAN);
    bb.putShort(0, (short) 2);
    bb.putShort(4, (short) (0x8000 | Math.round(clamped * 2.0)));
    return bb.array();
  }

  public static byte[] controlPacket(int type, int arg, int val) {
    ByteBuffer bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
    bb.putShort((short) type);
    bb.putShort((short) arg);
    bb.putInt(val);
    return bb.array();
  }

  private void report(String msg) {
    if (listener != null) listener.onState(msg);
  }

  public void scanAndConnect() {
    if (scanning || connected) return;
    BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
    if (bm == null) { report("Bluetooth unavailable"); return; }
    BluetoothAdapter ad = bm.getAdapter();
    if (ad == null || !ad.isEnabled()) { report("Bluetooth is off"); return; }
    scanner = ad.getBluetoothLeScanner();
    if (scanner == null) { report("BLE scanner unavailable"); return; }

    scanning = true;
    report("Scanning BLE for kettle\u2026");
    scanCb = new ScanCallback() {
      @Override public void onScanResult(int callbackType, ScanResult result) {
        if (!scanning || result == null || result.getDevice() == null) return;
        BluetoothDevice dev = result.getDevice();
        String name = "";
        try { name = dev.getName() != null ? dev.getName() : ""; } catch (SecurityException ignored) {}
        ScanRecord rec = result.getScanRecord();
        if (name.isEmpty() && rec != null && rec.getDeviceName() != null) name = rec.getDeviceName();
        boolean hasSvc = false;
        if (rec != null && rec.getServiceUuids() != null) {
          for (android.os.ParcelUuid pu : rec.getServiceUuids()) {
            if (pu != null && pu.getUuid() != null && pu.getUuid().toString().startsWith("2291c4b")) {
              hasSvc = true; break;
            }
          }
        }
        String lower = name.toLowerCase();
        if (hasSvc || lower.contains("stagg") || lower.contains("fellow") || lower.contains("ekg")) {
          stopScan();
          connect(dev, name);
        }
      }
      @Override public void onScanFailed(int errorCode) {
        stopScan();
        report("BLE scan failed (" + errorCode + ")");
      }
    };
    try {
      scanner.startScan(scanCb);
      main.postDelayed(stopScanTask, SCAN_TIMEOUT_MS);
    } catch (SecurityException se) {
      scanning = false;
      report("Bluetooth permission required");
    }
  }

  private final Runnable stopScanTask = new Runnable() {
    public void run() {
      if (scanning) {
        stopScan();
        if (!connected) report("No Stagg kettle found over BLE");
      }
    }
  };

  public void stopScan() {
    main.removeCallbacks(stopScanTask);
    if (!scanning) return;
    scanning = false;
    if (scanner != null && scanCb != null) {
      try { scanner.stopScan(scanCb); } catch (Exception ignored) {}
    }
    scanCb = null;
  }

  public void connect(BluetoothDevice dev, String name) {
    disconnect();
    deviceName = name == null ? "" : name;
    deviceAddress = dev.getAddress();
    lastSeq = -1; lastSettingsRev = -1; lastFreshMs = 0; initStep = 0;
    report("Connecting over BLE\u2026");
    try {
      if (Build.VERSION.SDK_INT >= 23) {
        gatt = dev.connectGatt(ctx, false, gattCb, BluetoothDevice.TRANSPORT_LE);
      } else {
        gatt = dev.connectGatt(ctx, false, gattCb);
      }
    } catch (SecurityException se) {
      report("Bluetooth permission required");
    }
  }

  public void disconnect() {
    stopScan();
    connected = false;
    servicesReady = false;
    lastFreshMs = 0;
    synchronized (writeQueue) { writeQueue.clear(); writeInFlight = false; }
    lastSeq = -1;
    cB1 = cB4 = cB5 = cB6 = cB7 = null;
    if (gatt != null) {
      try { gatt.disconnect(); } catch (Exception ignored) {}
      try { gatt.close(); } catch (Exception ignored) {}
      gatt = null;
    }
  }

  private void runInitStep() {
    if (gatt == null || !connected) return;
    try {
      switch (initStep++) {
        case 0:
          if (cB7 != null) gatt.readCharacteristic(cB7);
          else runInitStep();
          break;
        case 1:
          enableNotify(cB1);
          break;
        case 2:
          enableNotify(cB5);
          break;
        case 3:
          if (cB5 != null) gatt.readCharacteristic(cB5);
          else runInitStep();
          break;
        case 4:
          // Session reset ordinal on B4
          if (cB4 != null) writeChar(cB4, controlPacket(0, 0, rng.nextInt()));
          else runInitStep();
          break;
        case 5:
          // Request 500 ms B1 quick-status notification interval
          if (cB4 != null) writeChar(cB4, controlPacket(3, 1, STATUS_INTERVAL_MS));
          else runInitStep();
          break;
        default:
          servicesReady = true;
          report("BLE connected" + (firmware.isEmpty() ? "" : " (" + firmware + ")"));
          break;
      }
    } catch (SecurityException se) {
      report("Bluetooth permission required");
    }
  }

  private void enableNotify(BluetoothGattCharacteristic ch) {
    if (gatt == null || ch == null) { runInitStep(); return; }
    try {
      gatt.setCharacteristicNotification(ch, true);
      BluetoothGattDescriptor d = ch.getDescriptor(CCCD);
      if (d != null) {
        if (Build.VERSION.SDK_INT >= 33) {
          gatt.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        } else {
          d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
          gatt.writeDescriptor(d);
        }
      } else {
        runInitStep();
      }
    } catch (SecurityException se) {
      report("Bluetooth permission required");
    }
  }

  private void writeChar(final BluetoothGattCharacteristic ch, final byte[] value) {
    if (gatt == null || ch == null) return;
    final Runnable op = new Runnable() { public void run() {
      if (gatt == null || ch == null) { pumpWriteQueue(); return; }
      try {
        ch.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        boolean started;
        if (Build.VERSION.SDK_INT >= 33) {
          started = gatt.writeCharacteristic(ch, value, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothStatusCodes.SUCCESS;
        } else {
          ch.setValue(value);
          started = gatt.writeCharacteristic(ch);
        }
        if (!started) pumpWriteQueue();
      } catch (SecurityException se) {
        pumpWriteQueue();
      }
    }};
    synchronized (writeQueue) {
      if (!writeInFlight) {
        writeInFlight = true;
        op.run();
      } else {
        writeQueue.addLast(op);
      }
    }
  }

  private void pumpWriteQueue() {
    final Runnable next;
    synchronized (writeQueue) {
      next = writeQueue.pollFirst();
      if (next == null) { writeInFlight = false; return; }
      writeInFlight = true;
    }
    next.run();
  }

  /** Guarded single-shot B6 power command. Never retries automatically. */
  public boolean sendPower(boolean powerOn) {
    if (!isConnected() || cB6 == null || !isFresh()) return false;
    boolean is1226 = firmware.startsWith("1.2.26");
    boolean legacy = firmware.startsWith("1.1.") || firmware.startsWith("1.2.5");
    String cur = mode == null ? "" : mode.toUpperCase();
    if (powerOn && !cur.equals("S_OFF")) return false;
    if (!powerOn && !cur.equals("S_HEAT") && !cur.equals("S_HOLD")) return false;
    byte[] cmd;
    if (legacy) {
      cmd = (powerOn ? "ss S_StartupToTempr\n" : "ss S_Off\n").getBytes(StandardCharsets.US_ASCII);
    } else if (is1226) {
      cmd = "2\n".getBytes(StandardCharsets.US_ASCII);
    } else {
      return false;
    }
    try {
      writeChar(cB6, cmd);
      return true;
    } catch (SecurityException se) {
      return false;
    }
  }

  public boolean writeTarget(double c) {
    if (!isConnected() || cB5 == null) return false;
    if (!(firmware.startsWith("1.2.26") || firmware.startsWith("1.1.") || firmware.startsWith("1.2.5"))) return false;
    try {
      writeChar(cB5, targetPayloadC(c));
      return true;
    } catch (SecurityException se) {
      return false;
    }
  }

  public boolean supportsLegacyCli() {
    return firmware.startsWith("1.1.") || firmware.startsWith("1.2.5");
  }

  private boolean writeCli(String cmd) {
    if (!isConnected() || cB6 == null || !supportsLegacyCli()) return false;
    try {
      writeChar(cB6, (cmd + "\n").getBytes(StandardCharsets.US_ASCII));
      return true;
    } catch (SecurityException se) {
      return false;
    }
  }

  public boolean setClockMode(final int mode) {
    if (!isConnected() || mode < 0 || mode > 2) return false;
    if (supportsLegacyCli()) {
      boolean ok = writeCli("setsetting clockmode " + mode);
      if (ok) {
        main.postDelayed(new Runnable() { public void run() {
          if (isConnected()) writeCli("refresh 2");
        }}, 150);
      }
      if (ok) clockMode = mode;
      return ok;
    }
    if (firmware.startsWith("1.2.26") && cB5 != null) {
      ByteBuffer bb = ByteBuffer.allocate(17).order(ByteOrder.LITTLE_ENDIAN);
      bb.putShort(0, (short) 0x20);
      bb.put(12, (byte) mode);
      writeChar(cB5, bb.array());
      clockMode = mode;
      return true;
    }
    return false;
  }

  public boolean refreshDisplay(int currentMode) {
    if (!isConnected() || !supportsLegacyCli()) return false;
    final int orig = (currentMode == 1 || currentMode == 2) ? currentMode : 1;
    boolean ok = writeCli("setsetting clockmode 0");
    if (ok) {
      main.postDelayed(new Runnable() { public void run() {
        if (!isConnected()) return;
        writeCli("setsetting clockmode " + orig);
        main.postDelayed(new Runnable() { public void run() {
          if (isConnected()) writeCli("refresh 2");
        }}, 150);
      }}, 2000);
    }
    return ok;
  }

  public boolean setHold(int minutes) {
    if (!isConnected()) return false;
    if (supportsLegacyCli()) {
      return writeCli("setsetting hold " + minutes) && writeCli("refresh 2");
    }
    if (firmware.startsWith("1.2.26") && cB5 != null) {
      ByteBuffer bb = ByteBuffer.allocate(17).order(ByteOrder.LITTLE_ENDIAN);
      bb.putShort(0, (short) 0x40);
      bb.put(13, (byte) minutes);
      writeChar(cB5, bb.array());
      return true;
    }
    return false;
  }

  public boolean setSchedule(int h, int m, double c, boolean daily) {
    if (!isConnected() || !supportsLegacyCli()) return false;
    double exactC = Math.round(Math.max(40.0, Math.min(100.0, c)) * 2.0) / 2.0;
    int val = celsius ? (32768 + (int) Math.round(exactC * 2.0)) : (int) Math.round(exactC * 1.8 + 32.0);
    java.util.Calendar now = java.util.Calendar.getInstance();
    boolean ok = writeCli("setsetting Repeat_sched 0");
    ok = writeCli("setsetting schedon 0") && ok;
    ok = writeCli("setclock " + now.get(java.util.Calendar.HOUR_OF_DAY) + " " + now.get(java.util.Calendar.MINUTE) + " " + now.get(java.util.Calendar.SECOND)) && ok;
    ok = writeCli("setsetting schtime " + (h * 256 + m)) && ok;
    ok = writeCli("setsetting schtempr " + val) && ok;
    ok = writeCli("setsetting Repeat_sched " + (daily ? 1 : 0)) && ok;
    ok = writeCli("setsetting schedon " + (daily ? 2 : 1)) && ok;
    ok = writeCli("refresh 2") && ok;
    return ok;
  }

  public boolean cancelSchedule() {
    if (!isConnected() || !supportsLegacyCli()) return false;
    boolean ok = writeCli("setsetting Repeat_sched 0");
    ok = writeCli("setsetting schedon 0") && ok;
    ok = writeCli("refresh 2") && ok;
    return ok;
  }

  private void parseB1(byte[] raw) {
    if (raw == null || raw.length != 16) return;
    boolean allZero = true;
    for (byte b : raw) if (b != 0) { allZero = false; break; }
    if (allZero) return;

    int seq = (raw[4] & 0xff) | ((raw[5] & 0xff) << 8);
    if (lastSeq >= 0) {
      int diff = (seq - lastSeq) & 0xffff;
      if (diff == 0 || diff >= 0x8000) return; // ignore duplicate/out-of-order frames
    }
    lastSeq = seq;

    int stateCode = raw[6] & 0xff;
    lastStateCode = stateCode;
    String m = stateName(stateCode);
    int tempRaw = (raw[12] & 0xff) | ((raw[13] & 0xff) << 8);
    double t = tempRaw == 0 ? Double.NaN : (tempRaw / 10.0 - 50.0);
    if (!Double.isNaN(t) && (t < 0 || t > 120)) return;

    int targetRaw = (raw[14] & 0xff) | ((raw[7] & 8) != 0 ? 0x8000 : 0);
    double goal = decodeTemperature(targetRaw);
    if (goal < 40 || goal > 100) return;

    mode = m;
    tempC = t;
    targetC = goal;
    lastFreshMs = System.currentTimeMillis();

    int rev = raw[8] & 0xff;
    if (lastSettingsRev >= 0 && rev != lastSettingsRev && cB5 != null && gatt != null) {
      try { gatt.readCharacteristic(cB5); } catch (SecurityException ignored) {}
    }
    lastSettingsRev = rev;

    if (listener != null) listener.onStatus(t, goal, m, Double.isNaN(t));
  }

  private void parseB5(byte[] raw) {
    if (raw == null || raw.length != 17) return;
    ByteBuffer bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
    int mask = bb.getShort(0) & 0xffff;
    if ((mask & 0x100) == 0 || (mask & 2) == 0) return;
    int tRaw = bb.getShort(4) & 0xffff;
    double goal = decodeTemperature(tRaw);
    if (goal < 40 || goal > 100) return;
    boolean isC = (mask & 0x200) != 0;
    int h = -1;
    if ((mask & 0x40) != 0) {
      int hv = raw[13] & 0xff;
      if (hv == 0 || hv == 15 || hv == 30 || hv == 45 || hv == 60) h = hv;
    }
    targetC = goal;
    celsius = isC;
    if (h >= 0) holdMinutes = h;
    lastSettingsRev = raw[16] & 0xff;
    if ((mask & 0x20) != 0) {
      int cm = raw[12] & 0xff;
      if (cm >= 0 && cm <= 2) {
        clockMode = cm;
        if (listener != null) listener.onClockMode(cm);
      }
    }
    if (listener != null) listener.onSettings(goal, isC, holdMinutes);
    if ((mask & 4) != 0 && listener != null) {
      boolean enabled = (mask & 8) != 0;
      double sTemp = decodeTemperature(bb.getShort(6) & 0xffff);
      int sMin = raw[8] & 0xff;
      int sHour = raw[9] & 0xff;
      if (sHour >= 24 || sMin >= 60) { sHour = 0; sMin = 0; }
      if (sTemp < 40 || sTemp > 100) sTemp = Double.NaN;
      listener.onSchedule(enabled, sHour, sMin, sTemp);
    }
  }

  private final BluetoothGattCallback gattCb = new BluetoothGattCallback() {
    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
      if (newState == BluetoothProfile.STATE_CONNECTED) {
        connected = true;
        servicesReady = false;
        initStep = 0;
        try { g.discoverServices(); } catch (SecurityException se) { report("Bluetooth permission required"); }
      } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
        connected = false;
        servicesReady = false;
        lastFreshMs = 0;
        report("BLE disconnected");
      }
    }

    @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
      if (status != BluetoothGatt.GATT_SUCCESS) { report("BLE service discovery failed"); return; }
      for (BluetoothGattService svc : g.getServices()) {
        for (BluetoothGattCharacteristic ch : svc.getCharacteristics()) {
          UUID u = ch.getUuid();
          if (B1_STATUS.equals(u)) cB1 = ch;
          else if (B4_CONTROL.equals(u)) cB4 = ch;
          else if (B5_SETTINGS.equals(u)) cB5 = ch;
          else if (B6_COMMAND.equals(u)) cB6 = ch;
          else if (B7_VERSION.equals(u)) cB7 = ch;
        }
      }
      if (cB1 == null) { report("BLE kettle characteristics not found"); return; }
      runInitStep();
    }

    @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic ch, int status) {
      onCharRead(ch, ch.getValue(), status);
    }

    @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic ch, byte[] value, int status) {
      onCharRead(ch, value, status);
    }

    private void onCharRead(BluetoothGattCharacteristic ch, byte[] value, int status) {
      if (status == BluetoothGatt.GATT_SUCCESS && value != null) {
        UUID u = ch.getUuid();
        if (B7_VERSION.equals(u)) {
          int end = value.length;
          for (int i = 0; i < value.length; i++) if (value[i] == 0) { end = i; break; }
          firmware = new String(value, 0, end, StandardCharsets.US_ASCII).trim();
        } else if (B5_SETTINGS.equals(u)) {
          parseB5(value);
        }
      }
      if (!servicesReady) runInitStep();
    }

    @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
      if (!servicesReady) runInitStep();
    }

    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic ch, int status) {
      if (!servicesReady) {
        synchronized (writeQueue) { writeInFlight = false; }
        runInitStep();
      } else {
        pumpWriteQueue();
      }
    }

    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic ch) {
      onCharNotify(ch, ch.getValue());
    }

    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic ch, byte[] value) {
      onCharNotify(ch, value);
    }

    private void onCharNotify(BluetoothGattCharacteristic ch, byte[] value) {
      UUID u = ch.getUuid();
      if (B1_STATUS.equals(u)) parseB1(value);
      else if (B5_SETTINGS.equals(u)) parseB5(value);
    }
  };
}
