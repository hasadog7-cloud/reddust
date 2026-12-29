package altmenu;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.*;

/** Oyundaki hesapta otomatik tik: oyunun kendi saldiri/kullanma tuslarina basar. */
public final class Hand {
    private Hand() {}
    /** Araci olmadan dogrudan oyundaki hesabin ayari. */
    static final AutoClick DIRECT = new AutoClick();
    private static boolean attackHeld, useHeld;
    private static Object level;

    /** Vanilya moduna gecerken oyundaki hesabin oto tiki durur. */
    public static void stopDirect() { DIRECT.reset(); }

    /** Paneldeki dugmelerin degistirdigi ayar; karakter ne arkada ne oyundaysa null. */
    static AutoClick of(Minecraft mc, String name) {
        Bot bot = Bot.ALL.get(name);
        if (bot != null && bot.online()) return bot.auto;
        return Switcher.direct(mc, name) ? DIRECT : null;
    }

    static void tick(Minecraft mc) {
        Bot bot = null;
        for (Bot b : Bot.ALL.values()) if (b.online() && b.attached()) bot = b;
        // dunya degisince ya da araciya gecince dogrudan ayar kapanir
        if (mc.level != level || bot != null) { level = mc.level; DIRECT.reset(); }
        AutoClick auto = bot != null ? bot.auto : DIRECT;
        if (mc.player == null || mc.level == null || Switcher.switching()) {
            auto.pause();
            apply(mc, AutoClick.Press.NONE);
            return;
        }
        // menu acikken ya da pencere odakta degilken tuslara dokunulmaz (oyun kendisi birakir)
        if (!mc.mouseHandler.isMouseGrabbed()) { auto.pause(); return; }
        boolean block = false, entity = mc.hitResult instanceof EntityHitResult;
        long pos = 0;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            block = true;
            pos = hit.getBlockPos().asLong();
        }
        apply(mc, auto.hand(System.currentTimeMillis(), block, pos, entity));
    }

    private static void apply(Minecraft mc, AutoClick.Press press) {
        attackHeld = hold(mc.options.keyAttack, press.holdAttack(), attackHeld);
        useHeld = hold(mc.options.keyUse, press.holdUse(), useHeld);
        if (press.tapAttack()) tap(mc.options.keyAttack);
        if (press.tapUse()) tap(mc.options.keyUse);
    }

    /** Sadece bizim bastigimiz tusu birakir; "basili tutmayi degistir" ayarinda da calisir. */
    private static boolean hold(KeyMapping key, boolean want, boolean held) {
        if (want) {
            if (!key.isDown()) key.setDown(true);
        } else if (held) {
            key.setDown(false);
            if (key.isDown()) key.setDown(true);
        }
        return want;
    }

    private static void tap(KeyMapping key) {
        var bound = KeyMappingHelper.getBoundKeyOf(key);
        // atanmamis tusa basilmaz: atanmamis butun kisayollar tetiklenirdi
        if (!bound.equals(InputConstants.UNKNOWN)) KeyMapping.click(bound);
    }
}
