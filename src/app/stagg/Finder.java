package app.stagg;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Zero-dependency local Wi-Fi scanner for Stagg EKG kettles (HTTP port 80 fingerprint). */
public class Finder {
  public static final String ERR_NO_WIFI = "NO_WIFI";

  public static class Found {
    public final String ip;
    public final String kind; // "Legacy" or "Pro"
    Found(String ip, String kind) { this.ip = ip; this.kind = kind; }
  }

  public interface Callback {
    void done(ArrayList<Found> found, String error);
  }

  public interface Progress {
    void onFound(Found f);
    void onPass(int pass);
  }

  public static class Handle {
    final AtomicBoolean cancelled = new AtomicBoolean(false);
    public void cancel() { cancelled.set(true); }
    public boolean isCancelled() { return cancelled.get(); }
  }

  static String localSubnetPrefix() {
    try {
      Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
      if (ifaces == null) return null;
      while (ifaces.hasMoreElements()) {
        NetworkInterface nif = ifaces.nextElement();
        if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) continue;
        String name = nif.getName().toLowerCase();
        // Skip cellular/VPN interfaces when looking for home Wi-Fi
        if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("p2p")) continue;
        Enumeration<InetAddress> addrs = nif.getInetAddresses();
        while (addrs.hasMoreElements()) {
          InetAddress a = addrs.nextElement();
          if (a instanceof Inet4Address && a.isSiteLocalAddress() && !a.isLoopbackAddress()) {
            String host = a.getHostAddress();
            int dot = host.lastIndexOf('.');
            if (dot > 0) return host;
          }
        }
      }
    } catch (Exception ignored) {}
    return null;
  }

  static String probeHost(String ip, int tcpTimeoutMs, int httpTimeoutMs, AtomicBoolean cancelled) {
    if (cancelled != null && cancelled.get()) return null;
    // Fast TCP port 80 check first
    Socket s = new Socket();
    try {
      s.connect(new InetSocketAddress(ip, 80), tcpTimeoutMs);
    } catch (IOException e) {
      return null;
    } finally {
      try { s.close(); } catch (IOException ignored) {}
    }
    if (cancelled != null && cancelled.get()) return null;

    // Legacy firmware (1.2.5CL) fingerprint
    String state = fetch(ip, "/cli?cmd=state", httpTimeoutMs);
    if (state != null && (state.contains("cmd len 5:") || (state.contains("tempr=") && state.contains("units=")))) {
      return "Legacy";
    }
    if (cancelled != null && cancelled.get()) return null;

    // Newer Pro firmware (1.2.26+) fingerprint
    String root = fetch(ip, "/", httpTimeoutMs);
    if (root != null && (root.contains("Current version:") || (root.contains("Stagg") || root.contains("Corvo")))) {
      return "Pro";
    }

    return null;
  }

  static String fetch(String ip, String path, int timeoutMs) {
    HttpURLConnection c = null;
    try {
      c = (HttpURLConnection) new URL("http://" + ip + path).openConnection();
      c.setConnectTimeout(timeoutMs);
      c.setReadTimeout(timeoutMs);
      c.setInstanceFollowRedirects(false);
      c.setRequestProperty("Connection", "close");
      if (c.getResponseCode() != 200) return null;
      InputStream in = c.getInputStream();
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      byte[] buf = new byte[512];
      int n, total = 0;
      while ((n = in.read(buf)) > 0 && total < 4096) {
        o.write(buf, 0, n);
        total += n;
      }
      return new String(o.toByteArray(), "UTF-8");
    } catch (Exception e) {
      return null;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  static void sweepSubnet(
      final String prefix,
      final String self,
      final int tcpTimeoutMs,
      final int httpTimeoutMs,
      final int maxSeconds,
      final Set<String> seen,
      final List<Found> results,
      final Progress progress,
      final AtomicBoolean cancelled) {
    final ExecutorService pool = Executors.newFixedThreadPool(64);
    final CountDownLatch latch = new CountDownLatch(254);
    for (int i = 1; i <= 254; i++) {
      final String ip = prefix + i;
      pool.execute(new Runnable() { public void run() {
        try {
          if (!cancelled.get() && !ip.equals(self) && !seen.contains(ip)) {
            String kind = probeHost(ip, tcpTimeoutMs, httpTimeoutMs, cancelled);
            if (kind != null && !cancelled.get() && seen.add(ip)) {
              Found f = new Found(ip, kind);
              results.add(f);
              if (progress != null) progress.onFound(f);
            }
          }
        } finally {
          latch.countDown();
        }
      }});
    }
    try { latch.await(maxSeconds, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
    pool.shutdownNow();
  }

  public static Handle scan(final Callback cb) {
    return scan(null, null, cb);
  }

  public static Handle scan(final String preferredIp, final Progress progress, final Callback cb) {
    final Handle handle = new Handle();
    new Thread(new Runnable() { public void run() {
      final String self = localSubnetPrefix();
      if (self == null) {
        if (!handle.isCancelled()) cb.done(new ArrayList<Found>(), ERR_NO_WIFI);
        return;
      }
      final String prefix = self.substring(0, self.lastIndexOf('.') + 1);
      final List<Found> results = Collections.synchronizedList(new ArrayList<Found>());
      final Set<String> seen = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

      // Fast-path: check last-known IP first before sweeping the subnet
      if (preferredIp != null && preferredIp.matches("\\d+\\.\\d+\\.\\d+\\.\\d+") && !preferredIp.equals(self)) {
        String kind = probeHost(preferredIp, 550, 1200, handle.cancelled);
        if (kind != null && !handle.isCancelled() && seen.add(preferredIp)) {
          Found f = new Found(preferredIp, kind);
          results.add(f);
          if (progress != null) progress.onFound(f);
        }
      }

      // Pass 1: fast sweep (also warms ARP and wakes sleeping ESP32 kettles)
      if (!handle.isCancelled()) {
        if (progress != null) progress.onPass(1);
        sweepSubnet(prefix, self, 380, 1200, 6, seen, results, progress, handle.cancelled);
      }

      // Pass 2: automatic retry with wider timeout if Pass 1 found nothing
      if (results.isEmpty() && !handle.isCancelled()) {
        if (progress != null) progress.onPass(2);
        try { Thread.sleep(250); } catch (InterruptedException ignored) {}
        if (!handle.isCancelled()) {
          sweepSubnet(prefix, self, 750, 1400, 9, seen, results, progress, handle.cancelled);
        }
      }

      if (handle.isCancelled()) return;

      ArrayList<Found> sorted = new ArrayList<Found>(results);
      Collections.sort(sorted, new Comparator<Found>() {
        public int compare(Found a, Found b) {
          int ai = Integer.parseInt(a.ip.substring(a.ip.lastIndexOf('.') + 1));
          int bi = Integer.parseInt(b.ip.substring(b.ip.lastIndexOf('.') + 1));
          return ai - bi;
        }
      });
      cb.done(sorted, null);
    }}, "stagg-finder").start();
    return handle;
  }
}
