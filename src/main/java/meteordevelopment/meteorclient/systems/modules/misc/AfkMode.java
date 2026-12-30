package meteordevelopment.meteorclient.systems.modules.misc;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.render.RenderBlockEntityEvent;
import meteordevelopment.meteorclient.events.world.ParticleEvent;
import meteordevelopment.meteorclient.events.world.PlaySoundEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * AFK Tasarruf Modu: CPU, GPU ve RAM kullanımını en aza indirir.
 * Kapatıldığında (veya oyundan çıkıldığında) değiştirilen tüm oyun ayarlarını eski haline döndürür.
 */
public class AfkMode extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRender = settings.createGroup("Çizim ve Dünya");
    private final SettingGroup sgMemory = settings.createGroup("Bellek (RAM)");

    private final Setting<Integer> afkFps = sgGeneral.add(new IntSetting.Builder()
        .name("afk-fps")
        .description("AFK modundayken uygulanacak FPS sınırı.")
        .defaultValue(5)
        .range(1, 60)
        .sliderRange(1, 30)
        .build()
    );

    private final Setting<Boolean> blackScreen = sgGeneral.add(new BoolSetting.Builder()
        .name("black-screen")
        .description("Dünya çizimini örtmek için hafif koyu bilgi ekranı açar (ESC ile kapatılabilir).")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> muteSounds = sgGeneral.add(new BoolSetting.Builder()
        .name("mute-sounds")
        .description("AFK modundayken tüm oyun seslerini susturur.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableBobView = sgGeneral.add(new BoolSetting.Builder()
        .name("disable-bob-view")
        .description("Yürüyüş sarsıntısını geçici olarak kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> afkRenderDistance = sgRender.add(new IntSetting.Builder()
        .name("afk-render-distance")
        .description("AFK modundayken görüş mesafesi (chunk). 0 = değiştirme.")
        .defaultValue(2)
        .range(0, 16)
        .sliderRange(0, 12)
        .build()
    );

    private final Setting<Integer> afkSimulationDistance = sgRender.add(new IntSetting.Builder()
        .name("afk-simulation-distance")
        .description("AFK modundayken simülasyon mesafesi (chunk). 0 = değiştirme.")
        .defaultValue(5)
        .range(0, 16)
        .sliderRange(0, 12)
        .build()
    );

    private final Setting<Boolean> disableClouds = sgRender.add(new BoolSetting.Builder()
        .name("disable-clouds")
        .description("Bulutları geçici olarak kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableEntityShadows = sgRender.add(new BoolSetting.Builder()
        .name("disable-entity-shadows")
        .description("Varlık gölgelerini geçici olarak kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> cancelParticles = sgRender.add(new BoolSetting.Builder()
        .name("cancel-particles")
        .description("Tüm parçacık efektlerini durdurur.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> skipBlockEntities = sgRender.add(new BoolSetting.Builder()
        .name("skip-block-entities")
        .description("Sandık, tabela, bayrak gibi blok varlıklarının çizimini durdurur.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> autoGc = sgMemory.add(new BoolSetting.Builder()
        .name("auto-gc")
        .description("Belirli aralıklarla ve RAM eşiği aşıldığında bellek temizliği (GC) ister.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> gcIntervalSeconds = sgMemory.add(new IntSetting.Builder()
        .name("gc-interval-seconds")
        .description("Otomatik bellek temizliği aralığı (saniye).")
        .defaultValue(120)
        .range(30, 600)
        .sliderRange(30, 300)
        .visible(autoGc::get)
        .build()
    );

    private final Setting<Integer> ramWarningPercent = sgMemory.add(new IntSetting.Builder()
        .name("ram-warning-percent")
        .description("RAM kullanımı bu yüzdeyi geçince uyarı verir ve temizlik dener.")
        .defaultValue(85)
        .range(60, 95)
        .sliderRange(60, 95)
        .build()
    );

    private Integer prevFps;
    private Integer prevRenderDist;
    private Integer prevSimDist;
    private Boolean prevBobView;
    private Boolean prevShadows;
    private Object prevClouds;

    private long startMs;
    private long lastGcMs;
    private long lastWarnMs;
    private boolean snapshotTaken;
    private Screen prevScreen;
    private AfkStatusScreen statusScreen;

    public AfkMode() {
        super(Categories.Misc, "afk-mode", "AFK kalırken FPS, RAM ve CPU kullanımını düşürür; kapatınca ayarları geri yükler.");
    }

    @Override
    public void onActivate() {
        if (mc.options == null) return;
        snapshotTaken = false;
        saveSnapshot();
        applyLimits();
        startMs = java.lang.System.currentTimeMillis();
        lastGcMs = startMs;
        lastWarnMs = 0L;

        if (blackScreen.get() && mc.gui != null) {
            prevScreen = mc.gui.screen();
            statusScreen = new AfkStatusScreen(this, prevScreen);
            mc.gui.setScreen(statusScreen);
        }
        ChatUtils.info("AFK Tasarruf Modu açıldı (FPS sınırı: %d).", afkFps.get());
    }

    @Override
    public void onDeactivate() {
        restoreSnapshot();
        if (mc.gui != null && statusScreen != null && mc.gui.screen() == statusScreen) {
            mc.gui.setScreen(prevScreen);
        }
        statusScreen = null;
        prevScreen = null;
        ChatUtils.info("AFK Tasarruf Modu kapatıldı, ayarlar geri yüklendi.");
    }

    private void saveSnapshot() {
        if (snapshotTaken || mc.options == null) return;
        prevFps = OptionAccess.getInt(mc.options, "framerateLimit");
        prevRenderDist = mc.options.renderDistance().get();
        prevSimDist = OptionAccess.getInt(mc.options, "simulationDistance");
        prevBobView = mc.options.bobView().get();
        prevShadows = OptionAccess.getBool(mc.options, "entityShadows");
        prevClouds = OptionAccess.getObject(mc.options, "cloudStatus");
        snapshotTaken = true;
    }

    private void applyLimits() {
        if (mc.options == null) return;
        OptionAccess.setInt(mc.options, "framerateLimit", afkFps.get());
        if (afkRenderDistance.get() > 0) {
            mc.options.renderDistance().set(afkRenderDistance.get());
        }
        if (afkSimulationDistance.get() > 0) {
            OptionAccess.setInt(mc.options, "simulationDistance", afkSimulationDistance.get());
        }
        if (disableBobView.get()) {
            mc.options.bobView().set(false);
        }
        if (disableEntityShadows.get()) {
            OptionAccess.setBool(mc.options, "entityShadows", false);
        }
        if (disableClouds.get()) {
            OptionAccess.setEnumByName(mc.options, "cloudStatus", "OFF");
        }
    }

    private void restoreSnapshot() {
        if (!snapshotTaken || mc.options == null) return;
        if (prevFps != null) OptionAccess.setInt(mc.options, "framerateLimit", prevFps);
        if (prevRenderDist != null) mc.options.renderDistance().set(prevRenderDist);
        if (prevSimDist != null) OptionAccess.setInt(mc.options, "simulationDistance", prevSimDist);
        if (prevBobView != null) mc.options.bobView().set(prevBobView);
        if (prevShadows != null) OptionAccess.setBool(mc.options, "entityShadows", prevShadows);
        if (prevClouds != null) OptionAccess.setObject(mc.options, "cloudStatus", prevClouds);
        snapshotTaken = false;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        long now = java.lang.System.currentTimeMillis();
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        long max = Math.max(1L, rt.maxMemory());
        int pct = (int) ((used * 100L) / max);

        if (pct >= ramWarningPercent.get() && now - lastWarnMs > 60_000L) {
            lastWarnMs = now;
            ChatUtils.warning("AFK RAM uyarısı: %d / %d MB (%%%d)", used >> 20, max >> 20, pct);
            if (autoGc.get()) {
                java.lang.System.gc();
                lastGcMs = now;
            }
        } else if (autoGc.get() && now - lastGcMs >= gcIntervalSeconds.get() * 1000L) {
            java.lang.System.gc();
            lastGcMs = now;
        }
    }

    @EventHandler
    private void onParticle(ParticleEvent event) {
        if (cancelParticles.get()) event.cancel();
    }

    @EventHandler
    private void onPlaySound(PlaySoundEvent event) {
        if (muteSounds.get()) event.cancel();
    }

    @EventHandler
    private void onRenderBlockEntity(RenderBlockEntityEvent event) {
        if (skipBlockEntities.get()) event.cancel();
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (isActive()) toggle();
    }

    String uptimeText() {
        long sec = Math.max(0L, (java.lang.System.currentTimeMillis() - startMs) / 1000L);
        long h = sec / 3600L;
        long m = (sec % 3600L) / 60L;
        long s = sec % 60L;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    private static final class AfkStatusScreen extends Screen {
        private final AfkMode owner;
        private final Screen parent;
        private StringWidget infoWidget;
        private StringWidget ramWidget;

        AfkStatusScreen(AfkMode owner, Screen parent) {
            super(Component.literal("AFK Tasarruf Modu"));
            this.owner = owner;
            this.parent = parent;
        }

        @Override
        protected void init() {
            int cx = width / 2;
            int cy = height / 2;
            addRenderableWidget(new StringWidget(cx - 120, cy - 30, 240, 12,
                Component.literal("AFK Tasarruf Modu Açık"), font));
            infoWidget = addRenderableWidget(new StringWidget(cx - 120, cy - 10, 240, 12,
                Component.literal(""), font));
            ramWidget = addRenderableWidget(new StringWidget(cx - 120, cy + 8, 240, 12,
                Component.literal(""), font));
            addRenderableWidget(new StringWidget(cx - 120, cy + 30, 240, 12,
                Component.literal("ESC: Ekranı kapat (modül açık kalır)"), font));
            updateLabels();
        }

        @Override
        public void tick() {
            updateLabels();
        }

        private void updateLabels() {
            if (infoWidget == null || ramWidget == null) return;
            Runtime rt = Runtime.getRuntime();
            long usedMb = (rt.totalMemory() - rt.freeMemory()) >> 20;
            long maxMb = rt.maxMemory() >> 20;
            infoWidget.setMessage(Component.literal("Süre: " + owner.uptimeText() + "  |  FPS Sınırı: " + owner.afkFps.get()));
            ramWidget.setMessage(Component.literal("Oyun RAM: " + usedMb + " / " + maxMb + " MB"));
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
            g.fill(0, 0, width, height, 0xFF0A0A0A);
        }

        @Override
        public void onClose() {
            if (minecraft != null && minecraft.gui != null) {
                minecraft.gui.setScreen(parent);
            }
        }
    }
}
