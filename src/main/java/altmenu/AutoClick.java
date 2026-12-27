package altmenu;

import java.io.*;
import java.util.*;
import java.util.function.IntUnaryOperator;

/** Otomatik tik: ne yapilacagi (sol/sag) ve ne siklikla (basili tut / aralik) secilir. */
final class AutoClick {
    static final String[] NAMES = {"kapalı", "SOL TIK", "SAĞ TIK"};
    static final int OFF = 0, LEFT = 1, RIGHT = 2;
    private static final long[] INTERVALS = {0, 500, 1000, 2000, 5000}; // 0: basili tut

    /** Paket numaralari; -1: bu surumde yok. */
    record Ids(int action, int use, int attack, int swing) {}

    private int mode, step;
    // karakterden ayrilirken nisangahta ne vardi
    private boolean block, digging;
    private long pos, duration, next, finishAt;
    private int face, targetType = -1;
    private float aimYaw, aimPitch;
    // oyundaki hesap: basili tutma basladi mi, sureli modda kazilan blok
    private boolean holding, mining;
    private long minePos;

    /** Oyundaki hesap icin bu tikte tuslarin durumu. tap: bir kez bas; hold: basili tut. */
    record Press(boolean holdAttack, boolean tapAttack, boolean holdUse, boolean tapUse) {
        static final Press NONE = new Press(false, false, false, false);
    }

    /** block/pos: nisangahta blok var mi ve yeri; entity: nisangahta varlik var mi. */
    synchronized Press hand(long now, boolean block, long pos, boolean entity) {
        long every = INTERVALS[step];
        if (mode == OFF) return Press.NONE;
        if (mode == RIGHT) {
            if (every == 0) return new Press(false, false, true, false);
            if (now < next) return Press.NONE;
            next = now + every;
            return new Press(false, false, false, true);
        }
        if (every == 0) {
            // blok kazmayi oyun surdurur; varliga silah dolum suresiyle tekrar vurulur
            boolean tap = !holding || (entity && now >= next);
            holding = true;
            if (tap) next = now + 1000;
            return new Press(true, tap, false, false);
        }
        if (mining) {
            if (block && pos == minePos) return new Press(true, false, false, false);
            mining = false;
            next = now + every;
            return Press.NONE;
        }
        if (now < next) return Press.NONE;
        if (block) { mining = true; minePos = pos; }
        else next = now + every;
        return new Press(block, true, false, false);
    }

    synchronized int mode() { return mode; }
    synchronized String interval() {
        long ms = INTERVALS[step];
        return ms == 0 ? "Basılı tut" : ms < 1000 ? "0.5 sn" : ms / 1000 + " sn";
    }
    synchronized void nextMode() { mode = (mode + 1) % NAMES.length; pause(); }
    synchronized void nextInterval() { step = (step + 1) % INTERVALS.length; pause(); }

    synchronized void pause() { digging = holding = mining = false; next = 0; }
    /** Dunya degisti: eski nisan gecersiz. */
    synchronized void reset() { mode = OFF; block = false; targetType = -1; pause(); }

    /** ticks: kirma suresi (0: tek vurusta). */
    synchronized void aimBlock(long pos, int face, int ticks, float yaw, float pitch) {
        block = true; targetType = -1; this.pos = pos; this.face = face;
        duration = ticks <= 0 ? 0 : ticks * 50L + 100;
        aimYaw = yaw; aimPitch = pitch;
    }

    synchronized void aimEntity(int type, float yaw, float pitch) {
        block = false; targetType = type; aimYaw = yaw; aimPitch = pitch;
    }

    /** Bosluga bakiliyor: bakis degistiyse hedefi birak; degismediyse blok az once kirilmistir. */
    synchronized void aimNothing(float yaw, float pitch) {
        if (Math.abs(yaw - aimYaw) > 1 || Math.abs(pitch - aimPitch) > 1) { block = false; targetType = -1; }
    }

    /** Sirasi gelen paketler. target: verilen turde, bakilan yonde ve menzildeki varlik ya da -1. */
    synchronized List<byte[]> tick(long now, Ids ids, float yaw, float pitch, IntUnaryOperator target) throws IOException {
        List<byte[]> out = new ArrayList<>();
        long every = INTERVALS[step];
        if (digging) {
            if (now < finishAt) return out;
            digging = false;
            next = now + (every == 0 ? 250 : every);
            add(out, ids.action(), d -> dig(d, 2));
        } else if (mode == OFF || now < next) return out;
        else if (mode == RIGHT) {
            next = now + (every == 0 ? 250 : every);
            add(out, ids.use(), d -> { Codec.varInt(d, 0); Codec.varInt(d, 0); d.writeFloat(yaw); d.writeFloat(pitch); });
            return out;
        } else if (block) {
            next = now + (every == 0 ? 250 : every);
            add(out, ids.action(), d -> dig(d, 0));
            if (duration > 0) { digging = true; finishAt = now + duration; }
        } else if (targetType >= 0) {
            int entity = target.applyAsInt(targetType);
            if (entity < 0) return out;
            next = now + (every == 0 ? 1000 : every); // basili: silah dolum suresi
            add(out, ids.attack(), d -> Codec.varInt(d, entity));
        } else return out;
        add(out, ids.swing(), d -> Codec.varInt(d, 0));
        return out;
    }

    private void dig(DataOutputStream d, int action) throws IOException {
        Codec.varInt(d, action); d.writeLong(pos); d.writeByte(face); Codec.varInt(d, 0);
    }

    private interface Body { void write(DataOutputStream d) throws IOException; }

    private static void add(List<byte[]> out, int id, Body body) throws IOException {
        if (id < 0) return;
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(raw);
        Codec.varInt(d, id);
        body.write(d);
        out.add(raw.toByteArray());
    }

    /** Hedef menzilde (3.5 blok) ve bakis yonunun 30 derece icinde mi. */
    static boolean aimed(double dx, double dy, double dz, float yaw, float pitch) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len > 3.5 || len < 0.01) return false;
        double a = Math.toRadians(yaw), b = Math.toRadians(pitch);
        double dot = -Math.sin(a) * Math.cos(b) * dx - Math.sin(b) * dy + Math.cos(a) * Math.cos(b) * dz;
        return dot / len >= Math.cos(Math.toRadians(30));
    }
}
