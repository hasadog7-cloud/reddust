package altmenu;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Arka plandaki karakterin dunyasi: paketler oyuna yuklenmeden ham (chunklar sikistirilmis) saklanir. */
class Cache {
    static class Chunk { byte[] data; final LinkedHashMap<String, byte[]> updates = new LinkedHashMap<>(); }
    final List<byte[]> config = new ArrayList<>();
    volatile byte[] loginOk;
    byte[] join, respawn;
    final LinkedHashMap<String, byte[]> misc = new LinkedHashMap<>();
    final Map<Long, Chunk> chunks = new LinkedHashMap<>(128, 0.75f, true);
    final Map<Integer, LinkedHashMap<String, byte[]>> entities = new LinkedHashMap<>();
    /** Oyuncu listesinden silinenler: silme paketi varliklardan SONRA gonderilir, yoksa NPC'ler olusmaz. */
    final Set<UUID> hidden = new LinkedHashSet<>();
    final Map<UUID, String> playerNames = new HashMap<>();
    private static final int INFO_LIMIT = 500, DATA_LIMIT = 100;
    /** Per-bot cache guardrails; limits are deliberately conservative defaults. */
    static final int MAX_CHUNKS = 512;
    static final long MAX_CACHE_BYTES = 128L << 20;
    private static final int MAX_CONFIG_PACKETS = 256;
    private static final int MAX_ENTITIES = 2048;
    private long seq;
    /** Son olcumdeki boyut ve o zamandan beri eklenen veri: her pakette bastan toplamamak icin. */
    private long measured, grown;
    private long[] counted;
    private long countedAt;
    /** Gizli liste bu boyutu gecince temizlik yapilir. */
    private int sweepAt = 64;
    /** Dunya/sunucu her degistiginde artar. */
    int epoch;
    /** Arkaya alindiktan sonra gelen envanter paketleri (yuva basina sonuncusu). */
    final LinkedHashMap<String, byte[]> changed = new LinkedHashMap<>();
    /** Sunucunun istedigi kaynak paketleri (paket numarasi haric govde). Gecislerde oyuna tekrar gonderilir. */
    final Map<UUID, byte[]> packs = new LinkedHashMap<>();
    /** Oyunun block_update paket numarasi (Bot ayarlar). */
    static int blockUpdateId = -1;

    private static final Set<String> SINGLE = Set.of("set_health", "set_experience", "player_abilities", "set_held_slot",
        "set_time", "set_default_spawn_position", "set_chunk_cache_center", "set_chunk_cache_radius",
        "set_simulation_distance", "change_difficulty", "commands", "update_recipes", "tab_list", "initialize_border",
        "ticking_state", "server_data", "set_cursor_item");
    private static final Set<String> LOG = Set.of("player_info_update", "set_objective",
        "set_display_objective", "reset_score", "set_player_team", "boss_event", "update_advancements",
        "recipe_book_add", "recipe_book_settings");
    private static final Set<String> ENTITY = Set.of("set_entity_data", "set_equipment", "update_attributes",
        "rotate_head", "set_entity_motion", "set_passengers");

    /** Panel icin: {chunk sayisi, varlik sayisi, saklanan veri (bayt)}. Cagiran cache'i kilitler. */
    long[] stats() {
        long now = System.currentTimeMillis();
        if (counted != null && now - countedAt < 1000) return counted;
        countedAt = now;
        long bytes = size(config) + size(misc.values()) + size(changed.values()) + size(packs.values());
        for (Chunk c : chunks.values()) bytes += c.data.length + size(c.updates.values());
        for (var e : entities.values()) bytes += size(e.values());
        return counted = new long[]{chunks.size(), entities.size(), bytes};
    }
    private static long size(Collection<byte[]> list) {
        long n = 0;
        for (byte[] b : list) n += b.length;
        return n;
    }

    static void put(Map<String, byte[]> m, String key, byte[] v) { m.remove(key); m.put(key, v); }
    private static long key(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }

