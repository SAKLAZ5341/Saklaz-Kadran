# Saklaz Kadran: kurulum ve kullanım

Telefonda kadran tasarlarsın, "Saate gönder"e dokunursun, kadran Galaxy Watch Ultra 2'de açılır.
İki parça var: telefon uygulaması ve saatteki küçük yardımcı uygulama. Saattekini **bir kez** kurman yeterli.

## 1. APK'ları indir
1. github.com/SAKLAZ5341/Saklaz-Kadran > **Actions** sekmesi.
2. En üstteki yeşil tikli "Derle" çalışmasını aç.
3. Sayfanın altındaki **Artifacts** bölümünden **Saklaz-Kadran-APK**'yı indir (zip).
   İçinde iki dosya var: `Saklaz-Kadran-Telefon.apk` ve `Saklaz-Kadran-Saat.apk`.
   ("DENEME-gecici-imzali-APK" adlı olanı kurma: o geçici anahtarla imzalı bir denemedir.)

## 2. Telefona kur
`Saklaz-Kadran-Telefon.apk`'yı telefonda aç ve kur (bilinmeyen kaynaklara izin istenirse ver).

## 3. Saate bir kez kur (iş bilgisayarından, ASEDEN Saat'teki gibi)
1. Saatte: Ayarlar > Geliştirici seçenekleri > **Kablosuz hata ayıklama** açık.
2. `Saklaz-Kadran-Saat.apk`'yı `C:\Users\Satınalma\saat-ekrani` klasörüne koy.
3. O klasördeki Claude Code oturumuna (Galaxy Watch Ultra 2 ASEDEN kurulumu) saatteki
   bağlantı bilgisini yaz, kurulumu o yapar. Kendin yapmak istersen:
   ```
   platform-tools\adb connect 192.168.1.70:<port>
   platform-tools\adb install Saklaz-Kadran-Saat.apk
   ```
Saat uygulamasıyla birlikte ASEDEN kadranı da gelir.

## 4. Saatte izin ver
Saatte **Saklaz Kadran** uygulamasını aç, **Ekrana getir**'e dokun ve izni ver.
Bu izin olunca gönderdiğin kadran saatte kendiliğinden açılır.

## 5. Kullanım
- Telefonda bir kadranı aç. Önizlemede öğeye dokun: seçilir. Sürükle: taşınır. Sağ alttaki sarı kareden çek: boyutlanır.
- **Öğeler**: saat, akrep-yelkovan, kadran çizgileri, tarih, pil/adım/nabız gibi veriler, gösterge halkası,
  komplikasyon (en fazla 8), yazı, resim/logo, şekil ekle; sırasını değiştir.
- **Seçili öğe**: renk, yazı tipi, boyut, biçim; "sönük ekranda göster" ayarı.
- **Arka plan**: düz renk, geçişli renk ya da kendi fotoğrafın (karartma ayarıyla).
- "Sönük ekran görünümü" düğmesi, saat bileğin inikken nasıl görüneceğini gösterir.
- **Saate gönder**: telefon kadranı hazırlar, Google'ın kadran denetiminden geçirir, saate yollar.

Her gönderim saatteki aynı kadranın yerine geçer (Wear OS 6 bu yolla gönderilen tek kadrana izin veriyor).
Eski ASEDEN Saat kadranın ayrı bir uygulama olarak yerinde kalır.
Komplikasyonların bilgisini saatte kadrana uzun basıp "Düzenle"den istediğin zaman değiştirebilirsin.

## Denenenler ve denenmeyenler
- Denendi: bütün hazır kadranlar Google'ın kadran denetiminden geçti, iki uygulama da GitHub'da derlendi.
- Gerçek saatte ve telefonda henüz denenmedi: saate gönderme, izin akışı ve düzenleyicinin telefonda kullanımı.
  Sorun çıkarsa saatte ya da telefonda gördüğün mesajı bana yaz.
