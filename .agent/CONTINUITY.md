# NumLab — continuity log

## 2026-10-28 — Phase 0 + Phase 1
- Extracted handoff; then applied second handoff (logo-only change: new S-curve mark).
- Phase 0: multi-module scaffold (:app :ui :domain :data), version catalog, Hilt, theme tokens from
  template3.html, bundled fonts, nav (home / canvas/{module} / history placeholders), adaptive +
  monochrome icon, core-splashscreen, GitHub Actions CI. `assembleDebug` + `lint` green (0 errors).
- Phase 1: full port of math.js in :domain (parser, formatter, solvers, brackets, explain, compare,
  interpolation, bound, parsePoints, genNodes, errorByN, exports, use cases). 87/87 tests pass
  (82 golden at 1e-9 rel / 1e-6 for bounds, + property tests incl. 10k-case parser fuzz).
- Decisions: see docs/DECISIONS.md (hand-written parser instead of exp4j).
- Blockers: no device/emulator attached, so the Phase 0 "installs on device" gate is unverified.
  Coverage measurement (≥90 % DoD) not wired yet.
- Next: Phase 2 (Home: roots).

## 2026-10-28 — Phases 2–8
- Built Home (roots + interpolation), graph canvas (custom Compose plot, player, sheet, reveal),
  history notebook (Room), settings sheet (DataStore), brand splash + motion, signed release.
- Verified on a Pixel 6 API 35 emulator (installed this session): acceptance A/B/C/D by hand and
  4 Compose UI tests (`connectedDebugAndroidTest`), dark mode, 200 % font, rotation, R8 release
  smoke test, cold start 429–791 ms.
- Bugs found on device and fixed: parser `(?U)` regex crash (ICU), segmented-control height,
  label halo, zoom controls under status bar, dark-mode icon colour, swipe-undo state.
- Tests: domain 91 (golden 82/82) at 96.9 % line coverage; data 4 (Robolectric Room); ui 9
  (ViewModel); app 4 on-device. Lint 0 errors.
- Upload keystore generated at ~/.android/keystores/numlab-upload.jks; passwords in git-ignored
  keystore.properties. User must back these up.
- Decisions: docs/DECISIONS.md (custom Canvas plot, canvas overlay, etc.).
- Blockers / not done: no physical device, tablet, API 26/30, TalkBack or RTL pass; no
  macrobenchmark or screenshot tests. main not promoted (AGENTS.md: deliberate release only).

## 2026-11-29 — #52 + final release audit (0.7.0)
- #52 (Windows `:data` tests): root cause is Robolectric's SDK 35+ ICU lookup, which opens the
  android-all jar from a URL-encoded path (`%20` for a space in the user folder). Still present in
  Robolectric 4.18.1. Reproduced on Linux with `robolectric.dependency.dir` under a spaced folder
  (6/7 failed with the same NoSuchFileException → UnsatisfiedLinkError). Fix: `HistoryRepositoryTest`
  runs on SDK 34; 7/7 pass with spaces in the project, dependency and temp paths.
- Audit fixes: `<plurals>` for iteration counts and "points understood" ("1 iteration"),
  AutoMirrored backspace icon (RTL), `tasks.register` instead of the deprecated `by tasks.registering`,
  stepper "More" toggle only while focused (it truncated "TOLERANCE" to "TOL…" on the home screen).
- Emulator (numlab35, API 35): 5/5 `connectedDebugAndroidTest` pass; signed R8 release installs,
  cold start 973 ms, no crashes in logcat, test banner loads.
- Checks: 142 unit tests green, lint 0 errors, `:domain` coverage gate passes, no secrets in
  tracked files or history. Signed release APK + AAB built (same upload cert as 0.1.0:
  6644a021…f335). Built with `-Pnumlab.releaseCheck=false`, so it serves Google's test ads:
  no real AdMob IDs are configured on this machine.
- Left as-is: dependency-update lint warnings (no toolchain bumps at release), deprecated AdMob
  `getCurrentOrientationAnchoredAdaptiveBannerAdSize` (works; change needs real ads to verify).
- Env: host had only JDK 17; Temurin 21 unpacked to ~/.jdks (user dir, no system package).
- Follow-up (same day): user wants real AdMob ads. Swapped to `getLargeAnchoredAdaptiveBannerAdSize`
  (checked on the emulator: 128 dp banner, no overlap), release check now validates the ID format,
  rejects test IDs and mismatched accounts, and RELEASE.md has an AdMob go-live checklist.
- Blocker: the real AdMob app/banner IDs aren't on this machine and the Chrome extension wasn't
  connected, so the v0.7.0 GitHub Release (APK/AAB built with real IDs) and app-ads.txt on
  aguynamedkent7.github.io are waiting on the user.
- Released (same day): real AdMob IDs saved to ~/.gradle/gradle.properties (account
  pub-7830841324318229). Release check passed without overrides; emulator smoke test OK (request
  flagged as test device; error 3 no-fill is expected for a new ad unit). GitHub Release v0.7.0
  published from main @ 378f953 with APK + AAB (checksums verified after upload).
  app-ads.txt added to aguynamedkent7.github.io (main @ 1efe6c8) via the GitHub API, leaving the
  local v3 WIP untouched.
- User still to do: Play Console listing (Website = https://aguynamedkent7.github.io, Contains ads,
  Data safety per RELEASE.md), upload NumLab-0.7.0.aab, then link the listing in AdMob.