    private void block(int cx, int cz, String k, byte[] raw) {
        Chunk c = chunks.get(key(cx, cz));
        if (c != null) put(c.updates, k, raw);
    }

    void record(String type, byte[] raw) throws IOException {
        DataInputStream p = new DataInputStream(new ByteArrayInputStream(raw));
        Codec.readVarInt(p);
        if (SINGLE.contains(type)) put(misc, type, raw);
        else if (LOG.contains(type)) log(type, p, raw);
        else if (ENTITY.contains(type)) {
            // bas donusu, hiz, binici: sadece sonuncusu yeter
            boolean latest = type.equals("rotate_head") || type.equals("set_entity_motion") || type.equals("set_passengers");
            var e = entity(Codec.readVarInt(p));
            put(e, latest ? type : type + Arrays.hashCode(raw), raw);
            if (!latest) trim(e, type, DATA_LIMIT, 1);
        }
        else switch (type) {
            case "login" -> { changed.clear(); epoch++; join = raw; respawn = null; misc.clear(); hidden.clear(); chunks.clear(); entities.clear(); sweepAt = 64; counted = null; }
            case "respawn" -> { respawn = raw; chunks.clear(); entities.clear(); }
            case "game_event" -> put(misc, "event" + p.readByte(), raw);
            case "set_score" -> {
                String owner = Codec.string(p);
                put(misc, "score/" + Codec.string(p) + "/" + owner, raw);
            }
            case "level_chunk_with_light" -> {
                Chunk c = new Chunk();
                c.data = deflate(raw);
                chunks.put(key(p.readInt(), p.readInt()), c);
            }
            case "forget_level_chunk" -> { long v = p.readLong(); chunks.remove(key((int) v, (int) (v >>> 32))); }
            case "block_update", "block_entity_data" -> {
                long v = p.readLong();
                block((int) (v >> 38) >> 4, (int) (v << 26 >> 38) >> 4, type + v, raw);
            }
            case "section_blocks_update" -> {
                long v = p.readLong();
                if (!split(v, p)) block((int) (v >> 42), (int) (v << 22 >> 42), "s" + v + ":" + Arrays.hashCode(raw), raw);
            }
            case "light_update" -> block(Codec.readVarInt(p), Codec.readVarInt(p), "light", raw);
            case "add_entity" -> {
                int id = Codec.readVarInt(p);
                entities.remove(id);
                entity(id).put("add", raw);
            }
            case "remove_entities" -> { for (int i = Codec.readVarInt(p); i > 0; i--) entities.remove(Codec.readVarInt(p)); }
            case "entity_position_sync", "teleport_entity" -> {
                var e = entity(Codec.readVarInt(p));
                e.keySet().removeIf(k -> k.startsWith("move") || k.equals("tp"));
                e.put("tp", raw);
            }
            case "move_entity_pos", "move_entity_pos_rot" -> {
                var e = entity(Codec.readVarInt(p));
                e.put("move#" + seq++, raw);
                // tam konum hic gelmezse sinirsiz birikmesin
                if (e.size() > 420) trim(e, "move#", 400, 0);
            }
            case "move_entity_rot" -> put(entity(Codec.readVarInt(p)), "move_rot", raw);
            case "player_info_remove" -> {
                for (int i = Codec.readVarInt(p); i > 0; i--) hidden.add(new UUID(p.readLong(), p.readLong()));
                if (hidden.size() > sweepAt) { sweep(); sweepAt = hidden.size() + 64; }
            }
            case "update_mob_effect" -> put(entity(Codec.readVarInt(p)), "effect" + Codec.readVarInt(p), raw);
            case "remove_mob_effect" -> entity(Codec.readVarInt(p)).remove("effect" + Codec.readVarInt(p));
            case "container_set_content" -> {
                if (Codec.readVarInt(p) == 0) { misc.keySet().removeIf(k -> k.startsWith("slot")); put(misc, "content", raw); changed.clear(); put(changed, "content", raw); }
            }
            case "container_set_slot" -> {
                if (Codec.readVarInt(p) == 0) { Codec.readVarInt(p); String k = "slot" + p.readShort(); put(misc, k, raw); put(changed, k, raw); }
            }
            case "map_item_data" -> {
                int map = Codec.readVarInt(p);
                put(misc, "map/" + map + "/" + Arrays.hashCode(raw), raw);
                trim(misc, "map/" + map + "/", 32, 1);
                trim(misc, "map/", 200, 0);
            }
            case "set_player_inventory" -> {
                String k = "slot_p" + Codec.readVarInt(p);
                put(misc, k, raw); put(changed, k, raw);
            }
            default -> {}
        }
        // toplu blok paketi tek tek kayda bolununce buyur
        grown += type.equals("section_blocks_update") ? raw.length * 8L : raw.length;
        enforceLimits();
    }

