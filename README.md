<p align="center"><img src="https://github.com/crabcakes97/CRONCH-Labs/blob/main/assets/cronch-labs.png?raw=true" alt="CRONCH Labs" width="800"></p>

# Lumia Keyboard Reborn — HarmonyOS NEXT 🐔
**Native HarmonyOS edition · CRONCHWEI QA 0.0.2**

The Windows Phone-inspired keyboard from CRONCH Labs, independently ported to Huawei's native HarmonyOS application platform. The first target is the Nova 12 Ultra running HarmonyOS NEXT/7. This is an ArkTS / ArkUI input method, not an Android APK running in a compatibility container.

> **Development preview — source only.** The portable logic and integration fixtures pass on the development host. No signed HAP has been built, installed, or verified on a Huawei phone yet.

## Current native implementation

| Feature | Status |
| --- | --- |
| Native IMEKit input extension and soft-keyboard panel | Implemented in source; SDK/device validation pending |
| Original Windows 10 Mobile blue palette and weighted layout | Implemented in source |
| 12 language layout options, including German QWERTZ and Russian ЙЦУКЕН | Implemented in source |
| Shift, caps lock, symbols, punctuation, space and cursor controls | Implemented in source |
| Editor-specific Enter action | Implemented in source; app compatibility pending |
| Shared 3,972-glyph Unicode emoji catalog and basic emoticons | Implemented in source; availability depends on device font |
| Full Poultry Prediction Engine, swipe, emoji search, sound, voice and clipboard | Planned; not yet ported |

The keyboard does not read text from the editor or request network, microphone or clipboard access in this checkpoint. It sends explicit user key actions through the native InputClient.

## Get the source / 构建源码

- [Native source and installation notes](harmony/README.md)
- [Current QA status](harmony/BUILD-STATUS.md)
- [Porting roadmap](harmony/PORTING.md)
- [ArkTS and ArkUI implementation](harmony/overlay/entry/src/main/ets/)
- [Official HarmonyOS development tools](https://developer.huawei.com/consumer/en/doc/HarmonyOS-Guides/ide-command-line-building-app/)
- [Official IMEKit API documentation](https://developer.huawei.com/consumer/en/doc/harmonyos-references/js-apis-inputmethodengine/)

Create a matching native ArkTS Stage project, merge the supplied overlay, and compile using the official Huawei SDK and Hvigor. A valid device-specific debug signing profile is required to install a development HAP on the target phone. The Android release signing key does not apply.

### Portable host verification

```sh
node --test harmony/tests/core.test.ts
python3 harmony/tests/test_overlay.py
```

10 keyboard logic checks and 2 overlay checks passed. These tests do not replace ArkTS compilation or on-device typing tests.

## Android edition

The Android production app and its separate QA releases are unchanged. Visit [the Android main branch](https://github.com/crabcakes97/LumiaKeyboardReborn/tree/main) for Android source and [releases](https://github.com/crabcakes97/LumiaKeyboardReborn/releases) for APK downloads.

## 简体中文

Lumia Keyboard Reborn 的 HarmonyOS NEXT 原生移植版，采用 ArkTS、ArkUI 和 IMEKit。当前为源码测试阶段，已实现基础键盘布局、语言切换、大小写、符号与表情目录。尚未编译或签名 HAP，也未完成华为真机测试；词库预测、滑行输入和语音等功能仍需移植。Android 正式版不受影响。

## Credits

Maintained by [CRONCH Labs / RomLord14495 (crabcakes97)](https://github.com/crabcakes97). The native branch derives its layout and emoji catalog from our independent Android keyboard source; no Microsoft code, fonts, sounds or proprietary keyboard assets are included. See [Unicode/CLDR attribution](harmony/LICENSES/).

[CRONCH Labs](https://github.com/crabcakes97/CRONCH-Labs) · [WinDroid HarmonyOS](https://github.com/crabcakes97/WinDroid/tree/cronch-harmonyos-qa)
