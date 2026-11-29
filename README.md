<div align="center">

<img src="docs/assets/logo.svg" width="96" alt="NumLab logo">

# NumLab

**A numerical-analysis workbench for Android.**<br>
Find roots, interpolate data, and see every iteration step by step. Every feature works offline.

[![Release](https://img.shields.io/github/v/release/Aguynamedkent7/Elective2_PIT?label=release&color=2f5bea)](https://github.com/Aguynamedkent7/Elective2_PIT/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7f52ff?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/features-offline-555)

<br>

<img src="docs/screenshots/roots-home.png" width="200" alt="Root finding inputs and result">&nbsp;
<img src="docs/screenshots/roots-graph.png" width="200" alt="Bisection graph with iteration scrubber">&nbsp;
<img src="docs/screenshots/interpolation-graph.png" width="200" alt="Interpolation polynomial through data points">&nbsp;
<img src="docs/screenshots/history.png" width="200" alt="History notebook">

</div>

## What's new in 0.7.0

A hardening release that closes the November 2026 audit ([#35](https://github.com/Aguynamedkent7/Elective2_PIT/issues/35)).

- **No more crashes** from very long or deeply nested functions, huge or nearly identical interpolation values, or a damaged history entry or saved session.
- **More natural input.** `x sin(x)`, `2 pi x` and `sin x` work, and numeric fields accept `pi/2`, `1/3`, `sqrt(2)` and `−1`. The tolerance can be typed (e.g. `5e-4`), and suggested brackets now search up to ±1000.
- **More accurate results.** Newton works at the edge of a function's domain and for very small-scale functions. The working pane says when f(x) is exactly 0. An optional comparison that fails no longer hides the interpolation result.
- **Exports follow your Decimals setting**, and tiny roots export to LaTeX as `1.000 \times 10^{-9}` instead of `0.000000`.
- **Smoother.** The graph is sampled off the main thread, and the history limit (200) only counts unpinned runs, so a new save is never dropped straight away.
- **Accessibility.** Clearer TalkBack labels (*"Point 1, x coordinate"*), table rows read with their column names, and less re-announcing while you type.

Every behaviour change is recorded in [`docs/DECISIONS.md`](docs/DECISIONS.md).

## Features

### Root finding
- **Bisection**, **Newton–Raphson** and **Secant** methods.
- Type any `f(x)` (`x^3 - x - 2`, `ln(x) + x - 2`, `x sin(x)`, `2 pi x`, `√x`, `e^x`…) or tap one of the examples. Up to 500 characters.
- Start values accept constants and simple expressions such as `pi/2`, `1/3` or `sqrt(2)`.
- Suggested starting brackets when a sign change is detected, searching [-10, 10] first and then out to [-1000, 1000].
- Tolerance can be stepped by powers of ten or typed directly.
- Full iteration table (xₙ, f(xₙ), absolute and relative error) plus a plain-language walkthrough of each step.
- Clear errors when a method can't run, such as `f(a) and f(b) must have opposite signs`. Rows computed before the error stay on screen.

### Interpolation
- **Lagrange** and **Newton divided differences**.
- Enter up to 50 points row by row or paste them (`0 0, 1 0.8415, 2 0.9093`). Paste mode starts from the current points.
- Shows P(xₑ), the expanded polynomial, the Lagrange basis terms or divided-difference table, and the error.
- If you give the true function, it also shows the theoretical error bound. If the true value can't be computed, the result still shows and the Errors pane says why.

### Interactive graph
- Pan and zoom the plot. Root markers, brackets and tangent or secant lines follow the iteration you select.
- An iteration player autoplays once, then you can scrub to any step.
- For interpolation, drag a data point to watch the polynomial update, or drag the evaluation line.

### Notebook history
- Runs are saved when you open the graph or tap Save. You can pin, filter and reopen them.
- Preview the same problem with another method (**Try Newton**, **Try Secant**) right on the card.
- Swipe a card to delete it, with undo.
- Export as CSV or LaTeX, or copy the result as text, using your Decimals setting.

### Polish
- Light, dark and system themes.
- Respects the system's reduced-motion setting.
- Scales to 200 % font size, with TalkBack labels on every control.

<details>
<summary><b>More screenshots</b></summary>
<br>
<div align="center">
<img src="docs/screenshots/interpolation-home.png" width="200" alt="Interpolation inputs">&nbsp;
<img src="docs/screenshots/dark-graph.png" width="200" alt="Dark theme graph with iteration table">&nbsp;
<img src="docs/screenshots/dark-history.png" width="200" alt="Dark theme history">
</div>
</details>

## Download

Get the latest APK from the [**Releases**](https://github.com/Aguynamedkent7/Elective2_PIT/releases/latest) page and open it on your phone. Android will ask you to allow installs from your browser or file manager the first time. Requires Android 8.0 (API 26) or newer.

## Building from source

**Requirements:** JDK 21 (the Gradle toolchain is set to 21; JDK 17 fails with "Cannot find a Java installation matching languageVersion=21") and the Android SDK (compile SDK 37). Android Studio isn't required. On Windows, use `.\gradlew.bat` instead of `./gradlew`, and set `ANDROID_HOME` or `sdk.dir` in a git-ignored `local.properties` if Gradle reports "SDK location not found".

```sh
git clone https://github.com/Aguynamedkent7/Elective2_PIT.git
cd Elective2_PIT

./gradlew :app:assembleDebug        # debug APK → app/build/outputs/apk/debug/
./gradlew :app:installDebug         # install on a connected device or emulator
```

Release builds are signed with an upload key read from a git-ignored `keystore.properties` and use the real AdMob IDs from `numlab.admob.appId` / `numlab.admob.bannerId`. If any of these is missing, `assembleRelease` and `bundleRelease` stop with an error instead of producing an unsigned build or one with test ads. Pass `-Pnumlab.releaseCheck=false` for a local test build. See [`docs/RELEASE.md`](docs/RELEASE.md) for the full steps.

## Testing

```sh
./gradlew test                                  # unit tests (domain math, data, view models)
./gradlew :domain:jacocoTestCoverageVerification # ≥ 90 % line coverage on :domain
./gradlew lint                                  # Android lint
./gradlew :app:connectedDebugAndroidTest        # on-device acceptance tests
```

The math engine is checked against [`docs/reference/golden.json`](docs/reference/golden.json). That file holds expected outputs generated from a reference JavaScript implementation ([`math.js`](docs/reference/math.js)), and every case must pass.

## Architecture

Single-activity app built with Jetpack Compose and Material 3. It follows MVVM with unidirectional data flow: each screen has one immutable `UiState` exposed as a `StateFlow`.

```
:app ──► :ui ────► :domain
  └────► :data ──► :domain
```

| Module | Responsibility |
|---|---|
| `:domain` | Pure Kotlin/JVM, no Android imports. Expression parser (hand-written recursive descent), root solvers, interpolation, number formatting, exports. |
| `:data` | Room database for history, DataStore for settings. |
| `:ui` | Compose screens, the custom `Canvas` plot, motion and theming. |
| `:app` | Application entry point, Hilt wiring, navigation, AdMob banner and consent. |

Solvers and graph sampling run on `Dispatchers.Default`. A new input cancels the previous calculation.

## Privacy

Your calculations and history stay on your device. NumLab shows banner ads from **Google AdMob**, which is the only part of the app that uses the `INTERNET` permission. AdMob may collect device data such as the advertising ID, and asks for consent where the law requires it. NumLab has no accounts or analytics of its own. See the full [privacy policy](docs/PRIVACY.md).

## Project documents

- [`PLAN.md`](PLAN.md): scope, architecture and the phased build plan.
- [`docs/DECISIONS.md`](docs/DECISIONS.md): every deviation from the plan and why it was made.
- [`docs/RELEASE.md`](docs/RELEASE.md): signing, release process and Play Data safety answers.
- [`docs/PRIVACY.md`](docs/PRIVACY.md): privacy policy.
- [`docs/prototype-src/prototype.html`](docs/prototype-src/prototype.html): interactive design prototype (open in a browser).
