<div align="center">
  <img src="art/icon.png" alt="Seek" width="120">

  # Seek

  **Android için uygulama, kişi ve basit hesap araması**

  [![Son Sürüm](https://img.shields.io/github/v/release/aykq/seek?label=indir&color=blue)](https://github.com/aykq/seek/releases/latest)
  [![Lisans: MIT](https://img.shields.io/badge/lisans-MIT-green)](LICENSE)
  [![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/aykq/seek/releases)

  [English](README.md)
</div>

---

Seek, klavyesi açık bir arama kutusuyla açılır. Birkaç harf yazınca uygulamalarını ve kişilerini bulur. `12*7`, `100 usd try` ya da `5 km in mi` gibi küçük hesapları da listenin en üstünde gösterir.

## Özellikler

- **Uygulama arama**: uygulamayı adıyla, herhangi bir kelimesinin başıyla ya da baş harfleriyle bulur (`gps` yazınca Google Play Store). Küçük yazım hataları sorun olmaz, `whatsap` yine WhatsApp'ı bulur.
- **Kişiler**: sonuç satırından arama yapabilir, mesaj gönderebilir ya da WhatsApp'ı açabilirsin. Arama kutusu boşken yıldızlı kişilerin listelenir.
- **Uygulama kısayolları**: uygulamaların kendi kısayolları da sonuçlarda çıkar.
- **Alışkanlıklarını öğrenir**: sık açtığın uygulamalar yukarı çıkar. Kullanım erişimi verirsen Seek dışında açtıkların da sayılır.
- **Hesap makinesi**: `12*(3+4)`, `2^10`, `17%5`
- **Döviz**: `100 usd try`, `50 eur`. Kurlar günde bir kez güncellenir.
- **Birim çevirme**: `5 km in mi`, `30 c to f`
- **Hızlı erişim**: ana ekran arama çubuğu widget'ı ve Hızlı Ayarlar kutucuğu
- **Diller**: Türkçe ve İngilizce

## Kurulum

**[GitHub Releases](https://github.com/aykq/seek/releases/latest)** sayfasından `seek-*.apk` dosyasını indirip telefonunda aç.

**Gereksinim:** Android 8.0 ya da üstü.

## Başlarken

1. Seek'i aç. Kişilerde arama yapmak istiyorsan kişilere erişim izni ver.
2. Seek widget'ını ana ekrana ya da Seek kutucuğunu Hızlı Ayarlar'a ekle.
3. ⋮ → Ayarlar'dan şunları yapabilirsin:
   - uygulamaların daha iyi sıralanması için kullanım erişimi vermek,
   - Seek geç açılıyorsa "Hızlı açılış için arka planda tut"u açmak,
   - arama tuşu çeviriciyi açmadan hemen arasın diye "Doğrudan ara"yı açmak,
   - sayı biçimini seçmek: `1.234,56` ya da `1,234.56`. Seçmezsen telefonun diline göre belirlenir.

## Gizlilik

Kişilerin, uygulama listen ve kullanım verilerin telefondan çıkmaz. Seek'in internetten indirdiği tek şey, Avrupa Merkez Bankası verisini kullanan [frankfurter.app](https://www.frankfurter.app) üzerinden günlük döviz kurlarıdır. Reklam, analiz aracı ve hesap yok.

## Bilinen Sınırlar

- Web araması yok.
- Uygulamaların çalışırken oluşturduğu kısayolları yalnız varsayılan başlatıcı görebilir, bu yüzden Seek onları gösteremez.
- Bazı telefonlar arka plandaki uygulamaları sık kapatır. Seek geç açılıyorsa Ayarlar'da telefonuna göre bir ipucu var.

## Derleme

JDK 17 ve Android SDK gerekir.

```
./gradlew assembleDebug
```

`SEEK_RELEASE_KEYSTORE` ve `SEEK_RELEASE_KEYSTORE_PASSWORD` tanımlıysa release derlemesi imzalanır.

## Lisans

[MIT](LICENSE). Uygulamadaki IBM Plex Sans font dosyaları [SIL Open Font License 1.1](licenses/IBM-Plex-OFL.txt) ile lisanslıdır.