    /** Bound all long-lived packet collections. Called while the owning cache monitor is held. */
    void addConfig(byte[] raw) {
        config.add(raw);
        grown += raw.length;
        enforceLimits();
    }

    void putPack(UUID id, byte[] body) {
        packs.remove(id);
        packs.put(id, body);
        grown += body.length;
        while (packs.size() > 8 || size(packs.values()) > (16L << 20)) {
            var it = packs.entrySet().iterator();
            if (!it.hasNext()) break;
            it.next(); it.remove();
        }
        enforceLimits();
    }

    private void enforceLimits() {
        while (chunks.size() > MAX_CHUNKS) {
            var it = chunks.entrySet().iterator();
            if (!it.hasNext()) break;
            it.next(); it.remove();
        }
        while (entities.size() > MAX_ENTITIES) {
            var it = entities.entrySet().iterator();
            if (!it.hasNext()) break;
            it.next(); it.remove();
        }
        while (config.size() > MAX_CONFIG_PACKETS) config.remove(0);
        // Ust sinir asilmis olamazsa toplam hesaplanmaz.
        if (measured + grown <= MAX_CACHE_BYTES) return;
        measured = estimatedBytes();
        grown = 0;
        if (measured <= MAX_CACHE_BYTES) return;
        // Pay birakarak bosalt; once en eski chunk'lar atilir.
        long target = MAX_CACHE_BYTES / 10 * 9;
        for (var it = chunks.values().iterator(); measured > target && it.hasNext(); ) {
            Chunk c = it.next();
            measured -= c.data.length + size(c.updates.values());
            it.remove();
        }
        for (var it = misc.values().iterator(); measured > target && it.hasNext(); ) {
            measured -= it.next().length;
            it.remove();
        }
        for (var it = entities.values().iterator(); measured > target && it.hasNext(); ) {
            measured -= size(it.next().values());
            it.remove();
        }
        while (measured > target && !config.isEmpty()) measured -= config.remove(0).length;
        counted = null;
    }

    private long estimatedBytes() {
        long bytes = size(config) + size(misc.values()) + size(changed.values()) + size(packs.values());
        for (Chunk c : chunks.values()) bytes += c.data.length + size(c.updates.values());
        for (var e : entities.values()) bytes += size(e.values());
        return bytes;
    }

