/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.misc;

import java.util.HashMap;
import java.util.Map;

/** Turkish texts shown in the menu. Settings and config files keep the English names. */
public class Turkish {
    private static final Map<String, String[]> MODULES = new HashMap<>();

    public static String title(String module, String fallback) {
        String[] text = MODULES.get(module);
        return text != null ? text[0] : fallback;
    }

    public static String description(String module, String fallback) {
        String[] text = MODULES.get(module);
        return text != null ? text[1] : fallback;
    }

    /** Category and tab names. */
    public static String label(String name) {
        return switch (name) {
            case "Combat" -> "Savaş";
            case "Player" -> "Oyuncu";
            case "Movement" -> "Hareket";
            case "Render" -> "Görünüm";
            case "World" -> "Dünya";
            case "Misc" -> "Diğer";
            case "Modules" -> "Modüller";
            case "Config" -> "Ayarlar";
            case "GUI" -> "Tema";
            case "HUD" -> "Ekran";
            case "Friends" -> "Arkadaşlar";
            case "Macros" -> "Makrolar";
            case "Profiles" -> "Profiller";
            case "Servers" -> "Sunucular";
            default -> name;
        };
    }


    private static final Map<String, String> SETTINGS = new HashMap<>();
    private static final Map<String, String> WORDS = new HashMap<>();

    /** Ayar grubu adlarını Türkçeleştirir. */
    public static String group(String name) {
        if (name == null) return "";
        return switch (name) {
            case "General" -> "Genel";
            case "Render" -> "Çizim";
            case "Colors" -> "Renkler";
            case "World" -> "Dünya";
            case "Filter" -> "Filtre";
            case "Longer Chat" -> "Uzun Sohbet";
            case "Prefix" -> "Önek";
            case "Suffix" -> "Sonek";
            case "Sorting" -> "Sıralama";
            case "Anti Drop" -> "Düşürme Engeli";
            case "Auto Drop" -> "Otomatik Atma";
            case "Steal and Dump" -> "Al ve Boşalt";
            case "Auto Steal" -> "Otomatik Alma";
            case "Totem Pops" -> "Totem Patlamaları";
            case "Visual Range" -> "Görüş Alanı";
            case "Pearl" -> "İnci";
            case "Joins/Leaves" -> "Giriş / Çıkış";
            case "Events" -> "Olaylar";
            case "Actions" -> "Eylemler";
            case "Messages" -> "Mesajlar";
            case "Threshold" -> "Eşik";
            case "Whitelist" -> "Beyaz Liste";
            case "Blocks" -> "Bloklar";
            case "Entities" -> "Varlıklar";
            case "Yaw" -> "Yatay Açı (Yaw)";
            case "Pitch" -> "Dikey Açı (Pitch)";
            case "Previews" -> "Önizlemeler";
            case "Other" -> "Diğer";
            case "Hide Flags" -> "Bilgi Gizleme";
            case "Scrolling" -> "Kaydırma";
            case "Arrows" -> "Oklar";
            case "Players" -> "Oyuncular";
            case "Items" -> "Eşyalar";
            case "Overlay" -> "Ekran Kaplaması";
            case "HUD" -> "Ekran (HUD)";
            case "Entity" -> "Varlık";
            case "Appearance" -> "Görünüm";
            case "Tracer" -> "Takip Çizgisi";
            case "Sky" -> "Gökyüzü";
            default -> name;
        };
    }

