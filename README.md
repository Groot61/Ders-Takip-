# Ders Takip (Android / Kotlin)

Bu, Android Studio'da açılabilen başlangıç projesidir.

## Özellikler
- Telefonda yüklü uygulamalar arasından ders uygulaması seçimi
- Ders oturumunu başlatma / bitirme
- Android Kullanım Erişimi izniyle öndeki uygulamayı takip etme
- Seçilen uygulamadan 10 saniyeden uzun uzak kalınca bildirim ve titreşim

## Derleme
1. Android Studio'da bu klasörü aç.
2. Gradle senkronizasyonunun tamamlanmasını bekle.
3. Telefonda çalıştır veya Build > Build APK(s) ile APK üret.

## Telefonda izinler
- Ayarlar > Uygulamalar > Özel uygulama erişimi > Kullanım erişimi bölümünden Ders Takip'e izin ver.
- Android 13 ve üzerindeyse bildirim iznini kabul et.
- Bazı telefonlarda pil optimizasyonu servisi durdurabilir; gerekirse Ders Takip için pil kullanımını kısıtlamasız yap.

## Notlar
Android sürümüne ve üretici yazılımına göre arka plan servisleri sınırlandırılabilir.
Bu proje uygulama içeriklerini okumaz; yalnızca Android'in sağladığı uygulama kullanım olaylarını kullanır.
Uygulama listesi göstermek için QUERY_ALL_PACKAGES izni kullanılır; bu proje kişisel kullanım / APK yükleme içindir.