    /** Skor tablosu, takim, oyuncu listesi: eskiyen kayit silinir, ayni turden guncelleme ustune yazilir. */
    private void log(String type, DataInputStream p, byte[] raw) throws IOException {
        String hashed = type + Arrays.hashCode(raw);
        switch (type) {
            case "set_player_team", "set_objective" -> {
                String name = Codec.string(p), prefix = type + "/" + name + "/";
                int mode = p.readByte();
                if (mode == 0 || mode == 1) misc.keySet().removeIf(k -> k.startsWith(prefix));
                if (mode == 1) {
                    if (type.equals("set_objective")) misc.keySet().removeIf(k -> k.startsWith("score/" + name + "/"));
                    return;
                }
                put(misc, prefix + (mode == 2 ? "update" : mode == 0 ? "create" : hashed), raw);
            }
            case "boss_event" -> {
                String prefix = "boss/" + p.readLong() + p.readLong() + "/";
                int action = Codec.readVarInt(p);
                if (action == 0 || action == 1) misc.keySet().removeIf(k -> k.startsWith(prefix));
                if (action != 1) put(misc, prefix + action, raw);
            }
            case "reset_score" -> {
                String owner = Codec.string(p);
                String objective = p.readBoolean() ? Codec.string(p) : null;
                misc.keySet().removeIf(k -> k.startsWith("score/") && k.endsWith("/" + owner)
                    && (objective == null || k.equals("score/" + objective + "/" + owner)));
            }
            case "set_display_objective" -> put(misc, "display/" + Codec.readVarInt(p), raw);
            case "player_info_update" -> {
                int actions = p.readUnsignedByte();
                // yeniden eklenen oyuncu artik gizli degil
                if ((actions & 1) != 0) hidden.removeIf(u -> contains(raw, u));
                int count = Codec.readVarInt(p);
                if ((actions & 1) != 0 && count == 1) {
                    try {
                        DataInputStream np = new DataInputStream(new ByteArrayInputStream(raw));
                        Codec.readVarInt(np);
                        np.readUnsignedByte();
                        Codec.readVarInt(np);
                        UUID u = new UUID(np.readLong(), np.readLong());
                        String nm = Codec.string(np);
                        if (!nm.isEmpty() && nm.length() <= 16) playerNames.put(u, nm);
                    } catch (IOException ignored) {}
                }
                // oyuncu ekleme (bit 0) saklanir; tekil guncellemede sonuncusu yeter
                if ((actions & 1) == 0 && count > 0 && (count == 1 || actions == 16))
                    put(misc, "info/" + actions + "/" + count + "/" + p.readLong() + p.readLong(), raw);
                else if ((actions & 1) != 0) put(misc, hashed, raw);
                else { put(misc, "infoN/" + hashed, raw); trim(misc, "infoN/", INFO_LIMIT, 0); }
            }
            default -> put(misc, hashed, raw);
        }
    }

