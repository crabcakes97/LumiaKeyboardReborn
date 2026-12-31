![CRONCH Labs](https://github.com/crabcakes97/CRONCH-Labs/blob/main/assets/cronch-labs.png?raw=true)

Lumia Keyboard Reborn
=====================

**CRONCH Labs**

Lumia Keyboard Reborn is a powerful Android keyboard built from scratch with a Windows Phone soul and modern muscle.

It brings back the clean, flat, fast typing feel people loved, then adds the tools a modern keyboard needs: swipe typing, smart suggestions, clipboard history, screenshot paste, emoji, symbols, cursor control, themes, and offline voice typing.

No account. No cloud typing. Neither edition requests INTERNET. Automatic cloud backup is disabled. Your words stay on your phone.

**Latest release — 1.1.40:** [Release notes and checksums](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.40) · [Modern APK (Android 8.0+)](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/download/v1.1.40/LumiaKeyboardReborn-Modern-1.1.40.apk) · [Legacy APK (Android 4.0+)](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/download/v1.1.40/LumiaKeyboardReborn-Legacy-1.1.40.apk)

## 1.1.43 — Emoji search and keyboard placement QA

Removed every arrow button and the permanent search instruction row from emoji search: swipe horizontally through results, use Back to return to browsing, and × to clear. Windows Phone cursor nub arrows remain unchanged. W10 Mobile spacebar accepts a deliberate vertical drag without waiting for long press, and floating placement uses the full safe display bounds instead of the docked IME configuration; the measured keyboard stays intact within the host bound. Physical device validation still pending.

## 1.1.42 — Language and interaction QA

Russian (Русский) ЙЦУКЕН with ё/Ё via long-press е, offline Russian frequency lexicon, and language-specific correction geometry; German QWERTZ now has dedicated ä/ö/ü/ß keys. Choose **Settings → Typing → Languages**, tap to enable and hold to make current. Language preferences and learned words remain separate. Russian frequency data is licensed CC BY-SA 4.0; see [attribution](docs/RUSSIAN-LEXICON-ATTRIBUTION.txt).

Original emoji browsing grid restored; search is a contextual toolbar icon, with compact arrows and clear control in the search view. W10M nub feedback uses white inactive arrowheads and an accent shaft from the center for active movement. Suggestion replacement uses verified selection rather than deleting the old word first. Physical-device testing remains pending.

English context evidence now ranks genuine single-edit typos using the plausible corpus continuations rather than unrelated next words. Two seeded synthetic replays (480 cases, exact .41 corpus) improved manual top-1 from 297 to 431 and top-3 from 318 to 445. Unknown-word correct autocorrections increased 162 to 172 of 234; incorrect autocorrections fell 24 to 14. All 246 known typo-like literals and 480 clean words remained unmodified. This is synthetic corpus-derived evidence, not measured real-world typing accuracy.

**Previous QA:** [1.1.41 signed Modern and Legacy APKs, changelog and checksums](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.41-qa). The stable release remains 1.1.40.

## 1.1.40 — Typing reliability and dictionary polish

Autocorrect, suggestion taps, glide replacements and undo now use a verified editor-suffix replacement rather than assuming a composing region still exists. ASCII emoticon return preserves the selected preference and synchronizes the visible and pending keyboard page. ChatGPT, Gemini, Claude, Grok, DeepSeek and Copilot are ordinary English dictionary entries in both editions without an extra toggle. Two-letter frequency indexing limits completion scans while preserving rank; redundant page and shift redraws are avoided. Both original offline payloads and the existing signing certificate remain unchanged.

**Verification:** 226 new host repair checks and prior regression suites passed. Both release APKs were compiled, signed and independently verified. Physical duplicate-word replacement and emoticon return retesting is still welcome; no end-to-end typing-speed improvement is claimed. [Full release changelog and checksums](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.40).

## 1.1.39 — Windows 10 Mobile polish and context quality

Smaller action glyphs with the same touch targets, regular key lettering, wider comma, narrower spacebar, and subtler space marks across Windows 10 Mobile layouts. Hold Space in Move/Language mode to move the keyboard vertically; Warm is the default sound for new preferences. English contextual predictions better recover missing initial letters and respect sentence boundaries. Opt-in autocorrect protects known and learned words and abstains on conflicting evidence. Both editions retain offline assets and the existing signing certificate. Both signed APKs passed build and host checks; real-device validation remains pending. See the [release notes and measured synthetic cases](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.39).

## 1.1.36 — Toolbar and number return timer

This update adds the optional collapsible toolbar with a left/right three-dot menu, correct standalone English “i” capitalization, and an adjustable 0–3 second return-to-ABC timer after number entry. It corrects the standalone heart emoji category, improves cursor nub drag ownership and nearby-key forgiveness, and fixes the screenshot clipboard chip. Existing offline typing, five-million-entry English dictionary, Modern local GIF clipboard/picker and prior interaction features are preserved.

**Verification:** Both signed APKs were built from the [verified 1.1.36 source](https://github.com/crabcakes97/LumiaKeyboardReborn/commit/7001842c0af2ac008c870d3c96e3cc7fae69686a). 27 host suites passed, including 1,767 general regressions and the 3,972-sequence emoji catalog. Both signing certificates match 1.1.35; matching 1.1.35 installations can normally upgrade in place. Phone typing latency and interaction remain subject to physical-device testing. No new network permission.

**简体中文 — 1.1.36：** [正式版下载及校验值](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.36)。新增可折叠工具栏、可选左右三点菜单及数字输入后返回字母键盘的可调计时器；修复英文独立 i 自动大写、爱心表情分类、光标控制点拖动和截图剪贴板提示。保留完整离线词典和已有本地 GIF 功能。两版使用 1.1.35 相同的发布签名，主机测试通过，实机延迟仍需验证。

**Research and development:** Project Lumia Archaeology involved substantial comparison of public Lumia documentation, reference screenshots, confirmed firmware inventories and selected keyboard-component resource evidence across Windows Phone 7.8 through Windows 10 Mobile, plus published gesture-recognition and motor-control research. The custom Kotlin/Canvas IME and Poultry Prediction engine are written independently; AOSP LatinIME combined wordlists (Apache 2.0) contribute dictionary inputs alongside FrequencyWords, SCOWL and GeoNames. The exact LatinIME wordlist revision is not recorded. No Microsoft code, fonts, sounds or proprietary keyboard assets are incorporated. Read the [full firmware study](WP-STUDY.md) and see the [1.1.19 changelog](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.19).

The public comparative research is available in the [full firmware study](WP-STUDY.md) and [Windows Phone interaction and code-path study](WP-INTERACTION-STUDY.md). The latter includes the deeper Code-path Audit III: 77 specimen/module pairs, 70 with validated code entry points, 42,885 validated starts, 2,603,407 decoded instruction observations and 133,387 direct call-site observations across six verified handset images. These are bounded static observations, not unique recovered functions, source code, or proof of runtime parity.

## 1.1.35 — Local GIFs and era-specific symbol icons


**Signing change (important):** Starting with 1.1.35, Modern and Legacy are signed with a new CRONCH Labs release certificate. Android cannot update an installation signed with the previous certificate. Enable a fallback keyboard, export or note settings where possible, uninstall the previous edition (1.1.34 or earlier), then install the corresponding current release APK from this repository. Uninstalling may remove keyboard settings, learned words and clipboard history. Do not uninstall if you need to preserve data that you cannot export. New installations are unaffected.

**签名变更：** 从 1.1.35 起使用新的 CRONCH Labs 发布签名。旧签名版本无法直接覆盖安装；请先启用备用键盘并备份可导出的设置，再卸载旧版并安装新 APK。卸载可能清除设置、学习词汇和剪贴板记录。

New certificate SHA-256: `a9e86cf19cfc16b18010136bbe9e25bfc513c757acbc9c7b3ebe3d4e4c51dee9`. The signing credentials are not distributed with the source.

**QA follow-up:** separate photo/GIF quotas, deduplicated language loading, cold-swipe diagnostics and ordering, background opt-in Space autocorrection, same-app word-order context, and return to letters when an ordinary keyboard reopen leaves the emoji panel. Confirmed same-editor screenshot restoration retains its panel; normal clipboard/helper behavior is unchanged. Physical device validation remains pending.


- Modern: Clipboard → GIFs → Browse local GIFs and reuse saved GIFs. Original bytes preserve animation in compatible receiving apps; previews are static. No online GIF provider or network access. GIF and photo history can be cleared separately.
- WP7/8 number/symbol page uses a more-symbols arrow instead of the Shift arrow. Windows 10 Mobile has an independently drawn circled chevron. Existing height settings and default geometry remain unchanged, including 8.1 and Update 2.
- Warm sound pack remains available; no original Microsoft assets are shipped.

**简体中文 — 1.1.35：** Modern 剪贴板新增本地 GIF 标签及选择器，保留原始动画数据，不接入在线 GIF 服务或互联网权限。修正各时代符号页图标，保留键盘高度和已有声音预设。

## 1.1.34 — Early Lumia visual fidelity, Word Flow and settings swipe fixes

**7.0–8.0 visual fidelity fixes:** WP7.0, WP7.5 and WP7.8 share the Lumia 900-family visual reference, retaining their different input behavior. A contemporary WP7.8 Lumia 510 runtime screenshot (same 480×800 class) verifies 48px key pitch, 42×78px faces, 6px gutters on both axes, 84px row pitch, and median 16px lowercase glyph extent. The new independent Android layout normalizes these dimensions to the available width with bounded responsive sizes and measures the existing Android font's lowercase glyph height; original Microsoft fonts are not included. WP8.0 uses the genuine Lumia 1020 GDR2 firmware reference plus the original launch manual's approximately 27/155 row pitch and a period landscape photo for provisional gap/label calibration; the one-language letter layout places the comma before space as shown in the manual. User height, gap, label and explicit comma overrides remain available. No matched WP7.8 Lumia 900 or WP8.0 Lumia 1020 stock portrait screenshot proves every exact dimension. WP8.1 and Update 2 are unchanged.

**Settings quality of life:** horizontal page drags now have one owner from start to release, cancel pending radio/button clicks before navigating, and respect vertical scroll, sliders, interactive previews and text selection. Slow drags and fast final samples both work; canceled/multi-touch or stale gestures cannot change pages. Preserves the .33 Word Flow improvements and original prediction logic. Physical testing is still pending.

**Verification:** 1,767 existing general host regressions, 1,278 W10 geometry checks, 4,004 typography checks, 42 adaptive-tap checks, 38 ordered-glide/trace checks, 54 settings pivot gesture checks and 34 early-era geometry checks passed. Both Modern and Legacy Android builds are signed with the existing production certificate and retain their verified baseline assets. The synthetic swipe-only benchmark on the unchanged decoder reached 96.3% normal-trace top-1, 86.3% top-1 across normal/fast/rough traces; this does not measure complete keyboard intelligence or physical-device performance.

**Still in progress:** the 1080p Lumia Icon (929/RM-927, original WP8 Update 3 build 10521) is a promising additional 8.0 reference. The exact Icon/1020 stock keyboard component diff and matched stock portrait screenshots are not yet verified; 8.0 portrait gap/font calibration remains provisional. Real-device .34 settings, swipe/tap ordering, and early-era visual verification are still welcome. Exact historical touch and animation timing is not asserted.

**简体中文 — 1.1.34 正式版：** 优化 7.0–8.0 早期布局的按键间距、高度、字体比例及 8.0 单语言逗号位置；保留各版本的输入行为及自定义调整。8.1 与 Update 2 保持不变。修复设置页面横向滑动与控件点击冲突，保留纵向滚动、滑块、预览及文本选择。参考实机截图及原厂手册，部分比例仍需实机验证；不包含 Microsoft 字体、代码或资产。

## 1.1.33 — Word Flow-inspired interaction polish (included in 1.1.34)

This release builds on the independent existing frequency, contextual ranking, shape matching, thumb-offset and offline learning engine. Adaptive touch targets gently expand likely adjacent letters only at ambiguous face edges, with an optional setting and center/function/private-field safeguards. The existing page transition is non-spatial so painted and interactive key positions remain aligned. Swipe traces retain chronological Android batched motion samples and the actual owner pointer's release; a separate bounded worker performs the existing glide decoding from immutable input, ordered following taps, and guarded editor-context commit. Old results never overwrite a new editor; worker deadlines recover queue responsiveness. The original swipe/tap discrimination, ranking coefficients, cursor nub geometry, offline policy and user settings remain. Exact historical timings and proprietary ranking parity are not claimed; real-device validation remains pending.

## 1.1.32 — Cursor nub reference correction and layout quality of life

The right cursor nub now anchors between the last letter and Delete (M/Delete on English QWERTY), rather than the incorrectly mirrored N/M junction. The existing left position, grab radius and cursor routing are kept. True row boundaries keep the dot aligned when key height, number rows, one-handed width or custom layout settings change. Both letter and symbol pages use semantic adjacent-key selection. The supplied original-device one-handed photo is the visual reference; actual device validation remains welcome. **1,767 general host regression checks and 1,278 separate W10 geometry assertions passed.** Both editions retain the existing signing certificate, offline prediction, and 1.1.31 quality-of-life changes. No new permissions. See the [1.1.32 release notes](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.32).

**简体中文 — 1.1.32 正式版：** 修复右侧光标控制点位置，在英文 QWERTY 键盘上应位于 M 键和删除键之间，而非 N/M 键之间；按实际按键边界定位，保持单手模式、数字行以及自定义按键高度和宽度调整的正确位置。保留左侧控制点、拖动行为、离线预测及原签名。1,767 项主机回归测试及 1,278 项 W10 几何断言通过；仍欢迎真实设备反馈。

## 1.1.31 — Chat compatibility, keyboard layout and quality-of-life update

**Production release:** Modern and Legacy use the same signing certificate as 1.1.28. This release includes the intervening 1.1.29 sound and 1.1.30 editor-action fixes.

### Bug fixes and improvements

- **Chat fields and swipe typing:** Some ordinary message editors request no suggestions, which previously suppressed both the word strip and shape writing. A configurable chat-field compatibility policy restores offline predictions and swipe in eligible normal message fields. A re-opened keyboard refreshes the current editor's flags instead of retaining a stale suggestion decision. Explicit privacy, app-owned completion, passwords, numeric input, URL and email restrictions are preserved. Words from overridden fields are not learned. Turn off Chat field compatibility in Typing to follow the application's no-suggestions hint.
- **Context-aware Enter:** The key label and action dispatch now agree on the currently active Android editor's declared Search, Send, Go, Next, Previous, Done or custom action, including eligible multiline editors. A declared no-enter-action request is respected. Ordinary multiline text retains newline, while unspecified single-line fields receive native Return key events. This helps search and messaging fields behave as their apps intend.
- **Independent comma controls:** Dedicated comma Auto / Show / Hide is saved separately for each of the 11 keyboard modes and 3 styles (33 combinations), preserving existing layout defaults in Auto. The bottom row rebalances without widening beyond its original total width, symbols retain punctuation, hidden commas are accessible by holding period, and the existing Modern cursor nub remains unchanged.
- **Adjustable layouts:** Modern with a number row uses slightly taller letter rows to reduce cramped spacing without changing key reach or the nub. Full PC function, number, letter and bottom-row heights are now independently adjustable. Existing per-mode key sizing and persistent named layouts are retained.
- **Original key feedback:** Era automatic is the default when no explicit pack was selected. Classic Windows Phone 7.8, 8.0, 8.1, Update 2 and Windows 10 Mobile 1511 share the independently generated warm tap family, with distinct synthetic space, function/candidate and dictionary-add cues. Existing selected sound packs, volume and mute remain authoritative. Unverified era defaults remain Soft. No extracted Microsoft sound, firmware or code is distributed; the original generation script is included.
- **Build and maintainability:** Correct versioned package names; optional verified 1.1.28 payload reproduction uses `LUMIA_BASELINE28_APKS`, while a fresh source build remains supported with the licensed model inputs. Ordinary predictions stay on the latest-only worker introduced in .28. No added network permission, cloud predictor, or heavyweight typing model.

**Verification:** 1,449 host regression checks passed, plus mode/style preference and settings-reset fixtures. Both Android editions compiled, align correctly, and passed signature verification with the existing production certificate. The Modern and Legacy baseline assets match their verified 1.1.28 counterparts. Physical Gemini and cross-device performance testing remain welcome; host checks do not establish zero device lag, exact historical runtime parity or a Gboard accuracy score.

**简体中文 — 1.1.31 正式版：** 本次更新包含 1.1.29 和 1.1.30 的改进：修复部分普通聊天输入框候选词与滑行输入未启用的问题，保留密码、网址、邮件、隐私及应用自身补全限制；根据 Android 输入框声明的操作自动切换搜索、发送、完成等回车行为，普通多行输入仍可换行；11 种键盘模式与 3 种样式拥有独立逗号键设置，保留 Modern 光标控制点，优化数字行开启时的字母行高度，支持 PC 功能键行独立调整。新增独立合成的经典按键、空格、功能和添加词条音效，不包含 Microsoft 原始声音或固件。保留离线预测、原签名及原有设置，1,449 项主机回归测试与设置测试通过；欢迎真实设备报告。

See the [1.1.31 release notes](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.31) for the detailed cumulative changelog and downloads.

**1.1.28 — Quality-of-life and prediction responsiveness:** Clipboard Photos no longer remains open after normal keyboard dismissal; reopen letters (or the correct numeric pad) without clearing clipboard history, while deliberate same-editor screenshot/helper returns retain their panel. Ordinary suggestion ranking now uses a latest-only background worker, with current-editor and text validation before rendering; selected-word corrections and Space auto-correction confidence still use the existing synchronous paths. Optional correction lists are cached, and a separate bounded probation cache allows new words to be learned after the 500 established-word limit. Successfully committed composing words learn at punctuation and Enter; field-local context recognizes contractions without cross-app or protected-field learning. All .27 offensive-word ranking, 20 scrollable suggestions, and app-text suggestion controls remain; no added AI model or INTERNET permission. Both editions compiled and verified with the same production signing certificate. **1,181 host regression checks passed**, plus a separate background-worker smoke test. Host stress results are not full benchmark parity or evidence of zero device lag. Physical-device performance testing remains welcome. See the [Code-path Audit III](WP-INTERACTION-STUDY.md#code-path-audit-iii--deeper-static-reinspection) and [release notes](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.28).

**简体中文 — 1.1.28 质量与性能改进：** 正常关闭键盘后再次打开将返回字母键盘（数字输入框返回数字键盘），保留剪贴板内容。常规候选词计算移至后台线程，只保留最新待处理任务并验证当前输入框，避免旧候选词覆盖新输入。优化词典查询缓存和新词学习，支持标点、回车及缩写语境。保留离线预测、敏感词排序与 20 项候选词上限，无新增大模型或网络权限。两版使用原正式签名，1,181 项主机回归测试通过；仍欢迎真实设备的性能与交互测试。完整 Windows Phone 固件研究及深入代码路径审计见 [研究报告](WP-STUDY.md) 与 [交互研究](WP-INTERACTION-STUDY.md)。

**1.1.27 — Performance, prediction and customization:** A fixed Reset to defaults control stays visible on Keyboard, Adjust and Typing. Restore only the selected keyboard profile or all keyboard settings, with a confirmation and no deletion of saved custom layouts, learned words, clipboard history or saved colors. Custom English layouts use a visual tap-two-keys swap draft, clearly labeled built-in and saved presets, atomic Save and apply / Edit / Delete actions and an optional manual-row editor. All historical and Modern profiles retain their existing interaction behaviors. This release improves the independent prediction engine: literal completions, conservative contextual ranking, case preservation, and learning only from accepted swipe words. No new model, network dependency or forced autocorrection. 1,167 host regression tests passed; the 80-case internal host replay scored 72/80 (90%). This is not an Android device-to-device comparison. See the [detailed changelog](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.27). The extended dictionary search optimizes extended dictionary length filtering without changing candidate ordering. The new suggestion policy gates all already-classified offensive terms to deliberate near-complete manual input, expands the scrollable strip to 20 candidates when available, and adds a default-on switch for suggestions from app-entered text (including third-party dictation), independent of microphone access.

**1.1.26 — Interaction and prediction refinement:** Adds documented WP7-era Shift/symbol slide-release behavior, supported selected-word correction, and an optional return to letters after punctuation. Settings update profiles in place, the cursor nub no longer draws a redundant edge highlight, and clipboard controls retain their compact sections without instructional clutter. English offline correction uses a bounded corpus-context cache and strong multi-word evidence for close candidates, preserving learned, valid and ambiguous text. Automatic correction remains opt-in. Normal Android hardware-accelerated rendering remains independent of optional Modern Whisper Vulkan transcription; CPU fallback and live CPU transcription remain available. GPU speed and full historical runtime parity still require device testing. See the [interaction study](WP-INTERACTION-STUDY.md).

**1.1.25 — Metro refinement and interaction polish 🐔:** Includes the .24 customizable toolbar and master toggle, contextual correction improvements and separate text/photos clipboard tabs. New compact text rows restore the tap-to-paste hint; photos can be displayed as a thumbnail grid or list. Dedicated Gallery and tab-specific clear controls reduce clutter. Language settings retain the current scroll position, keyboard height is adjustable, and Metro settings sliders use rectangular handles with accessible touch targets. Key labels now maintain stable font weight across idle and active suggestion states. Adds documented era-specific hold alternatives, early input-field distinctions, per-language suggestion preferences, and Windows 10 Mobile interaction refinements. Both editions are signed with the existing release key; general host regression (1,083 tests), era, typography, clipboard, UI, emoji and Unicode fixtures passed. This is an independent implementation, not exact runtime parity with Microsoft keyboards. Original-device comparisons remain welcome. Offline Whisper remains CPU-based in this release; transcription time varies by hardware, recording and model.

**1.1.23 — Major interaction and quality-of-life update 🌷🌹🥀🪾🐔:** Follow-up to the maintainer's .22 observations. Gallery results stage one explicitly picked image in private storage and wait for the originating editor; Automatic voice prefers available verified on-device Android speech, explicit Whisper remains selectable. Selecting a theme now resets the manual accent and gradient override, the number-pad space label no longer shares a glyph, and language taps/swipes no longer cycle to another system IME. CRONCH Mode shows its actual state and its whole setting row is clickable. Editing after deleting a separator now predicts the complete rejoined prefix rather than composing a suffix-only word. W10M pressed cursor feedback is independently rendered. Includes source-audited input-class, voice lifecycle, inline autofill, Unicode grapheme editing, clipboard privacy and cursor/selection fixes, documented historical single-symbol glide and held language selection, named per-era layouts, Unicode Emoji 18.0 picker with 3,972 RGI/component sequences and CLDR 49 aliases (installed font support varies), emoji key/toolbar controls, complete scaled Adjust preview and easy scoped reset. See the public [Windows Phone interaction study](WP-INTERACTION-STUDY.md). Screenshot detection was confirmed working with full photo permission by the maintainer; no detector algorithm change. Local Whisper processing can take longer depending on device, recording length and selected model. Both APKs are signed with the previous release key; 1,083 general host regression tests passed alongside Unicode, emoji, layout and editor fixtures. The maintainer tested the .23 APK on Xiaomi and approved release; exact runtime parity is not established. Customizable toolbar ordering and a master toolbar toggle were added in subsequent updates.

**1.1.22 baseline (previously tested):** W10M's three reference-scaled sizes and measured URL layout, per-era layout settings, custom English letters/Colemak, swipe-to-symbol, W10M placement menu and space movement, cursor edge-repeat exclusivity, permission-aware screenshot picker hints, and a compact offline English context model (129,864 contexts; 553,750 continuation pairs) plus six-word field-local context. Normal synthetic top-1 swipe exceeded 90% on independent QWERTY and Colemak holdout traces; faster/rougher gestures remain below that target. WP7/8.1 appearance defaults unchanged. The original .22 build was signed and tested by the maintainer; behavior parity remains under review.

Latest release: [v1.1.40](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.40)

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

**Download size: approximately 388 MB.** Most of that size is bundled language packs and the three offline Whisper models, so voice typing works without downloading models separately.

- Offline Whisper voice typing
- 2,000,000 original English dictionary entries plus a separate supplemental lexicon of 3,000,000 attested rare forms and proper names; supplemental manual-prefix lookup only (Modern)
- Swipe typing with smart alternatives
- Clipboard history with images
- Screenshot pickup and paste (automatic detection requires full photo access; gallery-return changes need broader device retesting)
- Inline password autofill support
- Material You and custom themes
- Full toolbar
- 11 languages

**Legacy**
The lightweight build for older Android devices. **Download size: ~3.59 MB.**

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
| Download size | ~3.59 MB | ~388.20 MB |

Build
-----

Requires JDK 21, Android SDK 34 (build-tools and platform), and kotlinc. A source build no longer requires a prior signed APK: Modern requires the licensed offline model files (set `LUMIA_MODEL_ASSETS`) and native CPU libraries built via `native/build-native.sh`; Legacy does not need models or native libraries. For the optional 1.1.27 release-reproduction path, set `LUMIA_BASELINE25_APKS` to a directory containing both original signed [1.1.25 APKs](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.25). The build checks their exact hashes and reuses only unchanged models/dictionaries/native CPU payloads; all Kotlin, resources and manifests are rebuilt. For the optional 1.1.31-compatible release-reproduction path, set `LUMIA_BASELINE28_APKS` to a directory containing the two exact signed [1.1.28 APKs](https://github.com/crabcakes97/LumiaKeyboardReborn/releases/tag/v1.1.28); the build verifies their hashes before importing unchanged payloads. The optional ARM64 Vulkan library is pinned, with its source wrapper/build script and third-party licenses included; set `LUMIA_UNSIGNED_ONLY=1` for local unsigned testing. Set `LUMIA_SIGNING_PASSWORD` privately for your local development keystore; never commit a keystore or its credentials.

```sh
./build.sh all
./build.sh modern
./build.sh legacy
```

[Detailed v1.1.14 documentation, build instructions, and third-party licenses](docs/DETAILED_README.md)

Bug reports
-----------

Found a bug? Open an issue in [GitHub Issues](https://github.com/crabcakes97/LumiaKeyboardReborn/issues/new). Include your device model, Android version, edition (Modern or Legacy), app version, and steps to reproduce the problem. Attach a relevant screenshot or crash log if available, after removing personal information. Never include typed text, clipboard contents, passwords, or voice recordings.

The Emoji 18.0 picker includes 3,972 unique RGI/component sequences with Unicode CLDR 49 English names and aliases (Unicode License V3; see docs/EMOJI-CATALOG-PROVENANCE.md, docs/UNICODE-CLDR-LICENSE.txt and the bundled notices). Actual glyph availability follows the installed Android font; no OEM artwork or stickers are bundled.

The 1.1.31 production packaging used Kotlin 1.9.24, JDK 21 and Android SDK 34. Android SDK 34 resources retained. Original signed model/native assets were reused unchanged; source ZIP never contains signing credentials.

1.1.31 role-specific key feedback: the warm pack now also has independently synthesized 24 ms spacebar and function/candidate sounds, plus a 76 ms explicit dictionary-add effect. The older spacebar files match across specimens and the older function/candidate WAVs are identical; 1511 uses the same audible family at a different PCM rate for keyboard files. A single shared throttled SoundPool route plays at most one cue per event; explicit older packs and mute retain their existing waveforms. Accent picker and caret/nub feedback are pending: the generic cursor callbacks do not expose a reliably distinct joystick/flick source, and alternative text uses the same callback as ordinary text. No 1709 stock parity claim. These are independent synthetic cues; physical-device sound parity is not established.
