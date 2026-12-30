package altmenu;

import java.io.IOException;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

/** Tum AltMenu ayar ve kayit dosyalarini config/altmenu/ altinda toplar; eski dosyalari otomatik tasir. */
final class ConfigPaths {
    private ConfigPaths() {}

    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir();
    static final Path DIR = CONFIG_DIR.resolve("altmenu");

    static Path resolve(String fileName) {
        ensureDir();
        Path target = DIR.resolve(fileName);
        Path legacy = CONFIG_DIR.resolve(fileName);
        if (!Files.exists(target) && Files.exists(legacy)) {
            try {
                try {
                    Files.move(legacy, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(legacy, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                return legacy;
            }
        }
        return target;
    }

    private static void ensureDir() {
        try {
            Files.createDirectories(DIR);
        } catch (IOException ignored) {}
    }
}