    /** Ayar başlığını Türkçeleştirir; iç config anahtarı İngilizce kalır. */
    public static String settingTitle(String name, String fallback) {
        if (name == null || name.isEmpty()) return fallback;
        String exact = SETTINGS.get(name);
        if (exact != null) return exact;
        String[] parts = name.split("-");
        if (parts.length == 0) return fallback;
        boolean translated = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String raw = parts[i].toLowerCase(java.util.Locale.ROOT);
            String w = WORDS.get(raw);
            if (w != null) {
                translated = true;
            } else {
                w = raw.isEmpty() ? "" : Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
            }
            if (i > 0 && !w.isEmpty()) sb.append(' ');
            sb.append(w);
        }
        return translated ? sb.toString() : fallback;
    }

    private static void s(String key, String label) {
        SETTINGS.put(key, label);
    }

    private static void w(String en, String tr) {
        WORDS.put(en, tr);
    }

    private static void add(String module, String title, String description) {
        MODULES.put(module, new String[] { title, description });
    }

    static {
        add("auto-log", "Otomatik Çıkış", "Canın azalınca, totemin bitince ya da yabancı biri yaklaşınca sunucudan çıkar.");
        add("vanilla", "Vanilya", "Dokununca hileler ve ekran yazıları kapanır. Tekrar dokununca eski halin geri gelir.");
        add("afk-mode", "AFK Tasarruf Modu", "AFK kalırken FPS, görüş mesafesi, ses ve efektleri kısarak RAM ve CPU kullanımını düşürür.");
        add("performance-mode", "Performans Modu", "Oynanışı bozmadan parçacık, bulut, gölge ve uzak çizim yükünü kısar.");
        add("altmenu", "AltMenu", "Sol tık: hesap menüsünü açar. Sağ tık: tuşlar ve karakterin kaçmayacağı arkadaşlar.");
        add("ambience", "Ortam Renkleri", "Gökyüzü, sis, yaprak gibi çevre öğelerinin rengini değiştirir. Yalnızca senin ekranında.");
        add("anti-afk", "AFK Koruması", "Beklerken küçük hareketler yaparak sunucunun seni atmasını önlemeye çalışır.");
        add("anti-packet-kick", "Paket Atılma Koruması", "Çok büyük paketler yüzünden bağlantının kopmasını önlemeye çalışır.");
        add("auto-clicker", "Otomatik Tıklama", "Senin yerine otomatik tıklar. Farm başında işe yarar; bazı sunucular yasaklar.");
        add("auto-eat", "Otomatik Yemek", "Acıkınca ya da canın azalınca kendiliğinden yemek yer.");
        add("auto-jump", "Otomatik Zıplama", "Sürekli zıplar.");
        add("auto-reconnect", "Yeniden Bağlan", "Sunucudan düşünce otomatik olarak tekrar bağlanır.");
        add("auto-replenish", "Otomatik Doldurma", "Hızlı çubukta ya da elinde azalan eşyayı envanterden tamamlar.");
        add("auto-respawn", "Otomatik Doğma", "Ölünce beklemeden yeniden doğar.");
        add("auto-sign", "Otomatik Tabela", "İlk yazdığın tabelanın yazısını sonraki tabelalara da yazar.");
        add("auto-tool", "Otomatik Alet", "Yaptığın işe en uygun alete kendiliğinden geçer.");
        add("auto-totem", "Otomatik Totem", "Sol eline otomatik totem koyar. Envanterinde totem yoksa işe yaramaz.");
        add("auto-walk", "Otomatik Yürüme", "Kendiliğinden yürür.");
        add("better-chat", "Gelişmiş Sohbet", "Sohbete çeşitli kolaylıklar ekler.");
        add("better-tab", "Gelişmiş Oyuncu Listesi", "Tab listesinde iyileştirmeler yapar.");
        add("better-tooltips", "Ayrıntılı Eşya Bilgisi", "Bazı eşyaların üzerine gelince daha fazla bilgi gösterir.");
        add("blink", "Paket Bekletme", "Hareket bilgini bekletir; kapatınca bir anda ışınlanmış gibi görünürsün. Sunucu fark edebilir.");
        add("block-esp", "Blok Gösterici", "Seçtiğin blokları duvarların arkasından gösterir. İstersen çizgi ya da ok ile.");
        add("block-selection", "Blok Seçim Çerçevesi", "Baktığın bloğun çerçevesinin görünümünü değiştirir.");
        add("boss-stack", "Boss Çubuklarını Topla", "Boss can çubuklarını üst üste toplayıp ekranı sadeleştirir.");
        add("breadcrumbs", "İz Bırakma", "Geçtiğin yolu arkanda bir iz olarak gösterir.");
        add("break-delay", "Kırma Gecikmesi", "İki blok kırma arasındaki beklemeyi değiştirir.");
        add("break-indicators", "Kırma Göstergesi", "Kırılmakta olan bloğun ilerlemesini gösterir.");
        add("camera-tweaks", "Kamera Ayarları", "Üçüncü şahıs kamerasını ayarlamanı sağlar.");
        add("entity-owner", "Sahip Gösterici", "Baktığın evcil hayvan gibi varlıkların sahibinin adını gösterir.");
        add("esp", "Varlık Gösterici", "Seçtiğin canlıları ve varlıkları duvarların arkasından gösterir.");
        add("fake-player", "Sahte Oyuncu", "Deneme için yalnızca senin gördüğün sahte bir oyuncu oluşturur.");
        add("fast-use", "Hızlı Kullanım", "Eşyaları çok daha hızlı kullanır. Sunucu fark edebilir.");
        add("free-look", "Serbest Bakış", "Üçüncü şahısta yönünü değiştirmeden etrafa bakarsın.");
        add("freecam", "Serbest Kamera", "Karakterin yerinde dururken kamerayı gezdirirsin.");
        add("fullbright", "Tam Aydınlık", "Karanlık yerleri aydınlık gösterir.");
        add("gui-move", "Menüde Hareket", "Menü ya da envanter açıkken hareket edebilirsin.");
        add("instant-rebreak", "Anında Tekrar Kırma", "Aynı yere koyulan bloğu anında tekrar kırar.");
        add("inventory-tweaks", "Envanter Araçları", "Envanterle ilgili çeşitli kolaylıklar.");
        add("item-highlight", "Eşya Vurgulama", "Envanter ve sandık ekranlarında seçtiğin eşyaları renklendirir.");
        add("item-physics", "Eşya Fiziği", "Yerdeki eşyalar havada dönmek yerine zeminde durur.");
        add("light-overlay", "Karanlık Noktalar", "Canavar doğabilecek blokları işaretler.");
        add("liquid-interact", "Sıvı Etkileşimi", "Su ve lav ile etkileşime girmene izin verir.");
        add("logout-spots", "Çıkış Noktaları", "Bir oyuncunun oyundan çıktığı yeri kutu ile işaretler.");
        add("message-aura", "Yakındakine Mesaj", "Listendeki bir oyuncu görüş alanına girince ona özel mesaj gönderir.");
        add("middle-click-extra", "Orta Tık İşlevleri", "Orta tıklayınca seçtiğin işlemi yapar.");
        add("name-protect", "İsim Gizleme", "Ekranında oyuncu adlarını ve görünümlerini gizler. Ekran görüntüsü paylaşırken işe yarar.");
        add("nametags", "İsim Etiketleri", "Oyuncu, eşya ve varlıkların üstünde ayrıntılı etiket gösterir.");
        add("no-ghost-blocks", "Hayalet Blok Önleme", "Sunucuda olmayan sahte blokların oluşmasını önlemeye çalışır.");
        add("no-interact", "Etkileşim Engeli", "Seçtiğin blok ve varlıklarla yanlışlıkla etkileşmeni engeller.");
        add("no-mining-trace", "Canlının Arkasını Kaz", "Arada bir canlı olsa bile bloğu kazabilirsin.");
        add("no-render", "Görüntü Kapatma", "Seçtiğin efekt ve öğeleri çizmez. Telefonda performansa yardım edebilir.");
        add("no-rotate", "Bakış Kilidi", "Sunucunun bakış yönünü değiştirmesini engellemeye çalışır.");
        add("notifier", "Bildirimler", "Seçtiğin olayları sana bildirir.");
        add("portals", "Portalda Menü", "Nether portalının içindeyken menüleri kullanabilirsin.");
        add("rotation", "Bakış Sabitleme", "Bakış açını değiştirir ya da sabitler.");
        add("server-spoof", "İstemci Gizleme", "Sunucuya bildirilen istemci adını ve kaynak paketi davranışını değiştirir.");
        add("sneak", "Otomatik Eğilme", "Senin yerine eğilir.");
        add("sound-blocker", "Ses Engelleme", "Seçtiğin sesleri susturur.");
        add("spam", "Tekrarlı Mesaj", "Yazdığın mesajları sohbete tekrar tekrar gönderir. Çoğu sunucuda atılma sebebidir.");
        add("speed-mine", "Hızlı Kazma", "Blokları daha hızlı kazar. Sunucu fark edebilir.");
        add("sprint", "Otomatik Koşma", "Sürekli koşar.");
        add("stash-finder", "Depo Bulucu", "Yüklü alanlardaki sandık yığınlarını arar ve reddustpanel klasörüne kaydeder.");
        add("tracers", "Takip Çizgileri", "Nişangahtan seçtiğin varlıklara çizgi çeker. Stil ayarından ok da seçilebilir.");
        add("trajectories", "Atış Yolu", "Ok, inci gibi fırlatılan eşyaların gideceği yolu gösterir.");
        add("tunnel-esp", "Tünel Gösterici", "Tünelleri vurgular.");
        add("weather-changer", "Hava Durumu", "Hava durumunu yalnızca senin ekranında değiştirir.");
        add("webhook-notify", "Discord Bildirimi", "Seçtiğin olayları kendi Discord webhook adresine gönderir.");
        add("xray", "Xray", "Yalnızca seçtiğin blokları çizer; maden aramak için.");
        add("zoom", "Yakınlaştırma", "Tuşa basılı tutunca görüntüyü yakınlaştırır.");
        // Ayar başlıkları (sık kullanılan ve özel modül ayarları)
        s("afk-fps", "AFK FPS Sınırı");
        s("black-screen", "Koyu Bilgi Ekranı");
        s("mute-sounds", "Tüm Sesleri Sustur");
        s("afk-render-distance", "AFK Görüş Mesafesi");
        s("afk-simulation-distance", "AFK Simülasyon Mesafesi");
        s("disable-clouds", "Bulutları Kapat");
        s("disable-entity-shadows", "Varlık Gölgelerini Kapat");
        s("cancel-particles", "Parçacıkları Kapat");
        s("skip-block-entities", "Blok Varlıklarını Gizle");
        s("auto-gc", "Otomatik Bellek Temizliği");
        s("gc-interval-seconds", "Temizlik Aralığı (sn)");
        s("ram-warning-percent", "RAM Uyarı Eşiği (%)");
        s("disable-bob-view", "Yürüyüş Sarsıntısını Kapat");
        s("disable-fov-effects", "FOV Efektlerini Kapat");
        s("render-distance-cap", "Görüş Mesafesi Üst Sınırı");
        s("biome-blend", "Biyom Geçiş Yumuşatma");
        s("entity-distance-scale", "Varlık Çizim Mesafesi");
        s("auto-gc-on-high-ram", "Yüksek RAM'de Temizle");
        s("ram-threshold-percent", "RAM Temizlik Eşiği (%)");
        s("keep-modules", "Vanilya'da Açık Kalacaklar");
        s("open-key", "Açma Tuşu");
        s("main-account-key", "Ana Hesap Tuşu");
        s("webhook-url", "Webhook Adresi");
        s("send-coordinates", "Koordinat ve Sunucu Gönder");
        s("player-cooldown", "Oyuncu Bekleme Süresi (sn)");
        s("player-in-range", "Oyuncu Görüş Alanında");
        s("player-message", "Oyuncu Mesajı");
        s("totem-pop", "Totem Patlaması");
        s("totem-message", "Totem Mesajı");
        s("disconnect", "Bağlantı Koptu");
        s("disconnect-message", "Kopma Mesajı");
        s("reconnect", "Yeniden Bağlandı");
        s("reconnect-message", "Yeniden Bağlanma Mesajı");
        s("death", "Ölüm");
        s("death-message", "Ölüm Mesajı");
        s("ambient-color", "Ortam Rengi");
        s("animals-color", "Hayvan Rengi");
        s("banners", "Sancaklar");
        s("blacklist", "Kara Liste");
        s("blocks", "Bloklar");
        s("color", "Renk");
        s("cooldown", "Bekleme Süresi");
        s("delay", "Gecikme");
        s("disable-in-creative", "Yaratıcı Modda Kapat");
        s("entities", "Varlıklar");
        s("gamemode", "Oyun Modu");
        s("health", "Can");
        s("ignore-friends", "Arkadaşları Yoksay");
        s("ignore-own", "Kendi Eşyanı Yoksay");
        s("ignore-self", "Kendini Yoksay");
        s("items", "Eşyalar");
        s("jump", "Zıpla");
        s("keybind", "Tuş Ataması");
        s("line-color", "Çizgi Rengi");
        s("max-per-type", "Tür Başına Maksimum");
        s("messages", "Mesajlar");
        s("misc-color", "Diğer Varlık Rengi");
        s("mode", "Mod");
        s("monsters-color", "Canavar Rengi");
        s("name", "İsim");
        s("name-color", "İsim Rengi");
        s("random", "Rastgele");
        s("rotate", "Döndür");
        s("scale", "Ölçek");
        s("shape-mode", "Şekil Modu");
        s("show-friend-colors", "Arkadaş Renklerini Göster");
        s("show-hands", "Elleri Göster");
        s("side-color", "Yüzey Rengi");
        s("small-caps", "Küçük Büyük Harf");
        s("sneak", "Eğil");
        s("speed", "Hız");
        s("switch-delay", "Geçiş Gecikmesi");
        s("text", "Metin");
        s("tracer-color", "Çizgi Rengi");
        s("water-animals-color", "Su Hayvanı Rengi");
        s("whitelist", "Beyaz Liste");

        // Kelime bazlı Türkçeleştirme sözlüğü
        w("auto", "Otomatik"); w("max", "Maks."); w("min", "Min.");
        w("distance", "Mesafe"); w("range", "Menzil"); w("delay", "Gecikme");
        w("color", "Renk"); w("colors", "Renkler"); w("show", "Göster");
        w("hide", "Gizle"); w("disable", "Kapat"); w("enable", "Aç");
        w("render", "Çizim"); w("sound", "Ses"); w("sounds", "Sesler");
        w("chat", "Sohbet"); w("player", "Oyuncu"); w("players", "Oyuncular");
        w("entity", "Varlık"); w("entities", "Varlıklar"); w("block", "Blok");
        w("blocks", "Bloklar"); w("item", "Eşya"); w("items", "Eşyalar");
        w("mode", "Mod"); w("scale", "Ölçek"); w("speed", "Hız");
        w("size", "Boyut"); w("width", "Genişlik"); w("height", "Yükseklik");
        w("alpha", "Saydamlık"); w("opacity", "Opaklık"); w("outline", "Kenarlık");
        w("fill", "Dolgu"); w("shadow", "Gölge"); w("shadows", "Gölgeler");
        w("particle", "Parçacık"); w("particles", "Parçacıklar");
        w("cloud", "Bulut"); w("clouds", "Bulutlar"); w("weather", "Hava");
        w("fog", "Sis"); w("sky", "Gökyüzü"); w("world", "Dünya");
        w("server", "Sunucu"); w("friend", "Arkadaş"); w("friends", "Arkadaşlar");
        w("self", "Kendi"); w("own", "Kendi"); w("ignore", "Yoksay");
        w("only", "Sadece"); w("toggle", "Aç/Kapat"); w("key", "Tuş");
        w("message", "Mesaj"); w("messages", "Mesajlar"); w("prefix", "Önek");
        w("suffix", "Sonek"); w("time", "Süre"); w("duration", "Süre");
        w("cooldown", "Bekleme"); w("interval", "Aralık"); w("limit", "Sınır");
        w("count", "Sayı"); w("amount", "Miktar"); w("percent", "Yüzde");
        w("health", "Can"); w("hunger", "Açlık"); w("totem", "Totem");
        w("armor", "Zırh"); w("hand", "El"); w("hands", "Eller");
        w("slot", "Yuva"); w("slots", "Yuvalar"); w("inventory", "Envanter");
        w("chest", "Sandık"); w("storage", "Depo"); w("drop", "Bırak");
        w("steal", "Al"); w("dump", "Boşalt"); w("sort", "Sırala");
        w("filter", "Filtre"); w("list", "Liste"); w("fade", "Solma");
        w("glow", "Parlama"); w("tracer", "Çizgi"); w("tracers", "Çizgiler");
        w("arrow", "Ok"); w("arrows", "Oklar"); w("line", "Çizgi");
        w("side", "Yüzey"); w("shape", "Şekil"); w("label", "Etiket");
        w("name", "İsim"); w("names", "İsimler"); w("background", "Arka Plan");
        w("border", "Çerçeve"); w("font", "Yazı Tipi"); w("text", "Metin");
        w("log", "Kayıt"); w("notify", "Bildir"); w("mute", "Sustur");
        w("pause", "Duraklat"); w("reconnect", "Yeniden Bağlan");
        w("respawn", "Yeniden Doğ"); w("death", "Ölüm"); w("join", "Giriş");
        w("leave", "Çıkış"); w("disconnect", "Kopma"); w("teleport", "Işınlanma");
        w("movement", "Hareket"); w("jump", "Zıpla"); w("sneak", "Eğil");
        w("sprint", "Koş"); w("walk", "Yürü"); w("rotate", "Döndür");
        w("rotation", "Bakış"); w("zoom", "Yakınlaştırma"); w("camera", "Kamera");
        w("sensitivity", "Hassasiyet"); w("pitch", "Dikey Açı"); w("yaw", "Yatay Açı");
        w("smooth", "Yumuşak"); w("random", "Rastgele"); w("strict", "Katı");
        w("smart", "Akıllı"); w("stop", "Durdur"); w("start", "Başlat");
        w("reset", "Sıfırla"); w("save", "Kaydet"); w("copy", "Kopyala");
        w("clear", "Temizle"); w("check", "Kontrol"); w("custom", "Özel");
        w("default", "Varsayılan"); w("normal", "Normal"); w("fast", "Hızlı");
        w("slow", "Yavaş"); w("off", "Kapalı"); w("on", "Açık");
        w("all", "Tümü"); w("none", "Yok"); w("no", "Kapat");
        w("in", "İçinde"); w("with", "İle"); w("without", "Olmadan");
        w("when", "Durumunda"); w("while", "Sırasında"); w("after", "Sonra");
        w("before", "Önce"); w("anti", "Karşı"); w("ping", "Ping");
        w("durability", "Dayanıklılık"); w("coords", "Koordinatlar");
        w("coordinates", "Koordinatlar"); w("position", "Konum");
        w("distance", "Mesafe"); w("radius", "Yarıçap"); w("step", "Adım");
        w("thickness", "Kalınlık"); w("offset", "Kaydırma"); w("angle", "Açı");
        w("type", "Tür"); w("style", "Stil"); w("target", "Hedef");
        w("targets", "Hedefler"); w("switch", "Geçiş"); w("swap", "Değiştir");
        w("click", "Tıklama"); w("attack", "Saldırı"); w("break", "Kırma");
        w("place", "Yerleştirme"); w("eat", "Yeme"); w("food", "Yemek");
        w("use", "Kullanım"); w("hold", "Basılı Tut"); w("press", "Bas");
        w("force", "Zorla"); w("keep", "Koru"); w("prevent", "Engelle");
        w("cancel", "İptal"); w("skip", "Atla"); w("remove", "Kaldır");
        w("replace", "Değiştir"); w("highlight", "Vurgula"); w("box", "Kutu");
        w("boxes", "Kutular"); w("text", "Metin"); w("icon", "Simge");
        w("display", "Görünüm"); w("screen", "Ekran"); w("hud", "HUD");
        w("menu", "Menü"); w("button", "Buton"); w("bar", "Çubuk");
        w("value", "Değer"); w("multiplier", "Çarpan"); w("factor", "Çarpan");
        w("threshold", "Eşik"); w("level", "Seviye"); w("gamma", "Parlaklık");
        w("bright", "Aydınlık"); w("brightness", "Parlaklık");
        w("ambient", "Ortam"); w("rain", "Yağmur"); w("snow", "Kar");
        w("fire", "Ateş"); w("water", "Su"); w("lava", "Lav");
        w("portal", "Portal"); w("sign", "Tabela"); w("book", "Kitap");
        w("map", "Harita"); w("bundle", "Bohça"); w("shulker", "Shulker");
        w("ender", "Ender"); w("pearl", "İnci"); w("potion", "İksir");
        w("effect", "Efekt"); w("effects", "Efektler"); w("enchant", "Büyü");
        w("damage", "Hasar"); w("hurt", "Hasar"); w("blindness", "Körlük");
        w("nausea", "Bulantı"); w("darkness", "Karanlık"); w("armor", "Zırh");
        w("elytra", "Elitra"); w("shield", "Kalkan"); w("tool", "Alet");
        w("weapon", "Silah"); w("axe", "Balta"); w("pickaxe", "Kazma");
        w("shovel", "Kürek"); w("hoe", "Çapa"); w("sword", "Kılıç");
        w("bow", "Yay"); w("crossbow", "Arbalet"); w("trident", "Üç Dişli Mızrak");
        w("animal", "Hayvan"); w("animals", "Hayvanlar");
        w("monster", "Canavar"); w("monsters", "Canavarlar");
        w("mob", "Yaratık"); w("mobs", "Yaratıklar");
        w("vehicle", "Araç"); w("boat", "Tekne"); w("minecart", "Vagon");
        w("horse", "At"); w("silent", "Sessiz"); w("packet", "Paket");
        w("packets", "Paketler"); w("send", "Gönder"); w("receive", "Al");
        w("debug", "Hata Ayıklama"); w("info", "Bilgi"); w("warning", "Uyarı");
        w("error", "Hata"); w("status", "Durum"); w("active", "Aktif");
        w("inactive", "Pasif"); w("visible", "Görünür"); w("hidden", "Gizli");
        w("opacity", "Opaklık"); w("fade", "Solma"); w("blink", "Bekletme");
        w("fake", "Sahte"); w("real", "Gerçek"); w("vanilla", "Vanilya");
        w("global", "Genel"); w("local", "Yerel"); w("single", "Tekli");
        w("multi", "Çoklu"); w("both", "İkisi de"); w("either", "Herhangi Biri");
        w("left", "Sol"); w("right", "Sağ"); w("up", "Yukarı"); w("down", "Aşağı");
        w("front", "Ön"); w("back", "Arka"); w("top", "Üst"); w("bottom", "Alt");
        w("center", "Merkez"); w("middle", "Orta"); w("horizontal", "Yatay");
        w("vertical", "Dikey"); w("first", "İlk"); w("last", "Son");
        w("next", "Sonraki"); w("prev", "Önceki"); w("previous", "Önceki");
        w("new", "Yeni"); w("old", "Eski"); w("full", "Tam"); w("empty", "Boş");
        w("open", "Aç"); w("close", "Kapat"); w("locked", "Kilitli");
        w("unlocked", "Açık"); w("whitelist", "Beyaz Liste");
        w("blacklist", "Kara Liste"); w("ignored", "Yoksayılan");
        w("enabled", "Açık"); w("disabled", "Kapalı"); w("safe", "Güvenli");
        w("unsafe", "Güvensiz"); w("instant", "Anında"); w("tick", "Tick");
        w("ticks", "Tick"); w("second", "sn"); w("seconds", "sn");
        w("minute", "dk"); w("minutes", "dk"); w("hour", "sa"); w("hours", "sa");
        w("ms", "ms"); w("fps", "FPS"); w("ram", "RAM"); w("cpu", "CPU");

    }
}
