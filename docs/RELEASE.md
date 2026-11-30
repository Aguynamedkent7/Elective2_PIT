# Releasing NumLab

## Upload key (once)
The upload keystore lives **outside the repo**. Create it with:

```sh
mkdir -p ~/.android/keystores
keytool -genkeypair -v -keystore ~/.android/keystores/numlab-upload.jks \
  -alias numlab-upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=NumLab, O=NumLab"
```

Then create `keystore.properties` in the repo root (git-ignored):

```properties
storeFile=/home/<you>/.android/keystores/numlab-upload.jks
storePassword=...
keyAlias=numlab-upload
keyPassword=...
```

Without that file the release build is produced **unsigned**. Back up the `.jks` and the
passwords somewhere safe; enrol in **Play App Signing** on first upload so Google holds the app
signing key and this is only the upload key.

## AdMob IDs
Release packaging (`assembleRelease`, `bundleRelease`) **fails** when these properties or
`keystore.properties` are missing, so a Play build can never ship test ads or be unsigned (#24). For a
local test build without them, pass `-Pnumlab.releaseCheck=false`; it then uses Google's test IDs and
earns nothing. Create the app
and a banner ad unit in the [AdMob console](https://apps.admob.com), then add to `gradle.properties`
or `~/.gradle/gradle.properties`:

```properties
numlab.admob.appId=ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX
numlab.admob.bannerId=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
```

Debug builds ignore them and always show test ads. Never tap real ads on your own device, because
AdMob treats that as invalid traffic.

For EEA/UK users, create a GDPR message under **Privacy & messaging** in the AdMob console. The app
then shows it through UMP on launch and offers "Ad privacy choices" in Settings.

The release check also rejects Google's test IDs, malformed IDs, and an app ID and banner ID from
different AdMob accounts.

### AdMob go-live checklist
1. AdMob → **Apps → Add app** → Android → "not published yet" → name `NumLab`. Copy the **App ID**
   (`ca-app-pub-…~…`). Then **Ad units → Banner** and copy its ID (`ca-app-pub-…/…`).
2. Put both IDs in `~/.gradle/gradle.properties` (above) and build the bundle without `releaseCheck=false`.
3. **app-ads.txt**: publish `google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0` (your publisher
   ID is the digits of the App ID before `~`) at the root of your developer website, e.g.
   `https://aguynamedkent7.github.io/app-ads.txt` (`public/app-ads.txt` in that repo). Enter the same
   website as **Website** in the Play Console store listing.
4. After the Play listing is live, link it in AdMob (**App settings → Add app store details**). AdMob
   then reviews the app; until then ads serve in limited numbers.
5. Add your own phone as a test device in AdMob (**Settings → Test devices**) so you never tap a live ad.

## Version
- `numlab.versionCode` (single integer) and `numlab.versionName` in `gradle.properties`.
  Bump `versionCode` for every upload.

## Build
```sh
./gradlew test lint :domain:jacocoTestCoverageVerification   # all green before release
./gradlew :app:bundleRelease
```
Outputs:
- `app/build/outputs/bundle/release/app-release.aab` (upload this)
- `app/build/outputs/mapping/release/mapping.txt` (upload to Play Console for deobfuscated crashes)

## Smoke test the release build
```sh
./gradlew :app:assembleRelease          # add -Pnumlab.releaseCheck=false to test without real IDs/key
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -W -n app.numlab/.MainActivity   # TotalTime = cold start
```
Walk acceptance scripts A–D from PLAN.md §12. On-device UI tests (debug build):
`./gradlew :app:connectedDebugAndroidTest`.

To install the bundle itself: `bundletool build-apks --bundle=app-release.aab --output=numlab.apks --ks=... --ks-key-alias=numlab-upload`
then `bundletool install-apks --apks=numlab.apks`.

## Store assets
All Play listing graphics live in `docs/release/play-store/`:
- 512 px icon: `icon-512.png` (full-bleed, rendered from `docs/assets/logo.svg`).
- Feature graphic: `feature-graphic-1024x500.png` (1024×500, no alpha).
- Phone screenshots: `screenshots/*.png`, 1080×1920 (9:16), light and dark. Rendered from the real app
  at 360×640 dp, xxhdpi.
- Data safety: declare what the Google Mobile Ads SDK collects and shares (see Google's
  [data disclosure guide](https://developers.google.com/admob/android/privacy/play-data-disclosure)).
  In Play Console, also set **Contains ads** to yes and answer **Advertising ID** with yes.
- Privacy policy: Play requires a public URL for apps with ads. It must mention AdMob. Use
  `docs/PRIVACY.md` on GitHub (the same URL as Settings → About → Privacy policy,
  `about_privacy_url` in `ui/src/main/res/values/strings.xml`).

### Data safety answers
| Question | Answer |
|---|---|
| Does the app collect or share user data? | Yes, through the Google Mobile Ads SDK only |
| Data types | Device or other IDs (advertising ID); App info and performance (crash logs, diagnostics); Approximate location (from IP) |
| Shared with third parties? | Yes, with Google for advertising, analytics of ad delivery, and fraud prevention |
| Processed ephemerally? | No |
| Required or optional? | Required for ads; personalised ads follow the UMP consent choice |
| Encrypted in transit? | Yes |
| Can users request deletion? | No account data exists; history and settings stay on the device and are removed with the app |
| Contains ads | Yes |
| Advertising ID | Yes, used for advertising |

NumLab itself has no accounts, analytics or servers. History and settings are only copied by Android's
own backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`), which NumLab doesn't
read; Play's Data safety form doesn't count Android backup as collection.
