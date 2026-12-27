package altmenu;

import java.io.*;
import java.net.*;
import java.util.*;
import static altmenu.Codec.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.resolver.*;
import net.minecraft.world.phys.*;

/** Sohbet, yurume, yeniden dogma, oto tik. */
class BotActions extends BotLogin {
    BotActions(String name, String address) { super(name, address); }

    static final java.util.concurrent.ExecutorService WALK = java.util.concurrent.Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "altmenu-work"); t.setDaemon(true); return t; });
    static final java.util.concurrent.ExecutorService CHAT = java.util.concurrent.Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "altmenu-chat"); t.setDaemon(true); return t; });
    final java.util.concurrent.atomic.AtomicBoolean walking = new java.util.concurrent.atomic.AtomicBoolean();
    final java.util.concurrent.atomic.AtomicBoolean clicking = new java.util.concurrent.atomic.AtomicBoolean();

    /** "/..." komut, digerleri sohbet. */
    void say(String s) {
        String clean = Chat.sanitize(s);
        if (state != PLAY || closed || clean.isBlank()) return;
        if (clean.equals("/")) return;
        try {
            CHAT.execute(() -> {
                try {
                    if (clean.startsWith("/")) play("chat_command", d -> string(d, clean.substring(1)));
                    else play("chat", d -> { string(d, clean); d.writeLong(System.currentTimeMillis()); d.writeLong(0);
                        d.writeBoolean(false); varInt(d, 0); d.write(new byte[3]); d.writeByte(0); });
                } catch (Exception e) { note("Gönderilemedi"); Log.error("Gönderilemedi", e); }
            });
        } catch (Exception e) { Log.error("CHAT havuzu", e); }
    }

    boolean dead() { return !closed && state == PLAY && health <= 0 && health != -1 && !attached(); }

    /** Arkadaki karakter oldugunde yeniden dogurur (client_command, 0: yeniden dogma). */
    void respawn() {
        if (!dead()) return;
        try {
            CHAT.execute(() -> {
                try { play("client_command", d -> varInt(d, 0)); }
                catch (Exception e) { note("Yeniden doğulamadı"); Log.error("Yeniden doğma", e); }
            });
        } catch (Exception e) { Log.error("CHAT havuzu", e); }
    }

    /** Her tikte cagrilir (yaklasik yurume hizi). Engel ve bosluk goremez. */
    void step(int dx, int dz) {
        if (state != PLAY || closed || attached()) return;
        if (!walking.compareAndSet(false, true)) return; // onceki adim hala yaziliyorsa atla
        final double px, py, pz;
        synchronized (this) { x += dx * 0.2; z += dz * 0.2; px = x; py = y; pz = z; }
        try {
            WALK.execute(() -> {
                try {
                    play("move_player_pos", d -> { d.writeDouble(px); d.writeDouble(py); d.writeDouble(pz); d.writeByte(1); });
                    play("client_tick_end", d -> {});
                } catch (Exception e) { note("Yürüyemedi"); Log.error("Yürüyemedi", e); }
                finally { walking.set(false); }
            });
        } catch (Exception e) {
            walking.set(false);
            Log.error("WALK havuzu", e);
        }
    }

    /** Her tikte: oyundaysan nisani not eder (tuslara Hand basar), arkadaysa tik paketlerini yollar. */
    void autoTick(Minecraft mc) {
        if (state != PLAY || closed || !spawned) return;
        if (attached()) { aim(mc); return; } // elle giriste de (manual) nisan kaydedilir
        if (manual) return;
        if (!clicking.compareAndSet(false, true)) return;
        try {
            WALK.execute(() -> {
                try {
                    var ids = new AutoClick.Ids(outId("player_action"), outId("use_item"), outId("attack"), outId("swing"));
                    float ya, pi;
                    synchronized (this) { ya = yaw; pi = pitch; }
                    for (byte[] raw : auto.tick(System.currentTimeMillis(), ids, ya, pi, this::target)) {
                        int id = Codec.packetId(raw);
                        int off = idLength(id);
                        if (id < 0 || off > raw.length) continue;
                        send(id, d -> d.write(raw, off, raw.length - off));
                    }
                } catch (Exception e) { note("Otomatik tık gönderilemedi"); Log.error("Otomatik tık", e); }
                finally { clicking.set(false); }
            });
        } catch (Exception e) {
            clicking.set(false);
            Log.error("WALK havuzu", e);
        }
    }

    /** Karakterin basindayken nisangahtaki blok ya da varlik. */
    void aim(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.hitResult == null) return;
        float ya = mc.player.getYRot(), pi = mc.player.getXRot();
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var at = hit.getBlockPos();
            float progress = mc.level.getBlockState(at).getDestroyProgress(mc.player, mc.level, at);
            if (progress > 0) auto.aimBlock(at.asLong(), hit.getDirection().get3DDataValue(),
                progress >= 1 ? 0 : (int) Math.ceil(1 / progress), ya, pi);
        } else if (mc.hitResult instanceof EntityHitResult hit) {
            int type = entities.type(hit.getEntity().getId());
            if (type >= 0) auto.aimEntity(type, ya, pi);
        } else auto.aimNothing(ya, pi);
    }

    synchronized int target(int type) { return entities.target(type, x, y, z, yaw, pitch); }
}
