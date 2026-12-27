Lumia Keyboard Reborn
=====================

**CRONCH Labs — Engineering meets ✨fashion✨**

Lumia Keyboard Reborn is a powerful Android keyboard built from scratch with a Windows Phone soul and modern muscle.

It brings back the clean, flat, fast typing feel people loved, then adds the tools a modern keyboard needs: swipe typing, smart suggestions, clipboard history, screenshot paste, emoji, symbols, cursor control, themes, and offline voice typing.

No account. No cloud typing. Neither edition requests INTERNET. Automatic cloud backup is disabled. Your words stay on your phone.

**Research and development:** Project Lumia Archaeology involved substantial comparison of public Lumia documentation, reference screenshots, confirmed firmware inventories and selected keyboard-component resource evidence across Windows Phone 7.8 through Windows 10 Mobile, plus published gesture-recognition and motor-control research. The custom Kotlin/Canvas IME and Poultry Prediction engine are written independently; AOSP LatinIME combined wordlists (Apache 2.0) contribute dictionary inputs alongside FrequencyWords, SCOWL and GeoNames. The exact LatinIME wordlist revision is not recorded. No Microsoft code, fonts, sounds or proprietary keyboard assets are incorporated. Read the [full firmware study](WP-STUDY.md) and see the [1.1.19 changelog](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.19).

**1.1.22 — Windows 10 Mobile quality of life and improved Word Flow-style typing 🌷🌹🥀🪾:** Three reference-scaled W10M keyboard sizes, web-address-specific `.com` layout, per-era custom English layouts including Colemak, temporary symbol glides, placement controls, exclusive cursor edge-repeat, and permission-aware screenshot picker hints. The independent Poultry Prediction Engine adds deeper context and tuned English swipe matching; a held-out synthetic contextual phrase suite scored 91.33% first-choice (1,096/1,200), not a physical-device accuracy claim. The offline English context index contains 129,864 contexts and 553,750 continuation pairs. Existing WP7/8.1 appearances are retained. The maintainer confirmed automatic screenshot detection after granting full photo access. Known issues: gallery picker may return to the keyboard settings app, Auto voice can fail to open, number-pad space text overlaps its glyph, and changing themes can retain an old custom accent. Use Android on-device or explicit Whisper voice as a workaround. Offline Whisper transcription takes time depending on phone performance, audio length and model. No cloud transcription is required for either local voice option.

Latest public release: [v1.1.22](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.22)

**1.1.21 — Major Firmware-Informed Overhaul 🌷🌹🥀🪾:** Read-only keyboard component inspection covers six Lumia stock packages and a separate 1709 emulator reference; evidence and limitations are tracked in the research notes. WP8.1 visual reference proportions and symbol layout inform the original Flat implementation, with Update 2 sharing the family approximation. Windows 10 Mobile 1511 and 1709 have distinct research profiles and retain the same independently drawn W10M layout pending verified visual differences. The existing offline context uses up to four prior words and local field-scoped learning; the supplemental lexicon does not change the swipe or autocorrect ranking. Screenshot pickup and wrapped-line cursor navigation have targeted source fixes requiring physical-device QA. Both editions omit INTERNET, runtime model downloads and unrestricted voice recognizers. The supplemental tier leaves the original frequency, swipe and correction pools unchanged. Both signed APKs passed package integrity checks and 987 host regression tests passed. Known issue: screenshot pasting is not working yet on the maintainer's device; Windows 10 key spacing remains under review. See docs/SUPPLEMENTAL-LEXICON-AUDIT.json and the source attribution notices for the exact entry types and integrity checks.

**1.1.20 — Everyday polish:** Cursor nub arrows follow all four directions; batched touch input uses the original sample timestamps, bounded cursor steps, unaccelerated vertical travel, and slower edge-repeat. The setup test field keeps a stable height. Themes and CRONCH theme availability refresh live, switching styles clears stale touch state, and selected emoji matches appear near the front of the suggestion strip. English names and keywords now cover all 1,864 non-ASCII emoji glyphs in the panel. Screenshot pickup restores the simple MediaStore compatibility query and keeps its suggestion toggle independent from regular clipboard suggestions. The swipe decoder is unchanged; physical-device verification remains separate.

**1.1.19 — Metro polish:** The Lumia cursor nub uses the same reference ring, anchor and grab geometry across Flat, Material and Modern 2026; arrows illuminate in the active drag direction, including ordinary swipes before reaching an edge. Emoji panel touch routing now follows the actual grid and category-tab bounds in Flat, Material and Modern 2026, restoring right-edge scrubbing and direct emoji taps. Shows an actual two-color gradient across resting key faces and selected suggestion accents in all styles. Improves screenshot pickup with delayed MediaStore retries, storage-volume-specific image URIs, capture-time fallback, and clear Android 14 full vs selected photo-access status. The existing swipe decoder is unchanged.

**1.1.18 — Poultry Prediction:** Poultry Prediction swipe decoder reranks the existing shortlist using human-like rounded-corner gesture templates, absolute location and bounded thumb-offset compensation. Adds local previous-word and context-based ranking for ambiguous swipes without new data collection or network access. Includes a deterministic synthetic swipe benchmark. All 927 tests passed; first-choice accuracy improved from 62.0% to 79.2% across 2,000 synthetic English words. Physical Word Flow comparison remains unverified.

**1.1.17:** Removes the duplicate ABC category tab, keeps the Favorites clock first and bottom ABC return key, and adds a dedicated Animals and Nature category with a paw icon in every keyboard mode and both editions. Expands offline emoji suggestions with 1,496 keywords and aliases, preserves CRONCH mappings, and avoids ambiguous partial-word suggestions. Fixes invisible setup test-box text after an accent change by applying matching foreground/background colors on every refresh. Includes the 1.1.16 improvements below.

