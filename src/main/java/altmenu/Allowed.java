package altmenu;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Players that do not make a background character leave ("Oyuncu: ÇIK"). Filled by reddustpanel. */
public final class Allowed {
    private Allowed() {}

    private static volatile Set<String> names = Set.of();
    private static volatile Set<UUID> ids = Set.of();

    public static void set(Set<String> allowedNames, Set<UUID> knownIds) {
        Set<String> lower = new java.util.HashSet<>();
        Set<UUID> all = new java.util.HashSet<>(knownIds);
        for (String name : allowedNames) {
            lower.add(name.toLowerCase(Locale.ROOT));
            // the id an offline mode server gives this name
            all.add(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)));
        }
        names = lower;
        ids = all;
    }

    static boolean has(UUID id, String serverName) {
        return ids.contains(id) || (serverName != null && names.contains(serverName.toLowerCase(Locale.ROOT)));
    }
}
