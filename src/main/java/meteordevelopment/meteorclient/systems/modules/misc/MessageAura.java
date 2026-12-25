/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.misc;

import meteordevelopment.meteorclient.events.entity.EntityAddedEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.friends.Friends;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.meteorclient.utils.entity.fakeplayer.FakePlayerEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MessageAura extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<String>> targetPlayers = sgGeneral.add(new StringListSetting.Builder()
        .name("target-players")
        .description("Messages are sent only to these players. Empty list: nobody.")
        .build()
    );

    private final Setting<Integer> cooldown = sgGeneral.add(new IntSetting.Builder()
        .name("cooldown")
        .description("Seconds to wait before messaging the same player again.")
        .defaultValue(60)
        .min(0)
        .build()
    );

    private final Map<UUID, Long> lastSent = new HashMap<>();

    private final Setting<String> message = sgGeneral.add(new StringSetting.Builder()
        .name("message")
        .description("The specified message sent to the player.")
        .defaultValue("Merhaba!")
        .build()
    );

    private final Setting<Boolean> ignoreFriends = sgGeneral.add(new BoolSetting.Builder()
        .name("ignore-friends")
        .description("Will not send any messages to people friended.")
        .defaultValue(false)
        .build()
    );

    public MessageAura() {
        super(Categories.Misc, "message-aura", "Sends a specified message to any player that enters render distance.");
    }

    @EventHandler
    private void onEntityAdded(EntityAddedEvent event) {
        if (!(event.entity instanceof Player player) || player instanceof FakePlayerEntity) return;
        if (player.getUUID().equals(mc.player.getUUID()) || message.get().isBlank()) return;
        if (ignoreFriends.get() && Friends.get().isFriend(player)) return;

        String name = player.getName().getString();
        if (targetPlayers.get().stream().noneMatch(target -> target.strip().equalsIgnoreCase(name))) return;

        long now = System.currentTimeMillis();
        Long last = lastSent.get(player.getUUID());
        if (last != null && now - last < cooldown.get() * 1000L) return;
        lastSent.put(player.getUUID(), now);

        ChatUtils.sendPlayerMsg("/msg " + name + " " + message.get());
    }
}
