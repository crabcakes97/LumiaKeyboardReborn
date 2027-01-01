# Lumia Keyboard Reborn — HarmonyOS NEXT native native QA source (0.0.2)

**Private development checkpoint. No HAP compiled, signed or tested on a phone.** This is independent native source, not an Android APK conversion or an emulator claim. Uses the native 0.0.1 foundation and shared layout/emoji source from Android main eb571dd441a6bce83c2a581278f67d0e25e56024 (.43 generation). Android production is unchanged. Intended candidate target: CRONCHWEI NOVA 12 ULTRA, reported to run HarmonyOS NEXT; exact device OS/API and ability to install third-party input methods have not yet been measured.

## Included

- Native ArkTS InputMethodExtensionAbility with a fixed IMEKit soft-keyboard panel.
- Original W10 Mobile blue palette and weighted geometry from shared .43 definitions; 12 language layout options including German QWERTZ and Russian ЙЦУКЕН; one-shot shift, double-shift caps lock, symbols, spaces, punctuation, backspace, editor-specific Enter, and left/right cursor controls. The emoji panel ports the full 3,972-glyph .43 Unicode catalog in bounded pages, plus common emoticons. No Microsoft assets. Layout-specific long-press accents, complete search, swipe, prediction and sound remain follow-up work. Basic key actions are forwarded to the active native InputClient.
- The controller separates panel lifecycle from the UI and edit queue, drops queued edits on hide/editor switch, resets shift/symbol state, and bounds pending work. A previously issued operating-system call cannot be revoked; test focus changes with two fields.
- No app text retrieval, persistent learning, analytics, internet, clipboard, microphone or background data permissions. There is no model or suggestion dictionary in this first native stage.
- Ten desktop host tests execute the real TS state/queue logic; actual ArkTS SDK compilation, IME rendering, security behavior, and installation are **not** verified. Tests do not pretend to exercise HarmonyOS.

## Correct build approach (native HAP, not APK)

1. On the phone, confirm exact installed HarmonyOS version/API. Enable normal developer options and use the user's authorized Huawei developer account. Keep basic-access keyboard mode; no full-access permissions are needed for these keys.
2. Get DevEco Studio for Windows/macOS or the official Linux command-line tools, which include the matching HarmonyOS SDK/Hvigor/ohpm/hdc. Current Huawei tooling is documented here: https://developer.huawei.com/consumer/en/deveco-studio and https://developer.huawei.com/consumer/en/doc/doccenter-deveco-studio/ide-command-line-building-app/. Download/sign in using the official developer portal. This cloud had Node and JDK but no DevEco SDK, Hvigor, OHPM or HDC; an actual HAP compile was not possible here.
3. In matching DevEco Studio create a new **Empty Ability**, ArkTS **Stage** app for Phone, module `entry`. Use a new package identity such as `com.cronch.lumia.harmony` only if available in your Huawei account. Do not copy Android application manifests or private signing material.
4. Save the empty template; from the extracted prototype package, run a dry run against it:

   ```bash
   python3 tools/apply_overlay.py /path/to/NewDevEcoProject
   python3 tools/apply_overlay.py /path/to/NewDevEcoProject --apply
   ```

   The optional Python `json5` package is needed only if the template configs contain comments/trailing commas/non-JSON syntax. If you prefer not to install it, copy the contents under `overlay/` into the DevEco project while preserving the existing template files. In `entry/src/main/module.json5` merge the object from `extension-fragment.json` as one new element of `module.extensionAbilities` without deleting existing abilities. Add `"pages/LumiaKeyboard"` as a new `src` entry in `entry/src/main/resources/base/profile/main_pages.json`. Keep the original module type, SDK version, generated Hvigor/oh-package files, and ability settings. The overlay tool refuses conflicting existing files and backs up edited config files. Do **not** merge over an existing unrelated app or modify its signing.

5. Build the template via DevEco's **Build > Build Hap(s)/APP(s)** (or the appropriate matching official Hvigor build command shown by that template). Confirm the compiler accepts the IME APIs and the resources. Validate the HAP's package metadata and IME registration. On current SDKs, module signing is external to these source files.
6. For a real device, configure normal debug signing in DevEco; automatic signing is the simplest for one registered debugging phone. Manual signing requires debug certificate, device registration and debug profile in AppGallery Connect. Android APK key/certificates do not sign HarmonyOS HAPs. See https://developer.huawei.com/consumer/en/doc/app/agc-help-debug-overview-0000001955332054. Keep signing secrets entirely outside this source ZIP.
7. Use DevEco Run or the official HDC device install once the device is connected and authorized, e.g. `hdc list targets`, `hdc install path/to/signed.hap` (verify matching installed CLI's help). Navigate to system input-method settings and enable/select the new keyboard if recognized. Test in a disposable note. Do not disable the stock keyboard or alter firmware. If system policy prevents debug installation or activation, record it and use supported developer tooling rather than bypasses.

## Host tests

Node 24 can execute portable TS tests directly:

```bash
node --test tests/core.test.ts
```

Overlay merger test instructions in `tests/test_overlay.py`: `python3 tests/test_overlay.py`. Captured outputs are included. These are not ArkTS compile tests.

## Actual device QA checklist
- IME registers and enables; keyboard appears/disappears repeatedly without focus theft; hidden panel never receives taps.
- Typed text, shift (one-shot), symbols, punctuation, space, backspace, Enter, arrows; check real multiline / email / search fields. Editor-specific actions use getEditorAttribute; numeric/password layouts and dynamic editor-attribute updates remain TODO. Test Search, Go, Send, Done and multiline Enter on device.
- Switch rapidly between two input boxes, then hide/reopen; old pending key edits never land in new field. Check display rotation and keyboard height/insets. Fixed panel geometry is provisional, and native UI activation/resize still needs device testing.
- Avoid entering actual passwords into a test build. In protected editor test fields verify no readback, suggestions, storage or logging; source has no editor read API use. Do not add those features before classification is implemented.
- Inspect network/microphone/clipboard permissions: prototype requests none.
- Confirm stock IME remains switchable at all times. UI is original and independent from Microsoft assets.

## Why this is the first stage
Huawei's native public IMEKit explicitly covers third-party input methods and fixed Panel/input client APIs. Separate native HAP delivery and target SDK verification are essential on HarmonyOS NEXT. This is an updated native source checkpoint with host checks, not yet an installed system keyboard. `PORTING.md` maps the existing Poultry Prediction Engine (dictionary/correction/context/worker/swipe) and historical keyboard profiles to the next native stages, including protected-field boundaries. No fake parity/accuracy claim.

### Official API sources
- https://developer.huawei.com/consumer/en/doc/harmonyos-references/js-apis-inputmethod-extension-ability/
- https://developer.huawei.com/consumer/en/doc/harmonyos-references/js-apis-inputmethodengine/
- https://developer.huawei.com/consumer/en/doc/harmonyos-guides/inputmethod-application-guide/
- https://developer.huawei.com/consumer/en/doc/harmonyos-references/js-apis-display/
- https://developer.huawei.com/consumer/en/doc/harmonyos-guides-V13/input-method-subtype-guide-V13/
- https://developer.huawei.com/consumer/en/doc/HarmonyOS-Guides/hdc/
