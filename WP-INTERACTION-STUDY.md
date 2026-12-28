# CRONCH Labs — Project Lumia Archaeology: Interaction Audit II
## Verified stock firmware text-processing and layout subsystem reinspection, public interaction evidence, independent acceptance contracts

27 December 2026 • Public engineering study • Supplement to the 16,790-word Project Lumia Archaeology report. No Microsoft code, dictionary words, assets, fonts, waveforms, extracted binary payloads or screenshots appear in these deliverables.

## Executive result

The six exact archived stock Lumia handset originals were reopened, not just their previous file listings. Each entire original SHA-256 reproduced, totaling 9,779,776,019 bytes. Three bounded passes freshly opened and hashed **851 distinct specimen/path logical candidate payloads, 167,179,076 bytes; 702 parsed actual PE executable/resource structures; zero candidate or PE read errors**. This comprises 325 first-pass keyword-matched candidates, 78 explicitly targeted text processor and locale/lexicon dependency candidates, and 448 further keyboard-layout/word-break/edit-buffer-named dependency records. All 154 prior handset-era path/hash observations matched without conflict. Four WP7.8 IMGFS module directory records were not reconstructed. The 950's 116 language servicing metadata records and numerous specifically named layout DLLs are **not** 116 working keyboard languages or 448 independently verified on-screen keymaps. Exact role requires additional evidence. Prior 22 genuine W10M 1709 x86 logical payload observations are separately retained, not freshly read. Combined scope is 873 distinct candidate/specimen paths with fresh versus retained status; not exhaustive vendor source-function coverage.

Most useful correction: **single-symbol slide entry was documented before WP8.1**. Original 2011 Lumia 800 (WP7.5), Lumia 900 (WP7.8), 520 and 1020 (WP8.0), 930 and 640 (WP8.1/U2), and 950 (W10M) manuals all describe temporary one-symbol entry by moving a held touch from the number/symbol key then lifting. This differs fundamentally from continuous-path word swiping. Historical early modes should not acquire a false claim of word-shape typing, but should retain the documented symbol-only gesture. Additional direct manufacturer documentation supports both local language tap-cycle and intentional hold-selection for suitable profiles, W10M horizontal space language switching, and Shift capitalization of selected text in WP8.1. These verified behaviors should drive original app code and tests, not copied Microsoft algorithms or assets.

### 1. Scope, method and evidence discipline

Original hardware specimens: 900 RM-823 059P3M7 WP7.8 7.10.8858; 520 RM-914 059R9Z8 WP8.0 8.00.10211; 1020 RM-875 059T665 WP8 GDR2 8.00.10328; 930 RM-1045 059V9B0 WP8.1 8.10.12397; 640 LTE RM-1073 059X0B8 WP8.1 U2 8.10.15148; 950 RM-1104 059X4S8 W10M 1511 10.0.10586. Exact full hashes and byte counts are generated below. Separate development reference: genuine Microsoft x86 1709 emulator 15254.1, not the ARM 950 stock image, desktop Windows 1709, or the Lumia 950 XL RM1085 variant. No image flashed or executed.

All six archived firmware originals were independently verified against the recorded complete hashes and sizes before inspecting any logical streams. The 900 ZIP and selected nested ESCO/IMGFS image were verified separately. The FFU descriptor table maps bytes to disk sectors, the primary GPT header and table CRCs were checked, then the MainOS NTFS candidate files were opened. The selected IMGFS records were checked before bounded XPH decoding. Four module directory records remain unresolved as ordinary file streams; no independent OEM certificate-chain validation is asserted.

First pass enumerated actual Windows, System32, en-US, Programs/KeyboardCPL and selected servicing roots, following keyboard-named directories within bounded depth. It inspected keyboard, suggestion, text input, gesture, dictionary, emoji, settings and related keyword candidates. Second pass broadened candidate names using direct observed inventory (MTF, fuzzy, spellcheck, input host/service, locale manager, NL7 lexicons, language routers and LexiconUpdate). Third pass followed layout dependency observed in actual InputService imports and other KBD/word-break-named components. Generic input injection, gaming, inking, drivers not evidenced as typing components were excluded; other KBD-like candidates are retained as adjacent inventory where function uncertain. No user-data partition or unrelated OS subsystem was inspected for content. All code-bearing PE rows record architecture, section metadata, virtual/raw executable size, imported module identities and counts, named export count and bounded resource entry metadata. Resource category IDs and English settings semantic groups are retained, not localized strings. Opaque compiled layout formats are not translated or reconstructed; static symbol/semantic matches do not establish what happens when a user touches a key.

Evidence grades: F fresh logical-file hash, S internal resource/static interface observation, D documented manufacturer or first-party interaction, H contemporary direct hands-on observation, R retained earlier actual static reference, P proposed independent app contract, U unverified. Function/call graph, runtime latency, default settings, exact key geometry, all input scopes and locale coverage cannot be derived solely from DLL names, sizes/hashes or import tables. This audit is a comprehensive bounded survey of identified keyboard candidates and related code-bearing dependencies, not exhaustive disassembly of all OS functions or proof of all original runtime behavior. No source was reverse-executed or copied. The 1.1.23 engineering work and on-device tests are separate from this research report.

### 2. Findings by generation

**WP7.8:** Forty-two ordinary decoded logical IMGFS streams were actually read and match the retained evidence. Four separate KeyboardApi/Mdd/MiniPdd/Pdd-related records are module directory entries, not decoded complete executables. Of 25 dictionary records, 18 are substantial and seven exactly 28 bytes; not 25 proven complete lexicons. The English-US 12,986,742-byte dictionary is an actual locale-specific payload, not vocabulary-count evidence. 107 nonempty en-US KeyboardCPL resource strings categorize suggestions, correction, capitalization, language selection, spacing and learning/reset. No gesture-specific setting text was identified by the classifier, yet the original guide directly says symbol-only glide is supported—important demonstration that missing label does not mean missing behavior. Candidate-select and add-to-dictionary WAV headers re-read as mono 44,100 Hz 16-bit, 1,063/3,330 frames (approximately 24/76ms). These are candidate/dictionary feedback, not a proven ordinary typing click. Independently generate sounds, do not copy waveforms.

**WP8.0 520 vs 1020:** First pass found 63 paths each, 62 shared names, 48 identical hashes. Of 50 common localized settings MUIs, 39 are identical and 11 differ. The US English settings MUI exactly matches (141 nonempty entries, prefix ccd55eb6d312) and the actual English dictionary matches hashes. SuggestionBar.dll has equal 110,592 B size but different payload SHA; device-specific 480×800 vs 768×1280 buckets differ. Extended pass found the real MTF root, MTFServer, MTFBrowserDS, MTFFuzzyDS, MTFSpellcheckDS, three NL7-locale lexicon modules, InputService and LexiconUpdate. MTF.dll 73,728 B, 52,228 virtual executable bytes in both 520 and 1020 but distinct SHA. MTFBrowserDS and MTFSpellcheckDS match exactly across WP8.0 specimens while root/server/fuzzy differ despite equal byte sizes. Crucially fresh WpKbdLayout.dll 65,536 B and US KbdLayout0409.dll 24,576 B match byte-for-byte across 520/1020, as does WordBreakers.dll 28,672 B. This is strong evidence of a common layout/word boundary component family, not exact same runtime display dimensions. Use measured normalized geometry and shared WP8.0 behavior rather than invent GDR2-specific keys. 520 guide describes repeated tap language cycling while 1020 launch guide describes deliberate hold-select, motivating both compatible local actions.

Microsoft December 2012 engineering account describes Word Flow as improved WP7.5 Quick Correct with conversational frequency/preceding-word context/adaptive invisible touch target concepts. Original observed WP8 lexicons and compiled processing modules substantiate relevant subsystem presence, not proprietary ranking internals. Word Flow name does NOT establish full-word gesture typing before WP8.1. Maintain an independently authored core ranking, local vocabulary/context and user-chosen correction behavior. Do not adopt historical accuracy claims, vendor network calls or dictionary contents.

