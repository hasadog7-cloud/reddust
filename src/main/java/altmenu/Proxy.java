package altmenu;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** Oyun 127.0.0.1'e baglanir; secili karakterin acik sunucu baglantisina aktarilir. */
class Proxy {
    private static ServerSocket server;
    static volatile Bot selected;
    private static volatile long openUntil;

    /** Sadece Gecis'e dokununca, kisa sure icin tek baglanti kabul edilir. */
    static void open(Bot bot) { selected = bot; openUntil = System.currentTimeMillis() + 45000; }

    static synchronized int port() throws IOException {
        if (server == null) {
            server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            thread(() -> {
                while (true) {
                    try {
                        Socket s = server.accept();
                        if (System.currentTimeMillis() > openUntil) {
                            Log.add("Aracı: bağlantı reddedildi (süre doldu ya da ikinci bağlantı)");
                            s.close(); continue;
                        }
                        Log.add("Aracı: bağlantı kabul edildi");
                        openUntil = 0;
                        thread(() -> new Client(s).run());
                    }
                    catch (IOException e) { return; }
                }
            });
        }
        return server.getLocalPort();
    }

    private static void thread(Runnable r) { Thread t = new Thread(r); t.setDaemon(true); t.start(); }

    /** Kaynak paketi sonucunu kayda yazar; basarisizsa uyarir. */
    static void packResult(String name, int result) {
        if (result == 3 || result == 4) return;
        String[] text = {"yüklendi", "reddedildi", "indirilemedi", "", "", "adres geçersiz", "yüklenirken hata", "kaldırıldı"};
        String why = result >= 0 && result < text.length ? text[result] : "kod " + result;
        Log.add(name + " kaynak paketi: " + why);
        if (result == 2 || result == 5 || result == 6) Notify.show("Kaynak paketi", why);
    }

    static class Client {
        private final Socket socket;
        private final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
        private DataInputStream in;
        Client(Socket socket) { this.socket = socket; }

        private volatile int stage; // 0 giris, 1 ayar, 2 oyun
        private int playDisconnect;

