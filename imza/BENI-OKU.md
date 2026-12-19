# İmza anahtarları (gizli tut)

- `uygulama.p12`: telefon ve saat uygulamasının imzası. İkisi aynı anahtarla imzalanmalı; değişirse
  güncellemeler eski kurulumun üstüne yüklenmez.
- `kadran-yuzu.p12`: telefonda üretilen kadranların imzası (Watch Face Push uygulama anahtarından farklı
  bir anahtar ister). Telefon uygulamasının içine gömülür.
- Şifreler `imza.properties` dosyasında.

Bu depo özel (private) kalmalı. Herkese açık bir depoya koyma.

## Anahtarlar nerede
- Depoda yok (`.gitignore`). GitHub'da derleme, anahtarları Actions gizli değişkenlerinden alır:
  `IMZA_UYGULAMA_P12`, `IMZA_KADRAN_YUZU_P12`, `IMZA_PROPERTIES` (üçü de base64).
- Yerel derleme için bu klasöre `uygulama.p12`, `kadran-yuzu.p12`, `imza.properties` konur.
- Kalıcı anahtarlar 19.12.2026'da oluşturuldu. Sertifika SHA-256:
  `0caa11eb340e5f7c5a5d4d26d33d8d4b53e0f199e3837e7e4a2e77f07902ff58`
- Bir yedeğini bilgisayar dışında (USB bellek, şifre yöneticisi) mutlaka sakla.