**WP8.1 vs U2:** Direct file checks repeat all 12 930 and 13 640 earlier observations, including 640 3,733,100-byte English dictionary. Settings counts 181 and 193 nonempty strings with shared gesture, capitalization, correction, spacing, learning and emoji categories; extra labels do not establish extra features. Three inner resource entries actually match across both SuggestionBar libraries: STYLES.UIX 1,578 B / prefix 15d174d69108, SUGGESTIONSBAR.UIX 9,312 B / 7b7e74cea5fc, SUGGESTIONSCANDIDATEMODEL.UIX 1,850 B / c4160e27298e. Suggestion items 4,078 B (67f8cc8f30c8 vs 46b2bf08540b) and data table 15,113 B (0581c9df82e5 vs 659b9d62e095) differ. Distinct 1080×1920/720×1280 suggestion constant resources 1,596/1,657 B with 217 B associated tables also differ by hash. Favor sharing familiar WP8.1 visual roles while keeping U2's unique profile ID; difference in data is not proof of changed key coordinates.

The MTF root grows to 94,208 B on both WP8.1 references, with distinct code-section sizes and hashes. Three NL7 locale lexicon DLLs 0011/0404/0804 are actually byte-identical across 930/640. Actual InputService imports CoreMessaging, CoreUIComponents, TextInputFramework and WpKbdLayout.dll on both. The layout DLLs are each 61,440 B but differ in content, with 19,236 virtual executable bytes; WordBreakers.dll differs too. This shows real compiled text processing, framework and layout layers, unlike an inference from key-control-panel names. It does not identify exact code paths for the UI touch sequence. Both guides affirm full word-path typing and automatic separation between successive traces where the language supports it. First-party 2014 tips document selected text Shift case conversion, language-key tap cycle and a setting for returning from emoticons to letters. 8.1 guide also explicitly describes a hold language chooser. App can support both tap cycle and intentional hold chooser without changing host IME.

**W10M 1511 950:** Twelve earlier logical input/settings modules all match. New 116 records are 58 .mum language-qualified manifests and 58 paired catalogs. All 58 MUM files were additionally parsed as actual manifest XML, confirming assembly/package/identity/file/update/component structures; example locale af-za, ARM assembly version 10.0.13169.318. These describe servicing metadata, not evidence that all 58 writing modes are installed or support identical prediction/gestures. 950 SuggestionsBar.dll 139,264 B has modified named inner resources (styles hash 78a870d51ea0; suggestion items 4,110 B, bar 9,340 B, candidate model 1,935 B, data table 15,114 B); 1440×2560 constants 3,575 B and data 217 B hash e3105f62cc41/db55f39ce484. Distinguish compiled lengths from pixel geometry.

MTF.dll W10M is 172,032 B with 138,426 virtual executable bytes; MTFServer 196,608 B, distinct fuzzy/spellcheck/browser data-service modules. MtfDecoder.dll newly observed in 950 candidate set is 245,760 B / 216,797 executable bytes, SHA prefix c1d370e755dbccbb. Spell checking facility 708,608 B and Chinese/Japanese input routers have complete PE structures. InputService imports CoreMessaging/CoreUIComponents/TextInputFramework; MTF/MTFServer import CoreMessaging. Third pass includes many KBD DLLs (candidate system layout/locale records, not necessarily mobile touch layouts) and WordBreakers.dll 40,960 B. These independent static relationships substantiate actual integration layers, not vendor algorithm or runtime call path. Prior real November 2015 950 screenshot size reference shows widths small .827, medium .907, large 1.000 relative; normalized row pitch ~.151 and large pitch gutter ~.10. Keep responsive W10 geometry, do not impose on 7/8.1.

**1709:** Previous genuine x86 SDK installer/VHD verification and 22 logical keyboard file observations remain R evidence. Earlier WOF-aware analysis found file-version 15254.1 and six display buckets with same-sized divergent inner resource identities. This is official dev reference provenance, not ARM 950 OTA or equivalent physical phone. Earlier verified encoded VHD SHA 451d2fba22c097397ac20e7e0b7ea96f0398e0eeaba318b169e5cd4a1c5c161d, 2,885,103,616 B. No fresh whole VHD/actual device execution in this pass; all new conclusions are limited accordingly. 1511/1709 labels stay distinct; where no matched-size physical 1709 image is available, shared W10M renderer dimensions are provisional. No exact pressed nub arrow sprite, haptic amplitude or repeat/touch interval measured.

### 3. Interaction matrix (D/H documents in §5; U explicitly unknown)

| Behavior | WP7.0 | WP7.5 (800 launch docs) | WP7.8 | WP8.0 | WP8.1 / U2 | W10M family |
|---|---|---|---|---|---|---|
| Tap letter / alternates, editor-specific layout | D HTC & CTP | D | D/S | D/S | D/S | D/S, 1709 retained |
| Single shift / caps lock | D HTC hold | D double | D double | D double | D double/hold tips | D double, H hold |
| Temporary single-symbol slide | U | D | D | D both guides | D | D |
| Persistent symbols/secondary page | D | D | D | D | D | D |
| Continuous word shape / auto-space | U | U | no claim | Word Flow predictions, no shape claim | D supported languages | D supported languages |
| Language actions | Optional key D | D tap, single hidden | D tap cycle | D tap (520), hold-select (1020), single hidden | D tap and hold-select, optional comma | D lateral space, H gear/settings |
| Selected text case via Shift | U | U | U | U | D 2014 tips | family continuation P, exact U |
| Cursor editing | D host caret drag | D host | D host | D host | D host | D independent nub directional character/line |
| Placement/vertical keyboard movement | U | U | U | U | U | H held symbol menu / held vertical space on suitable handset |
| Double-space punctuation | U | not checked here | D | D | D | D |
| Candidate replacement, original correction, add-word | D general | D | D/S | D/S | D/S | D/S |
| URL/.com et al. | D CTP input scopes, RTM geometry U | D URL Enter | D field-sensitive | D field-sensitive | D suffix long-hold | H actual URL row; original 1709 geometry U |
| Switch back after emoji/emoticon | U | picker | picker | picker | D option | family, exact U |

WP7.0 manufacturer HTC HD7 launch-era guide confirms hold Shift, alternates, secondary symbols and optional language key. The Microsoft WP7 CTP design guide describes input-scope-specific email/@ and domain, URL/Go, 12-key telephone and search, but is explicitly pre-release—not proof of RTM layout pixels. WP7.5 firmware itself remains unavailable; the 2011 Lumia 800 primary guide is launch-era documentation. Modern, Modern 2026, Windows 8 Touch/Split/Full PC, both release editions, CRONCH themes, screenshot and offline voice are independent enhancement profiles: no phone stock FFU establishes desktop or modern Android behavior. Test these as independent policies.

### 4. Concrete independent acceptance contracts

1. **Press/hold/release:** stable key geometry per touch, one pointer owner, one valid lift commits one action. Real down/popup/drag/up/cancel semantics, and no stale commit after editor change, multi-touch conflict or rotation. Alternate popup anchored to actual key, clamped at edges and one-hand width; valid alternate vs cancel tested. Caps lock off/one-shot/lock, deliberate hold/double paths by documented family; selected text Shift on WP8.1 should case-transform the trusted live range (first-letter then all uppercase). No stale replacement or sensitive field operation.

2. **Quick symbol vs word swipe:** implement transient &123 press/slide/lift in WP75/78/80, not just 8.1/U2/10. A valid tap keeps durable symbol page, explicit second-page control reveals more. Temporary glide commits exactly one selected symbol and restores letters; outside/cancel/multi-pointer no symbol. Separate full-word swipe state; early modes historically tap-first unless explicit enhancement. W10 stationary hold menu eligible only when deliberate symbol glide has not claimed gesture; one operation wins. Test tap &123; quick slide to 7; held related currency/punctuation choice; rotation during transient gesture; W10 hold placement vs movement. No duplicate output.

