package meteordevelopment.meteorclient.systems.servers;

import altmenu.Hand;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.game.GameJoinedEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.systems.System;
import meteordevelopment.meteorclient.systems.Systems;
import meteordevelopment.meteorclient.systems.hud.Hud;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.nbt.CompoundTag;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.util.*;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * One saved setup (modules + HUD) per server; all singleplayer worlds share one.
 * Templates are setups the player saves by name.
 */
public class ServerProfiles extends System<ServerProfiles> {
    public static final String SINGLEPLAYER = "tek-oyunculu";

    private static final File ROOT = new File(MeteorClient.FOLDER, "server-profiles");
    private static final File SERVERS = new File(ROOT, "servers");
    private static final File TEMPLATES = new File(ROOT, "templates");
    private static final File BACKUPS = new File(ROOT, "backups");

    private String current = "";
    private final Map<String, String> applied = new HashMap<>();

    private boolean vanilla;
    private boolean vanillaHud;
    private final Set<String> vanillaModules = new HashSet<>();

    public ServerProfiles() {
        super("server-profiles");
    }

    public static ServerProfiles get() {
        return Systems.get(ServerProfiles.class);
    }

    public String current() {
        return current;
    }

    public String appliedTemplate() {
        return applied.get(current);
    }

    public List<String> servers() {
        return folders(SERVERS);
    }

    public List<String> templates() {
        return folders(TEMPLATES);
    }

    private static List<String> folders(File parent) {
        List<String> names = new ArrayList<>();
        File[] files = parent.listFiles(File::isDirectory);
        if (files != null) for (File file : files) names.add(file.getName());
        Collections.sort(names);
        return names;
    }

    public static String clean(String name) {
        String cleaned = name.strip().replaceAll("[^\\p{L}\\p{N}._ -]", "_");
        return cleaned.startsWith(".") ? "_" + cleaned : cleaned;
    }

    // Join and leave

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onGameJoined(GameJoinedEvent event) {
        String key = key();
        if (key == null || key.equals(current)) return;

        Modules modules = Modules.get();
        modules.setSwitching(true);
        try {
            // Never carry the temporary vanilla state into another server
            if (vanilla) restoreFromVanilla();
            if (!current.isEmpty()) write(new File(SERVERS, current));

            boolean first = current.isEmpty();
            current = key;
            File folder = new File(SERVERS, key);

            if (folder.isDirectory()) read(folder);
            // The very first server keeps the existing setup, later new ones start clean
            else if (!first) allOff();

            write(folder);
            save();
        } finally {
            modules.setSwitching(false);
        }
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        if (!current.isEmpty() && !vanilla) write(new File(SERVERS, current));
        save();
    }

    private String key() {
        if (mc.isLocalServer()) return SINGLEPLAYER;

        String name = Utils.getWorldName().toLowerCase(Locale.ROOT);
        // AltMenu takes a background character over through a local address: keep the setup
        if (name.isEmpty() || name.startsWith("127.0.0.1") || name.startsWith("localhost")) return null;

        return clean(name);
    }

    // Vanilla mode

    public boolean isVanilla() {
        return vanilla;
    }

    public void toggleVanilla(List<Module> keep) {
        if (vanilla) restoreFromVanilla();
        else {
            if (!current.isEmpty()) write(new File(SERVERS, current));

            vanillaModules.clear();
            for (Module module : new ArrayList<>(Modules.get().getActive())) {
                if (keep.contains(module)) continue;
                vanillaModules.add(module.name);
                module.disable();
            }

            vanillaHud = Hud.get().active;
            Hud.get().active = false;
            Hand.stopDirect();
            vanilla = true;
        }

        save();
    }

    private void restoreFromVanilla() {
        for (String name : vanillaModules) {
            Module module = Modules.get().get(name);
            if (module != null) module.enable();
        }

        Hud.get().active = vanillaHud;
        vanillaModules.clear();
        vanilla = false;
    }

    // Copy and templates

    public void copyFrom(String server) {
        leaveVanilla();
        read(new File(SERVERS, server));
        applied.remove(current);
        keep();
    }

    public void saveTemplate(String name) {
        leaveVanilla();
        write(new File(TEMPLATES, name));
    }

    /** Uses a template until {@link #closeTemplate()} brings the previous setup back. */
    public void openTemplate(String name) {
        leaveVanilla();
        // Keep the setup from before the first template when switching between templates
        if (!applied.containsKey(current)) write(new File(BACKUPS, current));
        read(new File(TEMPLATES, name));
        applied.put(current, name);
        keep();
    }

    public void closeTemplate() {
        leaveVanilla();
        File backup = new File(BACKUPS, current);
        if (backup.isDirectory()) read(backup);
        applied.remove(current);
        delete(backup);
        keep();
    }

    /** The template's settings stay on this server for good. */
    public void applyTemplate(String name) {
        leaveVanilla();
        read(new File(TEMPLATES, name));
        applied.remove(current);
        delete(new File(BACKUPS, current));
        keep();
    }

    public void deleteTemplate(String name) {
        delete(new File(TEMPLATES, name));
    }

    private void leaveVanilla() {
        if (vanilla) restoreFromVanilla();
    }

    private void keep() {
        write(new File(SERVERS, current));
        save();
    }

    // Files

    private void write(File folder) {
        Modules.get().save(folder);
        Hud.get().save(folder);
    }

    private void read(File folder) {
        Modules.get().load(folder);
        Hud.get().load(folder);
    }

    private void allOff() {
        for (Module module : new ArrayList<>(Modules.get().getActive())) module.disable();
        Hud.get().active = false;
    }

    private void delete(File folder) {
        try {
            FileUtils.deleteDirectory(folder);
        } catch (IOException e) {
            MeteorClient.LOG.error("Could not delete {}", folder.getName(), e);
        }
    }

    @Override
    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("current", current);
        tag.putBoolean("vanilla", vanilla);
        tag.putBoolean("vanillaHud", vanillaHud);

        CompoundTag modules = new CompoundTag();
        for (String name : vanillaModules) modules.putBoolean(name, true);
        tag.put("vanillaModules", modules);

        CompoundTag templates = new CompoundTag();
        applied.forEach(templates::putString);
        tag.put("applied", templates);

        return tag;
    }

    @Override
    public ServerProfiles fromTag(CompoundTag tag) {
        current = tag.getStringOr("current", "");
        vanilla = tag.getBooleanOr("vanilla", false);
        vanillaHud = tag.getBooleanOr("vanillaHud", false);

        vanillaModules.clear();
        for (var entry : tag.getCompoundOrEmpty("vanillaModules").entrySet()) vanillaModules.add(entry.getKey());

        applied.clear();
        CompoundTag templates = tag.getCompoundOrEmpty("applied");
        for (var entry : templates.entrySet()) applied.put(entry.getKey(), templates.getStringOr(entry.getKey(), ""));

        return this;
    }
}
