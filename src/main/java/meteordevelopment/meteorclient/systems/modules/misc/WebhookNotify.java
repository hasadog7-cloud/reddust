/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.misc;

import com.google.gson.Gson;
import meteordevelopment.meteorclient.events.entity.EntityAddedEvent;
import meteordevelopment.meteorclient.events.game.GameJoinedEvent;
import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.entity.fakeplayer.FakePlayerEntity;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

public class WebhookNotify extends Module {
    private static final String PREFIX = "https://discord.com/api/webhooks/";
    private static final long SEND_INTERVAL_MS = 2000;
    private static final int QUEUE_SIZE = 10;
    private static final Gson GSON = new Gson();

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgEvents = settings.createGroup("Events");

    private final Setting<String> webhookUrl = sgGeneral.add(new SecretStringSetting(
        "webhook-url", "Discord webhook adresi. Yalnızca " + PREFIX + " ile başlayan adres kabul edilir."));

    private final Setting<Boolean> sendCoordinates = sgGeneral.add(new BoolSetting.Builder()
        .name("send-coordinates")
        .description("Açıkken {coords} ve {server} doldurulur. Kapalıyken ikisi de boş kalır.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> playerCooldown = sgGeneral.add(new IntSetting.Builder()
        .name("player-cooldown")
        .description("Aynı oyuncu için yeniden bildirim göndermeden önce beklenecek saniye.")
        .defaultValue(60)
        .min(0)
        .build()
    );

    private final Setting<Boolean> onPlayer = toggleSetting("player-in-range", "Bir oyuncu görüş alanına girdiğinde.");
    private final Setting<String> playerMessage = messageSetting("player-message", "👀 {player} görüş alanına girdi {coords} {server}", onPlayer);
    private final Setting<Boolean> onTotem = toggleSetting("totem-pop", "Totemin patladığında.");
    private final Setting<String> totemMessage = messageSetting("totem-message", "💥 {player}: totem patladı {coords} {server}", onTotem);
    private final Setting<Boolean> onDisconnect = toggleSetting("disconnect", "Sunucu bağlantısı koptuğunda.");
    private final Setting<String> disconnectMessage = messageSetting("disconnect-message", "🔌 {player}: bağlantı koptu {coords} {server}", onDisconnect);
    private final Setting<Boolean> onReconnect = toggleSetting("reconnect", "Kopmadan sonra yeniden bağlandığında.");
    private final Setting<String> reconnectMessage = messageSetting("reconnect-message", "✅ {player}: yeniden bağlandı {coords} {server}", onReconnect);
    private final Setting<Boolean> onDeath = toggleSetting("death", "Öldüğünde.");
    private final Setting<String> deathMessage = messageSetting("death-message", "💀 {player}: öldü {coords} {server}", onDeath);

    private final BlockingQueue<Outgoing> queue = new ArrayBlockingQueue<>(QUEUE_SIZE);
    private final Map<UUID, Long> seenPlayers = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private boolean inGame;
    private boolean lost;
    private String lastCoords = "";
    private String lastServer = "";

    private record Outgoing(URI uri, String body, boolean test) {}

    public WebhookNotify() {
        super(Categories.Misc, "webhook-notify", "Seçilen olayları kendi Discord webhook adresine gönderir.");
        runInMainMenu = true;

        ScheduledExecutorService sender = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "reddustpanel-Webhook");
            thread.setDaemon(true);
            return thread;
        });
        sender.scheduleWithFixedDelay(this::sendNext, SEND_INTERVAL_MS, SEND_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private Setting<Boolean> toggleSetting(String name, String description) {
        return sgEvents.add(new BoolSetting.Builder().name(name).description(description).defaultValue(true).build());
    }

    private Setting<String> messageSetting(String name, String defaultValue, Setting<Boolean> toggle) {
        return sgEvents.add(new StringSetting.Builder()
            .name(name)
            .description("Yer tutucular: {player}, {coords}, {server}")
            .defaultValue(defaultValue)
            .visible(toggle::get)
            .build()
        );
    }

    @Override
    public void onActivate() {
        inGame = Utils.canUpdate();
        lost = false;
        seenPlayers.clear();
        remember();
    }

    @Override
    public void onDeactivate() {
        queue.clear();
    }

    @Override
    public WWidget getWidget(GuiTheme theme) {
        WButton test = theme.button("Test mesajı gönder");
        test.action = () -> {
            URI uri = webhookUri();
            if (uri == null) error("Webhook adresi boş veya geçersiz.");
            else if (!isActive()) error("Önce modülü aç.");
            else enqueue(uri, "reddustpanel test mesajı", true);
        };
        return test;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        remember();
    }

    @EventHandler
    private void onEntityAdded(EntityAddedEvent event) {
        if (!onPlayer.get() || mc.player == null) return;
        if (!(event.entity instanceof Player player) || player instanceof FakePlayerEntity) return;
        if (player.getUUID().equals(mc.player.getUUID())) return;

        long now = System.currentTimeMillis();
        Long last = seenPlayers.get(player.getUUID());
        if (last != null && now - last < playerCooldown.get() * 1000L) return;
        seenPlayers.put(player.getUUID(), now);

        // {coords} is always your own position
        notifyEvent(playerMessage.get(), player.getName().getString());
    }

    @EventHandler
    private void onPacket(PacketEvent.Receive event) {
        if (mc.player == null || mc.level == null) return;

        if (onTotem.get() && event.packet instanceof ClientboundEntityEventPacket packet
            && packet.getEventId() == EntityEvent.PROTECTED_FROM_DEATH && packet.getEntity(mc.level) == mc.player) {
            notifyEvent(totemMessage.get(), ownName());
        }
        else if (onDeath.get() && event.packet instanceof ClientboundPlayerCombatKillPacket packet
            && packet.playerId() == mc.player.getId()) {
            notifyEvent(deathMessage.get(), ownName());
        }
    }

    @EventHandler
    private void onOpenScreen(OpenScreenEvent event) {
        if (!inGame || !(event.screen instanceof DisconnectedScreen)) return;

        inGame = false;
        lost = true;
        if (onDisconnect.get()) notifyEvent(disconnectMessage.get(), ownName());
    }

    @EventHandler
    private void onGameJoined(GameJoinedEvent event) {
        inGame = true;
        seenPlayers.clear();

        if (!lost) return;
        lost = false;
        remember();
        if (onReconnect.get()) notifyEvent(reconnectMessage.get(), ownName());
    }

    private void remember() {
        if (mc.player != null) lastCoords = mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ();
        if (mc.getCurrentServer() != null) lastServer = mc.getCurrentServer().ip;
    }

    private String ownName() {
        return mc.getUser().getName();
    }

    private void notifyEvent(String template, String player) {
        URI uri = webhookUri();
        if (uri == null) return;

        remember();
        boolean coords = sendCoordinates.get();
        String content = template
            .replace("{coords}", coords ? lastCoords : "")
            .replace("{server}", coords ? lastServer : "")
            .replace("{player}", player)
            .strip();

        if (!content.isEmpty()) enqueue(uri, content, false);
    }

    /** Returns null unless the configured value is a Discord webhook address. Never logs the value. */
    private URI webhookUri() {
        String value = webhookUrl.get().strip();
        if (!value.startsWith(PREFIX)) return null;

        try {
            return URI.create(value);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }

    private void enqueue(URI uri, String content, boolean test) {
        if (content.length() > 2000) content = content.substring(0, 2000);

        String body = GSON.toJson(Map.of("content", content, "allowed_mentions", Map.of("parse", List.of())));

        // Drops the message if the queue is full
        if (!queue.offer(new Outgoing(uri, body, test)) && test) error("Gönderim kuyruğu dolu.");
    }

    private void sendNext() {
        Outgoing next = queue.poll();
        if (next == null) return;

        String result;
        try {
            HttpRequest request = HttpRequest.newBuilder(next.uri())
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("User-Agent", "reddustpanel")
                .POST(HttpRequest.BodyPublishers.ofString(next.body()))
                .build();

            int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            result = status / 100 == 2 ? null : "HTTP " + status;
        } catch (IOException | IllegalArgumentException e) {
            result = e.getClass().getSimpleName();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return;
        }

        // Exception messages may contain the address, so only the type or status is reported
        if (next.test()) {
            String failure = result;
            mc.execute(() -> {
                if (!Utils.canUpdate()) return;
                if (failure == null) info("Test mesajı gönderildi.");
                else error("Test mesajı gönderilemedi: %s", failure);
            });
        }
    }
}
