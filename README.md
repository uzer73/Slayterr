# Slayter — Android paketi

Bu klasör, Slayter'ın Android uygulaması ve Google Play için gerekenlerdir.

**Önemli: Bu proje henüz Android'de derlenmedi ve gerçek cihazda denenmedi.** Hazırlandığı ortamda Android SDK yoktu. Uygulamanın internetsiz sürümü, Android'deki yükleme düzeni taklit edilerek bilgisayar tarayıcısında denendi. İlk derlemede hata çıkarsa hata metnini gönder, düzeltelim.

## APK mı, AAB mi?

| Dosya | Ne için |
|---|---|
| **APK** | Telefona doğrudan kurmak, arkadaşlarına göndermek |
| **AAB** | Google Play'e yüklemek (yeni uygulamalarda zorunlu) |

İkisi de aynı projeden çıkar.

## Yol 1: GitHub ile (bilgisayara program kurmadan)

1. github.com'da yeni bir depo (repository) aç.
2. Bu klasörün **içindekileri** depoya yükle ("uploading an existing file"). `web-assets.zip` dosyasını açma, olduğu gibi yükle.
3. `.github` klasörü gizli olduğu için yüklenmeyebilir. Yüklenmediyse: "Add file → Create new file", ad olarak `.github/workflows/android.yml` yaz, `tools/android-workflow.yml` dosyasının içeriğini yapıştır ve kaydet.
4. **Actions** sekmesinde "Android" işinin bitmesini bekle.
5. İşin sayfasındaki `slayter-android` paketini indir. İçindeki `app-debug.apk` deneme sürümüdür.
6. APK'yı telefona at, aç, "bilinmeyen kaynaklardan yükleme" iznini ver.

## Kalıcı APK ve AAB (imza anahtarı)

Sana ayrıca gönderilen iki dosyayı kullan:

- `slayter-upload.keystore`
- `slayter-anahtar-bilgisi.txt` (parola ve anahtarın metin hali)

GitHub'da: **Settings → Secrets and variables → Actions → New repository secret**

- `KEYSTORE_BASE64` → bilgi dosyasındaki uzun metin
- `KEYSTORE_PASSWORD` → bilgi dosyasındaki parola

Sonra Actions'tan "Run workflow" ile tekrar çalıştır. Pakette artık `app-release.apk` ve `app-release.aab` de olur.

**Bu anahtarı ve parolayı güvenli bir yerde yedekle. Depoya yükleme, kimseyle paylaşma.**

**Deneme APK'sı yerine `app-release.apk` kullan.** GitHub her çalışmada deneme APK'sını farklı bir anahtarla imzalar. Yeni deneme sürümü eskisinin üstüne kurulmaz, silmen gerekir ve **notların silinir**.

## Yol 2: Android Studio ile

1. `web-assets.zip` içeriğini `app/src/main/assets/` klasörüne aç.
2. Projeyi Android Studio'da aç, eşitlemenin bitmesini bekle.
3. Telefonu bağlayıp ▶ ile çalıştır. İmzalı paket için: Build → Generate Signed App Bundle / APK. Anahtar adı (alias): `upload`.

## Telefonda denenecekler

- [ ] PDF, PowerPoint ve fotoğraf ekleme
- [ ] Parmakla ve kalemle çizme, yakınlaştırma
- [ ] PDF ve PowerPoint olarak kaydetme
- [ ] Geri tuşu
- [ ] Renk paleti, koyu tema, Arapça (sağdan sola)
- [ ] Uygulamayı kapatıp açınca her şeyin durması
- [ ] Tam ekran sunum, telefonu yan çevirme

## Google Play'e yükleme

1. **Geliştirici hesabı:** bir kerelik 25 ABD doları, 18 yaş ve üstü, kimlik doğrulaması.
2. **Gizlilik politikası:** `docs/privacy.html` içindeki `[GELİŞTİRİCİ ADI]` ve `[E-POSTA]` yerlerini doldur ve sayfayı yayınla. GitHub'da: Settings → Pages → "Deploy from a branch" → `main` / `docs`. Ücretsiz hesapta Pages için deponun herkese açık olması gerekir. Adres: `https://KULLANICI.github.io/DEPO/privacy.html`
3. **Uygulama oluştur** ve mağaza sayfasını `store/magaza-tr.md` (İngilizce: `store/listing-en.md`) ile doldur. Görseller `store/` içinde.
4. **Formlar:** `store/play-formlari.md`.
5. **Kapalı test:** yeni kişisel hesaplarda, yayına çıkmadan önce en az 12 test kullanıcısı 14 gün boyunca testte kalmalı.
6. `app-release.aab` dosyasını yükle, testi tamamla, üretim erişimi için başvur.

Paket adı `app.slayter.study`. İlk yüklemeden sonra değiştirilemez; başka ad istiyorsan önce `app/build.gradle` içinde değiştir.

Resmî bilgiler:
- https://support.google.com/googleplay/android-developer/answer/6112435?hl=en
- https://support.google.com/googleplay/android-developer/answer/14151465?hl=en-GB
- https://developer.android.com/google/play/requirements/target-sdk?hl=en

## Güncelleme çıkarmak

1. Yeni `web-assets.zip` dosyasını koy (`tools/make-web.py` üretir).
2. `app/build.gradle` içinde `versionCode` değerini 1 artır.
3. Tekrar derle.

## Bilmen gerekenler

- Android uygulaması, claude.ai'deki sayfadan ayrı bir kopyadır. Notlar ikisi arasında kendiliğinden taşınmaz.
- Kullanılan kütüphanelerin ve yazı tipinin lisansları `web-assets.zip` içinde `licenses/` klasöründedir.