    /**
     * Toplu blok degisimini tek tek block_update kaydina cevirir: her blok icin yalnizca son durum kalir,
     * boylece gunlerce calisan farm / redstone bellekte birikmez. Paket beklenen gibi degilse false.
     */
    private boolean split(long section, DataInputStream p) throws IOException {
        if (blockUpdateId < 0) return false;
        int count = Codec.readVarInt(p);
        if (count < 0 || count > 4096) return false;
        long[] changes = new long[count];
        for (int i = 0; i < count; i++) {
            long v = 0;
            for (int shift = 0; ; shift += 7) {
                if (shift > 63) return false;
                int b = p.readUnsignedByte();
                v |= (long) (b & 0x7F) << shift;
                if (b < 128) break;
            }
            changes[i] = v;
        }
        if (p.available() != 0) return false;
        int sx = (int) (section >> 42), sy = (int) (section << 44 >> 44), sz = (int) (section << 22 >> 42);
        for (long e : changes) {
            int x = (sx << 4) + (int) (e >> 8 & 15), y = (sy << 4) + (int) (e & 15), z = (sz << 4) + (int) (e >> 4 & 15);
            long pos = (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(raw);
            Codec.varInt(d, blockUpdateId);
            d.writeLong(pos);
            Codec.varInt(d, (int) (e >>> 12));
            block(sx, sz, "block_update" + pos, raw.toByteArray());
        }
        return true;
    }

    /** Listeden silinmis ve dunyada varligi kalmamis oyuncularin eski kayitlarini atar. */
    void sweep() {
        for (var it = hidden.iterator(); it.hasNext(); ) {
            UUID u = it.next();
            if (entities.values().stream().anyMatch(e -> e.containsKey("add") && contains(e.get("add"), u))) continue;
            misc.entrySet().removeIf(m -> single(m.getKey(), m.getValue()) && contains(m.getValue(), u));
            it.remove();
        }
    }

    /** Tek oyunculuk liste paketi mi? */
    static boolean single(String key, byte[] raw) {
        if ((!key.startsWith("player_info_update") && !key.startsWith("info")) || raw.length < 4) return false;
        try {
            DataInputStream p = new DataInputStream(new ByteArrayInputStream(raw));
            Codec.readVarInt(p); // packet id (1+ bayt)
            p.readUnsignedByte(); // actions bitmask
            return Codec.readVarInt(p) == 1;
        } catch (IOException e) {
            return false;
        }
    }

    /** Ayni onekli kayitlar siniri asarsa en eskiler silinir (ilk "keep" tanesi korunur). */
    private static void trim(Map<String, byte[]> m, String prefix, int limit, int keep) {
        int n = 0;
        for (String k : m.keySet()) if (k.startsWith(prefix)) n++;
        int skip = keep;
        for (var it = m.keySet().iterator(); n > limit && it.hasNext(); )
            if (it.next().startsWith(prefix) && skip-- <= 0) { it.remove(); n--; }
    }

    private static boolean contains(byte[] data, UUID u) {
        byte[] id = java.nio.ByteBuffer.allocate(16).putLong(u.getMostSignificantBits()).putLong(u.getLeastSignificantBits()).array();
        for (int i = 0; i + 16 <= data.length; i++)
            if (Arrays.equals(data, i, i + 16, id, 0, 16)) return true;
        return false;
    }

    /** set_passengers paketinde bu varlik binici mi? */
    static boolean rides(byte[] raw, int id) {
        try {
            DataInputStream p = new DataInputStream(new ByteArrayInputStream(raw));
            Codec.readVarInt(p); Codec.readVarInt(p);
            for (int i = Codec.readVarInt(p); i > 0; i--) if (Codec.readVarInt(p) == id) return true;
        } catch (IOException ignored) {}
        return false;
    }

    /** Oyuncu listesindeki ekleme kaydindan ad: once hizli haritadan bakar. */
    String nameOf(UUID u) {
        String cached = playerNames.get(u);
        if (cached != null && !cached.isEmpty()) return cached;
        for (var m : misc.entrySet()) {
            if (!m.getKey().startsWith("player_info_update")) continue;
            byte[] b = m.getValue();
            try {
                DataInputStream p = new DataInputStream(new ByteArrayInputStream(b));
                Codec.readVarInt(p);
                int actions = p.readUnsignedByte();
                if ((actions & 1) == 0) continue;
                int count = Codec.readVarInt(p);
                for (int i = 0; i < count; i++) {
                    UUID cur = new UUID(p.readLong(), p.readLong());
                    String name = Codec.string(p);
                    if (cur.equals(u) && !name.isEmpty()) return name;
                    if (i + 1 < count) break; // sonraki girisler degisken uzunluklu
                }
            } catch (IOException ignored) {}
        }
        return "oyuncu";
    }

    /** Kapanan karakterin dunyasi bellekte kalmasin. */
    void clear() { changed.clear(); config.clear(); misc.clear(); hidden.clear(); playerNames.clear(); chunks.clear(); entities.clear(); packs.clear(); join = null; respawn = null; sweepAt = 64; counted = null; }

    private LinkedHashMap<String, byte[]> entity(int id) { return entities.computeIfAbsent(id, i -> new LinkedHashMap<>()); }

    private static byte[] deflate(byte[] b) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (DeflaterOutputStream z = new DeflaterOutputStream(o, new Deflater(Deflater.BEST_SPEED))) { z.write(b); }
        return o.toByteArray();
    }
    static byte[] inflate(byte[] b) throws IOException {
        try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(b));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int total = 0, n;
            while ((n = in.read(buf)) >= 0) {
                total += n;
                if (total > Codec.MAX_PACKET_BYTES) throw new IOException("Sikistirilmis veri siniri asildi");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }
}
