package altmenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/**
 * Giris komutlarini diskte sifreli tutar. Anahtar config klasorunun DISINDA durur: klasoru paylasmak
 * sifreyi vermez. Bilgisayarin kendisine erisen birine karsi koruma saglamaz.
 */
final class Secret {
    private Secret() {}
    static final String PREFIX = "enc:";

    private static SecretKey key(Path file) throws IOException {
        if (!Files.exists(file)) {
            byte[] k = new byte[32];
            new SecureRandom().nextBytes(k);
            Files.write(file, k, StandardOpenOption.CREATE_NEW);
            try {
                Files.setPosixFilePermissions(file, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException | IOException ignored) {}
        }
        return new SecretKeySpec(Files.readAllBytes(file), "AES");
    }

    static String seal(String text, Path keyFile) throws IOException, GeneralSecurityException {
        byte[] iv = new byte[12];
        new SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(keyFile), new GCMParameterSpec(128, iv));
        byte[] body = c.doFinal(text.getBytes(StandardCharsets.UTF_8));
        byte[] all = Arrays.copyOf(iv, iv.length + body.length);
        System.arraycopy(body, 0, all, iv.length, body.length);
        return PREFIX + Base64.getEncoder().encodeToString(all);
    }

    /** Sifresiz (eski surumden kalan) deger oldugu gibi doner. */
    static String open(String value, Path keyFile) throws IOException, GeneralSecurityException {
        if (!value.startsWith(PREFIX)) return value;
        byte[] all = Base64.getDecoder().decode(value.substring(PREFIX.length()));
        if (all.length < 12 + 16) throw new GeneralSecurityException("Bozuk şifreli değer");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(keyFile), new GCMParameterSpec(128, all, 0, 12));
        return new String(c.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
    }
}
