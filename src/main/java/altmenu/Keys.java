package altmenu;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** Tus atamalari ve dakikalik FPS / RAM kaydi. */
final class Keys {
    private Keys() {}
    private static int ticks, samples, sum, min = Integer.MAX_VALUE;
    private static long last, gap;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                Switcher.tick(mc);
                for (Bot b : Bot.ALL.values()) {
                    try { b.autoTick(mc); } catch (Exception e) { Log.error("oto tik " + b.name, e); }
                }
                Hand.tick(mc);
                measure(mc);
            } catch (Exception e) {
                Log.error("Keys.tick", e);
            }
        });
    }

    static void toMain(Minecraft mc) {
        String name = AltMenu.main;
        if (name.isEmpty() || !AltMenu.names.contains(name)) return;
        // zaten ana hesapla dogrudan oyundaysan baglantiyi bozma
        boolean proxied = Bot.ALL.values().stream().anyMatch(b -> b.online() && b.attached());
        if (!proxied && mc.level != null && name.equals(mc.getUser().getName())) return;
        Switcher.go(mc, name);
    }

    private static void measure(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (last != 0) gap = Math.max(gap, now - last);
        last = now;
        if (++ticks % 20 != 0) return;
        int fps = mc.getFps();
        sum += fps; samples++; min = Math.min(min, fps);
        if (samples < 60) return;
        long bots = Bot.ALL.values().stream().filter(Bot::online).count();
        if (bots > 0) Memory.report("FPS ort " + sum / samples + " en az " + min + "  en uzun takilma " + gap + " ms  bot " + bots);
        samples = sum = 0; gap = 0; min = Integer.MAX_VALUE;
    }
}
