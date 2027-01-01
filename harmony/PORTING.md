# Poultry Prediction Engine — native implementation plan

Android main .43 source is the behavioral reference, not a library linked to HarmonyOS. Native prototype intentionally does not read editor content at all, therefore the status bar is static rather than a fake prediction strip. No dictionary or model payload has been bundled. There is no network/clipboard/mic permission. Preserve Android production and private QA unchanged.

| Android source seam | HarmonyOS NEXT target | Required validation |
|---|---|---|
| `WpKeyboardService.kt`, InputMethodService/InputConnection | `InputMethodExtensionAbility`, IMEKit InputClient and fixed Panel (scaffold) | Input lifecycle event-order and focus matrix on actual SDK/device |
| `KeyboardView.kt`, `Archaeology.kt`, `CustomLayout.kt` | ArkUI weighted grids first, original Canvas/gesture path later | Reference proportional geometry across density/orientation; no Microsoft assets |
| `Logic.kt` WordList / correction pools / profanity / learned words | Portable ranking module (ArkTS or OHOS native C++ with N-API) | Match exact offline fixtures before shipping; carry dictionary provenance/license notices |
| `ContextModel.kt` corpus index and correction ranking | Native binary parser of approved format, deterministic fixtures | Bounds/overflow validation, same ranking output, memory/CPU budgets |
| `PredictionWorker.kt` computePrediction / latest-only worker | ArkTS task pool or background native C++ with immutable snapshots & epoch gate | No stale result, no main-thread expensive ranking, 20-candidate cap; profile against Android |
| `Logic.kt` SwipeEngine, SwipePoint, geometry | ArkUI touch path & independent decoder backed by same fixtures | Candidate accuracy, pointer cancel, keyboard hide, no fake tap events |
| Clipboard, screenshot, preferences | Explicit HarmonyOS-approved capabilities only; defer until user-consent and actual secure editor checks | No background scanning or cross-app history |
| Offline voice / GPU (optional future) | Separate OHOS native build/NDK, device audio permission, visible opt-in | No Android .so reuse; CPU/GPU availability and model licensing on target |

## Hard privacy boundary
Before integrating predictions, observe official editor-attribute changes and explicitly classify protected fields, not only UI password state. Fail closed on unknown/unsupported state. Read at most an authorized bounded prefix from the current editor when suggestions are enabled; never store editor content or learn from app dictation/passwords/other protected fields. Field-scoped memory must be cleared on detach/hide/language change. A native background worker may compute from a minimal immutable snapshot and only return results to a still-current editor/epoch. The direct key path must not block on prediction. No unsolicited autocorrect from a stale prefix. Sensitive words should only be explicit near-complete suggestions, never surprise completions.

## Build ordering
1. Confirm installed HarmonyOS NEXT/6 version + API via the new device's About / official SDK compatibility. Validate this basic IME scaffold first.
2. Introduce type/enter-specific layouts, safe-area adaptation and accessibility. Add the original keyboard profiles, nub, theme and touch UX.
3. Port the existing context and dictionary engine with identical fixtures; do not use an unvalidated replacement or heavyweight model. Keep dictionary assets licensed and build a release-specific QA suite.
4. Add swipe, settings, and only then authorized optional clipboard/voice. Keep basic IME access mode by default. APK and Android production signing key do not apply to HAP.

## References
- Native IME service and UI: https://developer.huawei.com/consumer/en/doc/harmonyos-guides/inputmethod-application-guide/
- IMEKit APIs: https://developer.huawei.com/consumer/en/doc/harmonyos-references/js-apis-inputmethodengine/
- Native app build and HAP signing: https://developer.huawei.com/consumer/en/doc/doccenter-deveco-studio/ide-command-line-building-app/ and https://developer.huawei.com/consumer/en/doc/app/agc-help-debug-overview-0000001955332054
