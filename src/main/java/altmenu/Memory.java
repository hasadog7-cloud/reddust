package altmenu;

/** Yeni karakter acilirken oyunun olculen bellegine bakip uyarir; engellemez. */
final class Memory {
    private Memory() {}

    static synchronized void report(String line) {
        Runtime rt = Runtime.getRuntime();
        String text = java.time.LocalDateTime.now().withNano(0) + "  " + line + "  oyun RAM "
            + ((rt.totalMemory() - rt.freeMemory()) >> 20) + "/" + (rt.maxMemory() >> 20) + " MB\n";
        try {
            var file = ConfigPaths.resolve("altmenu-ram.txt");
            var oldFile = ConfigPaths.resolve("altmenu-ram-eski.txt");
            // 1 MB'ı geçince eskisi ayrılır, en fazla iki dosya kalır
            if (java.nio.file.Files.exists(file) && java.nio.file.Files.size(file) > 1 << 20)
                java.nio.file.Files.move(file, oldFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            java.nio.file.Files.writeString(file,
                text, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception e) { Log.error("Memory", e); }
    }

    static void check() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        if (used < rt.maxMemory() / 100 * 85) return;
        String text = "RAM " + (used >> 20) + " / " + (rt.maxMemory() >> 20) + " MB";
        Notify.show("Bellek az", text);
        Log.add("Uyarı: bellek az, " + text);
    }
}
