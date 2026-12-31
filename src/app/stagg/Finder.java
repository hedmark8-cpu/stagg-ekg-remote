package app.stagg;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Zero-dependency local Wi-Fi scanner for Stagg EKG kettles (HTTP port 80 fingerprint). */
public class Finder {
  public static class Found {
    public final String ip;
    public final String kind; // "Legacy" or "Pro"
    Found(String ip, String kind) { this.ip = ip; this.kind = kind; }
  }

  public interface Callback {
    void done(ArrayList<Found> found, String error);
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

  static String probeHost(String ip) {
    // Fast TCP port 80 check first
    Socket s = new Socket();
    try {
      s.connect(new InetSocketAddress(ip, 80), 260);
    } catch (IOException e) {
      return null;
    } finally {
      try { s.close(); } catch (IOException ignored) {}
    }

    // Legacy firmware (1.2.5CL) fingerprint
    String state = fetch(ip, "/cli?cmd=state", 900);
    if (state != null && (state.contains("cmd len 5:") || (state.contains("tempr=") && state.contains("units=")))) {
      return "Legacy";
    }

    // Newer Pro firmware (1.2.26+) fingerprint
    String root = fetch(ip, "/", 900);
    if (root != null && (root.contains("Current version:") || root.contains("Stagg"))) {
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

  public static void scan(final Callback cb) {
    new Thread(new Runnable() { public void run() {
      final String self = localSubnetPrefix();
      if (self == null) {
        cb.done(new ArrayList<Found>(), "Connect to Wi-Fi first");
        return;
      }
      final String prefix = self.substring(0, self.lastIndexOf('.') + 1);
      final List<Found> results = Collections.synchronizedList(new ArrayList<Found>());
      final ExecutorService pool = Executors.newFixedThreadPool(32);
      final CountDownLatch latch = new CountDownLatch(254);

      for (int i = 1; i <= 254; i++) {
        final String ip = prefix + i;
        pool.execute(new Runnable() { public void run() {
          try {
            if (!ip.equals(self)) {
              String kind = probeHost(ip);
              if (kind != null) results.add(new Found(ip, kind));
            }
          } finally {
            latch.countDown();
          }
        }});
      }

      try { latch.await(8, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
      pool.shutdownNow();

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
  }
}
