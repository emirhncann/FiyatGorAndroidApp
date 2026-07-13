# fiyatgor-mobile

Native Android (Kotlin + Jetpack Compose) fiyat gösterme uygulaması. Min SDK 24.

## Yapı

- `data/` — Retrofit `ApiService`, `PreferencesManager` (SharedPreferences), dinamik base URL
  (`DynamicBaseUrlInterceptor`), retry/backoff (`RetryInterceptor`), hata haritalama (`safeApiCall`).
- `ui/screens/` — `HomeScreen`, `SettingsScreen`.
- `ui/navigation/` — Navigation Compose.
- `util/VibratorHelper.kt` — barkod bulundu/bulunamadı titreşimi.

Sunucu IP ve port sabit değildir; `SettingsScreen`'den girilir ve `SharedPreferences`'ta saklanır.
Varsayılan öneri değerler `192.168.2.100` / `5080`'dir ama her ikisi de değiştirilebilir.

## Release keystore oluşturma

```
keytool -genkey -v -keystore fiyatgor-release.keystore -alias fiyatgor \
  -keyalg RSA -keysize 2048 -validity 10000
```

Ardından proje kökünde `keystore.properties` dosyasını `keystore.properties.example`'dan
kopyalayıp gerçek parolalarla doldurun (bu dosya `.gitignore`'da, commit'lenmez):

```
cp keystore.properties.example keystore.properties
```

## Release APK almak

```
./gradlew assembleRelease
```

`keystore.properties` yoksa release build imzasız üretilir (signing config atlanır).

## Sprint 7 — Lisans entegrasyonu

`LicenseRepository` ve `ApiService.validateLicense` şu an stub durumda; cloud lisans API'sinin
adresi netleşince `ApiClient`'a gerçek host eklenip `LicenseRepository.validate()` içindeki
TODO tamamlanacak (cache + grace period mantığı dahil).