**1.1.16:** Theme-aware accent resolution fixes mismatched blue cursor nubs and suggestion accents on colored themes. Custom accent selections remain available; Use theme accent restores the coordinated palette. Optional gradients now render on accent surfaces in Flat mode as well, with synchronized pair selection and preview. Screenshot detection scans recent images, retries failed copies, supports common localized screenshot names, and uses durable private image copies for clipboard paste. No new permissions.

**1.1.15 — Project Lumia Archaeology.** The Windows Phone archaeology profiles are now automatic in Flat phone modes: four-row era-specific layouts, symbol and language placement, tap or swipe behavior by generation, refined theme-matched cursor nub, independent contextual predictions and Metro click sound. CRONCH toolbars and features remain intact. The original modern and desktop styles are unchanged. 884/884 regression checks passed, and both editions compile against Android SDK 34. Physical-device verification is still pending. Both production APKs are signed and verified.

**Important:** 1.1.15 uses a new release signing key. Android cannot install it over v1.1.14 or earlier. Uninstall the old edition before installing the matching 1.1.15 APK; this can erase local keyboard settings, learned words, and clipboard history. Keep the older version if you need to preserve that data. See the [complete changelog](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.15).

Features retained from 1.1.14: Number pad now has an abc return key and no longer persists into text fields. The optional unfiltered dictionary appears in the suggestion strip when enabled. Key sound volume is adjustable from 0–100% (default 50%) with preview, and duplicate per-keystroke correction scanning was removed. 848/848 tests passed according to the supplied build report; on-device verification remains pending.

Editions
--------

**Modern**
The full build.

**Download size: ~345.52 MB.** Most of that size is bundled language packs and the three offline Whisper models, so voice typing works without downloading models separately.

- Offline Whisper voice typing
- 2,000,000 original English dictionary entries plus a separate supplemental lexicon of 3,000,000 attested rare forms and proper names; supplemental manual-prefix lookup only (Modern)
- Swipe typing with smart alternatives
- Clipboard history with images
- Screenshot pickup and paste (full photo access is required for automatic detection; gallery-return issue under investigation)
- Inline password autofill support
- Material You and custom themes
- Full toolbar
- 11 languages

**Legacy**
The lightweight build for older Android devices. **Download size: ~3.38 MB.**

- Small install size
- Basic cursor control
- Accent themes
- ASCII faces
- Compatible dictionaries
- No models, no native code, no network permission

Highlights
----------

- Windows Phone inspired flat design
- WP 7, 8, 8.1, Windows 10 Mobile 1511 and 1709, Windows 8 Touch, Split, and Full PC modes
- Cursor nub and spacebar cursor control
- Manual-choose autocorrect. It suggests, you decide.
- CRONCH Mode with exclusive themes and Poultry Prediction
- 72 accent colors, custom colors, and gradients
- Emoji, symbols, Unicode, and temperature panel
- Clipboard with text, images, pin, and delete
- Private by design. Clipboard and voice contents are never logged.

Other keyboards ask, "Did you mean crunch?"

Lumia Keyboard Reborn says, "No. He meant CRONCH." 🐔

Made by CRONCH Labs · github.com/crabcakes97

Built With
----------

Lumia Keyboard Reborn is written from scratch. No Microsoft code, fonts, sounds, or assets are used.

- **Kotlin** — keyboard, settings, suggestions, swipe decoder, clipboard, themes, and input logic
- **Custom Canvas rendering** — keys, panels, animations, and layouts drawn directly for speed and control
- **C++ / JNI** — native voice engine bridge in Modern
- **whisper.cpp** — offline Whisper transcription in Modern
- **OpenAI Whisper models** — tiny, base, and small bundled in Modern
- **Python** — dictionary building and prebuilt word-blob generation
- **Bash** — one build script for both editions, no Gradle
- **Android SDK 34** — targetSdk 34
- **JDK 21 + kotlinc** — build toolchain

Edition comparison
------------------

| | Legacy | Modern |
|---|---|---|
| Android | 4.0+ | 8.0+ |
| Package | `com.cronch.wpkeyboard.legacy` | `com.cronch.wpkeyboard` |
| Voice | On-device Android speech (Android 12+ when available) | Offline Whisper |
| Dictionary | Lightweight | 2,000,000 original English entries + 3,000,000 supplemental entries |
| Native code | None | Yes, voice only |
| Network | No network permission | No network permission |
| Download size | ~3.38 MB | ~345.52 MB |

Build
-----

Requires JDK 21, Android SDK 34 (build-tools and platform), and kotlinc. Set `LUMIA_SIGNING_PASSWORD` privately for your local development keystore; never commit a keystore or its credentials.

```sh
./build.sh all
./build.sh modern
./build.sh legacy
```

[Detailed v1.1.14 documentation, build instructions, and third-party licenses](docs/DETAILED_README.md)

Bug reports
-----------

Found a bug? Open an issue in [GitHub Issues](https://github.com/crabcakes97/LumiaKeyboardReborn/issues/new). Include your device model, Android version, edition (Modern or Legacy), app version, and steps to reproduce the problem. Attach a relevant screenshot or crash log if available, after removing personal information. Never include typed text, clipboard contents, passwords, or voice recordings.

Emoji names and keywords are based on Unicode CLDR release 47 English annotations (Unicode License V3, see docs/UNICODE-CLDR-LICENSE.txt and the bundled APK notice).

Private QA packaging used Kotlin 2.1.20, JDK 21 and Google Maven R8/D8 8.6.27 (set D8_JAR to that official jar). Android SDK 34 resources retained. Original signed model/native assets were reused unchanged; source ZIP never contains signing credentials.
