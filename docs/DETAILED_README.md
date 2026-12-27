# Lumia Keyboard Reborn 1.1.14

CRONCH Labs — Engineering meets ✨fashion✨.

A Windows Phone style keyboard for Android. Flat keys, blue cursor
nub on the keyboard, clipboard with images, full emoji panel,
Material You theming, Size adjustments in a WP interface.

Made by CRONCH Labs. Made with love by crabcakes97.
https://github.com/crabcakes97

Two editions from one shared source tree, same signing key,
version 1.1.14, versionCode 17, targetSdk 34:

| Feature | Legacy | Modern |
|---|---|---|
| Package | `com.cronch.wpkeyboard.legacy` | `com.cronch.wpkeyboard` |
| Android | 4.0+ (minSdk 14) | 8+ (minSdk 26) |
| Installs | alongside Modern, own settings | over 1.1.2, settings kept |
| Typing, layouts, languages | yes | yes |
| Dictionary | 25k English + 50k language packs | 2,000,000 original English + 3,000,000 supplemental entries + 100k language packs |
| Slang / tech / profanity lists | yes, gated | yes, gated |
| Poultry Prediction Engine | yes | yes |
| Cursor nub (hold or drag, arrows) | yes | yes |
| Swipe/shape gesture typing | yes | yes |
| ASCII faces + kaomoji | yes | yes |
| Clipboard text + fresh-copy chip | yes | yes |
| Image paste / gallery | no | yes |
| Voice | Android recognizer | Whisper small/base/tiny bundled, live partials |
| Inline autofill suggestions | no | yes, Android 11+ |
| Material You dynamic color | no (WP themes + accents) | yes, Android 12+ |
| Size | light, no models | under 450 MB (three Whisper models inside) |

Feature by Android version, plainly: core typing, languages,
themes, nub, ASCII faces and clipboard text work from Android
4.0. Runtime mic permission is Android 6+ (install-time before).
Emoji glyph filtering is Android 6+; older phones show what
their font has. Image paste needs Android 7.1+ and an app that
accepts images. Inline autofill needs Android 11+ and a provider
that supports it. Material You needs Android 12+. Whisper voice
is Modern only and needs a supported CPU (arm64/armv7); if the
native library cannot load, voice falls back to Android or says
so plainly. Nothing is faked on old versions: missing features
are absent or say why.

