/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.render.blockesp;

import meteordevelopment.meteorclient.utils.render.RenderUtils;
import java.util.HashMap;
import java.util.Comparator;
import java.util.ArrayList;
import org.joml.Vector3d;
import meteordevelopment.meteorclient.utils.render.ScreenMarker;
import meteordevelopment.meteorclient.utils.render.NametagUtils;
import meteordevelopment.meteorclient.renderer.Renderer2D;
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.BlockUpdateEvent;
import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.render.color.RainbowColors;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BlockESP extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    // General

    private final Setting<List<Block>> blocks = sgGeneral.add(new BlockListSetting.Builder()
        .name("blocks")
        .description("Blocks to search for.")
        .onChanged(_ -> {
            if (isActive() && Utils.canUpdate()) onActivate();
        })
        .build()
    );

    private final Setting<ESPBlockData> defaultBlockConfig = sgGeneral.add(new GenericSetting.Builder<ESPBlockData>()
        .name("default-block-config")
        .description("Default block config.")
        .defaultValue(
            new ESPBlockData(
                ShapeMode.Lines,
                new SettingColor(0, 255, 200),
                new SettingColor(0, 255, 200, 25),
                true,
                new SettingColor(0, 255, 200, 125)
            )
        )
        .build()
    );

    private final Setting<Map<Block, ESPBlockData>> blockConfigs = sgGeneral.add(new BlockDataSetting.Builder<ESPBlockData>()
        .name("block-configs")
        .description("Config for each block.")
        .defaultData(defaultBlockConfig)
        .build()
    );

    private final Setting<Boolean> tracers = sgGeneral.add(new BoolSetting.Builder()
        .name("tracers")
        .description("Render tracer lines.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Integer> maxPerType = sgGeneral.add(new IntSetting.Builder()
        .name("max-per-type")
        .description("Her blok turu icin en fazla kac blok cizilsin, en yakindan baslar. 0 = sinirsiz.")
        .defaultValue(0)
        .min(0)
        .sliderRange(0, 200)
        .build()
    );

    private final Setting<TracerStyle> tracerStyle = sgGeneral.add(new EnumSetting.Builder<TracerStyle>()
        .name("tracer-style")
        .description("Cizgi: her bloga cizgi. Ok: her blok turu icin yalnizca en yakinina ok ve mesafe.")
        .defaultValue(TracerStyle.Cizgi)
        .visible(tracers::get)
        .build()
    );

    private final List<ESPBlock> limited = new ArrayList<>();
    private final List<ESPBlock> arrowTargets = new ArrayList<>();
    private int ticks;

    private final BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();

    private final Long2ObjectMap<ESPChunk> chunks = new Long2ObjectOpenHashMap<>();
    private final Set<ESPGroup> groups = new ReferenceOpenHashSet<>();
    private final ExecutorService workerThread = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task);
        t.setDaemon(true);
        return t;
    });

    private DimensionType lastDimension;

    public BlockESP() {
        super(Categories.Render, "block-esp", "Renders specified blocks through walls.", "search");

        RainbowColors.register(this::onTickRainbow);
    }

    @Override
    public void onActivate() {
        synchronized (chunks) {
            chunks.clear();
            groups.clear();
        }
        limited.clear();
        arrowTargets.clear();

        for (ChunkAccess chunk : Utils.chunks()) {
            searchChunk(chunk);
        }

        lastDimension = mc.level.dimensionType();
    }

    @Override
    public void onDeactivate() {
        synchronized (chunks) {
            chunks.clear();
            groups.clear();
        }
        limited.clear();
        arrowTargets.clear();
    }

    private void onTickRainbow() {
        if (!isActive()) return;

        defaultBlockConfig.get().tickRainbow();
        for (ESPBlockData blockData : blockConfigs.get().values()) blockData.tickRainbow();
    }

    ESPBlockData getBlockData(Block block) {
        ESPBlockData blockData = blockConfigs.get().get(block);
        return blockData == null ? defaultBlockConfig.get() : blockData;
    }

    private void updateChunk(int x, int z) {
        ESPChunk chunk = chunks.get(ChunkPos.pack(x, z));
        if (chunk != null) chunk.update();
    }

    private void updateBlock(int x, int y, int z) {
        ESPChunk chunk = chunks.get(ChunkPos.pack(x >> 4, z >> 4));
        if (chunk != null) chunk.update(x, y, z);
    }

    public ESPBlock getBlock(int x, int y, int z) {
        ESPChunk chunk = chunks.get(ChunkPos.pack(x >> 4, z >> 4));
        return chunk == null ? null : chunk.get(x, y, z);
    }

    public ESPGroup newGroup(Block block) {
        synchronized (chunks) {
            ESPGroup group = new ESPGroup(block);
            groups.add(group);
            return group;
        }
    }

    public void removeGroup(ESPGroup group) {
        synchronized (chunks) {
            groups.remove(group);
        }
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        searchChunk(event.chunk());
    }

    private void searchChunk(ChunkAccess chunk) {
        workerThread.submit(() -> {
            if (!isActive()) return;
            ESPChunk schunk = ESPChunk.searchChunk(chunk, blocks.get());

            if (schunk.size() > 0) {
                synchronized (chunks) {
                    chunks.put(chunk.getPos().pack(), schunk);
                    schunk.update();

                    // Update neighbour chunks
                    updateChunk(chunk.getPos().x() - 1, chunk.getPos().z());
                    updateChunk(chunk.getPos().x() + 1, chunk.getPos().z());
                    updateChunk(chunk.getPos().x(), chunk.getPos().z() - 1);
                    updateChunk(chunk.getPos().x(), chunk.getPos().z() + 1);
                }
            }
        });
    }

    @EventHandler
    private void onBlockUpdate(BlockUpdateEvent event) {
        // Minecraft probably reuses the event.pos BlockPos instance because it causes problems when trying to use it inside another thread
        int bx = event.pos.getX();
        int by = event.pos.getY();
        int bz = event.pos.getZ();

        int chunkX = bx >> 4;
        int chunkZ = bz >> 4;
        long key = ChunkPos.pack(chunkX, chunkZ);

        boolean added = blocks.get().contains(event.newState.getBlock()) && !blocks.get().contains(event.oldState.getBlock());
        boolean removed = !added && !blocks.get().contains(event.newState.getBlock()) && blocks.get().contains(event.oldState.getBlock());

        if (added || removed) {
            workerThread.submit(() -> {
                synchronized (chunks) {
                    ESPChunk chunk = chunks.get(key);

                    if (chunk == null) {
                        chunk = new ESPChunk(chunkX, chunkZ);
                        if (chunk.shouldBeDeleted()) return;

                        chunks.put(key, chunk);
                    }

                    blockPos.set(bx, by, bz);

                    if (added) chunk.add(blockPos);
                    else chunk.remove(blockPos);

                    // Update neighbour blocks
                    for (int x = -1; x < 2; x++) {
                        for (int z = -1; z < 2; z++) {
                            for (int y = -1; y < 2; y++) {
                                if (x == 0 && y == 0 && z == 0) continue;

                                updateBlock(bx + x, by + y, bz + z);
                            }
                        }
                    }
                }
            });
        }
    }

    @EventHandler
    private void onPostTick(TickEvent.Post event) {
        DimensionType dimension = mc.level.dimensionType();

        if (lastDimension != dimension) onActivate();
        lastDimension = dimension;

        if (ticks++ % 10 == 0) updateNearest();
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        synchronized (chunks) {
            for (Iterator<ESPChunk> it = chunks.values().iterator(); it.hasNext(); ) {
                ESPChunk chunk = it.next();

                if (chunk.shouldBeDeleted()) {
                    workerThread.submit(() -> {
                        for (ESPBlock block : chunk.blocks.values()) {
                            block.group.remove(block, false);
                            block.loaded = false;
                        }
                    });

                    it.remove();
                } else if (maxPerType.get() == 0) chunk.render(event);
            }

            if (maxPerType.get() > 0) {
                for (ESPBlock block : limited) {
                    if (block.loaded) block.render(event);
                }
            }

            if (tracers.get() && !useArrows() && maxPerType.get() > 0) {
                for (ESPBlock block : limited) {
                    if (block.group == null) continue;
                    ESPBlockData data = getBlockData(block.group.block);
                    if (data.tracer) event.renderer.line(RenderUtils.center.x, RenderUtils.center.y, RenderUtils.center.z, block.x + 0.5, block.y + 0.5, block.z + 0.5, data.tracerColor);
                }
            }

            if (tracers.get() && !useArrows() && maxPerType.get() == 0) {
                for (ESPGroup group : groups) {
                    group.render(event);
                }
            }
        }
    }

    private void updateNearest() {
        limited.clear();
        arrowTargets.clear();
        if (maxPerType.get() == 0 && !useArrows()) return;

        Map<Block, List<ESPBlock>> byType = new HashMap<>();
        synchronized (chunks) {
            for (ESPChunk chunk : chunks.values()) {
                if (chunk.blocks == null) continue;
                for (ESPBlock block : chunk.blocks.values()) {
                    if (block.group != null) byType.computeIfAbsent(block.group.block, _ -> new ArrayList<>()).add(block);
                }
            }
        }

        for (List<ESPBlock> list : byType.values()) {
            list.sort(Comparator.comparingDouble(this::distanceTo));
            if (maxPerType.get() > 0) limited.addAll(list.subList(0, Math.min(maxPerType.get(), list.size())));
            arrowTargets.add(list.getFirst());
        }

        arrowTargets.sort(Comparator.comparingDouble(this::distanceTo));
    }

    private double distanceTo(ESPBlock block) {
        return mc.player.distanceToSqr(block.x + 0.5, block.y + 0.5, block.z + 0.5);
    }

    @EventHandler
    private void onRender2D(Render2DEvent event) {
        if (!useArrows() || mc.gameRenderer.gameRenderState().guiRenderState.isHudHidden) return;

        double centerX = mc.getWindow().getWidth() / 2.0;
        double centerY = mc.getWindow().getHeight() / 2.0;
        List<Double> used = new ArrayList<>();

        for (ESPBlock block : arrowTargets) {
            if (block.group == null || !getBlockData(block.group.block).tracer) continue;

            Vector3d projection = new Vector3d(block.x + 0.5, block.y + 0.5, block.z + 0.5);
            NametagUtils.to2D(projection, 1, false, true);
            double angle = Math.atan2(projection.y - centerY, projection.x - centerX);
            double cos = Math.cos(angle), sin = Math.sin(angle);

            // arrows pointing the same way get longer so that they and their labels stay apart
            double radius = 90;
            for (double other : used) {
                if (Math.abs(Math.atan2(Math.sin(angle - other), Math.cos(angle - other))) < 0.4) radius += 80;
            }
            used.add(angle);
            SettingColor color = getBlockData(block.group.block).tracerColor;

            double tipX = centerX + cos * radius, tipY = centerY + sin * radius;
            Renderer2D.COLOR.begin();
            Renderer2D.COLOR.triangle(
                tipX, tipY,
                tipX - cos * 18 - sin * 9, tipY - sin * 18 + cos * 9,
                tipX - cos * 18 + sin * 9, tipY - sin * 18 - cos * 9,
                color
            );
            Renderer2D.COLOR.render();

            String string = block.group.block.getName().getString() + " " + Math.round(Math.sqrt(distanceTo(block))) + "m";
            ScreenMarker.label(event, centerX + cos * (radius + 40), centerY + sin * (radius + 40), string, color);
        }
    }

    private boolean useArrows() {
        return tracers.get() && tracerStyle.get() == TracerStyle.Ok;
    }

    public enum TracerStyle {
        Cizgi,
        Ok
    }

    @Override
    public String getInfoString() {
        return "%s groups".formatted(groups.size());
    }
}
