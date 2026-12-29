package meteordevelopment.meteorclient.systems.modules.combat;

import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.AutoReconnect;
import meteordevelopment.meteorclient.utils.entity.fakeplayer.FakePlayerEntity;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.PlayerUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

public class AutoLog extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> health = sgGeneral.add(new IntSetting.Builder()
        .name("health")
        .description("Canın (ek kalpler dahil) bu değere inince çıkar. 20 = tam can. 0 = kapalı.")
        .defaultValue(6)
        .min(0)
        .sliderMax(19)
        .build()
    );

    private final Setting<Integer> totems = sgGeneral.add(new IntSetting.Builder()
        .name("min-totems")
        .description("Üstünde bundan az totem kalınca çıkar. 0 = kapalı.")
        .defaultValue(0)
        .min(0)
        .sliderMax(10)
        .build()
    );

    private final Setting<Boolean> strangers = sgGeneral.add(new BoolSetting.Builder()
        .name("strangers")
        .description("Arkadaş listende olmayan bir oyuncu yaklaşınca çıkar.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> range = sgGeneral.add(new IntSetting.Builder()
        .name("range")
        .description("Yabancı oyuncu kaç blok yaklaşınca çıkılacağı.")
        .defaultValue(32)
        .min(1)
        .sliderMax(128)
        .visible(strangers::get)
        .build()
    );

    private final Setting<Boolean> turnOff = sgGeneral.add(new BoolSetting.Builder()
        .name("turn-off-after-leaving")
        .description("Çıktıktan sonra AutoLog kapanır; tekrar girince hemen yeniden atmaz.")
        .defaultValue(true)
        .build()
    );

    public AutoLog() {
        super(Categories.Combat, "auto-log", "Leaves the server when you are in danger.");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.isLocalServer() || mc.player == null || mc.level == null) return;

        if (health.get() > 0 && PlayerUtils.getTotalHealth() <= health.get()) {
            leave("Canın " + health.get() + " veya altına indi.");
        }
        else if (totems.get() > 0 && InvUtils.find(Items.TOTEM_OF_UNDYING).count() < totems.get()) {
            leave("Totem sayın " + totems.get() + " altına indi.");
        }
        else if (strangers.get()) {
            for (Player player : mc.level.players()) {
                if (player == mc.player || player instanceof FakePlayerEntity || Friends.get().isFriend(player)) continue;

                if (mc.player.distanceTo(player) <= range.get()) {
                    leave("Yakında yabancı bir oyuncu var.");
                    return;
                }
            }
        }
    }

    private void leave(String reason) {
        // The exit is on purpose, so AutoReconnect must not bring the player back
        Modules.get().get(AutoReconnect.class).lastServerConnection = null;

        var connection = mc.player.connection;
        if (turnOff.get()) disable();
        connection.handleDisconnect(new ClientboundDisconnectPacket(Component.literal("[AutoLog] " + reason)));
    }
}
