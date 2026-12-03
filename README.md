# Iris Veri Seti Üzerinde PCA Uygulaması ve Spring AOP ile Performans İzleme

Bu proje, makine öğrenmesinin temel veri setlerinden biri olan **Iris veri seti** üzerinde **Temel Bileşenler Analizi (PCA - Principal Component Analysis)** uygulayan ve tüm veri işleme, analiz ve görselleştirme süreçlerini **Aspect-Oriented Programming (AOP)** yaklaşımıyla izleyen bir Java / Spring Boot uygulamasıdır.

---

## Proje Ekibi

| Üye | Görev ve Katkı Alanı |
| --- | --- |
| **Samed Aslan (`1250505003`)** | Veri seti yükleme, ön işleme, keşifsel analiz ve doğrulama kuralları |
| **Mustafa Batın Can (`1250505074`)** | PCA matematiksel implementasyonu, özdeğer/özvektör ayrıştırması ve görselleştirme |
| **Ömer Esen (`5250505023`)** | Spring AOP mimarisi, performans/log/hata aspect'leri, metrik toplama ve testler |

---

## Projenin Amacı ve Kapsamı

Projede iki temel mühendislik hedefi bir araya getirilmiştir:

1. **Veri Bilimi / Boyut İndirgeme (PCA):** 4 boyutlu Iris veri setini (150 gözlem, 3 tür) Z-skor standardizasyonu ile ölçeklendirmek, kovaryans matrisi üzerinden özdeğer/özvektör ayrıştırması yaparak 2 temel bileşene (`PC1`, `PC2`) indirgemek ve sonuçları grafiklerle görselleştirmek.
2. **Kesişen İlgilerin Ayrıştırılması (AOP):** İş mantığı sınıflarına (`service` katmanı) loglama, zamanlama, veri doğrulama ve hata yönetimi kodu karıştırmadan bu çapraz kesen sorumlulukları (`Cross-Cutting Concerns`) **Spring AOP** ve **AspectJ** anotasyonları ile modüler olarak yönetmek.

---

## Kullanılan Teknolojiler ve Kütüphaneler

- **Dil & Çalışma Zamanı:** Java 21+ (Java 25 uyumlu derleme yapılandırması)
- **Çatı (Framework):** Spring Boot 3.5.7 & Spring AOP (`spring-boot-starter-aop`)
- **Lineer Cebir & İstatistik:** Apache Commons Math 3.6.1 (`EigenDecomposition`, `Covariance`, `PearsonsCorrelation`, `DescriptiveStatistics`)
- **Görselleştirme:** XChart 3.8.8 (PNG grafik çıktıları)
- **Loglama:** SLF4J + Logback (`output/logs/iris-pca-aop.log`)
- **Raporlama & Metrikler:** Jackson Databind (JSON), CSV ve statik HTML rapor
- **Test:** JUnit 5 & Spring Boot Test

---

## Proje Mimarisi ve Klasör Yapısı

```text
.
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/grupodevi/irispca/
    │   │   ├── IrisPcaAopApplication.java
    │   │   ├── aspect/
    │   │   │   ├── annotation/        # @AuditLog, @MeasurePerformance, @ValidateData, @HandlePipelineError
    │   │   │   ├── LoggingAspect.java
    │   │   │   ├── PerformanceAspect.java
    │   │   │   ├── ExceptionHandlingAspect.java
    │   │   │   └── ValidationAspect.java
    │   │   ├── config/AopConfig.java
    │   │   ├── exception/             # DataValidationException, DatasetLoadException, PcaComputationException
    │   │   ├── metrics/               # PerformanceMetricsCollector, MethodMetricSummary
    │   │   ├── model/                 # IrisSample, IrisDataset, DatasetProfile, FeatureStats, PcaResult
    │   │   ├── runner/IrisPcaPipelineRunner.java
    │   │   └── service/
    │   │       ├── DataLoaderService.java
    │   │       ├── DataPreprocessingService.java
    │   │       ├── PcaAnalysisService.java
    │   │       ├── VisualizationService.java
    │   │       └── ReportExportService.java
    │   └── resources/
    │       ├── application.yml
    │       ├── logback-spring.xml
    │       └── data/iris.csv
    └── test/
        └── java/com/grupodevi/irispca/
            ├── AopAspectsIntegrationTest.java
            ├── DataPreprocessingServiceTest.java
            ├── PcaAnalysisServiceTest.java
            └── VisualizationServiceTest.java
```

---

## Iris Veri Seti ve PCA Analizi Süreci

