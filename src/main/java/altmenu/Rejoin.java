package altmenu;

import java.util.*;
import java.util.regex.Pattern;

/** Tekrar baglanma kurallari ve giris komutu ayirma (oyundan bagimsiz). */
final class Rejoin {
    private Rejoin() {}

    /** Sunucunun bilerek geri cevirdigi durumlarda tekrar denenmez. */
    private static final String[] FINAL = {"yasak", "whitelist", "white-list", "beyaz liste", "duplicate_login",
        "another location", "başka bir yer", "premium", "captcha", "doğrulama", "idling", "afk", "aktarmak istedi"};

    /** "ban" ayri kelime olarak aranir: "banka" gibi kelimeler sayilmaz. */
    private static final Pattern BAN = Pattern.compile("(?<!\\p{L})((temp|ip)?ban(ned|s)?(?!\\p{L})|banla)");

    static boolean refused(String reason) {
        String low = reason.toLowerCase(Locale.ROOT);
        if (BAN.matcher(low).find()) return true;
        for (String word : FINAL) if (low.contains(word)) return true;
        return false;
    }

    /** Yeterince uzun oyunda kaldiysa sayac sifirlanir. */
    static int attempt(long playedAt, int previous, long now, long stableMs) {
        return playedAt != 0 && now - playedAt >= stableMs ? 0 : previous;
    }

    /** Komutlar ";/" sinirindan ayrilir. */
    static List<String> commands(String value) {
        List<String> out = new ArrayList<>();
        for (String c : value.split(";(?=\\s*/)")) if (!c.isBlank()) out.add(c.trim());
        return out;
    }
}
