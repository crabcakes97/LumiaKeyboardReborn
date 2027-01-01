# QA status — 0.0.2

- Source base: previous native 0.0.1 and original .43 language row definitions, theme colors, key ratios and emoji data. The source revision is eb571dd441a6bce83c2a581278f67d0e25e56024.
- Native ArkTS IME lifecycle, queue, original blue palette, language cycling, letter/symbol/emoji grid and caps lock retained/implemented.
- Host tests: 10 TS tests, 2 overlay merge tests. Real source fixtures, not device tests.
- Full 3,972 Unicode entries, plus a small ASCII face set. Device font support can differ.
- No screen/microphone/network/clipboard access or editor-content reading. No root, APK wrapper or Android libraries.
- HAP compilation: not run because official matching HarmonyOS SDK/Hvigor are absent on this computer. Signing and IME registration require the official tools and registered device. No HAP file has been generated; do not rename the ZIP to HAP.
- Missing features: actual on-device testing; full offline dictionary/prediction/autocorrection and gesture/voice functionality; native emoji keyword search; app settings; full historical visual profiles, nub drag and accents. This is not a replacement for the production Android edition.
