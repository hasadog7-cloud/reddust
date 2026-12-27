package altmenu;

/** Karakter basina internet, gecikme ve baglanti suresi. */
class Stats {
    private volatile long received, sent, since, lastPing;
    private volatile int ping = -1;

    void in(int n) { received += n; }
    void out(int n) { sent += n; }
    void joined() { if (since == 0) since = System.currentTimeMillis(); }
    boolean pingDue() {
        long now = System.currentTimeMillis();
        if (now - lastPing < 10000) return false;
        lastPing = now;
        return true;
    }
    void pong(long sentAt) { ping = (int) Math.max(0, System.currentTimeMillis() - sentAt); }
    String ping() { return ping < 0 ? "" : ping + "ms"; }
    String uptime() {
        if (since == 0) return "";
        long min = (System.currentTimeMillis() - since) / 60000;
        return min < 60 ? min + "dk" : min / 60 + "sa " + min % 60 + "dk";
    }
    String traffic() { return String.format("↓%.1f ↑%.1f MB", received / 1048576.0, sent / 1048576.0); }
}
