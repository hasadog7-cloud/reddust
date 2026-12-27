package altmenu;

/** Yeni karakter acilirken oyunun olculen bellegine bakip uyarir; engellemez. */
final class Memory {
    private Memory() {}

    static synchronized void report(String line) {
        Runtime rt = Runtime.getRuntime();
        String text = java.time.LocalDateTime.now().withNano(0) + "  " + line + "  oyun RAM "
            + ((rt.totalMemory() - rt.freeMemory()) >> 20) + "/" + (rt.maxMemory() >> 20) + " MB\n";
        try {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
            var file = dir.resolve("altmenu-ram.txt");
            // 1 MB'i gecince eskisi ayrilir, en fazla iki dosya kalir
            if (java.nio.file.Files.exists(file) && java.nio.file.Files.size(file) > 1 << 20)
                java.nio.file.Files.move(file, dir.resolve("altmenu-ram-eski.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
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
