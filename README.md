# Durka

Durka, Android için geliştirilmiş çevrimdışı müzik kütüphanesi ve yerel ses oynatıcısıdır. Uygulama Kotlin, Jetpack Compose, Room, WorkManager ve AndroidX Media3 üzerine kuruludur.

> Android applicationId ve namespace geriye dönük uyumluluk için `com.kaan.melo` olarak korunur. Room veritabanı adı, SharedPreferences anahtarları ve mevcut WorkManager etiketleri de mevcut kullanıcı verisini/işlerini korumak için değiştirilmemiştir.

## Mevcut özellikler

- **Yerel müzik kütüphanesi:** İndirilen ses dosyalarını Room veritabanında kayıtlı tutar; parça adı ve sanatçıya göre arama yapılabilir.
- **Çevrimdışı oynatma:** Media3 tabanlı oynatıcı, mini oynatıcı ve tam ekran “Şimdi çalıyor” ekranı.
- **YouTube bağlantı çözümleme:** Tek video ve herkese açık oynatma listesi bağlantılarından parça bilgilerini listeleme.
- **İndirme kuyruğu:** WorkManager ile arka plan indirmeleri, parça adı/sanatçı bilgisi, ilerleme yüzdesi ve devam eden işi iptal etme.
- **Toplu playlist kuyruğu:** Listelenen parçaları topluca indirme kuyruğuna ekleme.
- **Yerel çalma listeleri:** Liste oluşturma, şarkı ekleme, listeyi görüntüleme ve silme.
- **Dosya içe aktarma ve paylaşma:** Android dosya seçicisinden yerel sesleri kütüphaneye kopyalama; şarkıları güvenli içerik URI'siyle paylaşma.
- **Kütüphane araçları:** Sanatçıya göre filtreleme, çoklu seçim, toplu silme, arama ve dinleme geçmişi.
- **İndirme güvenilirliği:** Yinelenen URL uyarısı, retry durumunda hata metni ve iptal/temizlik.
- **Oynatıcı kontrolleri:** Shuffle, Repeat, EQ, kuyruk düzenleme ve ekran kapansa da çalışan uyku zamanlayıcısı.
- **Kaynak tanıma:** YouTube, Spotify, Deezer ve doğrudan ses dosyası bağlantılarını tanıma.
- **Equalizer, araç modu, immersive araç görünümü ve playlist/ayar yedekleme.**

## Kaynak ve kullanım sınırları

Bağlantı tanıma, her platformdan ses akışı çıkarıldığı anlamına gelmez. Spotify ve Deezer için DRM veya oturum kısıtlamaları aşılmaz. YouTube tarafındaki çözümleme/indirme davranışı platform koşullarına ve telif haklarına tabidir. Uygulamayı yalnızca indirme ve kullanma hakkına sahip olduğun içeriklerde kullan. Doğrudan MP3, WAV, FLAC, M4A, OGG ve AAC dosyaları desteklenen indirme biçimleridir.

## Teknoloji yığını

- Kotlin
- Jetpack Compose + Material 3
- Room
- WorkManager
- AndroidX Media3
- Minimum Android sürümü: API 26
- Derleme JDK'sı: 17
- Gradle Wrapper: 8.9

## Proje yapısı

```
app/src/main/java/com/kaan/melo/
├── core/                  # Bağlantı ve ortak altyapı
├── data/local/            # Room veritabanı, DAO'lar ve şema geçmişi
├── data/                  # Repository, yedekleme ve yerel dosya içe aktarma
├── core/di/               # Uygulama bağımlılık container'ı
├── download/              # İndirme kuyruğu ve kaynak çözümleme
├── feature/               # Compose ekranları ve ViewModel'ler
├── player/                # Oynatıcı arayüzü ve PlayerViewModel
├── ui/components/         # Paylaşılan Compose bileşenleri
├── MainActivity.kt        # Ekran kabuğu ve Navigation Compose
└── MeloPlaybackService.kt # Media3 oynatma servisi
```

## Derleme

JDK 17 kurulu olmalıdır. Gradle Wrapper, Gradle 8.9 dağıtımını otomatik indirir. Testleri çalıştırmak için `./gradlew :app:testDebugUnitTest` kullan.

Linux/macOS:
```bash
./gradlew :app:assembleDebug
```

Windows:
```bat
gradlew.bat :app:assembleDebug
```

APK çıktısı: `app/build/outputs/apk/debug/app-debug.apk`

## Güvenlik ve yedekleme

- Keystore ve parolaları depoya commit etmeyin.
- Yedek dosyası playlist/ayar bilgisini içerir; ses dosyalarını içermez.
- Release küçültme (R8) ayrı cihaz/regresyon testleri tamamlanana kadar kapalıdır; kurallar `app/proguard-rules.pro` dosyasındadır.

## Doğrulama durumu

- Gradle 8.9 Wrapper ve CI wrapper checksum doğrulaması etkin.
- Debug APK ve Room schema export CI üzerinde derleniyor.
- LinkParser, DownloadScheduler, Room DAO ve 1 → 3 migration testleri mevcut.
- Gerçek Android cihazında pil, Bluetooth, araç modu ve uzun süreli arka plan oynatma testleri ayrıca yapılmalıdır.
