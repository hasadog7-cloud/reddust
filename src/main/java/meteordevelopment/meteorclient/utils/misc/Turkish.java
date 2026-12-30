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
    }
}