3. **Language and field policy:** one enabled in-app language should not show redundant switching or accidentally change Android host IME on space swipe. Multiple languages: tap cycles documented legacy profiles, intentional hold opens local enabled-layout chooser for 8.0/8.1 family. Dedicated explicit system keyboard picker remains accessible. W10 directional lateral space selects next/previous in-app language, no literal space committed; held vertical positioning separate from explicit cursor mode. Verify active label, locale and lexicon follow actual selection. URL suffix selection, email/@, phone/number, search and enter action use trusted editor metadata regardless of skin. Do not suggest or learn protected contents. Actual .22 already has domain alternatives; test functionality rather than duplicating.

4. **Word boundaries/candidates:** use real editor word adjacent to cursor; composing span and candidate ranker must reflect it. A maintainer reproduction showed d + accidental space + backspace then ont yielded the text dont while suggestions ignored d. After committed separator deletion reconstruct from editor's full prefix, permit don't as contextual correction, preserve literal when suggest-only. Candidate selection replaces only current verified word/range; stale results cannot target new editor or earlier phrase incorrectly. Regression: d-space-backspace-ont; previous-word tap; selected text replacement; apostrophe; punctuation; rapid edit of wrapped paragraph; secure/password and focus transitions. Learning explicit add-word/reset and safe local field context, no vendor dictionary import.

5. **Continuous path / edit:** 8.1 and W10 documents support word-path up commit and automatic space on consecutive swipes, for supported languages. Test tap burst vs swipe, short/rounded corners, repeated letters, custom Colemak real positions, language and one-hand switching; decoder score remains original and contextual. Don't claim 90% real users from synthetic benchmark. Backspace grapheme-safe single action, hold repeat project-chosen interval; release/cancel ends all callbacks. Toggle double-space punctuation only where enabled and appropriate (not immediate swipe's trailing space, URLs or protected fields). Host cut/copy and selection remain host-driven.

6. **Nub / space / layout:** W10 original guide documents held nub directional character/line movement. Compact arrow/dim feedback is independent reference-inspired art, exact arrow shape/timing U. Maintain one owner (raw drag vs edge repeat) and no skipped lines, stale repeat after lift, duplicate steps. Test line1→2→3→2→1, wrapped paragraphs, edge hold then re-entry, four directions, Unicode, one-hand and rotation. Number-pad space must paint a single label OR symbol; a maintainer reproduction confirmed this overlap in 1.1.22. W10 950 size calibration based on direct measured 2015 screenshots; apply shared geometry provisionally for 1709, preserve 8.1/7.x. No fixed raw pixel dimensions transferred from one phone.

7. **Modern behaviors (independent):** theme auto accent updates on theme selection, custom manual override explicit; a maintainer reproduction confirmed custom accent carryover when switching themes. CRONCH Mode entire accessible row intentional hit, visible state, special themes unlock without forced selection. Automatic screenshot detection confirmed working on Xiaomi once full photo access allowed; partial/denied honest picker hint, no permission bypass. Gallery return wrong activity separately fixed via same-editor and explicit result lifetime, reject stale/secure destinations. Offline voice provider selection choose available local engine, explicit Whisper remains available and latency disclosed; no silent dead end or cloud claim. Test actual Android input method, not just screenshot or mock.

Test gate: pure state and editor-connection regressions, actual SDK compilation both editions, physical Android user workflows, then actual original Lumia hardware/compatible emulator trace for original runtime claims. Compare each mode/theme, orientation, keyboard language, field type and display size; preserve source/APK digests and note whether behavior is D, F/S, R, H or new P. No percentage of original behavior parity should be claimed until original interaction traces are obtained. Modern options should remain optional enhancements rather than erased during historical cleanup.

### 5. Primary documentary references and contemporary hands-on evidence

