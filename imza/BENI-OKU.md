# İmza anahtarları (gizli tut)

- `uygulama.p12`: telefon ve saat uygulamasının imzası. İkisi aynı anahtarla imzalanmalı; değişirse
  güncellemeler eski kurulumun üstüne yüklenmez.
- `kadran-yuzu.p12`: telefonda üretilen kadranların imzası (Watch Face Push uygulama anahtarından farklı
  bir anahtar ister). Telefon uygulamasının içine gömülür.
- Şifreler `imza.properties` dosyasında.

Bu depo özel (private) kalmalı. Herkese açık bir depoya koyma.
