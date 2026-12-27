package altmenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Collection;

/** Config dosyalarini gecici dosyaya yazip atomik olarak degistirir. */
final class AtomicFiles {
    private AtomicFiles() {}

    static void writeString(Path file, String content) throws IOException {
        writeBytes(file, content.getBytes(StandardCharsets.UTF_8));
    }

    static void writeLines(Path file, Collection<? extends CharSequence> lines) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (CharSequence line : lines) sb.append(line).append(System.lineSeparator());
        writeString(file, sb.toString());
    }

    static void writeBytes(Path file, byte[] data) throws IOException {
        Path dir = file.getParent();
        if (dir != null) Files.createDirectories(dir);
        Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
        Files.write(tmp, data, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
