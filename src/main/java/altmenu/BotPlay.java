package altmenu;

import java.io.*;
import java.net.*;
import java.util.*;
import static altmenu.Codec.*;
import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.world.phys.*;

/** Oyun asamasi: gelen paketler, guven modu, giris komutlari. */
class BotPlay extends BotActions {
    BotPlay(String name, String address) { super(name, address); }

    long lastReport = System.currentTimeMillis();
    final Deque<String> commands = new ArrayDeque<>();
    long commandAt;

    /** Guven modu: karakteri cikarir ve sebebini yazar. */
    void leave(String why) {
        if (closed) return;
        reason = why;
        Notify.show(name + " çıktı", why);
        note("Güven modu: " + why);
        Log.add(name + " güven modu ile çıktı: " + why + " (" + world() + " " + pos() + ")");
        disconnect();
    }

    void checkPlayers() {
        if (closed || state != PLAY || !spawned || !Guard.player(name) || attached()) return;
        double px, py, pz;
        synchronized (this) { px = x; py = y; pz = z; }
        if (nearby.stranger(px, py, pz, cache.playerNames::get)) leave("yakında başka oyuncu");
    }

    /** Saatte bir eski kayitlari temizler ve bellek durumunu dosyaya yazar. */
    void hourly() {
        long now = System.currentTimeMillis();
        if (now - lastReport < 3600000) return;
        lastReport = now;
        long[] c;
        synchronized (cache) { cache.sweep(); c = cache.stats(); }
        Memory.report(String.format("%s  chunk %d  varlik %d  kayit %.1f MB", name, c[0], c[1], c[2] / 1048576.0));
    }

    void play(String type, DataInputStream p) throws IOException {
        switch (type) {
            case "keep_alive" -> { long k = p.readLong(); play("keep_alive", d -> d.writeLong(k)); }
            case "ping" -> { int k = p.readInt(); play("pong", d -> d.writeInt(k)); }
            case "login" -> {
                note("Oyuna girildi");
                stats.joined();
                play("player_loaded", d -> {});
                nearby.clear(); entities.clear(); auto.reset();
                try { // kendi numaramiz ve paneldeki dunya adi
                    selfId = p.readInt(); p.readBoolean();
                    for (int i = readVarInt(p); i > 0; i--) string(p);
                    readVarInt(p); readVarInt(p); readVarInt(p);
                    p.readBoolean(); p.readBoolean(); p.readBoolean();
                    readVarInt(p);
                    world = string(p);
                } catch (IOException e) { Log.error("Bot", e); }
            }
            case "respawn" -> { nearby.clear(); entities.clear(); auto.reset(); readVarInt(p); world = string(p); play("player_loaded", d -> {}); }
            case "add_entity", "remove_entities", "move_entity_pos", "move_entity_pos_rot",
                 "entity_position_sync", "teleport_entity" -> {
                p.mark(Integer.MAX_VALUE);
                nearby.packet(type, p, playerType);
                p.reset();
                entities.packet(type, p, playerType);
            }
            case "pong_response" -> { if (!manual && !attached()) stats.pong(p.readLong()); }
            case "damage_event" -> {
                if (readVarInt(p) == selfId && Guard.damage(name) && !attached()) leave("hasar aldı");
            }
            case "disconnect" -> throw readKick(p);
            case "transfer" -> throw transfer(p);
            case "cookie_request" -> cookie(outId("cookie_response"), p);
            case "start_configuration" -> { play("configuration_acknowledged", d -> {}); state = CONFIG; }
            case "chunk_batch_finished" -> { if (!delivered) play("chunk_batch_received", d -> d.writeFloat(1f)); }
            case "resource_pack_push" -> { if (!delivered) pack(OUT.get("resource_pack"), p); }
            case "system_chat", "set_title_text", "set_subtitle_text", "set_action_bar_text", "disguised_chat" ->
                note(Chat.line(type, p));
            case "open_screen" -> { readVarInt(p); readVarInt(p); note("[Menü açıldı] " + text(nbt(p, p.readByte()))); }
            case "show_dialog" -> note("Sunucu bir iletişim penceresi açtı (panelde gösterilemiyor)");
            case "map_item_data" -> note("Sunucu harita gönderdi (resimli doğrulama olabilir)");
            case "player_chat" -> note(Chat.player(p, from -> { synchronized (cache) { return cache.nameOf(from); } }));
            case "set_health" -> {
                float before = health;
                health = p.readFloat();
                food = readVarInt(p);
                if (attached()) return;
                if (health <= 0 && before != 0) {
                    // yeniden dogma yok: karaktere gecince olum ekrani gelir
                    note("Öldü");
                    Log.add(name + " öldü: " + world() + " " + pos());
                }
                if (before > 0 && health < before && Guard.damage(name)) leave("hasar aldı");
                if (health <= 0 && before != 0 && Guard.respawn(name)) respawn(); // guven modu cikardiysa bir sey yapmaz
            }
            case "player_position" -> {
                int tp = readVarInt(p);
                double nx = p.readDouble(), ny = p.readDouble(), nz = p.readDouble();
                p.readDouble(); p.readDouble(); p.readDouble();
                float ya = p.readFloat(), pi = p.readFloat();
                int f = p.readInt();
                synchronized (this) {
                    x = Motion.resolve(f, 1, x, nx);
                    y = Motion.resolve(f, 2, y, ny);
                    z = Motion.resolve(f, 4, z, nz);
                    yaw = (float) Motion.resolve(f, 8, yaw, ya);
                    pitch = (float) Motion.resolve(f, 16, pitch, pi);
                    spawned = true;
                }
                if (playedAt == 0) entered();
                play("accept_teleportation", d -> { varInt(d, tp); d.writeDouble(x); d.writeDouble(y); d.writeDouble(z);
                    d.writeFloat(yaw); d.writeFloat(pitch); });
            }
            default -> {}
        }
    }

    /** Ilk giriste, arkadaysa, kayitli komutlari 3 sn sonraya kurar. */
    void entered() {
        playedAt = System.currentTimeMillis();
        if (manual || attached()) return;
        commands.addAll(Rejoin.commands(Auto.command(name)));
        commandAt = playedAt + 3000;
    }

    /** Sunucu her saniye paket yolladigi icin ayri zamanlayici gerekmez. */
    void runCommands() {
        if (commands.isEmpty() || closed || state != PLAY || System.currentTimeMillis() < commandAt) return;
        if (attached()) { commands.clear(); return; }
        commandAt = System.currentTimeMillis() + 2000;
        say(commands.poll());
        // komutun kendisi yazilmaz: sifre icerebilir
        Log.add(name + " giriş komutu gönderildi");
    }
}