1.1.6: screenshot fix. Taking a screenshot while the keyboard is
open no longer leaves it closed where the IME can help it: our
code never hides the keyboard for a screenshot — HyperOS hides
the IME window for the screenshot UI and does not bring it back.
The keyboard now watches for that pattern (volume/screenshot
key, config change, window focus loss, screenshot image saved or
copied) and, only if the input connection is still active and
you did not dismiss it yourself (Back, app switch, field
unfocus), asks the system to show it again, at most twice.
Panel, language and strip state survive the interruption. If a
phone forcibly dismisses every keyboard for screenshots and
blocks re-show, state is still preserved on reopen, and About ->
Copy keyboard log shows the exact event sequence.
Cursor-close root cause (Kyle's log 2026-12-25 20:47-20:53 UTC):
dragging up to move lines, the finger exits the keyboard top
(y=-255 to -321), the touch lands outside, and the system
finishes/hides the IME. Commits were always 0; no hide call
from us. Fix: edge auto-repeat — hold the engaged nub finger
in an edge zone inside the keyboard and the cursor keeps
moving that way (arrow highlights, edge glows, release stops),
plus a smaller vertical step (16dp to 10dp) so a modest
30-60dp up-drag moves multiple lines. Expanding the IME
touchable area upward was rejected: it can block app touches
and jump layout on HyperOS; edge-repeat removes the need.
If a drag still exits and the system hides us, that hide is
treated as transient and the keyboard is restored; Back and
the hide chevron are never fought. Cursor-close on device
remains open until Kyle retests with a fresh log.

## 1.1.14: number pad return key

The number pad had no way back to letters: its bottom row was
comma, 0, space (labeled with the language name), enter, and a
leftover pad could carry into the next text field. Now the pad
has a visible abc key, text fields never inherit a leftover
pad, and long-pressing &123 opens the pad from letters, so
letters -> number pad -> letters works in any field. Numeric,
phone and date fields still open the pad first, and picking
letters there survives a hide/show of the same field.

Same build: Unfiltered dictionary now visibly works. It was
wired end to end, but corrections filled the visible strip
first (typing fuc showed fun/fix/bus, with the offensive
completion buried fourth), and nothing surfaced from a
2-letter prefix. Now fu/sh surface their completions in the
visible strip when the toggle is on, the profane completion
is never buried behind corrections, and it works in every
language. Off still hides every offensive entry, legit words
are unaffected, and password fields never suggest.

Also from tester feedback: key sound volume slider in
Settings, 0-100%, default 50% (playback was full volume),
with a Preview sound button. Zero mutes; the Key sound toggle
and sound packs work as before. Delay audit: suggestions no
longer run the correction scan twice per keystroke.

## 1.1.13: swipe double-space fix

Swipe typing left 2 spaces: a swipe already commits the word
plus one auto-space, and tapping space after it added a second.
Now that space tap is consumed as the same separator, so a
swipe word leaves exactly one trailing space and consecutive
swipes stay single-spaced. A second quick space tap still
makes the double-space period when that toggle is on. Swiping
mid-text no longer adds a space when one already follows the
cursor, and punctuation right after a swipe word attaches to
the word ("word." not "word .").

## 1.1.12: clipboard scroll speed

Scrolling copied entries was slow: the clipboard list had no
momentum (emoji and suggestion strip already flung, clipboard
stopped dead on lift), every move redrew the whole keyboard,
and each visible row re-ellipsized its text every frame.
Now: flick to fling with time-based friction, only visible
rows draw from cached offsets, row text ellipsizes once per
width, header buttons and row rects are cached/reused, and
scroll redraws only the list rect. A thin scrollbar thumb
shows position. Dragging keeps working if the finger leaves
the list area. Same look, same taps: tap pastes, hold pins
or deletes, X deletes.

Split layout fixed in the same build: center keys (g, v, 5/6)
stretched across a huge gap and rows misaligned. Split rows
now lay out as two anchored halves on one uniform unit with a
constant center gap, number row and bottom row included, and
the spacebar appears in both halves. Other modes unchanged.

## 1.1.11: Dr. Claude findings

Second-opinion review of 1.1.9 source, checked against 1.1.10.
Already fixed in 1.1.10: O(n^2) ellipsize (binary search now,
row text capped 240), toolbar double haptic (one dispatch per
key now), stale diag export version, exit-reason logging.
Confirmed absent: recycle() calls, duplicate ACTION_DOWN
dispatch. Still present, fixed in 1.1.11:

- Corrupt/missing clipboard image looped thumbnail warming
  forever (warm, fail, refresh, warm again). Failed ids are
  now remembered and skipped until re-stored; the panel only
  refreshes when a thumbnail actually decoded.
- Current-clip text used coerceToText on the main thread,
  resolving URI/intent clips through the content resolver.
  URI/intent items now yield no text (image path handles
  them); plain text caps at 100k, HTML-only clips strip tags.
- Diag.log decoded, appended, re-encoded, and persisted the
  whole log on the caller's thread per event. It now enqueues
  to a bounded queue; one background writer persists batches.
  Crash logging stays synchronous. Contents never logged.
- ImageHistory was not thread-safe (background store/warm vs
  UI reads). All access is synchronized now.

CRONCH Mode also controls themes: on shows Strawberry
Coquette, Alpine Ranch, Moai Stone, and Hello Kitty Pink in
the theme list; off hides them, normal themes only. Turning
it off with a CRONCH theme active switches to the last normal
theme used (else WP Blue) and settings says so. Turning it
back on restores access without forcing a theme change.

Tap-to-fix fix: tapping an earlier misspelled word while the
last typed word was still composing left stale composing
state; backspace then edited the old word (front -> fron)
instead of the tapped one. Stale composing now finishes in
place on selection change, typing, backspace, and suggestion
refresh, so cursor, suggestions, and backspace act on the
tapped word.

General UI perf: typefaces were resolved with Typeface.create
at 13 draw sites, palette rebuilt per frame, suggestion
widths re-measured per draw/touch, toolbar rects reallocated
per draw/touch. All cached now, keyed by their inputs. Panel
draw ms and action mainThreadMs in the log name remaining
costs on device.

Speed: correction candidates are capped at 600 and spread
across neighbor letters (an s-word no longer searches only
a-words). Swipe loop letters compute once per glide. Cursor
drag refreshes suggestions once after the drag, not per step.
Key layout, palette, toolbar rects, and suggestion widths are
cached. The English dictionary ships as a frequency head plus
a prebuilt sorted blob, so process start skips sorting about
2 million words. Dictionary load time logs under DICT.

Retest: copy a 10k-char text plus an image, open the clipboard
panel repeatedly. Corrupt image in history must show a
placeholder and stay quiet, no freeze, no service recreate.
Before/after evidence: `adb shell dumpsys activity exit-info
com.cronch.wpkeyboard`.

## 1.1.10: clipboard panel ANR fix

Chud's analysis of Kyle's diagnostic log: clipboard panel with a
cached image, keyboard service recreated ~5.3s after the
clipboard button, repeatedly — the input-dispatch ANR signature.
Code audit confirmed the prime suspect: row text truncation
dropped one character at a time and re-measured the whole
shrinking string each step, O(n^2) measureText on the UI thread
per visible row per frame. History entries cap at 10,000 chars
(~50M chars scanned per row draw); the current-clip row was
uncapped (100k chars = ~5B). Rows and display strings also
rebuilt every frame.

Fixes: binary-search ellipsizing (O(log n) measures, surrogate
safe), row display text hard-capped at 240 chars and computed
once, clipboard rows cached until data changes, history encode
moved off the UI thread, thumbnail decode stays background with
placeholders (already since 1.1.7). Bitmap draws now guard
recycled/empty bitmaps and recycled cache entries are evicted;
audit found no recycle() call anywhere in source, so a recycled
bitmap crash was not the mechanism — the guard is belt and
braces. Toolbar actions still dispatch on touch-down: that was
the 1.1.7 tap-delay fix, and nothing ties it to the panel hang.

Kyle's logcat slice (18:02 CST) had no ANR/FATAL/recycled
lines, but Xiaomi input-response times of 2647ms and 3329ms —
UI-thread freeze evidence, not ANR proof. Key feedback also
churned: AudioTrack stop/start 3x in 43ms on the main thread,
and double haptics (view performHapticFeedback + service
vibrator.vibrate on the same toolbar/suggestion/clip tap)
superseding each other (CANCELLED_SUPERSEDED, ~134ms
sequences). Fixes: key sounds are preloaded SoundPool samples
(synthesized WAV cached at service create, background thread;
play is a non-blocking pool dispatch, no AudioTrack restart),
exactly one short haptic dispatch per key event (view
KEYBOARD_TAP, throttled 40ms; service vibrate removed), sound
throttled 35ms. Duplicate-dispatch audit: toolbar fires on
touch-down with an up-guard, backspace fires on down/repeat
and is excluded on up, letters commit on up only — no
DOWN/MOVE/UP double dispatch found. Main-thread time per
keyboard action (onKey/onText/onEmoji/onSuggestion/onToolbar/
onClipPaste) logs when >=16ms, throttled. Note: Xiaomi
telemetry appVer UNKNOWN / 2_1.0.1 is not this app's version,
and backTemp vs socTemp are different sensors; neither is
evidence about this keyboard.

Isolation retest: turn key sounds AND vibration off, open the
clipboard panel with a cached image and a long copied text.
Then enable sounds only, then vibration only. Whichever
combination brings the freeze back names the contributor; the
log's panel draw ms + action mainThreadMs + last exit reason
separate draw cost, action cost, and ANR/crash/kill.

Diagnostics: panel open logs entry/image counts and longest
entry length; first panel draw and slow frames log draw ms,
rows, entries, images, thumbs (counts only, never contents).
Service create logs pid and, on Android 11+, the previous
process exit reason (ANR vs crash vs low-memory kill), so a
recreate names its cause in the extractable log. Log export
version string fixed (was stale at 1.1.7).

## 1.1.9: Unfiltered dictionary

One toggle replaces the two old offensive-words toggles:
**Unfiltered dictionary** — "Suggests every word in the
dictionary, including offensive ones." Off by default on new
installs. Upgrading installs keep their setup: Unfiltered
starts on only if either old toggle was explicitly on.
No preset enables it. With it off, no offensive suggestions,
completions, or corrections; legit words are unaffected and
typed text is never altered. With it on, everything suggests
as before.

## 1.1.8: typing + cursor fix

Kyle's 1.1.7 video/log: typing garbled with a selection box on
the last character and shift looking stuck solid; cursor
control scrolled the whole app screen and the editor restarted
input repeatedly during engaged nub drags (23:03-23:04 log),
then hid with NO_SIGNAL after a space-cursor drag (23:04:10).

Root causes, from code audit:
- Typing committed each letter, then marked the word as the
  composing region. In strict editors the next commit replaces
  the composing region, so words garbled and the composing span
  rendered like a selection. Now the word is tracked and sent
  with setComposingText: underline, cursor after the word,
  space/suggestion/punctuation commits it whole, backspace
  edits it. Password/URL/email fields commit directly.
- Shift: tapping shift while auto-capitalize had armed
  shift-once could become caps lock via a stale double-tap
  clock, and every input restart reset shift then auto-cap
  re-armed mid-sentence. Auto-cap tap now cancels, never
  locks; double-tap clock resets on consume/force; same-editor
  restarts preserve shift + composing. Shift-once renders as
  accent icon on the function face; only caps lock is solid
  accent with the dot. Auto-cap arms at sentence start only,
  never mid-word.
- Rollover: a second finger down now commits the held key in
  order instead of being ignored.
- Cursor: movement sent DPAD key events, which chat apps
  treat as scroll/focus. Nub, spacebar drag, edit-panel
  arrows, word/home/end and PC arrows now compute the new
  selection from extracted text (column-preserving line
  moves, code-point steps over emoji) and setSelection. No
  DPAD events in cursor paths; if an editor exposes no text,
  movement logs a fallback and does nothing rather than
  scrolling the app. Edge auto-repeat uses the same math.
- Restore: a hide during/just after a cursor drag is a
  transient signal, not NO_SIGNAL. Back/chevron intentional
  dismissal still never restores.
- Voice: stored "base" model pref from older installs
  migrated once to small, the 1.1.7 spec default; re-picking
  base in settings afterwards sticks.
- Logger: shift transitions with auto-cap reason, composing
  length/commit type, cursor method/offsets and
  restarts-during-drag count. Never text contents.

## 1.1.7: everything at once

Modern keyboard, 2026 style, with the Windows Phone flat design
kept. One build, both editions, installs over 1.1.7.

Languages (11): English (US), Español, Français, Deutsch,
Português, Italiano, Nederlands, Svenska, Polski, Türkçe,
Bahasa Indonesia.

| Language | Top | Home | Bottom letters |
|---|---|---|---|
| English / Nederlands / Polski / Indonesia | qwertyuiop | asdfghjkl | zxcvbnm |
| Español | qwertyuiop | asdfghjklñ | zxcvbnm |
| Français | azertyuiop | qsdfghjklm | wxcvbn' |
| Deutsch | qwertzuiop | asdfghjkl | yxcvbnm |
| Português | qwertyuiop | asdfghjklç | zxcvbnm |
| Italiano | qwertyuiop | asdfghjkl | zxcvbnm |
| Svenska | qwertyuiop | asdfghjklö | zxcvbnm |
| Türkçe | qwertyuiop | asdfghjklş | zxcvbnm |

Accents live on long-press: áéíóúü and ¡¿ (Español), éèàçù
(Français, ù also on U and M), äöüß (Deutsch), ãõç (Português),
àèéìòù (Italiano), ëïéèüöä (Nederlands), åäö (Svenska),
ąćęłńóśźż (Polski), ğüöçıİ (Türkçe, with Turkish i casing),
éè (Indonesia). French number row: & é " ' ( - è _ ç à.
Shift resets when you switch language. Caps lock stays.
The spacebar shows the language name on one line. The old
white toast pill is gone.

Z fix: the nub grab circle shrank from 24dp to 13dp (16dp
max at big nub sizes). Tapping Z, X, or comma types the key.
Hold or drag the dot itself for cursor. Nub position Left or
Right is in Keyboard settings and Adjust. Left sits by Z and
X. Right sits by delete.

Words appear in the text box as you type, underlined while
you type them where the app supports it. Tap a suggestion to
swap the word. Space keeps what you typed. Nothing is forced.

Dictionary: exactly 2,000,000 English entries in Modern.
Sources: FrequencyWords (MIT generator code, CC BY-SA 4.0 word-list content), AOSP LatinIME (Apache 2.0),
SCOWL (permissive; copyright Kevin Atkinson, used with
permission notice here), GeoNames place names (CC BY 4.0),
plus morphology kept only when attested in real text counts.
Everyday words rank first; the deep tier only surfaces on
longer prefixes. Each other language: 100,000 entries Modern,
50,000 Legacy, counted separately. Brands, chips, devices,
AI and game names suggest with exact case (Snapdragon 8 Elite,
Galaxy S26 Ultra, ChatGPT, Minecraft). Slang covers every
generation, Silent and Boomer to Gen Alpha, plus Southern
words. Headwords only. Urban Dictionary and Webster content
is not included, for copyright. Another keyboard's dictionary is
proprietary and was not used or extracted; AOSP's open
dictionary was. The Unfiltered dictionary toggle (off by
default) suggests every word in the dictionary, including
offensive ones. Typed text is never changed or blocked.

Voice: Whisper small (accurate final, default), base
(balanced), and tiny (fast, live partials while you speak)
are all bundled. No download needed. Spoken commands work:
period, comma, question mark, new line, new paragraph,
delete that, caps on, caps off, basic emoji names. Numbers
come out as digits. Audio stays in memory and is cleared.
Medium and large models are a later optional download.

Swipe: turning-point and double-letter detection, previous
word context, contractions, language layouts. Synthetic
benchmark, 2,000 words: top-1 1240/2000, top-3 1760/2000.
Real thumbs will differ. Alternatives ride the strip.

Modes, honest labels: Windows Phone 7.0, 7.5 Mango, 7.8
(same keyboard as 7.5), 8.0, 8.1, 8.1 Update 2 (same keyboard
as 8.1), Windows 10 Mobile 1511 and Lumia Windows 10 Mobile 1709 (separate research references, shared W10M rendering), Windows 8 Touch,
Windows 8 Split, Full PC. The nub, mic, and one-hand are
Windows 10 Mobile features, so only Lumia mode has the nub.
Other modes move the cursor with spacebar drag and the edit
panel. Windows 8 keys are lowercase. Full PC adds Esc,
F1-F12, Del, Ctrl, Alt, arrows, and a CRONCH key that opens
settings. Fonts are system sans weight and spacing, close to
the era look. No Segoe or Selawik font is bundled.
Handwriting is later.

Toolbar: Modern mode gets a floating pill. Mic in an accent
circle, suggestions centered like WP flat mode, emoji,
clipboard, edit, and three dots on the right. The dots open
Copy, Paste, Cut, Select all, Clipboard, Voice, Emoji, Edit,
Settings, Language, Photos, Symbols, Translate. Toolbar taps
act on touch down, no waiting. Clipboard opens instantly;
photo thumbnails decode in the background and swap in.
The 8.1 Circles toolbar style draws circle icons with the
same three-dots menu. It is our original adaptation of
Windows Phone app-bar language, not copied assets.

Photo paste works in every mode: clipboard history, Photos
in the three-dots menu, fresh-copy chip. The editor's accepted
image types are checked first. HEIC, HEIF, WebP, and PNG
convert to JPEG when that is what the app takes. If the app
takes no images, the photo is copied and you get a plain
"Copied. Long-press to paste." Password fields refuse photos.

Symbols: slash is on symbol page 1. Backslash and pipe are
page 2 and on slash long-press. Standard set present:
/ \ | ~ ` ^ _ = + < > [ ] { } ( ) ; : ' " , . ? ! @ # $ % & * -
The Symbols panel adds Temperature first (° ℃ ℉ °C °F °K),
Math, Arrows, Currency, Punctuation, Greek, Shapes, Weather,
with recents. Search by name or code exists in logic; the
search box UI is not in this build yet.

Live translate: the panel and toggle are here, default off.
Offline models are not in this build, so it says so plainly
and never sends your text anywhere. Per-language offline
model downloads are next. No cloud translation, ever,
without you choosing it.

Themes and colors: Flat, Material (improved, Material You
dynamic color on Android 12+, fallback palette below),
Modern 2026, Modern OLED, Midnight, Strawberry Coquette,
Alpine Ranch, Moai Stone, Hello Kitty Pink, High Contrast.
72 named accent colors, custom color by hex or sliders with
a contrast warning, gradient accent pairs. Style and era
mode are separate pickers. Nothing was removed.

Any age: Simple, Standard, and Power presets in Keyboard
settings. Simple means bigger keys and text, number row on,
suggest-only, slang off, Unfiltered dictionary off. No preset
turns on the Unfiltered dictionary or forced autocorrect. High Contrast
theme, adjustable key text, one-hand mode, and optional
readback of picked suggestions (off by default) are in.

Every major feature has its own toggle: live transcription,
voice formatting, silence auto-stop, swipe, nub, suggestions,
emoji suggestions, clipboard, Symbols panel, live translate,
animations, sounds (Soft, Mechanical, Bubble, None; made
here, no copied sounds), haptics, slang, tech, Unfiltered
dictionary, CRONCH Mode, autofill, readback, diagnostics.

Logger: About has Copy log, Share log, Save log to Downloads,
and Clear log. Events are tagged by part (IME, CURSOR,
COMPOSE, SWIPE, VOICE, DICT, LANG, MODE, THEME, TRANSLATE,
CLIPBOARD, AUTOFILL, CRASH), last 500, with version and
Android API in the export header. Never typed, clipboard,
transcript, or translation contents. Crashes record the
stack head. If anything misbehaves, send the log.

Home-screen live tile widget: mode, language, accent color.
Tap opens settings.

GIF support later, by Kyle's order. Not in this build, no
dead button.

Size, Modern: Whisper small 190 MB, base 60 MB, tiny 32 MB,
English dictionary 20 MB, language packs about 10 MB, native
libraries about 5 MB, app and themes small. Total is under
the 450 MB limit; exact APK bytes and SHA-256 ship with the
build report. Legacy stays light: no models, no native code.

Still to prove on Kyle's phone: cursor edge-repeat and
screenshot restore from 1.1.6, plus everything above.
Build-verified is not phone-proven.


## What this is, honestly

Original clean-room recreation of the Windows Phone 10 Mobile
keyboard look and behavior, written from studying observable
behavior: public screenshots and descriptions of the layout, key
proportions and gaps, the small blue cursor nub low-left by the
Z and X keys, suggestion strip, thin shift/backspace/enter icons,
ENG key, number/symbol pages, accent themes, and pivot settings UI.
Kyle's reference photo set the 1.1.1 look: light theme with white
keys and light gray gaps, lowercase labels, &123 / ENG / comma /
wide spacebar / period / enter, small blue dot with a dark ring at
the z/x/comma junction.

It is not Microsoft code. No Microsoft binaries, fonts, sounds, or
image assets are included, and nothing was decompiled or reverse
engineered. A Lumia 950 FFU was not downloadable from a legitimate
source (Microsoft's swrepository is dead, lumiafirmware is
payment/SMS gated, archive.org has no RM-1104 FFU), so the study was
public screenshots/docs only. Sounds are Android system keypress
sounds, type is the Android system sans, icons are drawn in code,
emoji render with the system emoji font. Dictionaries come from
FrequencyWords (Hermit Dave, MIT generator code, CC BY-SA 4.0 word-list content,
https://github.com/hermitdave/FrequencyWords): Modern English is
200,000 frequency-ordered words (the first 25,025 are the common
tier and rank highest; the extended tier only surfaces on longer
prefixes and near-length corrections, so everyday suggestions
stay clean), Legacy ships that 25,025-word tier. Spanish, French,
German, Portuguese and Italian packs are the top 20,000 words
each from the same source. Asset sizes: English about 1.6 MB,
each language pack about 170 KB. First-letter buckets, background
load, one word per line; old phones load a capped tier. Slang,
tech and profanity live in separate gated lists.

## Theme defaults (out of the box)

- Theme: **WP blue** (deep blue-black, blue-gray keys, white text)
- Accent: **blue** (#0078D7), so the cursor nub is blue
- Style: **WP flat** (square keys)
- Existing 1.0.x installs migrate to blue theme + blue accent once;
  after that, whatever you pick in settings sticks.

Accent matching is everywhere: cursor nub, pressed keys, key popup,
first correction in the strip, toolbar active state, clipboard /
emoji / edit panel accents, toggles, pivot underline, live tile,
sliders, footer link. Pick another accent and the nub follows it.
No stray hardcoded blue outside the intentional blue-theme surfaces.

## Themes and accents

Theme modes: WP blue (default), WP dark, WP light, Material You.
Material You is Monet dynamic color on Android 12–17 (SDK 31+),
read from the system dynamic palette resources
(`system_accent1_*`, `system_neutral1/2_*`, no AndroidX), dark/light
following the system. Below Android 12 it falls back to WP blue
with a note in settings. Settings chrome follows the theme too;
layout stays WP pivot.

Style: WP flat (square) or Material (rounded key corners, tonal
surfaces), applied to keyboard and panels.

Full Windows Phone accent palette, 22 colors: blue, lime, green,
emerald, teal, cyan, cobalt, indigo, violet, magenta, pink, crimson,
red, orange, amber, yellow, brown, olive, steel, mauve, taupe,
purple. WP color-squares grid in settings, name shown for the
selected color, applied live.

## Adjust

Settings pivot: setup / keyboard / **adjust** / typing / about.
The adjust page has a live keyboard preview at the top that updates
as you move sliders; every control changes the real keyboard too.
WP flat sliders, minimal text, reset button.

Keys sit on a uniform WP 10-unit grid: number/Q rows flush, A row
same key width centered with a half-unit margin each side, Z row
shift 1.5 + letters + delete 1.5, bottom row
1.5+1+0.75+4.5+0.75+1.5. Rows line up like the stock photos.

**Keys editor** (top of Adjust): tap a key in the preview to
select it (accent outline), then set that key's width (70–150%),
height (70–130%), and label size (70–150%). Row height sliders
(number/top/home/Z/bottom, 70–130%) sit under it. Widening a key
renormalizes its row so the keyboard never overflows. Overrides
save on this phone. "Reset this key" and "Reset all keys" clear
them; no overrides = exact WP grid.

| adjustment | range | default |
|---|---|---|
| keyboard height | 80–130% | 100% |
| key spacing | 0–8 dp | 3 dp |
| key text size | 80–130% | 100% |
| bottom padding | 0–48 dp | 0 dp |
| toolbar height | 32–56 dp | 44 dp |
| show toolbar | on/off | on |
| wide spacebar | on/off | off |
| key borders | on/off | off |
| key popup | on/off | on |
| popup size | 80–140% | 100% |
| show nub | on/off | on |
| nub size | 70–150% | 100% |
| nub opacity | 30–100% | 100% |
| long-press delay | short/normal/long | normal |

Reset restores all defaults above. Key height (compact/normal/tall),
number row, and one-handed mode live on the keyboard pivot.

## Cursor nub

Small accent dot with a dark ring, fixed at its anchor like the
Windows Phone original — it does not move. Left (default) sits
low-left at the z/x/comma junction like Kyle's photo. Right sits
mirrored by the delete key. Pick in Adjust under "Nub position".
Always visible in letter/symbol pages (toggle in settings).
Engage by holding 120ms (four arrows show) or just dragging
from it: clear movement past 10dp after a brief touch engages
and counts that travel, so the cursor moves in the same event.
Left/right moves by character, up/down by line, diagonal takes
the dominant axis, haptic tick per step, nub stays put. First
character lands within 9dp of drag at 100% cursor speed
(Adjust slider, 50-200%, also applies to spacebar drag); slow
drag is precise (about 4 characters per key-width), fast drag
accelerates on a velocity curve (about 9+ per key-width). A
plain tap types nothing. The nub touch is claimed on down:
zero letter commits before engage, during drag across keys, on
release, or on cancel. Spacebar drag is a secondary path:
slide horizontally on the spacebar or hold it (toggleable,
same ownership, zero spaces/letters during drag); normal space
tap and double-space period still work.
Edit-panel arrows tap/hold-repeat, word jump, home/end. One
state machine owns all cursor input; routing priority is nub
zone, spacebar drag, swipe typing, key press, long-press
popup. Cancel, outside touch, extra pointers, and leaving the
keyboard bounds (including the bottom nav zone) end cursor mode
only, never hide the keyboard from our code. Shift+nub selection
is deferred. If the keyboard ever closes during cursor control
on HyperOS, reproduce it, then About, Copy keyboard log, and
send the log: a cancel + window-hidden with no finish call from
us means the system gesture intercepted the touch.

## Clipboard (text + images)

Strip above the keys: suggestions, with small thin icons at the
right edge in WP flat mode (emoji, clipboard, voice, edit). No
boxes or chips. Hide them with "Show toolbar" in Adjust. Clipboard panel (WP flat): current clip on top,
history newest first (cap 30 text clips, 10,000 chars each),
tap to paste, long-press to pin/delete, pinned stay on top and
survive clear, clear button, empty state. Header actions: copy,
cut, paste, select all, gallery, clear. Copy/cut disabled in
password fields; nothing is captured from password fields.

Images: if the system clipboard holds an image, the panel shows a
thumbnail + paste action. Image history keeps private copies in
app storage (cap 12, downscaled to max 1280px unless small/GIF),
tap to paste, long-press or × to delete, clear clears images too.
Gallery button opens the system photo picker and inserts the
chosen image. Pasting uses `commitContent` with URI permission
grants (png/jpeg/gif/webp); **the target app must accept rich
content** — if it doesn't, you get a plain message, nothing breaks.

Android limit, plainly: apps can only read the clipboard while
focused, so history captures clips seen while the keyboard is open
(plus anything you copy through the toolbar). History stays on
this phone, in this app, no network, clear anytime in settings.

## Typing

Autocorrect modes: off / **suggest only (default)** / auto-fix.
Suggest only never force-corrects: the strip shows suggestions
only — no "keep" slot or label. Space keeps your word exactly.
Tap a suggestion to use it. Typing a keyword like crunch, chicken,
or fire puts an emoji at the end of the strip (crunch reads
CRONCH | cronch | 🐔); tap it to swap the word for the emoji.
Turn it off under Typing, or hold the emoji in the strip. Auto-fix is
opt-in: space applies a confident correction and shows an undo
chip; backspace right after also reverts. Engine is offline:
keyboard-adjacency weighted edit distance, transposition,
insertion/deletion, doubled letters, contractions as suggestions
(dont → don't), capitalization preserved (Teh → The, TEH → THE),
frequency ordering, learned words exempt and ranked high, known
words and internal-caps names left alone. Never in password, URL,
or email fields. And: other keyboards ask "Did you mean crunch?" —
this one offers CRONCH when you type crunch/cronc, manual choice
only, never forced, and cronch is never corrected away.

CRONCH Mode (on by default, toggle under Typing) is the Poultry
Prediction Engine™: type crunch, chicken, doritos, moai, penguin,
coop, bass, firmware, christmas, or 鸡 and the strip offers CRONCH
first, then the emoji or phrase (Alpine Ranch, Poultry Council,
CRONCH Labs, CRONCHMAS). Tap to use it. Space always keeps your
word. Local only, no network, never in password/URL/email fields.

**Unfiltered dictionary: off by default.** Suggests every
word in the dictionary, including offensive ones. With it on,
offensive words (variants and compounds) are suggested and
completed normally when you type the prefix, manual tap only,
never forced and never sanitized. With it off, offensive
words, including dictionary variants, are filtered from
suggestions, completions, and corrections, even on an exact
prefix; legit words like niggle and snigger are unaffected,
and typed text itself is never altered. Upgrading installs
keep their setup: if either old offensive-words toggle was
explicitly on, Unfiltered dictionary starts on; otherwise it
starts off. The filter is tested enabled and disabled, plus
the upgrade migration, in the pure test suite.

**Slang dictionary** (on by default): Gen X, millennial/texting,
Gen Z and Gen Alpha slang plus CRONCH terms, phrases included
(no cap, fanum tax, touch grass). **Tech dictionary** (on by
default): adb, fastboot, TWRP, Magisk, KernelSU, every maker,
every OS and skin (One UI, HyperOS, ColorOS, LineageOS...),
Android version names to Baklava, chipsets and device lines, all
in exact canonical case. Both are suggestions only, weighted
below common English, and never corrected away when typed.

The strip scrolls horizontally with momentum: swipe through
long suggestions, edge fade and a thin indicator show more
off-screen, tap selects once scrolling stops, new word resets. A corrected
word shows the original right after it, and unknown words get a
+word entry to add them to your dictionary. Symbol page 1 matches
the WP photos, period long-press is - ! : ? ., email/URL fields
get a .com key (hold for .org/.edu/.net), and holding shift locks
caps.

**Languages:** English (US), Español (QWERTY+ñ), Français
(AZERTY), Deutsch (QWERTZ), Português and Italiano, each with
its own layout, long-press accents, dictionary, suggestions and
learned words. Turn languages on under Typing, tap the language
key to switch, hold it for the picker. The spacebar shows the
active language when more than one is on. CRONCH Mode and emoji
keywords still work in every language.

Learned words: words you commit twice (or long-press a suggestion
to add) are learned locally (cap 500), suggested, exempt from
autocorrect. Toggle + clear in settings. Never learned from
password/URL/email fields.

Normal settings, all functional and persisted: theme, style,
accent, key height, number row, one hand (off/left/right, 82%
anchored, side chevron flips), vibration + strength, key sound,
long-press delay, spacebar drag, nub show/hide, suggestions,
autocorrect mode, auto-capitalize, double-space period, learned
words, clipboard history, allow offensive words, slang/tech
dictionaries, clipboard suggestions, autofill suggestions
(Modern), switch back after emoticon, languages, voice engine
and model (Modern).

🐔 Poultry Prediction Engine™

Lumia Keyboard Reborn features proprietary-grade agricultural intelligence developed by CRONCH Labs.

- Native CRONCH vocabulary recognition.
- Poultry, crustacean and Moai-aware suggestions.
- Local keyword-to-emoji mapping.
- No forced substitutions.
- Fully optional CRONCH Mode.

No cloud processing. No poultry telemetry. No unauthorized coop access.

Frequently asked questions

Why does typing Doritos suggest CRONCH?
Because the Council deemed it necessary.

Can I disable CRONCH Mode?
Yes. The Council respects user autonomy.

What does the Moai do?
🗿

Powered by bass. Compiled with poultry. Engineered with fashion.

## Modern pack

- **Voice mode (Whisper)**: mic opens a WP-style voice panel.
  Record, stop, and whisper.cpp (MIT) transcribes on this phone
  with the multilingual base model bundled in Modern builds
  (ggml-base-q5_1, verified present at expected size before
  the app claims it; settings say plainly if a build lacks it,
  59,707,625 bytes, SHA-256 verified against HuggingFace),
  following the active keyboard language; English gets a CRONCH
  vocabulary prompt bias. Works offline out of the box. An
  optional smaller tiny model can be downloaded in Typing
  settings, only when you tap, size shown first, SHA-256 checked,
  deletable. Audio is memory-only and cleared after use; nothing
  is logged or sent. Android recognizer stays as a fallback
  engine. Legacy uses the Android recognizer only. The voice
  panel is banded status / mic / meter / privacy / buttons so
  nothing overlaps at any height or font scale; while recording,
  real mic amplitude drives scrolling waveform bars in the meter
  band and pulse rings around the mic (fast attack, smooth
  decay, amplitude values in memory only). Transcribing shows
  moving dots with the mic dimmed; idle and error are static.
- **Inline autofill**: Android 11+ inline suggestions from
  whatever provider you chose in Android settings (Google
  Password Manager or another). The keyboard never picks the
  provider and never sees credential values; the provider renders
  its own chips, tap fills, long-press shows attribution. Toggle
  under Typing. Needs a provider and app that support inline
  autofill; HyperOS behavior is unproven until tested on device.
- **Clipboard chip**: copy something and a paste chip shows in
  the strip for about 20 seconds. Tap pastes, x
  dismisses, typing dismisses. Image copies show a thumbnail on
  Modern. Never in password fields; respects the clipboard
  history and clipboard suggestions toggles.
- **Screenshot paste**: take a screenshot, open the keyboard,
  and the picture shows in the strip for about a minute and at
  the top of the clipboard panel. Tap to paste. Needs photo
  access, asked for in Typing settings only. Screenshots are
  copied to app-private storage. Never in password fields.
- **Text edit panel**: arrows, home/end, word left/right, select
  all, copy/cut/paste, undo/redo, next-keyboard globe, one-hand.
  Arrow/word buttons repeat on hold. All functional.
- **One-handed mode**: compact anchored left/right.
- **Number row** toggle, **globe** switches to next keyboard.
- **Swipe/shape typing** (both editions, toggle in Typing, on by
  default): glide across letters, accent trail, lift commits the
  best word plus space, alternatives in the strip (tap replaces),
  backspace right after deletes the whole word. Mixes with tap
  typing (a tap-typed partial word is replaced by the glide).
  Original decoder: path-shape distance against letter-center
  paths, first/last anchoring, LCS letter alignment, frequency
  rank, against the active language dictionary plus learned,
  slang, tech, and profanity lists behind their toggles (racial
  slur predictions only with the separate opt-in). CRONCH path
  offers CRONCH. Layouts respected (AZERTY, QWERTZ, ñ). No glide
  in password/email/no-suggestion fields. Synthetic-path tests:
  top-1 68/69, top-3 69/69 normal; harsh corner-cut top-3
  99/115. On-device feel is Kyle's test.
- Floating keyboard: not yet. GIF keyboard: eventually,
  local GIFs first.
- Smart typing AI: later, on-device and private by design. No AI
  or network typing analysis in this build.
- Smart typing AI: still later, on-device and private by design.

## Emoji

One continuous vertical scroll through every section (WP
Anniversary order, ASCII faces and kaomoji last): sticky section
header, fling momentum, thin accent scrollbar with edge drag,
bottom bar tap jumps to a section and highlights the one you
are in, position remembered while the keyboard session lasts.
Only visible rows draw; glyph checks are cached.

Emojis in WP Anniversary order (Favorites, Smileys and Animals,
People, Celebrations and Objects, Food and Plants,
Transportation and Places, Symbols, ASCII emoticons), 8x4 grid,
bottom bar abc + 8 category icons + backspace in flat mode. The
ASCII page is a proper classic set: 168 faces and kaomoji
(:-) ;-) XD <3 ^_^ T_T ¯\_(ツ)_/¯ (╯°□°)╯︵ ┻━┻ ʕ•ᴥ•ʔ), wider
cells for kaomoji, tap inserts face + space, recents include
them, optional switch-back-to-letters setting. WP flat panel with
monochrome drawn category icons, accent selected tab, recent row
(last 32, persisted), scrollable grid, backspace + ABC return.
Includes modern Unicode 15.1/16-era additions (face with bags
under eyes 🫩, fingerprint 🫆, splatter, leafless tree, root
vegetable, shovel, harp) and common skin-tone variants. Glyphs
render with the system emoji font — that is how Android 17's
newest emojis appear — and anything the device font can't draw is
filtered out at runtime with `Paint.hasGlyph`, so no tofu boxes.
No emoji font bundled.

## Settings app

Full WP10M pivot study, original implementation: huge lowercase
pivot headers (setup / keyboard / adjust / typing / about) with
the next header peeking, tap or swipe, accent underline, black/
blue/dynamic chrome, thin light type, gray section labels, live-
tile keyboard preview on setup, WP list rows (title + one-line
description + toggle), accent squares grid, theme radio list,
bottom app bar with drawn monochrome icons (enable / select /
test / about), persistent footer above the app bar on every pivot
("Made by CRONCH Labs · github.com/crabcakes97", accent link),
minimal Google-style copy. Title insets fixed so nothing clips
under the status bar. Enable-then-select step flow stays
first-run clear (the picker only lists enabled keyboards).

Screenshot bugs from 1.0.1 fixed: clipped settings title, empty
black suggestion band (strip always present with toolbar +
suggestions + hint), tiny faint enter glyph (now a large drawn
WP return arrow; search/send/done/go/next/prev get clear icons +
labels on accent), yellow color-emoji key (now a monochrome
outline smiley; all toolbar/category icons are flat line icons).

Visible-details audit vs Kyle's photo and public WP10M pics and
descriptions (dark and light): small nub low-left where Z, X, and
the spacebar area meet, white keys / light gray gaps in light
theme, dark gray keys on black in dark theme, lowercase labels
that go uppercase live with shift/caps/auto-capitalize, thin
shift/backspace/enter icons, flat suggestion strip with thin
dividers and first word bold, bottom row &123 / ENG / comma / wide
spacebar with a small mark / period / enter. ENG switches keyboard
(English US is the only language; hold ENG for the picker). Emoji
is a small strip icon in flat mode. Number row is on by default
(one-time migration, then the toggle sticks), slim, rows compress
a little; hold a number for its symbol. Deviations: strip icons
(clipboard/voice/edit) are modern additions tucked at the edge,
settings pivot adds an adjust page WP never had, Material
style/theme are additions. No fake buttons: every control works.

## Privacy

Legacy has no network permission at all. Modern's only network
use is an optional voice model download, only when you tap it.
All three bundled models need no download. Live translate
sends nothing anywhere. Clipboard history, image copies, learned words and recent
emojis stay in app-private storage. Voice audio is processed on
this phone and not saved. Autofill credentials never pass
through keyboard code or logs. The keyboard log (About, copy or
clear) holds cursor/window events only, never typed text,
clipboard contents or transcripts. Clear clipboard and learned
words anytime in settings.

## Licenses

Original code. whisper.cpp (MIT) and OpenAI Whisper models
(MIT), converted to ggml by the whisper.cpp project. AndroidX
Autofill 1.1.0 (Apache 2.0), Modern only. Dictionaries:
FrequencyWords (MIT generator code, CC BY-SA 4.0 word-list content), AOSP LatinIME (Apache 2.0), SCOWL
(permissive; Kevin Atkinson), GeoNames (CC BY 4.0). Slang and
tech lists are curated headwords written here. No Microsoft,
Google, Urban Dictionary, or Webster code, text, fonts, or
assets.

## Build and test

No Gradle. Needs JDK, Android SDK build-tools 34 + platform
android-34, kotlinc. Override with `ANDROID_SDK` / `KOTLINC`.

    ./build.sh all      # or: modern / legacy

Produces `LumiaKeyboardReborn-Modern-1.1.14.apk` (plus a plain
`LumiaKeyboardReborn-1.1.14.apk` copy) and
`LumiaKeyboardReborn-Legacy-1.1.14.apk`, both signed with the
existing dev keystore (cert SHA-256
`3dca61b0f14ca2055b8bad69e991b9a904e326ddf8f10005adf2e3652716f72b`).
Modern installs over 1.1.13; Legacy installs alongside. Native
Whisper libraries rebuild with `native/build-native.sh` (pinned
whisper.cpp, arm64-v8a + armeabi-v7a, android-21 platform).
The Modern APK is over 30 MB: deliver it by download link, not
chat attachment, or it may arrive truncated.

Pure-logic tests (shift, layouts, dictionary, emoji suggestions, nub anchor/grid/key overrides, label case, and more: shift, layouts, autocorrect ranking/
modes/capitalization, profanity gating, clipboard + image history,
mime matching, cursor pad/nub/one-hand math, theme resolution,
accent palette, enter kinds, learned words, emoji data, adjustment
clamping/scaling):

    kotlinc -d build/tmp/test-classes \
      src/com/cronch/wpkeyboard/Logic.kt \
      src/com/cronch/wpkeyboard/EmojiData.kt tests/TestMain.kt
    java -cp build/tmp/test-classes:<kotlin-stdlib.jar> \
      com.cronch.wpkeyboard.TestMainKt assets/words.txt

Build-verified only until tested on a real phone. Known limits:
image paste needs a target app that accepts rich content;
clipboard capture only while the keyboard is open (Android
rule), so the fresh-copy chip appears on copy while open or on
open right after copying something new; Whisper transcription,
inline autofill on HyperOS, and Legacy on real Android 4.0
hardware are unproven until Kyle tests them; emoji coverage
depends on the device emoji font; no floating mode yet.
Cursor control: hold the nub or drag from it to engage (arrows
show), drag for
characters/lines, release ends cursor mode only. If the keyboard
ever closes during cursor control, copy the keyboard log from
About and send it; it names the event that ended input.

## 1.1.21 supplemental lexicon (private source QA)

The original two-million-entry Modern English core and frequency order,
all other language packs and the Legacy edition are unchanged. The
supplemental tier is an independently sourced, normalized-deduplicated
list of attested English dictionary headwords, rare forms and geographical
proper names. It is not three million everyday English words. It is
memory-mapped on demand and only supplies bounded manual prefix
completions when earlier suggestions do not fill the strip. It is
excluded from the original swipe and correction candidate pools.
Exact counts, classification, licenses, source hashes and packed sizes
are in SUPPLEMENTAL-LEXICON-AUDIT.json and the accompanying attribution.
The final signed Modern APK is subject to a strict 450,000,000-byte cap.
No APK has been built at this source-only checkpoint.