- [Microsoft pre-release WP7 UI interaction guide, keyboard section pp.18–20](https://manualzz.com/doc/34075862/microsoft-7-series-windows-phone-ui-design-and-interactio...) — context-specific input scopes; pre-release caveat.
- [HTC HD7 manufacturer guide FCC submission, pp.29–30](https://fcc.report/FCC-ID/NM8PD29150/1426050.pdf#page=29) — release-era keys, hold Shift, alternates and editor caret.
- [Nokia Lumia 800 ©2011, pp.26–28](https://usermanual.wiki/Microsoft/A.Manual-1607457.pdf#page=26) — direct early quick symbol, case, language, editor action.
- [Nokia Lumia 900 ©2013, pp.22–25](https://manualzz.com/doc/2079270/nokia-lumia-900-smartphone-user-guide) — symbols, quick glide, tap language cycle, suggestions.
- [Nokia Lumia 520 ©2013, pp.32–35](https://one.nz/MEDIA_ProductCatalog/m11310805_Nokia-lumia520-userguide.pdf#page=32) — WP8.0 quick symbol and repeated language taps.
- [Nokia Lumia 1020 issue 1.0 EN-US ©2013 pp.32–33](https://abcdocz.com/doc/330/user-guide-nokia-lumia-1020-issue-1.0-en-us) — launch guide quick symbol and hold-select language.
- [Microsoft Mobile Lumia WP8.1 Update pp.43–46](https://files.customersaas.com/files/Nokia_Lumia_930_User_manual.pdf#page=43), [8.1 Update 2 pp.43–47](https://www.spark.co.nz/content/dam/kb/public/images/ibase/mobile_devices/MicrosoftLumia640/Microsoft%20Lumia%20640%20-%20User%20Manual.pdf#page=43) — full word shape, local language picker and optional comma.
- [Microsoft Mobile Lumia with W10M pp.47–51](https://files.customersaas.com/files/Microsoft_Lumia_950_User_Manual.pdf#page=47) — cursor direction, lateral space language, quick symbol, words.
- [Microsoft Dec 2012 Word Flow account](https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/), [Microsoft Research 2014 shape-writing](https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/) — public original engineering context; no reconstructed algorithm.
- [Microsoft Devices Oct 2014](https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/) — selected text case, punctuation and dot-com choices, language cycling and emoticon return.
- [Microsoft Devices Sep 2015](https://blogs.windows.com/devices/2015/09/07/swipe-and-send-part-2-more-keyboard-tips-for-windows-phone/) — symbol slide, alternates, add word.
- [Windows Central 2015 Lumia 950 practical behavior](https://www.windowscentral.com/11-keyboard-tips-help-type-faster-windows-10-mobile) — contemporaneous hands-on placement/hold-space vertical move, Shift/cursor/URL. Qualified display-size note only. [Actual three-size visual reference](https://www.windowscentral.com/lumia-950-and-950-xl-change-keyboard-size).
- [Microsoft Windows SDK archive](https://learn.microsoft.com/en-gb/windows/apps/windows-sdk/downloads-archive) — official 1709 emulator lineage, earlier retained observations.

The appendix records selected exact hashes, structural boundaries and coverage. The complete metadata inventory is retained with the research archive. This publication is a research report, not a new APK release; no proprietary binaries or asset distribution, firmware/hardware flashing or claim of exact original runtime behavior.



## Appendix A — fresh original and logical payload coverage, exact reproducible identities

| Handset / OS | Original bytes | Complete SHA-256 | Fresh logical candidates | Prior matched / new | Logical bytes | PE parsed | Unresolved module records / PE errors |
|---|---:|---|---:|---:|---:|---:|---:|
| 900 / WP7.8 7.10.8858 | 366,053,907 | a2c67382202f7f4cf4178b5c59a35c9202f3728e58ce41accb865f85fe159ac9 | 42 | 42 / 0 | 75,830,257 | 13 | 4 / 0 |
| 520 / WP8.0 8.00.10211 | 1,320,943,616 | 06dab6f2523dd20025d5798c055ff13c143ef3e47666bd4ba24cd99d2adbfa86 | 136 | 13 / 123 | 29,606,434 | 135 | 0 / 0 |
| 1020 / WP8 8.00.10328 GDR2 | 1,468,268,544 | 730ffaa6f9e16da1203b85f46472753abe6dadfb74df781c6ad3e5557a005c89 | 136 | 62 / 74 | 29,605,922 | 135 | 0 / 0 |
| 930 / WP8.1 8.10.12397 | 1,757,544,448 | 2088136a624e62a31f5c3260f5996254ad9ead6c7514ee3157f718d137a10e3e | 88 | 12 / 76 | 8,046,592 | 88 | 0 / 0 |
| 640 / WP8.1 U2 8.10.15148 | 1,870,004,224 | 8042ce70d08963b485a68da90981d312f0ad0eed2e39c85854dd5de07d63e3e4 | 90 | 13 / 77 | 11,825,772 | 89 | 0 / 0 |
| 950 / Windows 10 Mobile 1511 10.0.10586 | 2,996,961,280 | 4fcd177127d3e00167afe3ea487e6d31c14dc77d8c341f4b5c1f16994a86c041 | 359 | 12 / 347 | 12,264,099 | 242 | 0 / 0 |

Total fresh handset observations 851, bytes 167,179,076; prior matched 154; zero conflicts and zero prior path misses. Retained official x86 1709 previous 22; no new VHD byte inspection. The complete row-level metadata inventory is retained with the research archive.

### Actual compiled text-processing and layout boundaries (selected module rows)
The table records exact logical byte identity and aggregate executable virtual section bytes as PE metadata. It does not include machine instructions or imply source-code size, function count, or observed execution. Each filename refers to the exact MainOS device image; full paths and all other rows are retained in the research inventory.

| Model | Logical file | Bytes | Virtual exec bytes | SHA-256 | Import modules / named export count |
|---|---|---:|---:|---|---:|
| 900 | SuggestionsBar.dll | 99,800 | 41,349 | b5cf6171e57c80c66c8c45de62c640a1ed834b784f16ff470c2b56cbf0615ba3 | 4 / 2 |
| 520 | SuggestionsBar.dll | 110,592 | 58,549 | b4d8379eb373a8e313b5c778a84579f64850ea3aeac96773b994e9fa8b104642 | 20 / 2 |
| 520 | InputService.dll | 921,600 | 797,203 | 11b7ec6272db108b0525f2f6004e13aff1bb78e36987fd38a5dfa8c512c45945 | 36 / 2 |
| 520 | MTFBrowserDS.dll | 81,920 | 60,175 | 9daa3fe3e01f9ef27236615f27813c782d632f72bf7a40d324e2d9bcdd6972a0 | 26 / 2 |
| 520 | MTFServer.dll | 110,592 | 86,938 | 406bb6d73acb7a04d1355bd1b2e1cd7d52bd8b37757d51383bfe862d3845ed54 | 17 / 6 |
| 520 | NL7Lexicons0011.dll | 2,473,984 | 3,164 | 3ae01a32e36fa0fbfca65c810e0760c6e7c63e8db9d642843d6deebf3c48960e | 5 / 0 |
| 520 | NL7Lexicons0404.dll | 380,928 | 3,164 | b2041f895d86376c118b1fd567e47a65c5ddbfcda0ce77759139578a4c612319 | 5 / 0 |
| 520 | NL7Lexicons0804.dll | 430,080 | 3,164 | 3f74674a7ec93b94ea33942d40a55e5f2853ecfa827892a15aac43b4b5550f7a | 5 / 0 |
| 520 | mtf.dll | 73,728 | 52,228 | f63c8a18faaea4cac427ef7a0fe9311b15091e6987779df952bf7cf0f214401e | 17 / 4 |
| 520 | mtffuzzyds.dll | 45,056 | 26,205 | d855802c21ba9a9d20d24d2197e8040f7b9d0a1027c2d974bad97f2e16d15d1b | 19 / 2 |
| 520 | mtfspellcheckds.dll | 40,960 | 21,314 | cd08a60b6cb3c1a799bbaafda947de25e0701889ebd2852219a359c1890abed7 | 16 / 2 |
| 520 | LexiconUpdate.exe | 40,960 | 21,730 | 3d32678522bfbf8dfd3a50727724ae07d7f8b4d2178ac3d71dfbfd0258ecb9a1 | 24 / 0 |
| 520 | KbdLayout0409.dll | 24,576 | 4,729 | d8e426838f1859b535952a4b833a6ec14a142af4efe7d5dc09a848728a01db01 | 8 / 1 |
| 520 | WordBreakers.dll | 28,672 | 9,535 | e84b4685d22032e33ef3177517216bc7542eddd9b319f0dc6eee16a08a9a83ad | 9 / 2 |
| 520 | WpKbdLayout.dll | 65,536 | 25,604 | 4f976436d9203e423282e9313252d0f1820e59189e4aa9ff41780d6cf3f7e7bd | 14 / 1 |
| 1020 | SuggestionsBar.dll | 110,592 | 58,549 | 1253105385af63b6b8982301748b1f546e425cbd3184b8a3b310ccc35257f697 | 20 / 2 |
| 1020 | InputService.dll | 921,600 | 798,163 | 3b930422a23029eb6da689da83112d650854bf250426f83ee6b9bb6c9fcd26a6 | 36 / 2 |
| 1020 | MTFBrowserDS.dll | 81,920 | 60,175 | 9daa3fe3e01f9ef27236615f27813c782d632f72bf7a40d324e2d9bcdd6972a0 | 26 / 2 |
| 1020 | MTFServer.dll | 110,592 | 86,938 | ee3071c80a9b16682992e72963c829bbae003d22f690c4182c6e9f304864500a | 17 / 6 |
| 1020 | NL7Lexicons0011.dll | 2,473,984 | 3,164 | ff074b71a728fdbdbf3be79e16f0ab5af4796c49d640197f4dcfe943be7687fc | 5 / 0 |
| 1020 | NL7Lexicons0404.dll | 380,928 | 3,164 | 3a7440a7de29b5ad7390a27ce5ca55f4be7aec1d445857c3f65cc3b7a733a305 | 5 / 0 |
| 1020 | NL7Lexicons0804.dll | 430,080 | 3,164 | 7daaa13d6c7b87f8d066246c8bc74990923a47da3f963ec8142f3a4bf42f513a | 5 / 0 |
| 1020 | mtf.dll | 73,728 | 52,228 | f9b6fb0866582fc1953a79fe43f9230e5954f7a880d29cad3407e0241619ad82 | 17 / 4 |
| 1020 | mtffuzzyds.dll | 45,056 | 26,205 | 5cc2e54bd8c468826a31c331b44b03f7856c6be34e0857b7cd9f7ea2d8d5bdea | 19 / 2 |
| 1020 | mtfspellcheckds.dll | 40,960 | 21,314 | cd08a60b6cb3c1a799bbaafda947de25e0701889ebd2852219a359c1890abed7 | 16 / 2 |
| 1020 | LexiconUpdate.exe | 40,960 | 21,730 | f88677c70c35a91c43876a8a4c3d1312da839d4bd15ad607f5f0b7f8e8275ce3 | 24 / 0 |
| 1020 | KbdLayout0409.dll | 24,576 | 4,729 | d8e426838f1859b535952a4b833a6ec14a142af4efe7d5dc09a848728a01db01 | 8 / 1 |
| 1020 | WordBreakers.dll | 28,672 | 9,535 | e84b4685d22032e33ef3177517216bc7542eddd9b319f0dc6eee16a08a9a83ad | 9 / 2 |
| 1020 | WpKbdLayout.dll | 65,536 | 25,604 | 4f976436d9203e423282e9313252d0f1820e59189e4aa9ff41780d6cf3f7e7bd | 14 / 1 |
| 930 | SuggestionsBar.dll | 151,552 | 91,125 | bc03b216593ad76e951d33865fb381208fc20c43966e7b29dbb34df25a8f347e | 24 / 2 |
| 930 | TextInputFramework.dll | 118,784 | 87,013 | ec600be8af23d276551a4e6a3f38321af5cee0b8569b885401263100baca9cfc | 16 / 6 |
| 930 | Windows.UI.Core.TextInput.dll | 65,536 | 36,990 | f3b5eb75c93708af791009458ab9781102a541808df174cc1e997724cce8c2c0 | 16 / 3 |
| 930 | InputService.dll | 1,470,464 | 1,280,915 | 3496e05db2e477fef7a6d8b0f38e650c70aa30852a425b172f79a703ea87e21a | 49 / 2 |
| 930 | MTFBrowserDS.dll | 94,208 | 68,287 | b827b8ffd35e1934d753d9b7a158290ee2ea85c01d276aac1937a4f5fbbf9db4 | 27 / 2 |
| 930 | MTFServer.dll | 106,496 | 81,786 | ae328d25c699fbeed69ed898f37226db09130c7f9cebb2e2d7db1a919d7312b8 | 16 / 6 |
| 930 | NL7Lexicons0011.dll | 2,478,080 | 2,204 | 9b0c385344bc55d871175b28c2a04e815f1a8e6865d8eaefc3b51f70e6b59d1f | 2 / 0 |
| 930 | NL7Lexicons0404.dll | 385,024 | 2,204 | 2b2803e691026d4822e936b07e88368001d99bc68e30b9ad58549043e067a9cd | 2 / 0 |
| 930 | NL7Lexicons0804.dll | 434,176 | 2,204 | cabc35596ed7ed7b13556eb2fff848af5b4fda56a112eba0a911f6f0bec3674e | 2 / 0 |
| 930 | mtf.dll | 94,208 | 69,220 | 6d2f7042cb38a91e7f1e30dd0dde8bf516b74993f4b49e09b35532051d93247d | 17 / 4 |
| 930 | mtffuzzyds.dll | 49,152 | 26,525 | 2fe926d37bf29ec2d154b049d7ff9bad86668105ce189e6061e4995b2ad36550 | 17 / 2 |
| 930 | mtfspellcheckds.dll | 40,960 | 18,578 | 67f7887509755678be96f5da83f4a983a55e39e49c75f721114a02425f42c2ab | 14 / 2 |
| 930 | LexiconUpdate.exe | 40,960 | 17,264 | adb09c288241747d5695c69d73ee3497541b9b15ecc96f9463a6b216c9aa9a69 | 24 / 0 |
| 930 | WordBreakers.dll | 28,672 | 7,343 | 750320fe574358c05c064a5cd2784b0a1817e9f5adf2424123215f997fc4a48f | 7 / 2 |
| 930 | WpKbdLayout.dll | 61,440 | 19,236 | 460593d287806ceb9f2186e56942e64377538652a9479c26d49c2c0279f69f4e | 12 / 1 |
| 640 | SuggestionsBar.dll | 151,552 | 91,253 | fd577e8e5396d2640fe4c31f27ba9ada587eeda50f7f6908b1184ab066be280c | 24 / 2 |
| 640 | TextInputFramework.dll | 114,688 | 87,029 | 17ba4f96ab3ed4c255c02f1cbf22de208003cc831b6e8d3d1fcda669de2b4912 | 16 / 6 |
| 640 | Windows.UI.Core.TextInput.dll | 61,440 | 37,038 | 1801067a6d72731248ad62911b7b93a365e02de76e1729e9f728c90274793300 | 16 / 3 |
| 640 | InputService.dll | 1,495,040 | 1,304,643 | 1337a3d748226a7fd7360672d36a4dd41990a7026d1ea236e56f958c32b0ae34 | 50 / 2 |
| 640 | MTFBrowserDS.dll | 94,208 | 68,527 | 4350874d08abd6a9f2a917a9fa2f96538ecc3f96bfe97ae7c9213f743c0e49c3 | 27 / 2 |
| 640 | MTFServer.dll | 110,592 | 82,922 | 97e083a4eb4cee3b05421023d8110d3dfb6295d106d13b3d4e75ab088182d596 | 16 / 6 |
| 640 | NL7Lexicons0011.dll | 2,478,080 | 2,204 | 9b0c385344bc55d871175b28c2a04e815f1a8e6865d8eaefc3b51f70e6b59d1f | 2 / 0 |
| 640 | NL7Lexicons0404.dll | 385,024 | 2,204 | 2b2803e691026d4822e936b07e88368001d99bc68e30b9ad58549043e067a9cd | 2 / 0 |
| 640 | NL7Lexicons0804.dll | 434,176 | 2,204 | cabc35596ed7ed7b13556eb2fff848af5b4fda56a112eba0a911f6f0bec3674e | 2 / 0 |
| 640 | mtf.dll | 94,208 | 69,556 | 089494f3982342f5dcd9501c60c4c0dcd3b0059c0526e65926445dc01da315cf | 17 / 4 |
| 640 | mtffuzzyds.dll | 49,152 | 26,525 | 1c5b80c771120664b72d764f016bb14cdf87b0fb4575de6b9ab2347271e2bee2 | 17 / 2 |
| 640 | mtfspellcheckds.dll | 40,960 | 18,578 | 67f7887509755678be96f5da83f4a983a55e39e49c75f721114a02425f42c2ab | 14 / 2 |
| 640 | LexiconUpdate.exe | 40,960 | 17,264 | 75892377b651fece8a927489ba5cfd21101a7f73b5428a50c5b014acdd0c012c | 24 / 0 |
| 640 | WordBreakers.dll | 28,672 | 7,343 | 079fbc3f85b087ccd11de5f1453f215023ba87e658539a339e61b4f70a2ca0b5 | 7 / 2 |
| 640 | WpKbdLayout.dll | 61,440 | 19,236 | 45725c5bbb261895aa71be496f9c893d4e3ad39965efb9710d633685c3324b6a | 12 / 1 |
| 950 | SuggestionsBar.dll | 139,264 | 78,037 | 23dbb0c83ae94ef84686fdf01eb998facd7b28ae26dfcc1387b5aa02d411d0c6 | 26 / 2 |
| 950 | TextInputFramework.dll | 245,760 | 212,842 | eb49d75040cf6d064e27e4c666e773ef8959ebddb948e7ee7435d62cde6fa7a2 | 21 / 9 |
| 950 | Windows.UI.Core.TextInput.dll | 135,168 | 101,794 | 62275a4d3df9be1801503d58c617e606f524c496620025d3e27da0904223cdbb | 21 / 3 |
| 950 | InputService.dll | 1,957,888 | 1,700,223 | 0400d0dc5858baa04c260252c453a0f67506013f439726f0b1780c461a2e3383 | 43 / 3 |
| 950 | MTF.dll | 172,032 | 138,426 | 97115976d5ab19fbdef42862c27676f6153afb5b111f7c1794d1f4a74aa97855 | 19 / 3 |
| 950 | MTFBrowserDS.dll | 94,208 | 67,423 | 031f06d47a019b0b37f4b1c97e30d4cc09dd4e55d7637c828cb3361e6d9f37cd | 27 / 2 |
| 950 | MTFFuzzyDS.dll | 86,016 | 57,469 | 54f21df39cb3ed7d078a3239a9553cbc6787bdb78ea375b39ce8d85eb1b4c5b9 | 21 / 2 |
| 950 | MTFServer.dll | 196,608 | 161,864 | 7109e59c253be85e0ce4a5c88ab1fc4e39ae42c355d04024c51c96609a36c4ac | 21 / 9 |
| 950 | MTFSpellcheckDS.dll | 57,344 | 30,402 | ab1d144789c8c22385de37abb7d79a65f57cd83c1c22a355d0fc5df7e5d365bb | 17 / 2 |
| 950 | MsSpellCheckingFacility.dll | 708,608 | 607,353 | 391c514a9da9bb0b32c22b4a058845d3b74042f749e5dc9555b8d1e858633a8e | 45 / 12 |
| 950 | MtfDecoder.dll | 245,760 | 216,797 | c1d370e755dbccbb2598e42c9e46b17b90789a43b869c28f024b8e1b42ec1fe8 | 13 / 2 |
| 950 | NL7Lexicons0404.dll | 385,024 | 2,732 | c28cc466fabdbf41ad4e50f3d0a0e0a17317c15e1607bbee3a561dfc2b83f948 | 2 / 0 |
| 950 | chxinputrouter.dll | 253,952 | 190,593 | a02d909b9b6faf073a9abbd0b94873971075ceea32b1a2c22b6c145437e2cc64 | 23 / 2 |
| 950 | jpninputrouter.dll | 49,152 | 24,289 | e8c5725bd5e7bf7782b7409869d7c8c89492296e21b8659dfe1dd9d7c50edd7d | 10 / 2 |
| 950 | LexiconUpdate.exe | 40,960 | 18,824 | 631b5863446cf30f3fc205623de53fcbefad723eaaed0953d58a62d1847e929e | 24 / 0 |
| 950 | WordBreakers.dll | 40,960 | 15,359 | 29fd084d7440aee20e758fe323b09da73a8f69c6e9e4df7931b771a8d735b64e | 7 / 2 |

The 900 four unresolved module directory records were k.KeyboardApi.dll, KeyboardMdd.dll, Keyboard_MiniPdd.dll, Keyboard_Pdd.dll. No other candidate read/PE errors recorded by these bounded methods; this is not an assertion about nonselected components or optional absent directories. All paths and skips are included in the per-model JSON observations.


## Appendix B — fresh display and typography measurement
The maintainer explicitly requested fine-tuning across the original displays. Preserve the already favorable 7.x and 8.1 proportions. The following are measured raster bounds, not a vendor font identity or raw layout constant. Temporary public reference images were fetched for measurement only; neither image is included in the report.

- W10M 1511: [25 November 2015 actual Lumia 950 size comparison](https://www.windowscentral.com/lumia-950-and-950-xl-change-keyboard-size), [2048×1202 JPEG](https://cdn.mos.cms.futurecdn.net/YrXVSvio2Jhi7n9PU5Csnj.jpg), exact SHA-256 8894de897ac2982ae97a717b9f637b79b7ac62ccfd0fcf82e126fa396cd8e951, matches previous source. Dark-theme URL editor. Three independent screen captures in order small / medium / large. Character top-row face boundaries sampled at top+9 px, grayscale key-face band 39<mean RGB<85; median centers give pitch. Bright neutral character bounds require all RGB channels >=160, and exclude adjacent key by measured face rectangles. JPEG anti-aliasing and pixel-resampling mean these are approximate thresholded glyph extents, not nominal sp or point sizes.
- WP8.1: [Microsoft 9 May 2014 direct landscape Word Flow screenshot](https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/), [650×390 JPEG](https://winblogs.thesourcemediaassets.com/sites/43/2014/05/Word-Flow_01.jpg), SHA-256 36c97291a480a6ba2b002dd3b63c3a7f7559f25ccde25d0406e038511ec83e81. Raster typography measured away from yellow swipe trace (third row). A landscape shot from another app/scale is not an exact portrait typography target.

| W10M size | Measured top-row median pitch | Face width range | Approx top-row face height | Measured neutral w/o glyph height | q/p glyph height incl descender | Idle warm nub core bbox |
|---|---:|---:|---:|---|---|---|
| Small | 56.0 px | 48–49 px | 78 px | 15/15 px | 22/22 px | 10×9 px |
| Medium | 61.5 px | 54–55 px | 86 px | 16/17 px | 24/24 px | 10×10 px |
| Large (stock default in source article) | 67.5 px | 60–61 px | 97 px | 18/19 px | 27/26 px | 10×11 px |

Small/medium/large face gutter about 7–8 px; occupied grid ratios near .827/.907/1.000. For W10M, neutral lowercase x-height approximately .26–.28 of **letter pitch**, descender glyph q/p approximately .39–.40 of pitch under this raster test. Warm idle nub accent core diameter about .15–.18 pitch (equivalently radius .075–.09). Existing original Archaeology.nubGeometry computes default core radius near .08 of pitch, consistent with idle core measurement; do not arbitrarily enlarge it. Outer ring appears larger/darker and follows gutter/key palette; precise boundary ambiguous against neighboring grayscale keys. The original light-theme photo corroborates a contrasting inner/outer ring and central accent ([Windows Central 2015 precision stick](https://www.windowscentral.com/keyboard-windows-10-phone-has-virtual-precision-pointing-stick)); angled photo not suitable for dimensions. The 8.1 actual landscape 53px letter pitch and 12px third-row x-height (~.226), b ascender 18px support keeping its existing font/geometry values independently from W10M; no decision to compact or expand already approved WP7/8.1 defaults. No original public screenshot in this pass establishes exact 7.0 label sizes or proportions, nor 1709 same-screen active font metrics.

Apply this **bounded visual delta** only if an actual rendered .23 W10M comparison misses: use Android's independent chosen typeface and Paint glyph bounds to calibrate text size to the observed neutral lowercase height/pitch ratio (nominal default near .27), while preserving accessibility font and per-era user adjustment. Actual font family, weight, stroke width, kerning, point size, DPI, model-wide physical dimensions, and Segoe font files were not identified from the raster or firmware and must not be guessed, copied or redistributed. Preserve host contrast and matching accent on keys, nub, suggestions and labels; the visual target is independent raster similarity, not OEM font reproduction. Measure portrait and landscape separately when additional original-device references become available.

Pressed nub arrows: original Microsoft W10M manual p.49 illustrates four directional arrows as a teaching schematic, not extracted pressed-state graphic. A contemporaneous [Ars Technica Dec 2015 review](https://arstechnica.com/gadgets/2015/12/windows-10-mobile-review-windows-on-phones-gets-rebooted-again/) describes arrow-key feedback while pressed. A [Feb 2015 preview hands-on](https://bookofadamz.com/windows-10-preview-for-phones-is-a-big-mess-so-far-but-thats-okay/) describes dimmer surrounding keys and small four-direction arrows; that is a preview observation not proof of exact 1511/1709 opacity, positions or arrow dimensions. Use independently drawn compact directional feedback as provisional, preserve accent/ring and test direction-state highlighting and canceled touch, rather than claim byte-exact original pressed artwork. No exact physical hold/release visual pose or font measurement is asserted for 1709. Continue to source an original hardware screen recording if the maintainer can obtain one.



## 1.1.26 follow-up: interaction, correction and Modern mode

The six original handset archives (Lumia 900, 520, 1020, 930, 640 and 950) were reverified; the separate 1709 x86 emulator reference remains comparative evidence. The deep static sweep examined 77 module/specimen pairs with validated executable starts for 70. Counts represent bounded static observations rather than unique functions, runtime traces or a reproduction of vendor algorithms. WP7.0/7.5 rely on contemporary Microsoft documentation; WP7.8's executable analysis is limited, and 1709's retained resource observations are not newly disassembled code. No proprietary code, assets, dictionaries or fonts are shipped.

| Era | Independent implementation / evidence |
| --- | --- |
| 7.0–7.8 | Microsoft launch-era press/slide/release Shift and single-symbol interaction; no later Word Flow in these profiles. |
| 8.0 | Era-specific symbol and language behavior; tap-first layout. |
| 8.1 / Update 2 | Shared suggestion UI resource evidence, documented Word Flow and alternates; no invented U2 differences. |
| 10 Mobile 1511 / 1709 | Separate reference profiles, cursor nub and field-specific behavior, guarded selected-word replacement; original device timings and exact ranking remain unverified. |
| Modern | Independent context ranking and correction, optional punctuation return, and normal Android hardware drawing separate from Whisper inference. |

For Modern mode we compared [AOSP LatinIME Suggest.java](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/master/java/src/com/android/inputmethod/latin/Suggest.java) and [LatinIME.java](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/src/com/android/inputmethod/latin/LatinIME.java), plus [Gboard's text correction documentation](https://support.google.com/gboard/answer/7068415). These references distinguish manual suggestions from confidence-gated edits, reject inappropriate replacements in protected contexts, and support user correction/undo. They do not reveal Gboard's proprietary engine. Our Kotlin implementation retains existing local word and frequency data rather than adding a language model. A 24-row access-order cache stores only matched public corpus rows. Automatic context-assisted decisions require a dominant continuation of at least two preceding words and an equally close familiar candidate; otherwise the typed text remains unchanged. A small known-typo fixture covers noisy dictionary entries and preserves learned literals. No prediction model size increase, network connection, or GPU requirement.

The [Android hardware acceleration documentation](https://developer.android.com/topic/performance/views/hardware-accel-views) and [InputMethodService implementation](https://android.googlesource.com/platform/frameworks/base/+/5a13569/core/java/android/inputmethodservice/InputMethodService.java) describe capability-based accelerated IME drawing and a pre-API21 opt-in. The app explicitly requests platform hardware acceleration without tying it to the optional Vulkan speech backend. No forced persistent hardware layers. Physical rendering, timing, thermals and GPU benefit remain to be measured.


## Code-path Audit III — deeper static reinspection
27 December 2026 • Public summary of independent engineering study, supplement to the original study and Interaction Audit II.

### Scope and reproducibility
The six complete, previously archived Lumia handset originals were read again and their SHA-256 and byte lengths reverified: 9,779,776,019 bytes. The WP8/8.1/W10M FFU segment manifest checks every ordered segment, complete byte length and whole hash before mounting a bounded read-only virtual MainOS NTFS stream; partition table integrity is checked by the existing reader. The WP7.8 ZIP, nested ESCO and boot.img are separately hash verified; selected ordinary IMGFS records are decoded in memory. This pass then opens selected actual compiled keyboard, input-service, layout, suggestion and text-processing payloads and checks each against the previous audited logical file hash. No raw bytes, disassembly listings, code, resources, proprietary fonts or dictionary data are included in the deliverables.

We examined 77 specimen/module pairs. Seventy had validated executable entry addresses and were scanned with Capstone Thumb disassembly, totaling 42,885 validated code starts / 2,603,407 decoded instructions / 133,387 direct call-site observations. 7,628 scanned intervals had at least one resolved import edge. Five resource-only/entryless settings modules and two WP7.8 payloads did not expose validated code starts in this method. WP7.8 has an export-start-only scan (some CE IMGFS module directories remain unreconstructed), not full function extent recovery. For ARMNT, exception table BeginAddress RVAs and nonforwarded exports were checked against mapped executable sections. Intervals extend to the next validated start or executable section bound and at most 65,536 bytes; undecodable bytes stop the interval. The scan counts branches to known starts, direct calls, indirect calls, and only simple intra-block literal/MOVW/MOVT/LDR register flows into verified IAT addresses or short import thunks. Names are categorized into broad semantic groups; these are not precise recovered functions or vendor logic. Counts include repeated code across devices and may include code-aligned data in imperfect intervals; they are neither unique functions nor executed instructions. COM/indirect virtual dispatch and unobserved branches remain unresolved. No original handset or emulator was executed.

| Device | Module pairs | Decoded | Validated starts | Decoded instructions | Direct call sites | Intervals with resolved import |
|---|---:|---:|---:|---:|---:|---:|
| Lumia 900 WP7.8 | 6 | 4 | 9 | 6,604 | 368 | 1 |
| Lumia 520 WP8.0 | 13 | 12 | 5,390 | 353,117 | 18,922 | 1,042 |
| Lumia 1020 WP8.0 GDR2 | 13 | 12 | 5,386 | 353,493 | 18,938 | 1,046 |
| Lumia 930 WP8.1 | 15 | 14 | 9,917 | 541,331 | 28,788 | 1,626 |
| Lumia 640 WP8.1 U2 | 15 | 14 | 10,135 | 562,927 | 30,139 | 1,632 |
| Lumia 950 W10M 1511 | 15 | 14 | 12,048 | 785,935 | 36,232 | 2,281 |

1709 remains an actual previously verified Microsoft x86 emulator resource and file reference (22 retained observations); no fresh x86 code path analysis or physical 1709 test is claimed. WP7.0/7.5 still rely on primary launch-era guidance, not verified handset binaries.

### Compiled subsystem findings
WP8.0 InputService is an independently observable substantial compiled layer: 3,766 / 3,762 validated starts and 240,254 / 240,630 instruction observations in 520/1020. Resolved imports include broad text-buffer, input and locale categories. US layout and word-break module pairs agree in decoded counts and previously validated hashes, supporting common layout/word-boundary architecture despite different screens. MTF/browser/fuzzy/spellcheck components are separately present, not proof of a single explicit mathematical decoder.

WP8.1 InputService grows to 6,204 starts and 348,160 instructions; U2 has 6,308 starts and 362,942 instructions. SuggestionsBar.dll partitions: 594/600 starts and 24,648/24,688 instruction observations; both have 1,306 direct call-site observations. WpKbdLayout and WordBreakers scans yield matching interval counts and instruction counts across these specimens, despite previous different file hashes. This is evidence of strongly related code structure, not exact identical UI/prediction or timing. Settings executable, suggestion rendering/runtime, text framework and separate candidate/data-service layers all have actual resolved import evidence.

W10M 1511 InputService scan yields 6,083 starts, 464,459 decoded instructions, 23,702 direct calls and 1,048 intervals with resolved IAT paths. The actual MtfDecoder.dll shows 565 validated starts, 30,260 instructions, 1,271 direct calls and 41 intervals with resolved imports, including text-buffer and an input-event category. It is not justified to attribute all those functions to swipe, to infer exact thresholds/ranking, or copy proprietary tables. This supports our separate editor, input-model, suggestion, and renderer modules, not one monolithic keyboard.

### Concrete behavior gaps and independent implementation
- **WP7 Shift glide:** Microsoft's 2011 keyboard engineering tips explicitly document sliding from Shift or Numbers/Symbols to a character. Reborn previously implemented temporary symbol glide (7.5/7.8 onward), but not the Shift equivalent, and excluded the 7.0 symbol shortcut. The pre-Mango date now supports enabling 7.0 symbol glide using the existing original gesture. Add a WP7-family flat-style single-pointer gesture: drag from Shift before hold-lock, visibly select a letter, release uppercase exactly once. Tap still shifts, deliberate hold still locks, cancel/outside/multiple pointers or layout change never commit. Use existing locale casing and original Android gesture thresholds (no claimed vendor timing). Scope early WP7; retain existing later profiles.
- **Selected-word correction:** Microsoft Lumia 950 guide pp.49–50 describes tapping a wrong word to see alternatives, and tapping an unknown word to add it. Microsoft 2014 Word Flow tips document add-word after selecting shaped text. Reborn cleared all candidates when any text was selected. Add historical-mode manual candidates only for a bounded single lexical token selected in a non-protected, suggestion-enabled editor. Use independent local correction ranking, original literal and explicit add when valid. Before replacement, verify exact editor identity, range, selected text and displayed choice, commit only the selected token without appending a space; reject stale selections. No automatic selection learning, no persistent capture or cloud. Multi-word selections retain existing copy/cut/edit and Shift case behavior. Existing immediate autocorrect revert remains.
- **Metro UI:** Microsoft WP8.1 Settings reference screenshots show light large headers and readable regular control labels. Keep original Android sans-serif weights (no Microsoft font files); apply regular to small actions, radio rows, entry fields, values and footer. Retain light pivot/title. Hue is degrees, not percentage. Remove decorative About flourish; maintain credits, privacy, diagnostics and CRONCH Labs identity. Update roadmap to observed behavior refinement, offline prediction and GPU device validation, accessibility / clipboard polish.
- **Observed Android redraw behavior:** a maintainer-recorded Android regression demonstration confirms correct active GPU app profile changing and keyboard appearance changing, but Settings Activity recreation causes a jump, scroll loss and visible IME flicker. In-place profile refresh should keep the Activity, test editor, and existing scroll containers while rebuilding dependent mode views and disposing stale callbacks. Rapid pivot changes should cancel old animations, reset transforms and honor Metro animations setting. Maintainer also reported a faint accent strip on the left near the keyboard; existing nub edge-repeat code paints a full-height accent rectangle at the edge, independently from the nub arrow. Remove that redundant overlay, preserve four-direction arrow and repeat logic. Actual retest needed. Previous screenshot of circular .24 sliders and apparent profile-switch failure were explained by two installed versions; not confirmed .25/.26 bugs.

### Primary evidence (behavior, distinct from static binary inference)
- Microsoft, “The science behind the Windows Phone keyboard” (2011): https://blogs.windows.com/windowsexperience/2011/04/28/the-science-behind-the-windows-phone-keyboard/
- Microsoft Lumia 950 manual, pp.49–50: https://files.customersaas.com/files/Microsoft_Lumia_950_User_Manual.pdf#page=50
- Microsoft, “Windows Phone 8.1: Essential Features and Tips” (2014): https://blogs.windows.com/devices/2014/09/23/windows-phone-8-1-essential-features-tips/
- Microsoft, “Swipe and Send: Best Word Flow Tips for Lumia” (2014): https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/
- Microsoft, “The secrets of the Windows Phone 8 keyboard” (2012): https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/
- Microsoft WP8.1 Settings reference (2015): https://winblogs.thesourcemediaassets.com/sites/43/2015/09/Windows-Phone-8_1_Sync-settings.jpg
- Android hardware acceleration for views: https://developer.android.com/topic/performance/hardware-accel — UI acceleration is default on capable Android versions at our target API, independent of optional GPU Whisper final decoding.

This pass improves evidence breadth and enables two concrete independent interaction implementations. It cannot certify every vendor runtime gesture, proprietary ranking function, touch threshold, locale-specific geometry, or stock hardware performance. Original-device and genuine emulator traces are the next validation step. Supporting aggregate observations and hashes were retained separately; this public study contains no firmware payload.

### Follow-up UI cleanup
The clipboard instruction rows were removed at the maintainer’s request; actual cards, labels, tap/hold actions and destructive-action confirmations remain. Detailed firmware evidence moved out of Settings into this study; concise labels remain. WP7 pre-Mango symbol glide enabled based on the April 2011 primary reference.

### Community-driven accessibility and convenience
The maintainer provided the Reddit comment requesting automatic return to letters after punctuation. Add a default-off Typing preference, distinct from the momentary symbol glide and emoticon-return behavior. A committed punctuation token on the persistent SYM/SYM2 page may return to ALPHA in a normal unprotected text field. Digits, mathematical symbols, numeric pads, URL/email/phone/password fields, disabled preference and other modes stay unchanged. This is an independent optional convenience, not a claim that every Microsoft version used that default.


### 1.1.28 implementation and quality-of-life follow-up
Ordinary candidate ranking was moved to a coalescing background worker, with the newest result validated against the live input scope. Source regression fixtures cover clipboard hide/reopen, established-word capacity and probation persistence, contractions, and latest-only scheduling; this is independent Android engineering, not proof of the vendor implementation. Both release APKs passed signing and package checks and 1,181 host checks passed. Physical device testing remains necessary.

## 1.1.29–1.1.31 sound reference and independent recreation

The original stock WP7.8 Lumia 900 RM-823 / 059P3M7 (build 7.10.8858) was re-read using the exact verified firmware ZIP SHA-256 `a2c67382202f7f4cf4178b5c59a35c9202f3728e58ce41accb865f85fe159ac9` and exact OS image SHA-256 `782ab1c892846c8c9090ad9727cdaa3dea458713583dbbbb253385a7de944812`. In addition to the previously observed distinct candidate-select/add-to-dictionary feedback effects, a logical IMGFS file named `KbdKeyTap.wav` was found at directory-record offset `0x1474e70c`: 2,736 bytes; 44,100 Hz mono 16-bit PCM; 1,346 frames, approximately 30.52 ms; prominent measured register near 668 Hz. This is authentic static filename/content evidence, not a runtime trace. Its SHA-256 is `204b9073343b4495061f69dc7502d941d61473eec6e6c48062bc3e1ff3d9f60d`.

The new Variant A sound is a separate, independent resonator/noise design, 1,367 samples at 44,100 Hz (31.0 ms, prominent ~670 Hz), generated only from original parameters in `tools/regenerate-wp78-warm-click.py`. It exactly matches the auditioned original-design recording, verified SHA-256 `ffe81f2408a9b62901b3fc803c4ec52d82d9e7248350f8432dc23456b4b538d4`. No source waveform, audio samples, or proprietary firmware bytes were used as inputs or included in the project.

Read-only direct checks of the allocated NTFS path `PROGRAMS\CommonFiles\Sounds` in the previously verified firmware then located the actual later-era tap files. These reads verified the prior first-range hash and all fetched embedded FFU security chunks; the static files were decoded as short UI WAVs. The firmware/references form one audible tap family:

| Profile | Specimen | KbdKeyTap.wav PCM and SHA-256 |
| --- | --- | --- |
| WP7.8 | Lumia 900 RM-823 | 44.1 kHz, 1,346 frames, 2,736 bytes; `204b9073343b4495061f69dc7502d941d61473eec6e6c48062bc3e1ff3d9f60d` |
| WP8.0 | Lumia 520 RM-914 | exact same file SHA-256 and sample format |
| WP8.1 | Lumia 930 RM-1045 | exact same file SHA-256 and sample format |
| WP8.1 Update 2 | Lumia 640 RM-1073 | exact same file SHA-256 and sample format |
| W10M 1511 | Lumia 950 RM-1104 | 48 kHz, 1,466 frames, 2,976 bytes; `4c00fc75d7ab2f59a8f20dd0faa389c69499f25866cbf2ad4b6592ffecc6749f` |

The 1511 stock reference has 30.54 ms length, ~665 Hz dominant register, and ~645 Hz spectral centroid, compared with ~668 Hz / ~645 Hz for the older file. For reference-only analysis, sample-rate converting the older stock waveform to 48 kHz produced normalized cross-correlation 0.999897 at zero lag with the 1511 reference; this supports the same audible family, not a claim of bitwise file identity or runtime behavior. No stock audio sample was incorporated into the implementation. The older stock specimens also have distinct named `KbdSpacebar.wav`, `KbdFunction.wav`, and `KbdAccentPicker.wav` references; their hashes are recorded in the research extraction receipts. The existing app plays one chosen pack for all key events; this checkpoint does not claim distinct per-key feedback use without further interaction testing.

Era automatic now shares the single verified independent warm tap design in WP7.8, WP8.0, WP8.1, WP8.1 Update 2 and W10M 1511. All other profiles retain Soft until their reference is verified. All explicitly stored concrete sound packs (including None), old pack waveforms, master mute, and volume remain unchanged. No physical device playback parity is claimed.

1.1.29 role-specific follow-up: the warm pack now also has independently synthesized 24 ms spacebar and function/candidate sounds, plus a 76 ms explicit dictionary-add effect. The older spacebar files match across specimens and the older function/candidate WAVs are identical; 1511 uses the same audible family at a different PCM rate for keyboard files. A single shared throttled SoundPool route plays at most one cue per event; explicit older packs and mute retain their existing waveforms. Accent picker and caret/nub feedback are pending: the generic cursor callbacks do not expose a reliably distinct joystick/flick source, and alternative text uses the same callback as ordinary text. No 1709 stock parity claim. This records the independent implementation included in 1.1.31, not an installed-device result.

## Right nub placement correction (1.1.32)

The maintainer supplied an original-device one-handed reference showing the right nub at the M/Delete junction, not the N/M junction. The prior independent implementation mistakenly assumed geometric symmetry and its host regression asserted the same wrong value. The correct right reference is adjacent to Delete (8.5 of a 10-unit English QWERTY shift row), independently of one-hand scale, optional number row or adjusted key widths. The vertical anchor uses the shared row boundary, not the height of either neighboring key face. The left z/x position, grab size, cursor ownership, directional movement, sound and other era behavior remain unchanged. This is evidence of a corrected visual relationship, not proof of exact firmware timing or ranking parity.
