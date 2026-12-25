# reddustpanel 0.0.1

Redstone destek modu. Minecraft 26.3, Java 25, Fabric.

[Meteor Client](https://github.com/MeteorDevelopment/meteor-client) (commit dbf9987) üzerinden sadeleştirilmiş kişisel sürüm. Lisans: GPL-3.0 (`LICENSE`).

## Build (GitHub Actions)

1. Dosyaları private depoya yükle (klasör yapısı bozulmadan).
2. **Actions → Build → Run workflow** (her push'ta da çalışır).
3. Bitince çalışmanın altındaki **reddustpanel** dosyasını indir: jar ve `urls.txt` içindedir.

## Bağımlılık doğrulama (ilk başarılı build'den sonra)

1. Depoda **Add file → Create new file**, ad: `.github/workflows/verify.yml`
2. İçine şunu yapıştır ve commit et:

```yaml
name: Verification metadata
on: workflow_dispatch
permissions:
  contents: read
jobs:
  verify:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          persist-credentials: false
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '25'
      - uses: gradle/actions/setup-gradle@v5
      - run: bash gradlew --write-verification-metadata sha256 --no-configuration-cache build
      - uses: actions/upload-artifact@v7
        with:
          name: verification-metadata
          path: gradle/verification-metadata.xml
```

3. **Actions → Verification metadata → Run workflow**.
4. Bitince `verification-metadata` dosyasını indir ve zip'i aç.
5. Depoda `gradle` klasörüne gir, **Add file → Upload files** ile `verification-metadata.xml` dosyasını yükle.
6. **Build** workflow'u yeşil olmalı. Doğrulama hatası verirse log'u sakla ve incele.
7. `verify.yml` dosyasını sil.

Sha256 değerleri, dosyaları ilk indirdiğin andaki hallerini sabitler; sonraki değişiklikler build'i durdurur.
Bir kütüphane sürümünü değiştirirsen bu adımları tekrarla.

## Kullanım notları

- `zoom`: varsayılan tuş Z, basılı tut. Mojo Launcher'da ekrana Z tuşu ve kaydırma düğmeleri ekle.
- `webhook-notify`: adresi modül menüsüne yapıştır, modülü aç, "Test mesajı gönder"e bas.