        /** Oyunda sebebi yazan bir kopma ekrani gosterir. */
        void fail(String why) {
            Log.add("Aracı: " + why);
            try {
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                DataOutputStream d = new DataOutputStream(raw);
                Codec.varInt(d, stage == 0 ? 0 : stage == 1 ? 2 : playDisconnect);
                if (stage == 2 && playDisconnect < 0) { close(); return; }
                String safe = why == null ? "Baglanti hatasi" : why.replace('\n', ' ').replace('\r', ' ');
                if (safe.length() > 500) safe = safe.substring(0, 500);
                if (stage == 0) {
                    byte[] json = ("{\"text\":\"" + safe.replace('"', ' ').replace('\\', ' ') + "\"}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    Codec.varInt(d, json.length);
                    d.write(json);
                } else {
                    d.writeByte(8);
                    d.writeUTF(safe);
                }
                send(raw.toByteArray());
                Thread.sleep(500);
            } catch (Exception ignored) {}
            close();
        }

        void send(byte[] packet) { queue.add(packet); }
        void close() { try { socket.close(); } catch (IOException ignored) {} }

        private byte[] read() throws IOException {
            byte[] b = new byte[Codec.size(Codec.readVarInt(in))];
            in.readFully(b);
            return b;
        }

        /** Paketleri gonderir, oyun yukleyene kadar bekler. Bu sirada oyunun ayar paketini yakalar. */
        private byte[] loadPacks(Bot bot) throws IOException {
            var waiting = bot.sendPacks(this);
            if (waiting.isEmpty()) return null;
            Log.add(bot.name + ": kaynak paketi yükleniyor");
            // uzun indirmede oyun zaman asimina ugramasin (ayar asamasi keep_alive = 4)
            var timer = new java.util.Timer(true);
            timer.schedule(new java.util.TimerTask() {
                @Override public void run() { send(new byte[]{4, 0, 0, 0, 0, 0, 0, 0, 1}); }
            }, 10000, 10000);
            byte[] settings = null;
            try {
                int infoId = bot.configOutId("client_information", 0);
                int packId = bot.configOutId("resource_pack", 6);
                while (!waiting.isEmpty()) {
                    byte[] b = read();
                    int pid = Codec.packetId(b);
                    if (pid == infoId) settings = b;
                    if (pid != packId) continue;
                    int off = Codec.varIntLength(pid);
                    if (b.length - off < 17) continue;
                    var p = new DataInputStream(new java.io.ByteArrayInputStream(b, off, b.length - off));
                    var id = new java.util.UUID(p.readLong(), p.readLong());
                    int result = Codec.readVarInt(p);
                    packResult(bot.name, result);
                    if (result != 3 && result != 4) waiting.remove(id); // 3 kabul, 4 indirildi: henuz bitmedi
                }
            } finally { timer.cancel(); }
            return settings;
        }

        /** Oyun <-> sunucu: oyun asamasi ve (sunucu degisiminde) ayar asamasi. */
        private void relay(Bot bot) throws IOException {
            int configAck = bot.outId("configuration_acknowledged");
            int knownPacks = bot.configOutId("select_known_packs", 7);
            int finishConfig = bot.configOutId("finish_configuration", 3);
            while (true) {
                byte[] b = read();
                int pid = Codec.packetId(b);
                if (stage == 1) {
                    // bilinen paket yok de: sunucu tum veriyi gondersin, sonraki geciste lazim
                    if (pid == knownPacks) b = BotBase.packet(knownPacks, d -> Codec.varInt(d, 0));
                    bot.forward(b);
                    if (pid == finishConfig) { stage = 2; Log.add(bot.name + ": dünyaya girildi"); }
                } else {
                    bot.fromClient(b);
                    if (pid == configAck) stage = 1;
                }
            }
        }

        /** Ilk giris: oyun sunucuyla bastan sona kendisi konusur. */
        private void live(Bot bot) throws IOException {
            Log.add(bot.name + ": elle giriş başladı, doğrulamayı sen geç");
            bot.startManual(this);
            byte[] b = read();
            while (Codec.packetId(b) != 3) b = read();
            bot.forward(b);
            stage = 1;
            relay(bot);
        }

        void run() {
            Bot bot = selected;
            Thread writer = null;
            try {
                socket.setTcpNoDelay(true);
                in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
                byte[] hand = read();
                if (bot == null || hand.length == 0 || hand[hand.length - 1] != 2) {
                    Log.add("Aracı: el sıkışma reddedildi (tür " + (hand.length == 0 ? -1 : hand[hand.length - 1]) + ")");
                    return;
                }
                read(); // login hello
                playDisconnect = bot.disconnectId();
                writer = new Thread(() -> {
                    try {
                        while (true) {
                            byte[] b = queue.take();
                            Codec.varInt(out, b.length);
                            out.write(b);
                            if (queue.isEmpty()) out.flush();
                        }
                    } catch (Exception e) { close(); }
                });
                writer.start();
                if (bot.manual) { live(bot); return; }
                Log.add(bot.name + " 1/4: oyun aracıya bağlandı, sunucu bekleniyor");
                for (int i = 0; i < 200 && !bot.ready() && bot.online(); i++) Thread.sleep(100);
                if (!bot.ready()) { fail("Karakter baglanamadi: " + bot.reason); return; }
                Log.add(bot.name + " 2/4: karakter hazır, ayarlar yükleniyor");
                byte[] loginOk;
                synchronized (bot.cache) { loginOk = bot.cache.loginOk; }
                if (loginOk == null) { fail("Karakter giris kaydi bulunamadi"); return; }
                send(loginOk);
                stage = 1;
                while (Codec.packetId(read()) != 3) {}
                int epoch;
                synchronized (bot.cache) { epoch = bot.epoch(); bot.cache.config.forEach(this::send); }
                byte[] settings = Settings.textures() ? loadPacks(bot) : null;
                int finishConfig = bot.configOutId("finish_configuration", 3);
                int infoId = bot.configOutId("client_information", 0);
                send(BotBase.packet(finishConfig, d -> {}));
                for (byte[] b = read(); Codec.packetId(b) != finishConfig; b = read()) if (Codec.packetId(b) == infoId) settings = b;
                stage = 2;
                if (!bot.online()) { fail("Sunucu baglantisi: " + bot.reason); return; }
                Log.add(bot.name + " 3/4: dünya yükleniyor");
                if (!bot.attach(this, epoch)) { fail("Sunucu geçiş sırasında dünya değiştirdi, tekrar Geç'e dokun"); return; }
                Log.add(bot.name + " 4/4: dünya gönderildi");
                if (settings != null) bot.settings(settings);
                relay(bot);
            } catch (EOFException e) {
                // oyun kendi kapatti: hata degil
                Log.add("Oyun bağlantıyı kapattı (aşama " + stage + ")" + (bot == null ? "" : " " + bot.name));
            } catch (Exception e) {
                Log.error("aracı aşama " + stage + (bot == null ? "" : " " + bot.name), e);
                if (!socket.isClosed()) fail("Aktarma hatasi (asama " + stage + "): " + e.getClass().getSimpleName() + ": " + e.getMessage());
            } finally {
                if (bot != null) bot.detach(this);
                if (writer != null) writer.interrupt();
                close();
            }
        }
    }
}
