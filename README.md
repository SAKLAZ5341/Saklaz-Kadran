# Saklaz Kadran

Telefonda Galaxy Watch Ultra 2 (Wear OS 6) için kadran tasarlayıp tek dokunuşla saate gönderen uygulama.

- **mobile**: telefon uygulaması (kadran düzenleyici + saate gönderme)
- **wear**: saatteki küçük yardımcı uygulama (gelen kadranı kurar). Bir kez kurulur.
- **core**: kadran üretici (Watch Face Format XML, APK paketleme, imzalama, önizleme)
- **tools**: varsayılan kadranı ve doğrulamayı derleme sırasında üreten araçlar

APK'lar GitHub Actions'ta derlenir: Actions sekmesi > son çalışma > "Saklaz-Kadran-APK".

`imza/` klasöründe imza anahtarları var. Bu depo **özel kalmalı**; anahtarlar kaybolursa
saatteki uygulama güncellenemez, yeniden kurulması gerekir.

## Başka uygulamadan tasarım alma (Saklaz asistanı)

Telefon uygulaması `com.saklaz.kadran.TASARIM_AL` eylemli bir intent ile hazır tasarım alır:

- `tasarim_json` (String): Kadran'ın tasarım JSON'u (en fazla 200 000 karakter).
- `saate_gonder` (Boolean): `true` ise kadran açılır ve **"Saate gönder" onayı sorulur**. Kadran hiçbir zaman sormadan saate gitmez, çünkü bu girişi telefondaki her uygulama kullanabilir.

Telefonda olmayan resimler ve fotoğraf arka planı atılır; tasarım yeni bir kimlikle kaydedilir ve düzenleyicide açılır.
