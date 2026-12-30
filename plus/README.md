# TubeHaus+

A personal variant of the [TubeHaus](https://github.com/biolend83/tubehaus) Android app. It lives on the
`tubehaus-plus` branch, on top of the official `android-app` branch, and installs beside the official app
(`app.tubehausplus`).

## What is different

- Subscriptions shows its last list at once when the app opens, while the new videos load.
- **Shorts**: a row of Shorts in Subscriptions, newest first, in the groups too. They are kept for 60 days, so
  they stay while YouTube's RSS is down, and RSS is asked again after 15 minutes instead of an hour.
- **Hide Shorts** hides only the Shorts tab. **Hide Shorts in Home** and **Hide Shorts in Subscriptions** are switches of their own.
- **Starting tab**: Home, Subscriptions, Watch later or Library.
- **Load ahead while scrolling** (off, 5, 10, 20 or 30): the pictures of the coming videos are ready before they scroll in.
- **Back** returns to a list exactly where it was left, also with the floating mini player.
- **Watch later** tab in the phone's bottom bar.
- **Notifications**: one per video, only for the channels whose bell is on (Subscriptions → Manage), with a
  Watch later button. `android/src/main/assets/bells.txt` can hold channel IDs to switch on once.
- All of these settings are in one section, **Settings → TubeHaus+**.
- No "Support TubeHaus" popup (the link stays in Settings → About).
- A copy can be built for one household: `android/src/main/assets/preset.txt` (not in git) with `server=`,
  `cfId=`/`cfSecret=` (a Cloudflare Access service token for that server), `aiUrl=` and `aiModel=` lines signs in there
  without typing the address and fills in the AI assistant where the device reaches it.
- **Updates** come from that server: `y/app/app.json` and `y/app/TubeHausPlus.apk` (offered when the app opens, or
  Settings → TubeHaus+ → Check for updates).
- No offers of the official app's updates.

## Build

    docker build -t tubehaus-plus-build plus
    docker run --rm -v "$PWD:/src" -w /src tubehaus-plus-build ./gradlew :android:testDebugUnitTest :android:assembleRelease -Parm64=true -Pplus=<n>

Raise `<n>` with every release. Signing reads `TUBEHAUS_KEYSTORE`, `TUBEHAUS_KEYSTORE_PASSWORD` and
`TUBEHAUS_KEY_ALIAS`; the key itself is not in this repository, and an update needs the same key.
`android/src/main/jniLibs/arm64-v8a/libthv8.so` comes from the official 3.1.0 APK.

## Bring in a new official version

    git fetch https://github.com/biolend83/tubehaus.git android-app
    git merge FETCH_HEAD
