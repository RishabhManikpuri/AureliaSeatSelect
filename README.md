# Aurelia — 3D seat selection

[![CI](https://github.com/RishabhManikpuri/AureliaSeatSelect/actions/workflows/ci.yml/badge.svg)](https://github.com/RishabhManikpuri/AureliaSeatSelect/actions/workflows/ci.yml)

An immersive airline seat picker built with Jetpack Compose. Instead of a flat seat grid, the camera
flies through the aircraft: the fuselage turns into an x-ray of its cabins, a tap lifts a cabin, a
second tap dives into it, and you land at the window of your recommended seat, with the view you'll
actually see.

<p align="center">
  <img src="docs/screenshots/01-landing.png" width="200" alt="Landing: London to Tokyo route with the aircraft over the clouds"/>
  <img src="docs/screenshots/02-cabin-map.png" width="200" alt="Cabin map: x-ray of the aircraft with Business lifted"/>
  <img src="docs/screenshots/03-seat.png" width="200" alt="Seat 4A: window view of Mt Fuji with seat details"/>
  <img src="docs/screenshots/04-first-suite.png" width="200" alt="First Suite upgrade, held"/>
</p>

## Demo

The full journey in about a minute, recorded on a Redmi phone running Android 15:

1. Route overview
2. Cabin x-ray, lifting each cabin
3. Dive into Business seat 4A
4. Browsing 4A, 5A and 3A
5. The First Suite and The Residence, with a hold
6. A dive into Economy
7. Flying back out

https://github.com/user-attachments/assets/def3c6ad-0e15-412b-a884-ef2e1c56ed96

## Download

Get the signed APK from the [latest release](https://github.com/RishabhManikpuri/AureliaSeatSelect/releases/latest). It needs Android 8.0 (API 26) or newer. To install it, allow installs from your browser or file manager when Android asks.

## Features

- **One continuous camera.** Every screen is a camera position over the same scene, so moving between them is animated, not a page change:
  - Landing → cabin x-ray: the upper half of the plane scans away to show the cabins.
  - Cabin x-ray → seat: the camera dives into the chosen cabin and lands at its window.
  - Seat → seat: the camera slides along the row.
  - Seat → suite: an iris opens into the suite.
- **Four cabins:** First, Business, Premium and Economy, each with its own fares, seat maps and recommended seat.
- **Upgrade path:**
  - From a seat you can step up to the First Suite and then The Residence.
  - Each upgrade shows its price difference from the seat you picked.
  - Travellers already in First skip straight to The Residence.
- **Holds:** selecting a seat or suite holds it for 15 minutes, confirmed with a haptic tap.
- **Smooth on real hardware:**
  - The scene is drawn with Canvas triangle meshes, GPU blur on Android 12+, and cached projections.
  - It runs at about 50 fps during transitions on a mid-range phone.

## Architecture

The app follows the [recommended Android architecture](https://developer.android.com/topic/architecture): **Clean Architecture modules**, **MVVM** with **unidirectional data flow**, and **Hilt** for dependency injection.

### Modules

Arrows point from a module to the modules it depends on. Everything points inward, towards `:core:domain`, which depends on nothing.

```mermaid
flowchart TB
    app[":app<br/><small>Hilt root, MainActivity</small>"]
    feature[":feature:seatselect<br/><small>ViewModel, screens, 3D scene</small>"]
    designsystem[":core:designsystem<br/><small>Theme, shared components</small>"]
    data[":core:data<br/><small>Repositories, Hilt bindings</small>"]
    domain[":core:domain<br/><small>Models, use cases, contracts</small>"]

    app --> feature
    app --> data
    feature --> designsystem
    feature --> domain
    data --> domain

    classDef ui fill:#EEEDFE,stroke:#534AB7,color:#3C3489
    classDef core fill:#E1F5EE,stroke:#0F6E56,color:#085041
    class app,feature,designsystem ui
    class data,domain core
```

| Module | Layer | Responsibility |
|---|---|---|
| `:core:domain` | Domain | Business models (`Money`, `Flight`, `Seat`, `Suite`, holds), repository interfaces and use cases such as `GetUpgradePathUseCase`. Pure Kotlin: a build check fails on any `android.*` or `androidx.*` import. |
| `:core:data` | Data | `FlightDataSource` (a demo source today), record-to-domain mappers, `DefaultFlightRepository` (caches seat maps, runs on an injected IO dispatcher) and `InMemoryHoldRepository`. `DataModule` binds the interfaces to these implementations. |
| `:core:designsystem` | UI kit | Theme, colours, type scale, and generic components (glass surfaces, buttons, `PriceChip`, `StepIndicator`), with no flight-specific code. |
| `:feature:seatselect` | Presentation | `SeatSelectionViewModel`, UI state, actions and effects, the domain-to-UI mapper, the screen chrome and the 3D aircraft scene. |
| `:app` | Composition root | `@HiltAndroidApp` application and the `@AndroidEntryPoint` activity. |

### Data flow

```mermaid
flowchart LR
    screen["Screen<br/><small>Compose route</small>"]
    vm["ViewModel<br/><small>StateFlow</small>"]
    uc["Use cases<br/><small>Domain logic</small>"]
    repo["Repository<br/><small>Data access</small>"]

    screen -- "SeatSelectionAction" --> vm
    vm -- "invoke" --> uc
    uc -- "suspend / Flow" --> repo
    repo -. "domain models" .-> uc
    uc -. "results" .-> vm
    vm -. "SeatSelectionUiState" .-> screen
    vm -. "SeatSelectionEffect" .-> screen

    classDef ui fill:#EEEDFE,stroke:#534AB7,color:#3C3489
    classDef core fill:#E1F5EE,stroke:#0F6E56,color:#085041
    class screen,vm ui
    class uc,repo core
```

- **State:**
  - `SeatSelectionViewModel` combines four inputs: the journey, the flight overview, the current seat map and the active hold.
  - `SeatSelectionUiMapper` turns them into one immutable `SeatSelectionUiState`, exposed with `stateIn(WhileSubscribed(5s))`.
  - The mapper does all money, time and text formatting, so composables only lay out strings.
- **Actions:** the screen reports intent through a single `onAction(SeatSelectionAction)`. The ViewModel decides what happens.
- **Navigation:** the camera's stages are a pure state machine in [`Journey.kt`](feature/seatselect/src/main/kotlin/com/aurelia/seatselect/feature/seatselect/Journey.kt). It's saved in `SavedStateHandle`, so the journey survives the process being killed.
- **One-off events:** things like "hold confirmed" go through a `Channel`. The screen collects them only while it is at least `STARTED`.
- **Route/screen split:**
  - `SeatSelectionRoute` owns the ViewModel (`hiltViewModel()`), effects and back handling.
  - `SeatSelectionScreen` is stateless.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.3.20 (built into AGP) |
| UI | Jetpack Compose (BOM 2026.03.01), Material 3 |
| Architecture | MVVM, Clean Architecture, unidirectional data flow |
| DI | Hilt 2.61 with KSP 2.3.15, `androidx.hilt` 1.4.0 |
| Async | Kotlin Coroutines and Flow 1.10.2 |
| Lifecycle | AndroidX Lifecycle 2.10, `SavedStateHandle` |
| Build | AGP 9.5.3, Gradle 9.9.4, version catalog, configuration cache |
| SDK | min 26, target and compile 37 |

## Getting started

**Requirements:** JDK 17 and Android SDK 37. Open the project in Android Studio, or use the command line.

Build the debug APK:

```bash
./gradlew :app:assembleDebug
```

Install it on a connected device:

```bash
./gradlew :app:installDebug
```

Run all unit tests:

```bash
./gradlew test
```

### Release builds

Release builds are shrunk with R8 and signed with a keystore read from `keystore.properties`. That file is git-ignored; copy [`keystore.properties.example`](keystore.properties.example) and fill it in. Without it, `assembleRelease` produces an unsigned APK.

Build the signed release APK:

```bash
./gradlew :app:assembleRelease
```

## Releasing

Releases are published automatically by [`.github/workflows/release.yml`](.github/workflows/release.yml).

1. Bump `versionCode` and `versionName` in [`app/build.gradle.kts`](app/build.gradle.kts), then commit and push.
2. Tag the commit with the same version and push the tag:

   ```bash
   git tag -a v1.0.2 -m "Aurelia v1.0.2" && git push origin v1.0.2
   ```

The workflow then:

1. Checks that the tag matches `versionName`, and stops if it doesn't.
2. Runs the tests.
3. Builds the release APK and signs it with the release key.
4. Verifies the signature.
5. Publishes a GitHub Release with the APK, its `.sha256` file, and notes listing the changes since the previous tag.

If a release for the tag already exists, for example one you wrote by hand, only its APK is replaced. Running the workflow by hand from the Actions tab is a dry run: it builds a signed APK as a workflow artifact and publishes nothing.

Signing uses four repository secrets:

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | The keystore file, base64-encoded (`base64 -i release.jks`) |
| `SIGNING_KEY_ALIAS` | The key alias |
| `SIGNING_STORE_PASSWORD` | The keystore password |
| `SIGNING_KEY_PASSWORD` | The key password |

## Tests

| Module | What's covered |
|---|---|
| `:core:domain` | Upgrade path and its pricing, fare ordering, and `Money` refusing to mix currencies |
| `:core:data` | Record mapping (including recline types), seat-map caching, holds published to observers |
| `:feature:seatselect` | `Journey` state machine. ViewModel end to end with real repositories on a test dispatcher: loading, cabin preview and dive, upgrade pricing, holds and their effect, and restoring the journey after process death |

## Project structure

```
AureliaSeatSelect/
├── app/                       # Hilt application + MainActivity
├── core/
│   ├── domain/                # model/, repository/, usecase/
│   ├── data/                  # source/, repository/, di/
│   └── designsystem/          # theme/, component/
├── feature/
│   └── seatselect/            # ViewModel, contract, mapper, chrome, scene/
└── gradle/libs.versions.toml  # version catalog
```
