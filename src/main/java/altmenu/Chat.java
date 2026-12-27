package altmenu;

import java.io.*;
import java.util.*;
import java.util.function.Function;
import static altmenu.Codec.*;

/** Sohbet ve baslik paketlerini panel satirina cevirir. */
final class Chat {
    private Chat() {}

    /** Sohbet/komut metnini kontrol karakterlerinden temizler ve 256 karakterle sinirlar. */
    static String sanitize(String s) {
        if (s == null) return "";
        String clean = s.replaceAll("[\r\n\u0000]", "").replaceAll("§.", "").trim();
        return clean.length() > 256 ? clean.substring(0, 256) : clean;
    }

    static String line(String type, DataInputStream p) throws IOException {
        String s = text(nbt(p, p.readByte()));
        return switch (type) {
            case "system_chat" -> p.readBoolean() ? "[Ekran altı] " + s : s;
            case "set_title_text", "set_subtitle_text" -> "[Başlık] " + s;
            case "set_action_bar_text" -> "[Ekran altı] " + s;
            default -> s;
        };
    }

    static String player(DataInputStream p, Function<UUID, String> nameOf) throws IOException {
        readVarInt(p);
        UUID from = new UUID(p.readLong(), p.readLong());
        readVarInt(p);
        if (p.readBoolean()) p.readFully(new byte[256]);
        return "<" + nameOf.apply(from) + "> " + string(p);
    }
}