### 1. Veri Seti Kapsamı
Kullanılan `src/main/resources/data/iris.csv` dosyası klasik UCI / Fisher Iris veri setidir:
- **Toplam Gözlem:** 150
- **Sınıf Dağılımı:** `Iris-setosa` (50), `Iris-versicolor` (50), `Iris-virginica` (50)
- **Sayısal Özellikler (cm):**
  - `sepal_length` (Min: `4.3`, Max: `7.9`, Ort: `5.843`)
  - `sepal_width` (Min: `2.0`, Max: `4.4`, Ort: `3.054`)
  - `petal_length` (Min: `1.0`, Max: `6.9`, Ort: `3.759`)
  - `petal_width` (Min: `0.1`, Max: `2.5`, Ort: `1.199`)

### 2. Ön İşleme ve PCA Adımları
1. **Temizleme (`cleanMissingValues`):** Eksik/geçersiz sayısal değerler sütun ortalaması ile doldurulur; sınıf etiketi olmayan satırlar ayrıştırılır.
2. **Standardizasyon (`standardize`):** Özellikler farklı ölçek etkisini ortadan kaldırmak için Z-skor formülü ile ölçeklenir: `z = (x - μ) / σ`.
3. **Kovaryans Matrisi ve Özdeğer Ayrıştırması (`applyPca`):**
   - Kovaryans matrisi: `Σ = (1 / (n - 1)) * Z^T * Z`
   - Özdeğer ve özvektör hesabı: `Σ * v_i = λ_i * v_i`
   - İlk 2 bileşen (`PC1`: **%72.77**, `PC2`: **%23.03**) toplam varyansın **%95.80**'ini koruyarak 4 boyutu 2 boyuta indirger (Geri oluşturma MSE: `0.041710`).

---

## AOP Mimarisi ve Aspect Sıralaması

Servis katmanındaki metotlar çağrıldığında Spring AOP Proxy (CGLIB) aracılığıyla 4 farklı Aspect sırayla devreye girer:

| Sıra (`@Order`) | Aspect Sınıfı | Advice Türü | Sorumluluk |
| --- | --- | --- | --- |
| `1` | `LoggingAspect` | `@Before`, `@AfterReturning`, `@AfterThrowing` | Metot giriş/çıkış parametrelerini ve sonuç özetlerini SLF4J ile konsola ve dosyaya loglar. |
| `2` | `PerformanceAspect` | `@Around` | `System.nanoTime()` ile nanosaniye/milisaniye cinsinden süre ve JVM bellek değişimini ölçer; `PerformanceMetricsCollector` içine kaydeder. |
| `3` | `ExceptionHandlingAspect` | `@AfterThrowing` | Oluşan istisnaları (`VERI_DOGRULAMA_HATASI`, `VERI_YUKLEME_HATASI`, `PCA_HESAPLAMA_HATASI`) sınıflandırıp detaylarıyla raporlar. |
| `4` | `ValidationAspect` | `@Before` | Null/boş veri, `NaN`/`Infinity`, pozitif olmayan ölçüm ve geçersiz `nComponents` değerlerini metot çalışmadan önce engeller. |

---

## Kurulum ve Çalıştırma

### Gereksinimler
- **Java JDK 21** veya üzeri
- **Apache Maven 3.9+**

### Testleri Çalıştırma
```bash
mvn test
```

### Uygulamayı Çalıştırma
```bash
mvn spring-boot:run
```

Uygulama çalıştığında kontrollü doğrulama/hata senaryolarını da test ederek `output/` klasörü altına aşağıdaki çıktıları üretir:
- **Grafikler (`output/charts/`):**
  - `01_pca_scatter_2d.png` — Türlere göre 2B PCA dağılım grafiği
  - `02_scree_explained_variance.png` — Bireysel ve kümülatif açıklanan varyans (Scree Plot)
  - `03_feature_loadings.png` — Özelliklerin PC1 ve PC2 yükleri
  - `04_aop_performance_chart.png` — AOP ile ölçülen metot çalışma süreleri
- **Rapor ve Metrikler:**
  - `output/iris_pca_report.html` — Tüm tablo ve grafikleri içeren özet rapor
  - `output/metrics/aop_performance_metrics.json` — Detaylı JSON performans metrikleri
  - `output/metrics/aop_performance_metrics.csv` — CSV performans tablosu
  - `output/logs/iris-pca-aop.log` — Kalıcı AOP işlem logları

---

## Örnek Görsel Çıktılar

### 2B PCA Projeksiyonu (PC1 vs PC2)
![Iris 2B PCA](output/charts/01_pca_scatter_2d.png)

### Scree Plot — Bireysel ve Kümülatif Açıklanan Varyans
![PCA Scree Plot](output/charts/02_scree_explained_variance.png)

### Özellik Yükleri (Loadings)
![Feature Loadings](output/charts/03_feature_loadings.png)

### AOP Metod Performans Analizi
![AOP Performans](output/charts/04_aop_performance_chart.png)
