# Feature modules

Trail Sense extracts concrete, independently buildable units from `shared` into `feature` modules. These modules are not a complete platform UI decomposition: shared Compose screens, Android-native tool implementations, platform services, resources, and navigation remain in their existing modules.

## Dependency graph

```text
core <- feature:navigation <-+
core <- feature:weather     <-+<- shared <- app
core <- feature:maps        <-+
core <- feature:guides      <-+
```

Feature modules must not depend on `shared` or `app`. Put platform-independent domain logic, persistence-free calculations, and algorithms in `core` when they are reused across features. Put a cohesive feature implementation in its feature module. Keep Compose app shells, generated resources, tool catalog wiring, platform permissions, file pickers, sensor/camera adapters, and Android-native implementations in `shared` or `app`.

## Current responsibilities

- `feature:navigation`: shared destination/session navigation logic in `SharedNavigator`.
- `feature:weather`: shared weather subsystem orchestration and historic temperature forecasting. Climate image decoding stays in `shared` behind `WeatherClimateSource`.
- `feature:maps`: bounded offline-map blob reading, the Mapsforge binary reader, and shared GeoJSON feature helpers. Map storage, pickers, rendering, and photo maps stay in `shared`/`app`.
- `feature:guides`: survival-guide chapter parsing, loading, subsection indexing, and search strategies. The chapter/icon catalog, localized resources, and Compose screens stay in `shared` and are injected through `GuideLoader`/`SurvivalGuideSearch` assembly.

## Build and verification

Use focused tasks rather than broad recursive test tasks:

```bash
./gradlew --max-workers=2 \
  :feature:maps:jvmTest :feature:guides:jvmTest \
  :shared:compileKotlinJvm :app:compileDebugKotlin
./scripts/lint.sh
git diff --check
```

When checking native klib wiring locally, use the single simulator compile task rather than broader packaging or test tasks:

```bash
./gradlew --max-workers=2 :shared:compileKotlinIosSimulatorArm64
```

Multiplatform CI keeps the existing `:core:jvmTest`, `:shared:jvmTest`, and `:shared:createDistributable` desktop checks and adds the feature module JVM tests that contain tests. The iOS job similarly adds the feature module simulator tests. WebAssembly builds consume the feature klibs transitively through `shared`.
