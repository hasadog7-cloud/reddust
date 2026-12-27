package altmenu;

import java.io.*;
import java.util.zip.*;

/** Paket cercevesi: uzunluk, sikistirma ve acilim sinirlari. */
final class Frames {
    private Frames() {}

    static byte[] read(DataInputStream in) throws IOException {
        byte[] data = new byte[Codec.size(Codec.readVarInt(in))];
        in.readFully(data);
        return data;
    }

    /** threshold < 0: sikistirma kapali. Acilan veri daima sinirli ve uzunlukla tutarli olmalidir. */
    static byte[] decode(byte[] data, int threshold) throws IOException {
        if (data == null || data.length > Codec.MAX_PACKET_BYTES)
            throw new IOException("Sikistirilmis paket boyutu siniri asildi");
        if (threshold < 0) return data;
        DataInputStream p = new DataInputStream(new ByteArrayInputStream(data));
        int declared = Codec.readVarInt(p);
        if (declared < 0 || declared > Codec.MAX_PACKET_BYTES)
            throw new IOException("Gecersiz acilmis paket boyutu: " + declared);
        if (declared == 0) return readBounded(p, Codec.MAX_PACKET_BYTES);
        try (InflaterInputStream inflater = new InflaterInputStream(p)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(declared, 8192));
            byte[] buffer = new byte[8192];
            int total = 0, n;
            while ((n = inflater.read(buffer)) != -1) {
                if (n == 0) continue;
                total += n;
                if (total > declared || total > Codec.MAX_PACKET_BYTES)
                    throw new IOException("Sikistirma acilimi bildirilen boyutu asti");
                out.write(buffer, 0, n);
            }
            if (total != declared) throw new IOException("Sikistirilmis paket uzunlugu uyusmuyor");
            return out.toByteArray();
        } catch (ZipException e) {
            throw new IOException("Bozuk sikistirilmis paket", e);
        }
    }

    private static byte[] readBounded(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0, n;
        while ((n = in.read(buffer)) != -1) {
            if (n == 0) continue;
            total += n;
            if (total > limit) throw new IOException("Paket boyutu siniri asildi");
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static byte[] encode(byte[] data, int threshold) throws IOException {
        if (data.length > Codec.MAX_PACKET_BYTES) throw new IOException("Giden paket boyutu siniri asildi");
        if (threshold >= 0) {
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            DataOutputStream c = new DataOutputStream(packed);
            if (data.length < threshold) { Codec.varInt(c, 0); c.write(data); }
            else {
                Codec.varInt(c, data.length);
                DeflaterOutputStream z = new DeflaterOutputStream(c);
                z.write(data);
                z.finish();
            }
            data = packed.toByteArray();
        }
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        Codec.varInt(new DataOutputStream(frame), data.length);
        frame.write(data);
        return frame.toByteArray();
    }
}
