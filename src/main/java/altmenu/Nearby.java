package altmenu;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import static altmenu.Codec.*;

/** Guven modu icin yakindaki oyuncularin yeri. */
class Nearby {
    private static class Near {
        final UUID id; final int type; volatile double x, y, z;
        Near(UUID id, int type) { this.id = id; this.type = type; }
    }
    private final Map<Integer, Near> players = new ConcurrentHashMap<>();

    private static final Map<String, UUID> OFFLINE = new ConcurrentHashMap<>();

    private final boolean everything;
    Nearby() { this(false); }
    /** everything: oyuncular yerine butun varliklari izler (otomatik vurma icin). */
    Nearby(boolean everything) { this.everything = everything; }

    void clear() { players.clear(); }

    int type(int id) { Near n = players.get(id); return n == null ? -1 : n.type; }

    /** Goz hizasindan bakilan yondeki, verilen turden en yakin varlik; yoksa -1. */
    int target(int type, double x, double y, double z, float yaw, float pitch) {
        int best = -1;
        double nearest = Double.MAX_VALUE;
        for (var e : players.entrySet()) {
            Near n = e.getValue();
            double dx = n.x - x, dz = n.z - z, eye = y + 1.62;
            // hedefin govdesinde bakisin denk geldigi yukseklik: yakin ve kisa hedefler de tutulur
            double look = eye - Math.tan(Math.toRadians(pitch)) * Math.sqrt(dx * dx + dz * dz);
            double dy = Math.max(n.y + 0.2, Math.min(n.y + 1.6, look)) - eye, d = dx * dx + dy * dy + dz * dz;
            if (n.type == type && d < nearest && AutoClick.aimed(dx, dy, dz, yaw, pitch)) { nearest = d; best = e.getKey(); }
        }
        return best;
    }

    void packet(String type, DataInputStream p, int playerType) throws IOException {
        if (type.equals("remove_entities")) {
            for (int i = readVarInt(p); i > 0; i--) players.remove(readVarInt(p));
            return;
        }
        int id = readVarInt(p);
        if (type.equals("add_entity")) {
            UUID u = new UUID(p.readLong(), p.readLong());
            int kind = readVarInt(p);
            if (everything || kind == playerType) { Near n = new Near(u, kind); absolute(n, p); players.put(id, n); }
            return;
        }
        Near n = players.get(id);
        if (n == null) return;
        switch (type) {
            case "move_entity_pos", "move_entity_pos_rot" -> {
                // 26.3: ozellik sayisi (bit 0 yerde, kalani adim sayisi); adimlar birbirine eklenir
                int steps = readVarInt(p) >>> 1;
                if (steps < 0 || steps > 256) return;
                for (int i = 0; i < Math.max(1, steps); i++) {
                    if (steps > 0) readVarInt(p);
                    n.x += p.readShort() / 4096.0; n.y += p.readShort() / 4096.0; n.z += p.readShort() / 4096.0;
                }
            }
            case "entity_position_sync" -> {
                // 26.3: tur 0 tek konum, tur 1 adim listesi (sonuncusu guncel)
                int count = readVarInt(p) == 0 ? 0 : readVarInt(p);
                if (count < 0 || count > 256) return;
                for (int i = 0; i < Math.max(1, count); i++) {
                    absolute(n, p);
                    if (count > 0) readVarInt(p);
                }
            }
            default -> absolute(n, p);
        }
    }

    private static void absolute(Near n, DataInputStream p) throws IOException {
        n.x = p.readDouble(); n.y = p.readDouble(); n.z = p.readDouble();
    }

    boolean stranger(double x, double y, double z, java.util.function.Function<UUID, String> names) {
        for (Near n : players.values()) {
            double dx = n.x - x, dy = n.y - y, dz = n.z - z;
            if (n.id.version() != 2 && dx * dx + dy * dy + dz * dz <= Guard.RANGE * Guard.RANGE && !own(n.id) && !Allowed.has(n.id, names.apply(n.id))) return true;
        }
        return false;
    }

    private static boolean own(UUID id) {
        for (String n : AltMenu.names)
            if (id.equals(OFFLINE.computeIfAbsent(n, k -> UUID.nameUUIDFromBytes(("OfflinePlayer:" + k).getBytes(StandardCharsets.UTF_8))))) return true;
        for (Bot b : List.copyOf(Bot.ALL.values())) {
            byte[] ok = b.cache.loginOk;
            if (ok != null && ok.length >= 17) {
                ByteBuffer u = ByteBuffer.wrap(ok, 1, 16);
                if (id.equals(new UUID(u.getLong(), u.getLong()))) return true;
            }
        }
        return false;
    }
}
