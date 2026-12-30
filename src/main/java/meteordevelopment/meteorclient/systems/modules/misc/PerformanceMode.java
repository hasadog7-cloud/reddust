package meteordevelopment.meteorclient.systems.modules.misc;

import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.render.RenderBlockEntityEvent;
import meteordevelopment.meteorclient.events.world.ParticleEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;

/**
 * Performans Modu: Oynanışı bozmadan gereksiz görsel yükü kısar.
 * Kapatıldığında önceki ayarlar otomatik olarak geri yüklenir.
 */
public class PerformanceMode extends Module {
    private final SettingGroup sgVisual = settings.getDefaultGroup();
    private final SettingGroup sgMemory = settings.createGroup("Bellek (RAM)");

    private final Setting<Boolean> cancelParticles = sgVisual.add(new BoolSetting.Builder()
        .name("cancel-particles")
        .description("Gereksiz parçacık efektlerini kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableClouds = sgVisual.add(new BoolSetting.Builder()
        .name("disable-clouds")
        .description("Bulutları kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableEntityShadows = sgVisual.add(new BoolSetting.Builder()
        .name("disable-entity-shadows")
        .description("Varlıkların yerdeki gölgelerini kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableFovEffects = sgVisual.add(new BoolSetting.Builder()
        .name("disable-fov-effects")
        .description("Hız/iksir kaynaklı görüş açısı (FOV) efektlerini kapatır.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> disableBobView = sgVisual.add(new BoolSetting.Builder()
        .name("disable-bob-view")
        .description("Yürüyüş sarsıntısını kapatır.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> renderDistanceCap = sgVisual.add(new IntSetting.Builder()
        .name("render-distance-cap")
        .description("Görüş mesafesini bu değerin üstündeyse kısar. 0 = dokunma.")
        .defaultValue(0)
        .range(0, 32)
        .sliderRange(0, 20)
        .build()
    );

    private final Setting<Integer> biomeBlendCap = sgVisual.add(new IntSetting.Builder()
        .name("biome-blend")
        .description("Biyom renk geçiş yumuşatma seviyesi (0 en hızlı). -1 = dokunma.")
        .defaultValue(0)
        .range(-1, 7)
        .sliderRange(-1, 7)
        .build()
    );

    private final Setting<Double> entityDistanceScale = sgVisual.add(new DoubleSetting.Builder()
        .name("entity-distance-scale")
        .description("Varlık çizim mesafesi çarpanı (düşük değer daha akıcı).")
        .defaultValue(0.75)
        .range(0.5, 2.0)
        .sliderRange(0.5, 1.5)
        .build()
    );

    private final Setting<Boolean> skipBlockEntities = sgVisual.add(new BoolSetting.Builder()
        .name("skip-block-entities")
        .description("Sandık, tabela ve bayrak gibi yoğun blok varlıklarının çizimini kapatır.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> autoGcOnHighRam = sgMemory.add(new BoolSetting.Builder()
        .name("auto-gc-on-high-ram")
        .description("RAM kullanımı eşiği geçince otomatik temizlik (GC) ister.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Integer> ramThresholdPercent = sgMemory.add(new IntSetting.Builder()
        .name("ram-threshold-percent")
        .description("Otomatik temizlik için RAM yüzdesi eşiği.")
        .defaultValue(88)
        .range(70, 95)
        .sliderRange(70, 95)
        .visible(autoGcOnHighRam::get)
        .build()
    );

    private Integer prevRenderDist;
    private Integer prevBiomeBlend;
    private Double prevEntityDistScale;
    private Double prevFovScale;
    private Boolean prevBobView;
    private Boolean prevShadows;
    private Object prevClouds;
    private boolean snapshotTaken;
    private long lastGcMs;

    public PerformanceMode() {
        super(Categories.Misc, "performance-mode", "Oynanışı bozmadan gereksiz görsel yükü kısar; kapatınca ayarları geri yükler.");
    }

    @Override
    public void onActivate() {
        if (mc.options == null) return;
        snapshotTaken = false;
        saveSnapshot();
        applyPreset();
        lastGcMs = 0L;
        ChatUtils.info("Performans Modu açıldı.");
    }

    @Override
    public void onDeactivate() {
        restoreSnapshot();
        ChatUtils.info("Performans Modu kapatıldı, ayarlar geri yüklendi.");
    }

    private void saveSnapshot() {
        if (snapshotTaken || mc.options == null) return;
        prevRenderDist = mc.options.renderDistance().get();
        prevBiomeBlend = OptionAccess.getInt(mc.options, "biomeBlendRadius");
        prevEntityDistScale = OptionAccess.getDouble(mc.options, "entityDistanceScaling");
        prevFovScale = mc.options.fovEffectScale().get();
        prevBobView = mc.options.bobView().get();
        prevShadows = OptionAccess.getBool(mc.options, "entityShadows");
        prevClouds = OptionAccess.getObject(mc.options, "cloudStatus");
        snapshotTaken = true;
    }

    private void applyPreset() {
        if (mc.options == null) return;
        if (renderDistanceCap.get() > 0 && mc.options.renderDistance().get() > renderDistanceCap.get()) {
            mc.options.renderDistance().set(renderDistanceCap.get());
        }
        if (biomeBlendCap.get() >= 0) {
            OptionAccess.setInt(mc.options, "biomeBlendRadius", biomeBlendCap.get());
        }
        OptionAccess.setDouble(mc.options, "entityDistanceScaling", entityDistanceScale.get());
        if (disableFovEffects.get()) {
            mc.options.fovEffectScale().set(0.0);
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
        if (prevRenderDist != null) mc.options.renderDistance().set(prevRenderDist);
        if (prevBiomeBlend != null) OptionAccess.setInt(mc.options, "biomeBlendRadius", prevBiomeBlend);
        if (prevEntityDistScale != null) OptionAccess.setDouble(mc.options, "entityDistanceScaling", prevEntityDistScale);
        if (prevFovScale != null) mc.options.fovEffectScale().set(prevFovScale);
        if (prevBobView != null) mc.options.bobView().set(prevBobView);
        if (prevShadows != null) OptionAccess.setBool(mc.options, "entityShadows", prevShadows);
        if (prevClouds != null) OptionAccess.setObject(mc.options, "cloudStatus", prevClouds);
        snapshotTaken = false;
    }

    @EventHandler
    private void onParticle(ParticleEvent event) {
        if (cancelParticles.get()) event.cancel();
    }

    @EventHandler
    private void onRenderBlockEntity(RenderBlockEntityEvent event) {
        if (skipBlockEntities.get()) event.cancel();
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (!autoGcOnHighRam.get()) return;
        long now = java.lang.System.currentTimeMillis();
        if (now - lastGcMs < 45_000L) return;
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        long max = Math.max(1L, rt.maxMemory());
        if ((used * 100L) / max >= ramThresholdPercent.get()) {
            java.lang.System.gc();
            lastGcMs = now;
        }
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (isActive()) toggle();
    }
}
