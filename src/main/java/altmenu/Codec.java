package altmenu;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Paket okuma/yazma yardimcilari. */
final class Codec {
    private Codec() {}

    /** Ceviri anahtari cozucu; oyun acilirken AltMenu baglar, testlerde anahtar oldugu gibi kalir. */
    static java.util.function.UnaryOperator<String> translate = k -> k;

    static final int MAX_PACKET_BYTES = 8 << 20;
    static final int MAX_STRING_BYTES = 1 << 20;
    static final int MAX_NBT_ELEMENTS = 1 << 20;

    /** Bozuk veri bellegi tasirmasin. */
    static int size(int n) throws IOException {
        if (n <= 0 || n > MAX_PACKET_BYTES) throw new IOException("Bozuk paket boyutu: " + n);
        return n;
    }

    /** Paket basindaki VarInt kimligini guvenli okur; bos veya bozuksa -1 doner. */
    static int packetId(byte[] raw) {
        if (raw == null || raw.length == 0) return -1;
        int v = 0;
        for (int i = 0, shift = 0; i < raw.length && shift < 35; i++, shift += 7) {
            int b = raw[i] & 0xFF;
            v |= (b & 0x7F) << shift;
            if (b < 128) return v;
        }
        return -1;
    }

    /** VarInt'in kac bayt tuttugunu dondurur. */
    static int varIntLength(int v) {
        int n = 1;
        while ((v & ~0x7F) != 0) { v >>>= 7; n++; }
        return n;
    }

    static void varInt(DataOutputStream d, int v) throws IOException {
        while ((v & ~0x7F) != 0) { d.writeByte((v & 0x7F) | 0x80); v >>>= 7; }
        d.writeByte(v);
    }
    static int readVarInt(DataInputStream d) throws IOException {
        int v = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = d.readUnsignedByte();
            v |= (b & 0x7F) << shift;
            if (b < 128) return v;
        }
        throw new IOException("Bozuk paket");
    }
    static void string(DataOutputStream d, String s) throws IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        varInt(d, b.length);
        d.write(b);
    }
    static String string(DataInputStream d) throws IOException {
        int n = readVarInt(d);
        if (n < 0 || n > MAX_STRING_BYTES) throw new IOException("Bozuk metin boyutu: " + n);
        byte[] b = new byte[n];
        d.readFully(b);
        return new String(b, StandardCharsets.UTF_8);
    }
    static void uuid(DataOutputStream d, UUID u) throws IOException {
        d.writeLong(u.getMostSignificantBits());
        d.writeLong(u.getLeastSignificantBits());
    }

    static Object nbt(DataInputStream d, int type) throws IOException {
        switch (type) {
            case 1: return d.readByte();
            case 2: return d.readShort();
            case 3: return d.readInt();
            case 4: return d.readLong();
            case 5: return d.readFloat();
            case 6: return d.readDouble();
            case 8: return d.readUTF();
            case 7: case 11: case 12: {
                int count = d.readInt();
                int elem = type == 7 ? 1 : type == 11 ? 4 : 8;
                if (count < 0 || count > MAX_NBT_ELEMENTS / elem) throw new IOException("Bozuk NBT dizi boyutu: " + count);
                d.skipNBytes((long) count * elem);
                return "";
            }
            case 9: {
                int item = d.readByte(), n = d.readInt();
                if (n < 0 || n > MAX_NBT_ELEMENTS) throw new IOException("Bozuk NBT liste boyutu: " + n);
                List<Object> list = new ArrayList<>(Math.min(n, 64));
                for (int i = 0; i < n; i++) list.add(nbt(d, item));
                return list;
            }
            case 10: {
                Map<String, Object> map = new HashMap<>();
                for (int t = d.readByte(); t != 0; t = d.readByte()) { String k = d.readUTF(); map.put(k, nbt(d, t)); }
                return map;
            }
            default: return "";
        }
    }
    static String text(Object o) {
        if (o instanceof List<?> l) {
            StringBuilder b = new StringBuilder();
            for (Object e : l) b.append(text(e));
            return b.toString();
        }
        if (!(o instanceof Map<?, ?> m)) return String.valueOf(o);
        String s = "";
        if (m.containsKey("text")) s = text(m.get("text"));
        else if (m.containsKey("")) s = text(m.get(""));
        else if (m.containsKey("translate")) {
            String key = String.valueOf(m.get("translate"));
            s = translate.apply(key);
            List<?> args = m.get("with") instanceof List<?> l ? l : List.of();
            int next = 0;
            var found = java.util.regex.Pattern.compile("%(?:(\\d+)\\$)?s").matcher(s);
            StringBuilder out = new StringBuilder();
            while (found.find()) {
                int i = found.group(1) == null ? next++ : Integer.parseInt(found.group(1)) - 1;
                found.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(i >= 0 && i < args.size() ? text(args.get(i)) : ""));
            }
            s = found.appendTail(out).toString();
            if (s.equals(key)) for (Object a : args) s += " " + text(a);
        }
        if (m.containsKey("extra")) s += text(m.get("extra"));
        return s;
    }
}
