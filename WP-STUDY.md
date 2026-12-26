# Windows 10 Mobile / Word Flow keyboard — clean-room behavior study

For Lumia Keyboard Reborn. Original code only. This study is built from
observable/public sources only: Microsoft and Lumia user guides, Microsoft
blogs and support pages, reviews, tips articles, forums describing behavior,
public screenshot descriptions, and Kyle's reference photos in
`~/workspace/user/files/` (`8292_3_w2z6.jpg`, `8298_10_pvor.jpg`,
`8299_9_ai1g.jpg`, `8300_8_wkdx.jpg`, `8301_7_xngp.jpg`, `8302_6_inu4.jpg`,
`8303_5_froy.jpg`). No firmware, no binaries, no decompiling or reverse
engineering, no Microsoft assets, fonts, or sounds were used.

Confidence tags: **confirmed** = documented in a guide/Microsoft source or
directly visible in the reference photos; **likely** = consistent secondary
sources or photo measurement; **unknown** = no public source found, do not
invent it. Geometry numbers are photo-measured approximations, not official
specs — no public source found publishes exact key-unit dimensions.

Naming note: Microsoft's spelling is **"Word Flow"** (two words). It began as
the name of the prediction/correction engine (WP8, renamed from WP7.5
"Quick Correct"); shape/swipe writing was added in WP8.1 and marketing then
conflated the name with gliding. **Confirmed:**
https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/
https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/

---

## 1. Layout grid

### Structure

- **Confirmed:** Four key rows under a suggestion strip. Flat rectangular
  keys, thin gaps, no rounded corners in W10M. Official part list:
  character keys, Shift, cursor controller, numbers/symbols key, smiley key,
  comma key, space key, Enter key, backspace key; "layout can vary in
  different apps and languages."
  https://microsoft-lumia-950.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/
- **Likely (photo-measured):** All four rows are essentially equal height
  (~1 unit each). The suggestion strip is roughly 0.7–1 row tall. In
  portrait the keyboard occupies roughly the bottom 40% of the screen.
  W10M resizing/shifting (section 8) changes absolute size, not internal
  proportions. https://www.pocket-lint.com/review/136495-windows-10-mobile-review-a-new-hope

### Key unit widths (likely, photo-measured on a 10-unit grid)

| Row | Layout | Widths |
|---|---|---|
| 1 | `q w e r t y u i o p` | 10 × 1.0 |
| 2 | `a s d f g h j k l` | 9 × 1.0, offset ~0.5 unit from each edge (`a` sits under the q/w boundary) |
| 3 | Shift `z x c v b n m` Backspace | Shift ~1.5, letters 7 × 1.0, Backspace ~1.5 |
| 4 | varies (below) | sums to 10 |

- Shift and Backspace are the only widened keys in the letter area, ~1.5
  units each. **Likely.**
- In the dark theme Shift, Backspace, `&123`, emoji, and Enter render in a
  lighter grey than letter keys (clear in `8299`). **Confirmed by photo.**
  Note: one research pass found no textual source describing a separately
  colored function-key family; the photos are the evidence.
- In the light theme (`8292`) keys are white/near-white with light-grey
  gaps, letters dark, and `&123`/`ENG` labels appear in an accent/gold
  tone. **Confirmed by photo.**
- Key labels are lowercase at rest. **Confirmed by photo.**
- There is **no number row** on the WP letter page. Numbers come from the
  `&123` page or long-pressing the top row (section 4). **Confirmed.**

### Bottom row variants

- **Multi-language (`8292`, confirmed):** `&123` (~1.5) · `ENG` (1.0) ·
  `,` (1.0) · space (~3.5–4) · `.` · Enter. The language key replaces the
  emoji key in that slot. WP8.1: "The language key is only shown when more
  than one language is selected." W10M guide: the language key, if present,
  sits "between the numbers and symbols and comma key," and switching moved
  to swiping left/right on the spacebar (WP8.1 tapped ENG).
  https://microsoft-lumia-950.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/
  https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/
  https://microsoft-lumia-640.helpdoc.net/en-us/basics-2/write-text-2/use-the-on-screen-keyboard-2/
- **Single language with emoji (`8299`, confirmed):** `&123` (~1.5) ·
  smiley (1.0) · `,` (~0.75–1.0) · space · `.` (1.0) · Enter (~1.5). The
  spacebar can carry the language name (e.g. `<简>` in `8299`). In `8292`
  the spacebar shows two short horizontal lines near centre — likely a
  swipe/language indicator; exact meaning **unknown**.
- **No emoji/ENG (`8298`, confirmed):** `&123` (~1.5) · `,` (1.0) · space
  (wider, ~4.5) · `.` · Enter. Enter glyph and fill vary by field type:
  `8298` shows a white/accent-filled key with a right-arrow "go/search"
  glyph; `8299` shows a plain return-style arrow on grey.
- **Comma key — WP8.1 vs W10M contradiction:** In WP8.1 the comma was
  optional (Settings → keyboard → advanced → "Show a comma key when
  available," oddly requiring ≥2 keyboards installed). In W10M the comma is
  in the standard part list.
  https://microsoft-lumia-640.helpdoc.net/en-us/basics-2/write-text-2/use-the-on-screen-keyboard-2/
- **Field variants (confirmed by photo):** email/URL fields swap the
  comma/emoji area for `.com` (`8301`: `abc` · `.com` · space…). Long-press
  `.com` slides to `.org`/`.edu`/`.net` (order reported inconsistently).
- Early W10M had a bug where ENG remained with a single keyboard and the
  smiley was missing. **Likely** (forum report):
  https://forums.windowscentral.com/threads/windows-10-for-phone-keyboard.341386/

### Number/symbol pages

**Confirmed from `8300`/`8301` photos; page-2 grid unknown:**

- Page 1, row 1: `1 2 3 4 5 6 7 8 9 0` (10 × 1.0). Numbers stay on both
  symbol pages (**likely**, WP7-era review).
- Page 1, row 2: `@ # $ % & * ( ) - \` (`8301` confirms the left half;
  `8300` shows `-` and `\` at right).
- Page 1, row 3: circled-`>` page-switch key (~1.5, in Shift's slot) ·
  `! ; : " ?` … · Backspace (~1.5). Exact middle order is partly obscured
  by the popup in `8300`; `!`, `;`, `:` are visible in `8301`.
- Page 1, row 4: `abc` · emoji/`.com` · `,` · space · `.` · Enter.
- **WP8.1 vs W10M contradiction:** WP8.1 guides say tap the **Shift** key
  on the symbols page for more characters; W10M replaced that with the
  dedicated circled-arrow key (photo + forum: "an arrow pointing towards
  the right for more options… that's where [+=] is").
  https://forums.windowscentral.com/threads/how-do-you-make-and-using-windows-phones-keyboard.302595/
  http://download-support.webapps.microsoft.com/supportFiles/phones/files/pdf_guides/devices/Lumia520/04092014/Nokia_Lumia_520_UG_en_US_Cricket.pdf
- Exact page-2 character grid: **unknown** from sources gathered. Do not
  invent it and call it WP.
- Hold `&123` and slide to a number/symbol, release inserts it and returns
  to letters. **Confirmed** (guide + tips). Same pattern for Shift-slide
  (section 3).

### Phone/number pad

- **Likely, weak source; no photo.** Telephone input scopes get an "analog
  dialing keyboard" (3×4 arrangement implied, grid not documented);
  long-press period offers `, ( ) X .` and long-press `0` enters `+`.
  Digits/decimal scopes get numbers plus decimal point; long-press period
  offers `. , -`. Exact layout **unknown**.
  https://topic.alibabacloud.com/a/windows-phone-keyboard-usage_1_22_32354636.html

---

## 2. Cursor nub ("cursor controller" / "precision pointing stick")

W10M only. WP8.1 has no nub; cursor placement there was press-and-hold in
the text with a magnifier/caret drag. **Confirmed/likely.**
https://deploy.manualzilla.com/doc/5850262/windows%C2%AE-phone-8s-by-htc%C2%AE-user-manual

### Look

- **Confirmed (photos):** A tiny solid accent-coloured dot inside a dark
  circular halo/ring, sitting **on the corner junction of four keys**,
  overlapping all of them. It is not a key of its own.
- Dot diameter ≈ 0.1–0.15 key width; halo ≈ 0.3–0.4 key width. **Likely**
  (photo-measured).
- Colour follows the system accent: blue in `8292`, red in `8298`, orange
  in `8299`/`8301`. Windows Central at reveal: "Positioned on the lower
  left of the keyboard and in blue (likely the Accent color)."
  https://www.windowscentral.com/keyboard-windows-10-phone-has-virtual-precision-pointing-stick

### Position

- **Confirmed with a contradiction to flag:** lower-left, at the
  z-row/bottom-row boundary — but the exact corner differs between photos.
  - `8299`, `8292`: at the **z/x boundary** (below-right corner of `z`,
    above the emoji-or-ENG/comma boundary). Phone Scoop: "where the Z, X,
    and spacebar converge."
    https://www.phonescoop.com/articles/article.php?a=16948&p=all
  - `8298`: at the **Shift/z boundary** (below-left corner of `z`, above
    `&123`/comma).
  - `8301` (symbols page): between `!` and `;` — the equivalent z/x slot,
    supporting z/x as the final position.
- **Likely explanation:** `8298` is an earlier build/variant; final W10M
  anchors at z's lower-right corner. Not proven.
- One tips article says "between the first and second row of letters";
  that contradicts every photo — disregard.
  https://www.journeybytes.com/windows-10-mobile-helpful-tips-and/

### Fixed vs movable

- **Likely fixed anchor, not a draggable puck.** Every description is
  "tap and hold the cursor controller, and drag your finger to the
  direction you want" (official guide) or "nudge/drag it right and the
  cursor is nudged right by one position… or drag and hold and the cursor
  starts shuffling along" (All About Windows Phone). No source describes
  it staying where dropped or relocating; the only relocation is the
  left/right setting. Finger drags away from a fixed point; on release
  everything returns to rest.
  https://microsoft-lumia-950.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/
  https://allaboutwindowsphone.com/features/item/21079_Ten_compelling_reasons_why_Win.php

### Activation, drag mapping, speed

- **Confirmed in outline:** requires **tap-and-hold/long-press** to engage.
  Phone Scoop and JourneyBytes both say a long-press **calls up four
  arrows** (← → ↑ ↓) around it, which you then push toward. A plain tap
  appears to do nothing (**likely**; no source documents tap behaviour,
  and accidental `zzzz`s from missing the nub are a documented complaint).
  https://www.phonescoop.com/articles/article.php?a=16948&p=all
- Direction mapping is cardinal and direct: left/right moves the caret
  character-by-character; up/down moves by line ("from one character or
  line to another" — guide). Pocketnow: "slide it left or right or up or
  down to move your cursor in that direction… like the arrow keys on your
  desktop keyboard." Flicking moves faster / dragging slower is described
  by JourneyBytes. **Confirmed direction model; exact rates unknown.**
  https://pocketnow.com/windows-10-mobile-review/
- **Speed/acceleration: unknown, reviews contradict.** Engadget (Lumia
  950): "it moves so slowly I basically gave up on it." Notebookcheck:
  cursor "moved quickly via pressing the TrackPoint." AAWP: one-position
  nudge per drag, continuous "shuffling" on drag-and-hold. No source
  documents distance-proportional speed or an acceleration curve. Safest
  model: discrete repeat while held in a direction, rate unknown.
  https://www.engadget.com/2015-11-27-microsoft-lumia-950-review.html
  https://www.notebookcheck.net/Microsoft-Lumia-950-Smartphone-Review.160885.0.html
- **Selection with Shift: unknown.** No public source found documents
  Shift+nub text selection. Wikipedia's version table says "virtual
  pointing stick for text selection," but the guide's selection method is
  tap-a-word then drag the selection circles. Do not implement Shift+nub
  as confirmed behaviour.
  https://en.wikipedia.org/w/index.php?title=Windows_10_Mobile&oldid=694137731#Version_history

### Left/right variants

- **Confirmed setting exists:** Settings → Time & Language → Keyboard →
  More keyboard settings → **Cursor controller: Off / Left / Right**
  (label wording varies by source: "Left-handed / Right-handed" in one,
  "left/right-hand usage" in another). Which handedness label maps to
  which side is only weakly sourced — verify before shipping labels.
  https://mspoweruser.com/windows-10-mobile-keyboard-feature-roundup/
  https://duanenewman.net/blog/post/strange-keyboard-layout-on-windows-10-mobile-lumia-950xl/
  https://www.journeybytes.com/windows-10-mobile-helpful-tips-and/
- Right-side placement presumably mirrors to the m/period/Enter/Backspace
  corner. **Likely, not photo-confirmed.**

### How users describe it

Universally a ThinkPad TrackPoint clone: "little digital nubbin"
(Pocket-lint), "cursor 'Nudge' control" (AAWP), "precision pointing stick"
(Microsoft's term via Windows Central/MS Power User), "small button…
Microsoft appropriately calls it Cursor controller" (JourneyBytes).
Consensus: useful for fixing typos without fat-fingering the text; fiddly,
easy to hit `z` instead, takes practice.
https://www.pocket-lint.com/review/136495-windows-10-mobile-review-a-new-hope

---

## 3. Shift / caps

- **Tap Shift — confirmed:** one-shot uppercase for the next letter, then
  back to lowercase. Guide wording is just "Tap the shift key"; tips
  clarify it "only capitalize[s] the next first letter." Slide from Shift
  to a letter and release also types it capitalised (WP7-era tip, same
  pattern as `&123`-slide).
  https://microsoft-lumia-950.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/
  https://the-en.com/2011/05/06/some-quick-wp7-typing-tips/
- **Caps lock — confirmed, method contradiction:** Lumia 950 (W10M) guide:
  **double-tap** Shift to lock, **tap once** to return to normal. WP7/WP8
  HTC/LG guides and W10M tips also say **press-and-hold** Shift activates
  caps lock; Microsoft's WP8.1 blog garbles it as "hold the Shift key and
  double tap it." Safest clean-room model: support both double-tap and
  long-press; tap once to exit.
  https://www.manua.ls/htc/windows-phone-8s/manual?p=44
  https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/
  https://mlumiafans.blogspot.com/2015/12/11-keyboard-tips-that-will-help-you.html
- **Indicators:** letter key labels switch to **uppercase glyphs** when
  Shift is engaged (**confirmed**, WP-era description; consistent with
  lowercase labels at rest in photos). The exact Shift-key highlight in
  W10M (accent fill vs underline vs inverted arrow) is **not documented**
  in sources found; a highlighted Shift key is **likely** by analogy with
  accent-filled selected keys elsewhere (`8300`/`8303`), but the precise
  visual is unknown. The Shift glyph itself is a thin simple `↑` in the
  reference photos, not a block arrow. **Confirmed by photo.**
  https://blancer.com/tutorials/i-phone/680787/windows-phone/
- **Selected-word case cycling — confirmed WP8.1, likely W10M:** tap a
  typed word to select it, tap Shift once → Capitalized, twice → ALL
  CAPS, three times → lowercase.
  https://www.windowscentral.com/capitalize-words-easily-windows-phone-81
- **Auto-capitalize — confirmed:** per-language setting "Capitalize the
  first letter of a sentence," alongside correct-misspelled and
  double-space-period toggles. Double-tapping space inserts period +
  space and capitalizes the next sentence start. Proper names/contacts
  auto-capitalize from the dictionary. Shape writing capitalizes sentence
  starts automatically. Field type can suppress it (password/email/URL —
  **likely**, documented for WP7 input scopes).
  https://support.microsoft.com/en-gb/word/turn-autocorrect-on-or-off-in-word-on-a-mobile-device
  http://blog.peterritchie.com/posts/Getting-the-most-of-Windows-Phone-8.1-keyboard

---

## 4. Long-press

- **Timing: unknown.** No Microsoft doc or review found states a
  millisecond delay. "Tap and hold" is the only documented feel. Do not
  borrow numbers from third-party clone keyboards. (wmkeyboard.app, a
  modern recreation that search keeps surfacing, was deliberately
  excluded as a source for original behaviour throughout this study.)
- **Popup look — confirmed (`8300` photo):** alternates appear as a
  horizontal strip of square cells, each ~1 key wide × ~1 key tall,
  floating directly above the row containing the pressed key, extending
  leftward from above the origin key. Cells are light grey/white with
  dark glyphs even on the dark keyboard; the currently selected cell is
  **accent-filled** (red `.` in `8300`) with a light glyph.
- **Key-press preview — confirmed (`8301`):** distinct from long-press; a
  single accent-filled square ~1 key wide, taller than the key, popping
  up above the finger with the glyph in white. WP8 changed selected
  letters to the user's accent colour.
  https://www.windowscentral.com/keyboard-windows-phone-8-makes-use-users-accent-choice
- **Punctuation row — contents confirmed, order contradiction:**
  long-press `.` gives common punctuation. Photo `8300` shows left→right
  `-  !  :  ?  .` with `.` rightmost/accent (the origin). A WP8.1 blog
  lists `'-', '!', '?', ',', '.'` — comma instead of colon. Set/order may
  vary by version or field; photo evidence favours `- ! : ? .` for W10M.
  Slide across the strip to choose, release to insert; or tap the target.
  https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/
  http://blog.peterritchie.com/posts/Getting-the-most-of-Windows-Phone-8.1-keyboard
  https://bigfix-ecare.blogspot.com/2014/02/keyboard-tips-that-will-make-you-type.html
- **Accented letters — mechanism confirmed, exact order unknown:**
  tap-and-hold a base letter; guide says "tap the accent or the accented
  character," user blogs say drag onto the accented letter and release —
  **both likely work**. WP7-era US-English letters with alternates: A, E,
  I, O, U, S, M, N, C, plus period. Exact per-letter order (e.g.
  à á â ã ä å æ) is **not documented** in sources found. Case follows
  Shift state (**likely**).
  https://microsoft-lumia-950.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/
  https://the-en.com/2011/05/06/some-quick-wp7-typing-tips/
- **Top-row number alternates — confirmed W10M; flag vs WP8.1:**
  long-press `q`–`p` gives `1`–`0` (q=1 … p=0), slide/release to insert.
  A W10M changelog summary lists "Long press on QWERTZUIOP letters for
  number access" as a Threshold addition, suggesting **WP8.1 did not have
  this**. Some other keys carry symbol alternates in W10M; which
  keys/symbols is **unknown**.
  https://forums.windowscentral.com/threads/windows-keyboard.452543/
  https://www.journeybytes.com/windows-10-mobile-helpful-tips-and/
- **Symbol alternates — confirmed examples:** on the symbols page,
  long-pressing a symbol reveals related symbols: currency key → other
  currencies; `(` → bracket variants; period → punctuation. `.com` →
  `.org`/`.edu`/`.net`. `&123` hold-and-slide and Shift-slide as above.
  https://deploy.manualzilla.com/doc/5850262/windows%C2%AE-phone-8s-by-htc%C2%AE-user-manual
- **Slide-to-select — confirmed universal pattern:** press → popup/strip
  appears → slide without lifting → highlighted cell follows finger
  (accent fill) → release commits. Tap-after-popup is an alternative for
  accents. Cancelling by sliding off the strip: **unknown**.

---

## 5. Suggestion strip, autocorrect, shape writing

### Strip layout

- **Confirmed:** single row directly above the keys; suggestions appear as
  you type and you **swipe/flick left on the strip to see more** — a
  horizontally scrolling list, not fixed slots. WP8.1 and W10M guides use
  identical wording.
  http://download-support.webapps.microsoft.com/supportFiles/phones/files/pdf_guides/devices/Lumia520/04092014/Nokia_Lumia_520_UG_en_US_Cricket.pdf
  https://manualmachine.com/nokia/lumia950xl/2817017-instruction-manual/
- **Visible word count: no fixed number in any source** — variable with
  word length/screen, more by scrolling. One WP8 account lists after
  "The": "hotel, first, 8X, Hilton, and more" (≥4 reachable). Exact cap
  **unknown**; do not claim a fixed 3-slot strip is WP behaviour.
  https://pocketables.com/2012/11/word-flow-is-one-of-windows-phone-8s-best-hidden-features.html
- **Mic: far left end of the strip on W10M** (**confirmed** by photo
  `8303`; a speech icon was added to the suggestion strip in early W10M
  builds). It disappears if Privacy → Speech, inking & typing "Getting to
  know you" is off. WP8.1 mic position **unknown**; WP8.1 had no keyboard
  mic in the layout/guide (voice was Cortana/Search-key hold).
  https://betawiki.net/index.php?title=Windows_10_Mobile_build_9867&oldid=349509
  https://learn.microsoft.com/en-us/answers/questions/2730744/voice-activation-microphone-on-text-messaging-keyb
- Plain white/dark words on the strip background, no boxes or dividers;
  the autocorrect candidate is **bold**, not accent-coloured.
  **Confirmed** (photos + guides). In photo `8298`: mic left, three plain
  suggestions, nothing else on the strip.

### Bolding and tap behaviour

- **Bold = the autocorrect candidate:** "If the suggested word is marked
  in bold, your phone automatically uses it to replace the word you
  wrote." Non-bold suggestions are tap-to-accept only. **Confirmed**
  across WP8.1/W10M guides and the WP7-era manual.
  https://www.manualshelf.com/manual/lg/lgc900b-abwabk/owner-s-manual-english/page-32.html
- Caveat: the `+word` dictionary-add entry also appears bold; bold there
  means "tap to add," not pending autocorrect.
  https://allaboutwindowsphone.com/features/item/19217_How_to_Add_words_to_the_Window.php
- Tap a suggestion to insert it / replace the current partial word.
  Optional setting "Insert a space after I select a suggestion."
  **Confirmed.**
  https://forums.windowscentral.com/threads/is-there-no-predictive-texting-on-the-lumia-950.414592/
- Tap a word already in the text → strip repopulates with corrections for
  that word. **Confirmed** (guides).

### Autocorrect

- **Auto-fix on commit, not suggest-only** (when "Correct misspelled
  words" is on): the bold candidate replaces your word when you tap
  space. HTC WP8 manual: "If you see the word you want highlighted in
  bold, just tap the space bar to insert the word." Auto-apostrophes in
  contractions. Whether punctuation/enter also commit: **likely, not
  directly sourced**.
  https://files.phonecompass.com/2026/03/htc-accord-manual.pdf
- **Revert/undo — confirmed:** tap the corrected word in the text → strip
  returns with **your original typing as the first candidate**; tap it to
  restore. The phone remembers what you actually typed.
  https://blogs.windows.com/windowsexperience/2011/04/28/the-science-behind-the-windows-phone-keyboard/
  https://news.microsoft.com/speeches/steve-ballmer-and-joe-belfiore-windows-phone-7-press-conference/
- **W10M Anniversary change:** build 14327 "updated the autocorrection
  logic, so you can now abort an autocorrection by tapping on the bolded
  word" — tapping the bold strip candidate before committing cancels the
  pending correction (interpretation **likely**; changelog wording only).
  https://www.windowscentral.com/heres-whats-fixed-and-whats-broken-windows-10-mobile-preview-build-14327
- **Backspace:** tap deletes one character (**confirmed**). After a
  shape-typed word, one backspace deletes the **whole word** (**likely**,
  single forum report). Hold-repeat rate and whole-word hold behaviour
  **unknown**. No swipe-left-on-backspace delete — that is SwiftKey, do
  not import it.
  https://argos-support.co.uk/storage/uploads/5078185_D0012.pdf?direct
  https://forums.windowscentral.com/threads/just-switched-from-w10m-need-some-help.488258/
- Turning off "Suggest text" on W10M reportedly also kills misspell
  highlighting, correction, emoticon suggestion, and shape writing
  (**likely**, one guide) — treat Suggest as a master gate, in tension
  with the separate per-feature toggles.
  https://www.journeybytes.com/how-to-turn-off-keyboard-prediction-in/
- **Dynamic hit targets — confirmed (Microsoft):** invisible key target
  areas resize based on prediction, so likely next letters are easier to
  hit. Engine used ~600k words/phrases chosen from 2.5B reviewed (WP8
  figures), frequency data, and trigram context.
  https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/

### Next-word prediction

- **Confirmed:** after a space the strip does not go blank; it shows
  predicted next words, tappable in sequence to build a sentence.
  https://pocketables.com/2012/11/word-flow-is-one-of-windows-phone-8s-best-hidden-features.html
  https://www.techradar.com/reviews/pc-mac/software/operating-systems/windows-phone-8-1086692/review/5
- Context model: word frequency + **trigram (three words of context)**.
  **Confirmed** (Microsoft blog above).
- **Emoji in the strip (WP8.1+) — confirmed:** typing "love" offers ❤️;
  context-aware ("swim suit" → bikini, "thumbs up" → 👍, "LOL"
  supported); after shape-writing a word, the matching emoji is the next
  suggestion. AnandTech also notes suggestions may not populate above
  ~45 wpm (WP8.1 observation). This matches the emoji row above the open
  panel in photo `8303` (typed word "sad").
  https://www.neowin.net/news/windows-phone-81s-emoji-recommendations-are-amazing/
  https://anandtech.lostweb.net/show/7940/3/

### Learned words

- Phone **learns words after you've written them a few times**; contact
  names feed suggestions. **Confirmed** (guides).
  https://blogs.microsoft.com/blog/2014/04/02/microsoft-unveils-updates-to-windows-and-windows-phone-at-build-2014/
- Manual add: type the word, tap it, tap **`+word`** in the strip → added
  to the custom dictionary and thereafter used as an autocorrect target.
  **Confirmed:**
  https://allaboutwindowsphone.com/features/item/19217_How_to_Add_words_to_the_Window.php
- **No editable word-list UI:** only clear everything via Settings →
  keyboard → advanced → **reset suggestions**. One W10M guide claims you
  can't add/edit the bank at all — **contradiction**; the Lumia 950
  guide's `+` method wins, that author likely meant no list editor.
- W10M regression reports: learning/prediction felt worse than WP8.1,
  long shape-words failing; Anniversary improved long-word recognition.
  Build 14322 had a known issue resetting user dictionaries. **Likely**
  (user reports).
  https://forums.windowscentral.com/threads/windows-10-mobile-keyboard-woes.439895/
  https://venturebeat.com/business/microsoft-releases-new-windows-10-mobile-preview-with-cortana-edge-and-lock-screen-improvements

### Profanity

- **Confirmed (WP8.1):** swears are in the dictionary but blacklisted —
  typed correctly, "fuck" autocorrects to "duck"; you cannot `+`-add
  them because the system already knows/flags them. There is **no
  profanity toggle** (unlike Google Keyboard).
  https://www.windowscentral.com/how-swear-using-word-flow-keyboard-windows-phone-81
  https://forums.windowscentral.com/threads/wp-8-1-custom-dictionary.273149/
  https://www.phonearena.com/news/You-can-teach-Windows-Phone-8.1-to-cuss_id55208
- Teaching path: fix the autocorrected word back, **send** the message,
  repeat ~3–5 times → the swear enters the dictionary (still
  autocorrected), then autocorrection stops, eventually it suggests/fixes
  toward the swear. W10M continuation of the same scheme: **likely, no
  direct source**.

### Shape / swipe writing

- Setting label: **"Type as I flick through letters"** (some locales/
  builds say "swipe" — naming contradiction; "flick" is the W10M Lumia
  950 wording). On by default in WP8.1; tap-typing and shape writing
  intermix freely, no mode switch. **Confirmed.**
  https://www.windowscentral.com/do-you-swipe-with-your-windows-phone-81-word-flow-keyboard
- Gesture: finger down on first letter, glide letter-to-letter, lift to
  commit; **spaces auto-inserted** between shape words, no spacebar tap
  needed. Guide: "keep on swiping without tapping the space key. Your
  phone adds the spaces." **Confirmed.**
  https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/
- **Trail look:** "a trace line of your swiping actions" / "a streak of
  colour following your finger" — a continuous colored line over the keys
  while gliding. **Confirmed as a line/streak; exact color, width, fade
  unknown** — do not assert a specific color from these sources.
- Alternatives for a mis-recognized shape word live in the strip (tap to
  replace) — **likely**. Weak spots: words not in dictionary, ambiguous
  contractions (it's/its).
  https://anandtech.lostweb.net/show/7940/3/
- Shape writing does nothing on the numbers/symbols page; punctuation via
  tapping, double-tap space for period+capitalize. **Likely.**
  https://www.tipoweek.com/2014/09/12/tip-o-the-week-240-word-flow-on-windows-phone-8-1/
- Sliding through the spacebar to continue a glide explicitly did not
  work on WP. **Likely** (forum).
  https://forums.windowscentral.com/threads/do-you-use-the-swype-keyboard.277484/page-5
- Trap: the Microsoft Research prototype used grouped-letter keys for
  blind texting — that is **not** the shipping QWERTY layout.
  https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/

---

## 6. Emoji panel

### Categories and order (W10M Anniversary, build 14322+)

**Favorites → Smileys and Animals → People → Celebrations and Objects →
Food and Plants → Transportation and Places → Symbols → ASCII
emoticons.** **Confirmed** (Microsoft Insider blog):
https://blogs.windows.com/windows-insider/2016/04/14/announcing-windows-10-insider-preview-build-14322/

- Category icons (photo `8303` + changelog): clock, smiley, person,
  balloon, pizza slice, car, heart, `;-)` — selected icon white on a
  solid accent-filled cell, others white outline on dark grey.
  **Confirmed/likely.**
  https://betawiki.net/index.php?title=Windows_10_Mobile_build_14319&diff=396595&oldid=395667
- Pre-Anniversary icons differed: Favorites was a **heart** (→ clock),
  Transportation an **airplane** (→ car), Symbols a **weather glyph**
  (→ heart). Heart-first bar = pre-14319; clock-first = Anniversary+.
- **WP8.1 vs W10M contradiction:** Windows Report says categories were
  "just like it was the case before" with the same list, while
  Microsoft/BetaWiki say "slightly reorganized" with rearranged lists and
  new icons. Resolution: category names/order likely broadly carried
  over; icons and internal ordering changed. Exact WP8.1 names/order
  **unknown** — do not back-port the Anniversary list as proven WP8.1
  fact. Older "five categories + heart favorites" descriptions describe
  the **desktop** Windows touch keyboard, not the phone.
  https://windowsreport.com/new-emoji-windows-10-mobile/
  https://www.howtogeek.com/208890/how-to-use-emoji-on-your-smartphone-or-pc/

### Recents / Favorites

- Favorites is a **full category page** (first tab), not a recents row.
  The clock icon implies recent/frequent; Microsoft still calls it
  "Favorites." Whether it is auto-populated by recency/frequency or
  user-pinned (long-press to add): **unknown**. Do not implement pinning
  as confirmed original behaviour.

### ASCII emoticons page

- Last category, **"ASCII emoticons,"** icon `;-)` (**confirmed**).
  Contents are text faces inserted as characters (**likely**); exact
  inventory **unknown**. Do not import the later desktop Win+. kaomoji
  taxonomy (PC Windows 10 1903+, not W10M).
  https://www.windowscentral.com/how-type-emoji-kaomoji-symbols-hardware-keyboard-windows-10
- Typing `:-)` in messaging rendered as a smiley on WP — app-side
  rendering, distinct from inserting text from the panel.
  https://www.windowscentral.com/tip-microsoft-releases-emoji-cheat-sheet-you-texting-nerds

### Skin tones

- WP8.1: no skin-tone modifiers (Unicode 8.0 added them in 2015).
  **Confirmed timeline:**
  https://learn.microsoft.com/it-it/globalization/fonts-layout/emoji
- Early W10M: default people emoji were **grey**; Anniversary switched
  the default to **yellow** with five Fitzpatrick tones in the set.
  **Confirmed:**
  https://mspoweruser.com/full-list-of-new-features-in-the-windows-10-mobile-anniversary-update/
  https://blogs.windows.com/windowsexperience/2016/08/04/project-emoji-the-complete-redesign/
- **Phone picker behaviour: largely unknown / limited.** Emojipedia
  (Anniversary): the phone keyboard "doesn't make any attempt" to expose
  the combinations; many emoji aren't on the keyboard, copy-paste
  required. The oft-quoted "single toggle changes skin tone of all
  characters" describes the **desktop** touch keyboard — flagging that
  misattribution explicitly. No evidence of an iOS-style long-press tone
  picker on W10M phone.
  http://blog.emojipedia.org/diverse-emoji-families-come-to-windows/

### Panel layout

- Anniversary-era (photo `8303`, **confirmed**): **8 columns × 4 rows**
  of dark tiles with thin separators; bottom bar is **10 cells** —
  `abc` far left, 8 category icons, backspace (boxed-×) far right. The
  category bar **is** the bottom row; there is no extra space row. Above
  the grid, the strip persists (mic far left + emoji suggestions for the
  typed word — **likely** function, visible in the photo).
- Earlier era (photo `8302`, **confirmed by photo**): 6-column grid,
  `abc` bottom-left, backspace at the right end of a wide blank row, no
  visible category bar. Likely WP8.x-era or a cropped state; do not use
  it for category order. Exact OS version unknown.
- Paging/scrolling within a category on phone: **unknown** from text
  sources. (Desktop arrow-paging is desktop, not phone.)
- Glyph style eras: WP8.1 / pre-Anniversary flat colour, **no thick
  outline**, early W10M people grey. Anniversary redesign: **crisp thick
  black outlines**, yellow default people, Unicode 9 set. Outline = late
  W10M; flat no-outline = WP8.1/early W10M (opposite of a common
  assumption). **Confirmed:**
  http://blog.emojipedia.org/diverse-emoji-families-come-to-windows/
  https://blog.emojipedia.org/ninja-cat-the-windows-only-emoji/
- Setting "Switch back to letters after I type an emoticon" existed in
  WP8.1 advanced settings (**confirmed**, section 8). W10M carry-over
  unconfirmed.

---

## 7. Themes, accents, sounds, vibration

### Dark/light

- **Confirmed — system theme, not a keyboard theme picker.** WP8/8.1:
  Settings → theme / start + theme, dark (black) or light (white)
  background plus an accent colour explicitly said to appear in "the
  keyboard." W10M: Settings → Personalization → Colors, Light or Dark
  mode plus accent applied to "many UI elements."
  https://www.eightforums.com/threads/windows-phone-8-accent-color-and-background-theme-change.36664/
  https://www.thurrott.com/mobile/windows-phone/4722/windows-10-mobile-tip-customize-start
  https://onmsft.com/feature/top-5-tips-setting-windows-10-mobile-start-screen/
  https://www.wpxbox.com/5-ways-personalize-windows-10-mobile/
  https://www.phonescoop.com/articles/article.php?a=16948&p=all
  https://www.techradar.com/reviews/phones/mobile-phones/microsoft-lumia-950-1306004/review
- **Likely keyboard rendering:** dark = black/near-black field and gaps,
  very dark-grey flat key faces, white legends, strip on black with white
  text and the candidate bold. Light = white/very-light-grey field, gaps
  and strip, light-grey/white key faces, black legends. Photos refine
  this: dark letter keys are dark slate with lighter-slate function keys
  (`8299`); light keys are white on light-grey gaps with function keys on
  grey (`8292`).
- **Exact key-face/gap/strip hex values: unknown** from public textual
  sources. Do not invent hexes and call them WP values. A public
  theme-token summary gives system `PhoneChromeColor` `#1F1F1F` dark /
  `#DDDDDD` light and background/foreground `#000000/#FFFFFF` dark,
  `#FFFFFF/#000000` light, but does not establish that keyboard key faces
  use the chrome token.
  https://pub.dev/documentation/wp_pivot_flutter/latest/wp_components/WpPhoneThemeData-class.html

### Accents

**Confirmed published WP8 list — twenty accents, settings order:**

| Name | Hex | Name | Hex |
|---|---|---|---|
| lime | `#A4C400` | crimson | `#A20025` |
| green | `#60A917` | red | `#E51400` |
| emerald | `#008A00` | orange | `#FA6800` |
| teal | `#00ABA9` | amber | `#F0A30A` |
| cyan | `#1BA1E2` | yellow | `#E3C800` |
| cobalt | `#0050EF` | brown | `#825A2C` |
| indigo | `#6A00FF` | olive | `#6D8764` |
| violet | `#AA00FF` | steel | `#647687` |
| pink | `#F472D0` | mauve | `#76608A` |
| magenta | `#D80073` | taupe | `#87794E` |

Source (states twenty WP8 colours in phone-settings order, values from
public SDK 8.0 design resources):
https://pub.dev/documentation/wp_pivot_flutter/latest/wp_components/WpAccentColor.html
Corroborating list: https://marcofranssen.nl/windows-phone-theme-colors
Also: https://www.kodyaz.com/windows-phone-8/accent-color-list-used-in-windows-phone-8.aspx
http://www.creepyed.com/2012/11/03/windows-phone-8-theme-colors-hex-rgb/

Contradictions/variants:

1. **Cobalt changed:** WP8.1 cobalt reported `#0B6CF8` vs WP8.0
   `#0050EF`; a lighter `#3E65FF` variant reported on some phones.
   Version/device-dependent.
   https://codeberg.org/DrewNaylor/Retiled/issues/3
2. **20 vs 21:** one WP8 guide says "one of 21 accent colors"; developer
   material says an operator/manufacturer accent could be preinstalled.
   Best reconciliation: 20 standard + possible carrier/OEM extra.
   https://dainnovation.blogspot.com/2013/05/the-complete-guide-to-windows-phone-8.html
   https://aresluna.org/ui-style-guides/Windows Mobile/Design library for Windows Phone 8 (2015)/ff402557.html
3. **Default:** developer guidance summarized as dark background with blue
   accent by default, subject to operator/manufacturer override. "Blue"
   there is not automatically a named settings swatch.
4. **W10M is a different palette:** 49 (Thurrott) or 48 (another guide)
   unnamed accent swatches in Personalization → Colors, maker-dependent.
   No names/hex list found. Do not reuse the WP8 20-name list as the W10M
   list. No unrestricted custom-accent picker in standard W10M Settings.
   https://www.thurrott.com/mobile/windows-phone/4722/windows-10-mobile-tip-customize-start
   https://itechgreet.blogspot.com/2015/08/tips-to-personalize-your-windows-10.html
   https://www.cloudspress.com/how-to-add-a-custom-accent-color-to-windows-10-mobile/

### Pressed/popup/strip colours

- **Confirmed WP8:** selected letters shown in the user's **accent
  colour** (changed from black/white in earlier WP). Safest reading:
  pressed/selected key legend or highlight uses accent; sources do not
  distinguish legend-only vs full fill. Photos (`8301`) show a full
  accent-filled preview cell with white glyph.
  https://www.windowscentral.com/keyboard-windows-phone-8-makes-use-users-accent-choice
- **Confirmed W10M:** long-press spacebar move mode highlights the whole
  keyboard in the accent colour while draggable.
  https://windowsreport.com/move-screen-keyboard-windows-10-windows-10-mobile/
- Long-press popup: light cells, selected cell accent-filled (**confirmed
  by photo `8300`**; textual sources alone left this unknown).
- Suggestion candidate distinguished by **bold**, no source says
  accent-coloured. **Confirmed.**
  http://ia800509.us.archive.org/0/items/micrisoft-lumia-windows-10-user-guide/Lumia_with_Windows_10_UG_en_US_djvu.txt

### Sounds and vibration

- **Sound — confirmed WP8/8.1:** controlled outside Keyboard settings in
  Settings → ringtones+sounds ("play a sound for … key presses");
  hardware volume off silences them. WP7-era tips imply **on by default
  then**.
  http://download-support.webapps.microsoft.com/ncss/PUBLIC/en_MY/webpdf/100000173653/Lumia_820_UG_en_GB.pdf
  https://plusdigit.com/2013/05/18/72-windows-phone-7-tips-and-tricks/
- **Sound — confirmed W10M location, scope ambiguous:** Settings →
  Personalization → Sounds → Play sound for → Key press checkbox. The
  guide frames it as dial-pad tones; whether it governed keyboard, dial
  pad, or both is **ambiguous**. W10M default **unknown**.
  https://www.journeybytes.com/windows-10-mobile-helpful-tips-and/
- **Vibration — likely none for keys:** no keyboard keypress-vibration
  toggle in WP8.1/W10M stock settings found. Guides document vibration
  for the **navigation keys** (W10M: Extras → Touch → "Vibrate when I tap
  the navigation keys") and calls, separately. A recent low-authority
  page claiming a "Vibrate on key press" keyboard toggle contradicts
  contemporary guides — treat as probably false, do not implement on that
  evidence.
  http://ia800509.us.archive.org/0/items/micrisoft-lumia-windows-10-user-guide/Lumia_with_Windows_10_UG_en_US_djvu.txt
  https://forums.windowscentral.com/threads/help-enable-keyboard-vibration.240139/
  https://forums.windowscentral.com/threads/how-do-you-disable-key-vibration-feedback.202870/
  https://www.techradar.com/reviews/phones/mobile-phones/htc-8s-1098442/review/4

---

## 8. Extras: one-handed, voice, language, settings, gestures

### One-handed / resize / move (W10M additions; none found in WP8.1)

- **One-handed shift — confirmed:** on large-screen phones, long-press
  `&123` (or the language key), tap the layout icon, choose left/right;
  the keyboard **shrinks and shifts to that side**. Centre/justified
  restores full width. Later builds also allowed press-space-and-slide
  left/right into one-handed mode and sliding back to centre (build
  14361 changelog, extending it to additional 5-inch devices) — both
  entry methods existed; version-dependent.
  http://ia800509.us.archive.org/0/items/micrisoft-lumia-windows-10-user-guide/Lumia_with_Windows_10_UG_en_US_djvu.txt
  https://www.wpxbox.com/how-to-change-keyboard-size-in-windows-10-mobile/?amp=1
  https://duanenewman.net/blog/post/strange-keyboard-layout-on-windows-10-mobile-lumia-950xl/
  https://www.windowscentral.com/do-you-use-one-handed-keyboard-windows-10-mobile
  https://nokiapoweruser.com/windows-10-mobile-build-14361-available-now-for-fast-ring-official-changelog/
- **Size threshold contradiction:** "large screen," "phablets," "greater
  than 5 inches," "5in or above," "≥5 inches" all appear. Exact
  eligibility **unknown**; early phablet-only vs later 5-inch. Separate
  OS reachability (long-press Start shrinks the whole display) is not
  keyboard one-handed mode.
  https://www.expertreviews.co.uk/technology/software-services/windows-10-mobile-review-the-futures-bright-but-be-wary
  https://nokiapoweruser.com/windows-10-mobile-tutorial-how-to-set-up-one-handed-mode-keyboard-settings-for-phablets/
- **Keyboard size — confirmed W10M:** Settings → Time & language →
  Keyboard → More keyboard settings → **Keyboard size: Small / Medium /
  Large**. Large was default on Lumia 950/950 XL. Smaller shrinks
  inter-key space and may increase typos. Exact scale factors **unknown**.
  WP8.1 had no size setting (**likely**).
  https://www.windowscentral.com/lumia-950-and-950-xl-change-keyboard-size
- **Move vertically — confirmed W10M:** tap-and-hold **spacebar** (~1s,
  keyboard highlights in accent), drag **up or down**, release to leave
  it there; position persisted for the next appearance across apps. Not
  a free-floating window: official guide says vertical only. Secondary
  wording claiming "anywhere/floating" is a **contradiction**; official
  guide preferred.
  https://windowsreport.com/move-screen-keyboard-windows-10-windows-10-mobile/
  https://learn.microsoft.com/en-us/answers/questions/2712865/windows-10-mobile-keyboard-problem

### Voice dictation

- **Confirmed W10M, new vs WP8.1:** microphone icon on/above the top of
  the keyboard (in/near the suggestion strip, far left per photo
  `8303`). Tap, speak; words appear as spoken, punctuation automatic.
  https://www.windowscentral.com/new-keyboard-windows-10-preview-phone
  http://www.trustedreviews.com/opinion/windows-10-phone-features-2922238
  https://nokiapoweruser.com/windows-10-mobile-build-14327-available-now-for-fast-ring-official-changelog/
- **Gating — confirmed:** mic disappears if Settings → Privacy → Speech,
  inking & typing → "Getting to know you" is off. A "Show dictation
  button" style setting is also reported. Language availability followed
  Cortana/voice rollout (build 14327 added Spanish (Mexico), Portuguese
  (Brazil), French (Canada)).
  https://learn.microsoft.com/en-us/answers/questions/2730744/voice-activation-microphone-on-text-messaging-keyb
  https://www.manua.ls/honeywell/dolphin-75e/manual?p=70
- Stop behaviour, listening UI, timeout: **unknown**.
- **WP8.1:** no keyboard mic; voice via Cortana/Search hold. Do not put a
  mic on a faithful WP8.1 keyboard.
  https://images-na.ssl-images-amazon.com/images/I/B17greiznCS.pdf

### Language switch (ENG)

- **WP8/8.1 — confirmed:** language key only when >1 keyboard selected;
  label e.g. ENG; tap cycles to next language (layout + suggestions
  change); tap-and-hold lists all added languages.
  https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/
  https://phone.fyicenter.com/263_Windows_Phone_8_Basics-Keyboard_tips-Change_keyboard_languag.html
  http://download-support.webapps.microsoft.com/ncss/PUBLIC/en_MY/webpdf/100000183175/Nokia_Lumia_1020_UG_en_GB.pdf
  https://www.manua.ls/htc/windows-phone-8s/manual?p=45
- **W10M — changed, confirmed:** primary method is **swipe left/right on
  the spacebar** until the desired language appears. Optional language
  key between `&123` and comma, enabled by More keyboard settings →
  **Show the language switching key**; hiding it shows the emoji/smiley
  button instead — they share the bottom-row slot. Unchecking show-
  language-key is how you get the emoji button back.
  https://www.journeybytes.com/windows-10-mobile-helpful-tips-and/
  https://www.anirdesh.com/gujarati/gujarati-ime-windows-phone.php
- With multiple languages, long-pressing the language key (instead of
  `&123`) opens the gear/layout menu. Whether hold still listed
  languages as in WP8.1: **unknown/contradictory**. One source's settings
  path inserts a "Gestures" level not seen elsewhere — likely erroneous.

### Settings lists

**WP8/8.1 — Settings → keyboard (confirmed structure):**

1. Installed keyboard list; **add keyboards** (some download); long-press
   a listed keyboard → remove.
2. Per-language checkboxes (not all options for all languages):
   **Suggest text** · **Highlight misspelled words** · **Correct
   misspelled words** · **Insert a space after selecting a suggestion** ·
   **Insert a period after double-tapping the SPACEBAR** · **Capitalize
   the first letter of a sentence**. (WP7 combined Suggest+Highlight into
   one checkbox, five total; WP8 split them, six. Later builds add
   "Suggest emoticons" and "Type as I flick/swipe through letters.")
3. **advanced:** **reset suggestions** · **Show a comma key when
   available** · **Switch back to letters after I type an emoticon** ·
   improve/send keyboard-usage info to Microsoft (wording varies).

Sources:
https://www.manualpdf.cl/samsung/ativ-odyssey/manual?p=105
https://dainnovation.blogspot.com/2013/05/the-complete-guide-to-windows-phone-8.html
https://lt.mans.io/files/viewer/601112/122
https://images-na.ssl-images-amazon.com/images/I/B17greiznCS.pdf
https://manualzilla.com/doc/7146170/wiley-windows-phone-7-companion
https://www.manualowl.com/m/Samsung/SGH-I677/Manual/239098?page=98

Defaults: suggest/correct/capitalize/double-space-period/space-after-
suggestion normally on (**likely**, guides instruct clearing them to
disable). Exact default for every checkbox: **unknown**.

**W10M — Settings → Time & language → Keyboard (confirmed items):**

1. Installed keyboards; **+ Add keyboards**; long-press to remove.
2. Per-language settings; **Suggest text** first, **Correct misspelled
   words** confirmed by Microsoft Q&A. Full WP8.1 carry-over **likely**
   but not confirmed item-by-item.
3. **More keyboard settings:** **Keyboard size** Small/Medium/Large ·
   **Cursor controller** Off/Left/Right · **Show the language switching
   key** (off reveals emoji button). Show-dictation-button also reported.
4. Entry from the keyboard: long-press `&123` (single language) or the
   language key (multiple) → gear icon → Keyboard settings; same popup
   holds left/centre/right layout icons.

Sources:
http://ia800509.us.archive.org/0/items/micrisoft-lumia-windows-10-user-guide/Lumia_with_Windows_10_UG_en_US_djvu.txt
https://www.journeybytes.com/how-to-turn-off-keyboard-prediction-in/
https://learn.microsoft.com/en-us/answers/questions/2712043/how-to-turn-on-spelling-checker-in-windows-10-phon
https://www.wpxbox.com/how-to-change-keyboard-size-in-windows-10-mobile/?amp=1
https://duanenewman.net/blog/post/strange-keyboard-layout-on-windows-10-mobile-lumia-950xl/
https://phoneradar.com/lumia-950-lumia-950-xl-faqs-tips-tricks-and-useful-options/

**Unknown for W10M:** whether reset suggestions, show-comma, emoticon
switch-back, and telemetry remained, moved, or were removed. Do not
present the WP8.1 Advanced list as confirmed W10M.

### Double-space period and punctuation spacing

- **Confirmed WP7→W10M:** double-tap spacebar at sentence end inserts
  **period + space** and capitalizes the next letter, governed by
  "Insert a period after double-tapping the SPACEBAR."
  https://blogs.windows.com/windowsexperience/2011/04/28/the-science-behind-the-windows-phone-keyboard/
  http://ia800509.us.archive.org/0/items/micrisoft-lumia-windows-10-user-guide/Lumia_with_Windows_10_UG_en_US_djvu.txt
  https://www.digitaltrends.com/mobile/windows-phone-8-helpful-tips/
- Exact timing window and behaviour after existing space/punctuation:
  **unknown**.
- Suggestion selection inserts a trailing space if that toggle is on.
  **Confirmed.** Shape-word completion auto-adds separating spaces.
  **Confirmed.** Voice dictation punctuation automatic, spacing rules
  unstated.
- **Likely:** tapping `.` or `,` alone inserted only the mark (no
  auto-space-after-punctuation toggle exists in any settings list found;
  double-tap-space is presented as the way to get period+space).
- Space-retraction before punctuation (`word .` → `word.`), `?`/`!`
  capitalization, URL/email/number spacing: **unknown**. A modern
  clone's documented retract-space rule must not be backported as
  historical fact.

### Spacebar gestures — important negative

- **No spacebar-drag cursor control in WP8.1/W10M.** That is a later
  SwiftKey/Gboard gesture; implementing it is a modern addition, not WP
  fidelity. Spacebar gestures were: tap = space / accept bold candidate;
  double-tap = period + space + capitalize; swipe left/right = switch
  language (W10M); long-press + drag = move keyboard vertically (W10M,
  large devices). Cursor control was the nub. **Confirmed/likely.**

---

## 9. Gap analysis vs Lumia Keyboard Reborn 1.1.1 (1.1.2 in progress)

Baseline: shipped 1.1.1 (defaults: WP blue theme, blue accent `#0078D7`,
WP flat style, number row on, suggest-only autocorrect), cross-checked
against Kyle's 1.1.1 screenshots and the WP reference photos. 1.1.2 in
progress at study time: fixed nub with Left/Right option, uniform WP grid,
individual key adjustment, cursor-drag-closes-keyboard fix, thinner shift
icon — **none of the 1.1.2 items were verified when this study was
written**, so they are marked "in progress," not done.

Verdicts: **match** = behaves/looks like WP; **close** = right idea, detail
off; **wrong** = contradicts WP behaviour; **missing** = WP feature absent;
**intentional** = Kyle-ordered modern addition/deviation, keep, but do not
call it WP replica behaviour.

| Area | WP behaviour | 1.1.1 state | Verdict |
|---|---|---|---|
| Key grid | Uniform 10-unit grid; a-row 9 × 1.0 offset 0.5; shift/backspace 1.5; bottom sums to 10 | Each row independently normalized (q/z 10 units, a-row 9 stretched keys, bottom 9.1) — seams misalign ("boxes not lined up") | **wrong** → 1.1.2 grid fix in progress |
| Number row | None on letter page; top-row long-press = 1–0 | Slim number row on by default (0.60× height, letters 0.90×) | **intentional** (Kyle ordered); keep toggle, note WP has none |
| Bottom row | `&123` · ENG-or-emoji (shared slot) · `,` · space · `.` · Enter; ENG only with >1 language or show-language-key on | `&123` 1.5 · ENG 1.0 · `,` 0.75 · space 3.6 · `.` 0.75 · enter 1.5; ENG always shown; emoji is a strip icon in replica mode | **close** — widths off (comma/period 0.75 vs ~1.0, total 9.1 vs 10); ENG/emoji slot logic missing |
| Spacebar mark | Blank or language name; small centre mark in `8292` (meaning unknown) | Blank with small `=` centred | **close** |
| Enter key | Return arrow on grey; accent-filled + go/search glyph by field | Thin return arrow; accent-filled icon+label for editor actions | **match/close** |
| Shift icon | Thin simple `↑` | Big block-arrow outline 22×26dp, filled when shifted, dot for lock | **wrong** look → thinner icon in 1.1.2 |
| Backspace icon | Thin tag+× style | Thin tag+× outline | **close** |
| Label case | Lowercase at rest, uppercase under shift/caps/autocap | Same, live flip incl. alternates | **match** |
| Shift/caps gestures | Tap once; caps double-tap (W10M guide) and/or long-press (WP7/8, tips); tap exits; selected-word case cycling | Tap once; double-tap ≤400ms caps; tap exits; no long-press caps, no word case cycling | **close** — add long-press caps + case cycling |
| Auto-capitalize | Setting; sentence start, after double-space period; proper names | Field start / newline / after `.!?`+space; toggle | **close** — proper-name handling depends on dictionary case |
| Nub look | Tiny accent dot (Ø ~0.1–0.15 key width) in dark ring/halo (~0.3–0.4 key width) on the 4-key junction | Accent dot r=6.5dp (9dp dragging), dark ring + white halo | **close** — larger than WP; shrink toward photo proportions |
| Nub position | Fixed anchor, z/x corner (final W10M); Off/Left/Right setting | Default z/x junction, but **movable**: follows finger, stays dropped, persists (Kyle's screenshots: parked at h/j) | **wrong** → 1.1.2 fixed Left/Right in progress |
| Nub activation | Tap-and-hold engages; four arrows appear; then drag/flick; plain tap does nothing | Immediate drag moves cursor; plain tap types key under nub | **wrong/close** — needs hold-to-engage + arrows; tap-typing is a modern choice, keep only if Kyle wants it |
| Nub drag mapping | Cardinal; L/R char, U/D line; nudge per drag, hold = continuous; flick faster | Accumulator steps 13dp/24dp, faster drag = smaller threshold, haptic per step | **close** — model is plausible; WP rate/acceleration unknown, cannot claim exact |
| Cursor-close bug | Dragging never dismisses keyboard | Cursor drag could close keyboard (Kyle bug report) | **wrong** → fix in 1.1.2 scope |
| Hold-space cursor | Does not exist; hold-space moves keyboard vertically, swipe-space switches language | Hold-space drag = cursor mode (toggleable), spacebar shows "Cursor" | **wrong** for fidelity / **intentional** modern addition — conflicts with WP spacebar gestures; decide which wins |
| Long-press popup | Light square cells ~1 key each above the row, selected accent-filled, slide+release commits | Light cells, selected accent, slide to select, release commits | **match/close** |
| Period alternates | `- ! : ? .` (W10M photo) | `,?!;:'"-` | **wrong** set/order |
| Comma alternates | Not documented | `;:'"` | **unknown** vs WP — keep as own design |
| Top-row alternates | Number 1–0 (q=1…p=0); some other keys have symbols (which: unknown) | Number first, then accents; accents only on a c d e g i l n o r s t u y z | **close** — number-first matches; accent coverage/order unverifiable |
| Accent alternates | Letters A E I O U S M N C + period (WP7 US list); exact order unknown | Broader letter set | **close** — fine as own design; order cannot be claimed WP |
| Key-press preview | Single accent square above finger, white glyph | Accent cell above key, size adjustable, toggleable | **match** |
| Symbol page 1 | `1234567890` / `@#$%&*()-\` / page-arrow `!;:"?`… backspace / `abc` emoji-or-`.com` `,` space `.` enter | `123…` / `@#$_&- +()/` / `=\<*"':;!?` back / `abc` emoji `,` space `.` enter | **wrong** layout vs photos |
| Symbol page 2 | Exists via circled-arrow key; grid unknown | Own second page (`~\|•√π÷×¶Δ` etc.) | **close** — existence right, contents own design, do not claim WP |
| Email/URL variant | `.com` key, long-press `.org/.edu/.net` | No email/URL variant | **missing** |
| Phone/number pad | Dialing scope pad (grid unknown); long-press `0` = `+`, period alternates | 4×4 number pad for number/phone/datetime | **close** — exact WP grid unknown |
| Suggestion strip | Mic far left (W10M); plain words, bold candidate; **swipe left for more**; variable count; nothing else on strip | Mic left, but emoji/clipboard/edit icons right squeeze suggestions into 3 equal slots; first bold; no swipe-for-more; blank band when toolbar off | **close/wrong** — right-side icons are modern additions shrinking the strip; 3 fixed slots is not WP |
| Autocorrect default | Auto-fix: bold candidate replaces on space (setting on by default) | Suggest-only default (Kyle: manual choose, not force); auto-fix opt-in with undo chip + backspace-revert | **intentional** deviation — Kyle's explicit preference wins; label it, keep auto-fix available |
| Revert correction | Tap corrected word → original typing is first candidate | Undo chip + backspace-revert in auto-fix mode; tap-word corrections unclear | **close** — add tap-word → original-first |
| Abort pending correction | Tap bold candidate before commit cancels (build 14327+) | Not present | **missing** (minor) |
| Next-word prediction | Strip predicts after space; trigram context; emoji as next suggestion | No next-word prediction; strip empty after space | **missing** — biggest prediction gap |
| Emoji suggestions | Context-aware ("love"→❤️, "swim suit"→bikini, "thumbs up"→👍); after shape word, emoji is next | Keyword map exact/unambiguous prefix, emoji in slot 3 | **close** — mechanism right, context/phrase cases missing |
| Learned words | Learns after a few uses; `+word` in strip to add; no list UI, reset-all only | Cap 500, learns after 2 commits or long-press suggestion; clear in settings | **close** — add `+word` strip entry; list/clear UI is modern, keep |
| Profanity | Blacklisted: "fuck"→"duck", no toggle, teach by fixing+sending 3–5× | Offensive words allowed by default, toggle | **intentional** deviation (Kyle ordered) — opposite of WP, keep |
| Shape/swipe writing | "Type as I flick through letters," on by default, auto-spaces, colored trail line, whole-word backspace after shape word | Not implemented | **missing** — biggest single WP feature gap |
| Dynamic hit targets | Invisible targets resize by prediction | Not implemented | **missing** (hard; low priority) |
| Emoji categories | Favorites(clock) · Smileys and Animals · People · Celebrations and Objects · Food and Plants · Transportation and Places · Symbols(heart) · ASCII emoticons(`;-)`); 8×4 grid; bar = `abc` + 8 icons + backspace, 10 cells | 9 categories (smileys/people/animals/food/travel/activities/objects/symbols/flags) + recents; 8-col grid; bottom bar 12 cells **plus** an extra `abc ENG , space . enter` row and strip on top | **wrong** order/set; extra rows vs photo `8303` |
| Emoji recents | Favorites is a full first category page (population rule unknown) | Recents (32) as clock tab | **close** — rename/position to Favorites-first; rule is own design either way |
| ASCII emoticons | Last category page, text faces | Not present | **missing** |
| Skin tones | Anniversary: yellow default, tones in set, picker mostly not exposed on phone | Tone variants as separate entries in people, no long-press picker | **close** — acceptable; do not claim WP picker |
| Themes | System dark/light only; dark slate keys/lighter function, light white keys/grey gaps (photo values are ours to pick; WP hexes unpublished) | WP blue (invented deep blue-black), WP dark `#2E343B`/`#4A525C`, WP light white/`#D9D9D9`, Material You Monet; flat vs rounded style | **close** — dark/light match photos well; blue theme + Material You + rounded are **intentional** additions |
| Accents | WP8: 20 named in fixed order (hex table §7), cobalt `#0B6CF8` in 8.1; W10M: 48/49 unnamed swatches | 22 accents incl. blue `#0078D7` default and purple extra | **close/intentional** — Kyle ordered blue default; for fidelity offer exact WP8 20 in order with published hexes |
| Pressed/popup colour | Accent fill, white glyph | Accent fill, white foreground; shift-active accent fill | **match** (shift highlight exact WP visual unknown) |
| Key sound | System setting outside keyboard (ringtones+sounds → Personalization → Sounds → Key press); WP7 on by default, W10M default unknown | In-app sound toggle | **close** — location/default differ; fine for Android |
| Vibration | No keyboard vibration toggle found; navigation-key vibration only | Vibration toggle + strength | **intentional** modern addition — WP replica would default it off |
| One-handed | Long-press `&123`/language key → layout icons left/centre/right; shrink+shift; large-device gated; later space-slide entry | 82% anchored mode, chevron flip, edit-panel entry | **close** — behaviour similar, entry point differs |
| Keyboard size | Small/Medium/Large setting (Large default 950/XL); exact scales unknown | Continuous adjust sliders (height 80–130%, spacing, text, padding, toolbar…) | **intentional** superset — could add S/M/L presets mapping to slider values |
| Move keyboard | Hold space, drag up/down, accent highlight, position persists | Bottom-padding slider; no hold-space move (hold-space = cursor) | **missing/wrong** — conflicts with hold-space cursor choice |
| Voice dictation | Mic far left of strip; privacy-gated visibility; auto punctuation | System recognizer via strip mic; own on-device engine planned later | **close** — position right; engine is Kyle's roadmap item |
| Language switch | W10M: swipe spacebar; optional ENG key replaces emoji slot; WP8.1 tap ENG / hold list | ENG tap = next IME, long-press = picker; English only | **close** — Android IME switching is the right local equivalent; spacebar swipe would conflict with cursor/move gestures |
| Settings | Per-language: Suggest / Highlight / Correct / space-after-suggestion / double-space period / capitalize (+ emoticons, flick); More: size, cursor controller, show language key | Pivot setup/keyboard/adjust/typing/about; typing page covers suggestions/emoji/CRONCH/autocorrect/autocap/double-space/offensive/learned/clipboard | **close** — most WP items present under own names; missing: highlight-misspelled as separate toggle, space-after-suggestion toggle, switch-back-after-emoticon |
| Double-space period | Period + space + capitalize, toggle | Implemented, toggle | **match** |
| Clipboard / edit panel / adjust / Poultry Engine | No WP counterpart | Clipboard text+images, edit panel, per-key adjust (1.1.2), CRONCH Mode suggestions | **intentional** modern additions (Kyle ordered) — keep, clearly not WP |
| README vs code | — | Adjust defaults disagree: gap 3dp vs code 2dp; strip 44dp vs code 40dp | **wrong** docs — fix whichever is intended |

### Prioritized fix list

Exact values are given only where a source or photo supports them.
"Photo" values are measurements, not Microsoft specs.

**P0 — correctness Kyle already flagged (1.1.2 scope, verify on device):**

1. Uniform 10-unit grid: q-row 10 × 1.0; a-row 9 × 1.0 with 0.5-unit
   margins; z-row shift 1.5 + 7 × 1.0 + backspace 1.5; bottom row sums
   to 10 (`&123` 1.5 · ENG/emoji 1.0 · `,` 1.0 · space ~3.5 · `.` 1.0 ·
   enter 1.5, photo proportions). Per-key adjust must renormalize within
   the row so seams stay aligned.
2. Nub fixed anchor at z/x junction (Left) or mirrored m/period corner
   (Right, likely); never follows finger, never persists a drop point;
   migration clears stored movable position. Shrink toward photo size:
   dot Ø ~0.1–0.15 key width, ring/halo ~0.3–0.4 key width, accent dot
   in dark ring.
3. Cursor drag (nub and any space-drag) must never dismiss the keyboard:
   consume down/move/up/cancel, no hide calls on cursor paths, guard
   fast downward dismiss gestures.
4. Thin shift glyph (simple `↑` stroke) matching reference photos;
   backspace/enter/emoji icons same thin weight.

**P1 — WP behaviour gaps, cheap to medium:**

5. Nub activation: tap-and-hold to engage, show four arrows around the
   nub while engaged, drag/flick cardinal (L/R = char, U/D = line),
   release returns to rest. Decide plain-tap behaviour with Kyle (WP:
   likely nothing; current: types key under nub).
6. Resolve the spacebar conflict explicitly: WP = swipe switches
   language, hold+drag moves keyboard up/down (accent highlight,
   persisted). Current hold-space cursor is modern. Options: keep cursor
   (label intentional), or move cursor fully to the nub and give
   spacebar the WP gestures. Do not silently keep both meanings.
7. Symbol page 1 to photo layout: `1234567890` / `@#$%&*()-\` /
   page-arrow + `!;:"?`… + backspace / `abc` · emoji-or-`.com` · `,` ·
   space · `.` · enter. Period long-press alternates `- ! : ? .` in that
   order, origin rightmost/accent. Add email/URL field variant with
   `.com` key and `.org/.edu/.net` long-press.
8. ENG/emoji shared slot: "Show language key" toggle — on shows ENG in
   the bottom slot, off shows emoji there (WP W10M logic). Strip keeps
   mic far left only in replica mode; move emoji/clipboard/edit icons
   behind a modern-toolbar toggle so the replica strip is mic + words.
9. Suggestion strip: swipe-left for more candidates (scrolling list, no
   fixed 3 slots); bold = pending auto-fix candidate only; tap corrected
   word → original typing first; `+word` entry to add to dictionary;
   tap bold candidate before commit aborts correction (14327+).
10. Emoji panel to Anniversary order: Favorites(clock) · Smileys and
    Animals · People · Celebrations and Objects · Food and Plants ·
    Transportation and Places · Symbols(heart) · ASCII emoticons(`;-)`),
    8 × 4 grid, bottom bar exactly `abc` + 8 category icons + backspace
    (10 cells), no extra space row in replica mode. Add ASCII emoticons
    page (contents are own design; WP inventory unknown). Flags category
    is modern — keep only outside replica order or as an extra after
    ASCII, labelled as addition.
11. Caps: add long-press Shift = caps lock alongside double-tap; add
    selected-word case cycling (Capitalized → ALL CAPS → lowercase).
12. Settings parity items: "Insert a space after selecting a
    suggestion" toggle, "Switch back to letters after emoticon" toggle,
    highlight-misspelled separate from suggest. Rename cursor setting to
    Off/Left/Right wording. Add Small/Medium/Large size presets mapping
    onto existing sliders (exact WP scales unknown — own values).

**P2 — bigger builds:**

13. **Shape/swipe writing** ("Type as I flick through letters"): glide
    letter-to-letter, lift commits, auto-space between shape words,
    colored trail line over keys (color/width/fade own design — WP exact
    values unknown), alternatives in strip, whole-word backspace after a
    shape word, no shape input on symbol page, sentence-start
    auto-capitalize, emoji suggestion after shape word. This is the
    largest missing WP feature.
14. **Next-word prediction:** strip stays populated after space;
    frequency + context (WP used trigram over ~600k words/phrases —
    a smaller on-device model is fine, but do not claim WP's corpus).
    Include phrase-context emoji ("thumbs up" → 👍, "swim suit" → 👙).
15. One-handed entry parity: long-press `&123` (or ENG) → popup with
    gear + left/centre/right layout icons, alongside current entry.
    Hold-space vertical move with accent highlight + persisted offset
    (depends on item 6 decision).
16. Accent fidelity option: exact WP8 twenty in settings order with
    published hexes (§7 table; cobalt `#0B6CF8` for 8.1), keeping Kyle's
    blue `#0078D7` default and extra accents as additions. Note W10M's
    real palette was 48/49 unnamed swatches — neither list is "the W10M
    list."
17. Dynamic hit targets by prediction (WP confirmed, hard, invisible —
    only if typing accuracy work is wanted). Dictionary growth beyond
    25,025 words helps corrections/prediction but WP's ~600k figure
    includes phrases; size/perf tradeoff is ours to measure.

**Keep as intentional deviations (Kyle's orders, do not "fix" toward
WP):** blue theme + blue accent default, number row on, suggest-only
autocorrect default with manual choose, offensive words allowed,
clipboard (text+image), edit panel, adjust sliders + per-key editor,
Material You/rounded style options, vibration, CRONCH Mode / Poultry
Prediction Engine, emoji keyword suggestions, learned-words list UI.
Label them as modern additions in README so replica claims stay honest.

### Contradictions flagged across sources

1. Nub corner: z/x (`8292`, `8299`, `8301`, Phone Scoop) vs Shift/z
   (`8298`) — likely early build vs final.
2. Nub speed: "so slow I gave up" (Engadget) vs "moved quickly"
   (Notebookcheck) vs nudge + hold-to-shuffle (AAWP).
3. Caps lock: double-tap only (Lumia 950 guide) vs double-tap or
   long-press (WP7/8 guides, W10M tips) vs "hold and double tap" (MS
   blog).
4. Symbol page 2 access: Shift key (WP8.1) vs circled-arrow key (W10M).
5. Period popup set: `- ! : ? .` (W10M photo) vs `- ! ? , .` (WP8.1
   blog).
6. Language switching: tap ENG (WP8.1) vs swipe spacebar (W10M).
7. Comma key: optional setting (WP8.1) vs standard (W10M).
8. Top-row number long-press: W10M addition; not evidenced for WP8.1.
9. Nub, mic, one-handed, size, move: W10M additions; absent in WP8.1.
10. Accents: WP8 20 named (cobalt changed in 8.1; 20 vs 21 with OEM
    extra) vs W10M 48/49 unnamed.
11. Emoji categories: "same as before" (Windows Report) vs "slightly
    reorganized" (Microsoft); icons definitely changed at Anniversary.
12. Shape-writing setting name: "flick" vs "swipe" by locale/build.
13. One-handed eligibility: phablet-only vs ≥5-inch vs >5-inch; entry via
    `&123` menu vs spacebar slide (both existed, version-dependent).
14. Keyboard move: vertical only (official guide) vs "anywhere/floating"
    (secondary sources).
15. Learned-word adding: `+word` method (Lumia guide) vs "can't add"
    (one W10M guide).
16. Key-press sound scope in W10M: keyboard vs dial pad vs both.
17. Cursor-controller setting labels: Left/Right vs Left-handed/
    Right-handed, and which label maps to which side.

### Explicit unknowns (do not invent)

Exact key-unit geometry (photo estimates only); long-press delay in ms;
nub repeat rate/acceleration and right-side exact anchor; Shift+nub
selection; Shift-key highlight visual; per-letter accent alternate
order; symbol page-2 grid; phone-pad exact grid; spacebar centre-mark
meaning; visible suggestion count cap; shape-trail color/width/fade;
Favorites population rule; ASCII emoticons inventory; emoji in-category
paging gesture; W10M phone skin-tone picker mechanics; WP8.1 emoji
category names/order and mic presence; exact dark/light key hex values;
W10M accent names/hexes; W10M defaults for sound and several checkboxes;
whether WP8.1 Advanced settings survived into W10M; dictation stop UI;
punctuation space-retraction rules.


---

## 10. Addendum (2026-12-25): WP7 → W10M modes + Windows 8/8.1 touch keyboard

Scope and method: observable/public sources only — archived Microsoft
docs and user guides, contemporary reviews, Microsoft blogs, design
documentation, and Kyle's photos already cited in §§1–9. No FFU, no
binaries, no decompiling, no Microsoft assets/fonts/sounds/code.
Confidence per item: **confirmed** (primary doc/guide or multiple
contemporary sources agree), **likely** (one good source or consistent
secondary reporting), **unknown** (not evidenced; do not invent).
Where this addendum repeats §§1–9 it cross-references instead of
re-deriving.

### 10.1 Windows Phone 7 / 7.5 Mango keyboard

- **Layout (confirmed):** full alphabet layouts only (QWERTY/AZERTY/
  QWERTZ), no T9/phone-keypad letter mode. Three letter rows plus a
  bottom row carrying `&123`, comma, emoticon (smiley) key, wide
  space, period, enter; shift bottom-left of the letter block,
  backspace bottom-right. Comma and period always present in the
  default text layout — a praised WP7 trait. Context layouts swap
  keys: URL fields get `.com`, email gets `@` + `.com`, phone fields
  a dial pad. Keys are squarish, tightly spaced, flat monochromatic
  faces — white-on-black or black-on-white following the system
  dark/light theme — with a letter popup above the key on press.
  Sources: LG-C900B WP7 user guide; Engadget WP7 review; AnandTech
  WP7 review keyboard section; LG E900 manual summary.
- **Suggestion strip (confirmed):** bar above the keyboard; tap a
  suggestion to insert, scroll/slide the bar sideways for more;
  bold candidate is what space will commit (autocorrect-on-space
  default); tap a corrected word to get the original back as first
  candidate; `+word` in the bar adds to the user dictionary.
  Settings per keyboard language: capitalize first letter of
  sentence, suggest text + highlight misspelled, correct misspelled
  words, insert period on double-tap space, insert space after
  selecting a suggestion. Reset suggestions clears learned words.
  Sources: Microsoft "science behind the Windows Phone keyboard"
  (2011); Pocketnow WP7 keyboard demo transcript; Nokia 900 guide.
- **Emoticon key/panel, pre-emoji (confirmed):** dedicated smiley key
  in the bottom row opens **two full pages of text emoticons**
  (smiley/frowny/kissy/silly faces), second page via a "More" arrow.
  These insert character sequences, not color emoji — WP7 predates
  the WP8 emoji panel (§6). Exact inventory/order: **unknown** from
  text sources; do not claim a recovered list. Sources: LG-C900B
  guide; Engadget; InfoWorld WP7 vs iPhone 4.
- **Symbol pages (confirmed):** `&123` page shows 0–9, common
  punctuation and symbols; a right-arrow/"More" key flips to page 2
  (foreign currency, math, more symbols) while the number row stays
  put across both pages. Long-press on symbol keys reveals related
  symbols (e.g. `(` → `< { [`). Period long-press gives punctuation
  variants; press-and-slide from punctuation/shift/symbol keys
  selects in one gesture. Sources: LG-C900B guide; AnandTech;
  Microsoft keyboard tips.
- **Shift/caps (confirmed):** three states — off, shift (one-shot),
  caps lock via tap-and-hold **or** double-tap shift; tap again to
  release. Caps engagement had an extra audible tap in reviews.
  Letter key labels are uppercase glyphs in WP7 screenshots/guides
  (**likely** as a universal rule; the WP style guide separately
  says keyboard *words* are lowercase except the language key).
- **Key popups (confirmed):** pressed key pops its letter above the
  key; long-press a letter opens an accent picker (a/e/i/o/u etc.);
  accents also auto-applied by autocorrect where the word requires
  one. Cursor placement: press-and-hold in text raises an
  accent-colored cursor handle above the finger to drag — no nub,
  no magnifier. Sources: Engadget; AnandTech; LG guides.
- **Accent/themes (confirmed):** system dark/light background plus a
  single accent color chosen in Settings → theme; keyboard follows
  dark/light (black keyboard on dark, white on light) and accent
  shows in cursor handle, pressed states and suggestion emphasis.
  Exact WP7 accent count/hex list: **unknown** here (WP8's twenty
  are §7; do not back-project them onto WP7).
- **Sound (confirmed/likely):** distinctive clicky, typewriter-like
  key sound reported in reviews; system-level sound settings govern
  it. A dedicated keyboard-only sound toggle and any vibration
  option: **unknown** — no source found; assume none in replica
  mode, keep modern toggles labelled as additions.
- **Language/ENG (likely):** multiple keyboard languages selectable
  in Settings → keyboard; language key appears on the keyboard when
  more than one is enabled, tap cycles, hold lists choices (fully
  documented for WP8/8.1 in §8; WP7 guides show the same settings
  shape). Exact WP7 key label (`ENG` vs globe): **unknown**.
- **Copy/paste (confirmed, with a date correction):** tap a word to
  highlight, drag the end arrows to extend, tap the copy icon near
  the selection; paste icon appears in the suggestion bar above the
  keyboard, disappears after one paste, pan the suggestion bar to
  bring it back for repeat pastes; long-press menu copy for
  non-selectable text copies the whole block; formatting/images do
  not survive paste; Latin-alphabet languages only in early docs.
  **Contradiction flagged:** the task brief says "WP7.5 copy/paste"
  and Mango reviews list copy/paste as a 7.5 feature, but copy/paste
  actually shipped earlier in the WP7 "NoDo" update (2011) and was
  refined by Mango; several manuals just say "Windows Phone 7
  supports copy and paste." Implement the behavior, not the date.
  Sources: PhoneArena HTC Radar (7.5) review; LaptopMag Mango
  review; Samsung Focus Flash manual; archived WP7.5 copy/paste
  help text.
- **No shape writing, no nub, no mic key, no one-hand/size options
  in WP7/7.5 (confirmed by absence across guides/reviews):** shape
  writing arrives WP8.1, nub/mic/one-hand/size in W10M (§8).
  Voice was a system/app feature (hold Start/search), not a
  keyboard-strip mic.

### 10.2 WP8 vs WP8.1 vs W10M — differences that matter for modes

| Aspect | WP8 | WP8.1 | W10M |
|---|---|---|---|
| Nub | none (confirmed) | none (confirmed) | yes, fixed anchor, hold-engage, Left/Right setting (§2) |
| Mic in keyboard | none found (likely) | none in strip; voice app-level (likely; §8 unknown) | mic far-left of strip (confirmed) |
| Suggestion strip | words only, bold = pending correction, swipe-left more, `+word` (confirmed) | same + emoji suggestions in strip (confirmed) | mic + words; bold/abort behavior per §5 |
| Shape writing | no (confirmed) | yes, Word Flow, on by default, mixes with tapping (confirmed) | yes + see-word-while-swiping preview (likely) |
| Emoji | color emoji panel arrives (confirmed) | more emoji, emoji predicted in strip (confirmed) | Anniversary reorder, ASCII page, skin tones (§6) |
| Symbol pages | `&123`, page flip arrow, long-press alternates (confirmed) | Shift key flips to symbol page 2 (likely, §9 contradiction 4) | circled-arrow page-2 key; top-row long-press numbers (confirmed §1) |
| ENG/language | tap language key cycles, hold lists (confirmed) | tap ENG; comma key optional setting (confirmed) | swipe spacebar switches; show-language-key toggle shares slot with emoji (confirmed §8) |
| Shift/caps | double-tap or hold = caps (confirmed) | same (confirmed) | double-tap documented; long-press also reported — contradiction §9.3 |
| Key label case | uppercase letters (likely) | uppercase letters (likely) | uppercase letters (confirmed photos) |
| Spacing/key face | flat, tight, squarish, minimal gaps (likely) | same family, minor polish (likely) | flat, uniform 10-unit grid, thin separators (§1) |
| Accent/themes | dark/light + 20 named accents (confirmed §7) | cobalt hex changes; 20/21 with OEM extra (confirmed §7) | dark/light + 48/49 unnamed swatches (confirmed §7) |
| Sound/vibration | key sound system setting; no keyboard vibration toggle found (likely) | same (likely) | sound scope contradicted; vibration modern addition (§7) |
| One-hand/size/move | none (confirmed) | none (confirmed) | one-hand, S/M/L size, hold-space vertical move (confirmed §8) |
| Autocorrect default | on, bold candidate commits on space (confirmed) | on (confirmed) | on; tap bold aborts in later builds (§5) |
| Profanity | blacklisted, corrected away (e.g. fuck→duck), no toggle (confirmed §5) | same (likely) | same (likely) |

Kyle deviations stay labelled modern: suggest-only default,
offensive-words allowed, slur opt-in, number row, clipboard/edit
toolbar, Material You, vibration, CRONCH Mode.

### 10.3 Windows 8 / 8.1 touch keyboard (tablet/PC)

- **Standard layout (confirmed):** full-width QWERTY (or selected
  language layout), **lowercase letter labels** that uppercase with
  shift/caps — the clearest visual tell vs WP's uppercase keys.
  Bottom area: `&123`, Ctrl, smiley/emoticon key, wide space,
  left/right cursor arrows `<` `>`, keyboard-selector key at
  bottom-right. Shift keys both sides of the bottom letter row,
  backspace top-right, enter right side (label/icon varies by
  context). Apostrophe/comma/period/question-mark on the letter
  page. Sources: Microsoft Old New Thing keyboard diagram
  (2014-04-17); MakeUseOf Win8 touch keyboard guide; Surface Pro
  user guide.
- **Ctrl + arrows (confirmed):** a real Ctrl key — Ctrl+C/X/V/Z/Y
  and other shortcuts work from the touch keyboard; `<`/`>` arrows
  move the cursor. This is the Win8 copy/paste story on the
  keyboard itself, alongside touch selection handles + tap
  Copy/Paste context commands in the app. No nub anywhere in
  Windows 8/8.1 (confirmed by layout docs).
- **Split/thumb layout (confirmed):** keys split to left/right
  screen edges for two-thumb holding; center gap carries extra
  keys — sources describe typing text and numbers without flipping
  to `&123` (a center number column is **likely**; exact center
  inventory varies by language/version, **unknown** in detail).
  Resizable by dragging a handle/dots by the left spacebar. Win8.1
  adds portrait support for standard and split. Sources: MakeUseOf;
  Excel 2013 guide excerpt; Win8.1 keyboard guides.
- **Full PC / standard layout option (confirmed, with a naming
  trap):** Settings → PC settings → Typing can add the "standard
  keyboard layout" (hardware-keyboard-like, more keys) as a touch
  keyboard choice; it is **off by default** in Win8. Separately, the
  Ease of Access **On-Screen Keyboard** is a different, older-style
  resizable/dockable keyboard with optional number pad and keys
  like PgUp/PgDn/PrtScn. **Contradiction flagged:** articles that
  say "Windows 8 has no function/Windows keys" mean the default
  touch keyboard; the full layout and the accessibility OSK do
  have them. For our Full PC mode, model the standard-layout
  option, not the accessibility OSK, and label it as such.
- **Handwriting panel (confirmed behavior):** layout-selector
  choice alongside standard/split; write with finger or stylus in a
  panel, print works better than script per guides; continuous
  multi-character input, mixed-language strokes reported, tap a
  recognized character for correction alternatives. Recognition
  engine itself is out of scope — behavior only, roadmap for us.
- **Key popups / child keys (confirmed):** Win8.1 adds autocomplete
  suggestions and "child keys": press-and-hold a key for related
  characters (top-row letters → numbers, symbols → accented/
  currency variants), slide to select. Win8.0 touch keyboard
  lacked built-in autocomplete (the Bing app faked a suggestion
  bar abutting the keyboard — Old New Thing, confirmed and a good
  caution against copying screenshots blindly).
- **Bottom row / number pad (confirmed/likely):** `&123` flips to
  numbers+punctuation page (tab key appears there in some
  contexts); dedicated number pad belongs to the accessibility OSK
  and to numeric input scopes, not the default letter layout
  (**likely**). Language switching via the keyboard-selector key
  (bottom-right), which also switches layout (standard/split/
  handwriting) and can close the keyboard; installed language
  layouts listed there. Exact selector menu order: **unknown**.
- **Emoji:** smiley key opens an emoticon/emoji picker page; tap
  again to return (confirmed). Category structure vs WP panel:
  **unknown** from text sources — reuse our panel, don't claim
  Win8 category fidelity.
- **Toolbar/app-bar circles + ellipsis (confirmed, app context):**
  the circle-icon + `...` pattern is the **Windows Phone
  ApplicationBar**, not a keyboard toolbar: up to four circle icon
  buttons (circle drawn by the system around a glyph), ellipsis at
  the right; tap/drag ellipsis expands upward revealing icon
  labels plus a text menu list (guideline max ~5 items); minimal
  state shows only the ellipsis; compact shows buttons. WinJS on
  WP8.1 documents minimal/compact/open states. In keyboard
  context the honest mapping is: our 8.1-circles toolbar style is
  an original adaptation of app-bar language to copy/paste/edit
  actions — label it inspired-by, not a recovered WP keyboard
  feature. Sources: Microsoft Learn ApplicationBar docs;
  Visual Studio Magazine app-bar walkthrough; Windows Developer
  Blog WinJS on WP8.1.
- **Copy/paste UI summary:** WP7–8.1: selection handles + copy icon,
  paste icon in suggestion bar. Win8/8.1: selection handles +
  context Copy/Paste, plus Ctrl+C/V on the touch keyboard. W10M:
  selection + paste affordances, no clipboard history (our history
  panel is a modern addition).

### 10.4 Typography: Segoe WP vs Segoe UI, open alternative

- **Segoe WP (confirmed):** Windows Phone-specific Segoe variant,
  narrower proportions for small screens, tuned for ClearType in
  portrait/landscape; a further "Segoe WP N" was narrower still.
  **Segoe UI (confirmed):** the Windows desktop/tablet UI font;
  Windows 8's Segoe UI revision moved glyphs (1 2 4 5 7 8 I Q
  notably) closer to Segoe WP. Observable differences are minor
  letterform/numeral details and width — at keyboard sizes, weight,
  case and spacing read louder than the family difference.
- **Case rules (confirmed):** WP letter keys uppercase; Win8/8.1
  touch keys lowercase until shift/caps; Metro UI headings/pivots
  lowercase, large and light; keyboard *words* lowercase except
  the language key (WP style guide). Body/settings copy in our app
  stays properly capitalized per Kyle's order — pivot headers are
  the lowercase exception.
- **Sizes/weights (likely/unknown):** no published keyboard key
  point sizes found. Metro hierarchy uses large light display type
  (pivot titles), semibold for emphasis, regular for body; key
  labels sit in regular/light at a size filling roughly half the
  key height in photos. Treat exact dp as our own tuning, labelled
  as such.
- **Selawik license check (confirmed):** Microsoft's open
  metric-compatible Segoe UI replacement, SIL Open Font License
  1.1, five weights (Light, Semilight, Regular, Semibold, Bold),
  no italics, Latin code pages 1252/1250/1254/1257, Reserved Font
  Name "Selawik". OFL permits bundling/redistribution with
  software including commercial use; conditions: include the
  license + copyright notice, don't sell the font by itself,
  modified versions must not use the reserved name. **Verdict:
  bundleable** for Win8/WP modes with attribution in About/README;
  check glyph coverage for ñ/ß/ç/ù/äöü and ASCII emoticons before
  shipping, fall back to system sans per-glyph. Segoe UI/WP
  themselves: proprietary, never bundle.
  Sources: Microsoft Learn Selawik typography page; Selawik OFL
  text via Microsoft GitHub.

### 10.5 Metro design language — original, applicable pieces

- **Origin (confirmed):** roots in Encarta/MSN and Windows Media
  Center, sharpened in Zune (2006), formally introduced as Metro
  with Windows Phone 7 (2010), then Windows 8. Swiss/transport-
  signage inspiration: typography as navigation, content before
  chrome, flat color, no gradients/bevels/textures, "authentically
  digital."
- **Pivot (confirmed):** lowercase large headers, swipe between
  filtered views, next header peeking at the edge as affordance.
  Our settings pivot already follows this; keep header clip clean
  (content must never peek under the header — Kyle's bug report).
- **Panorama (confirmed):** wider-than-screen canvas, title running
  off-edge. Applicable to settings/About hero only; not keyboard.
- **App bar (confirmed):** §10.3 — circles + ellipsis, minimal/
  compact/open, labels on expand, max four primary actions.
- **Turnstile/tilt (confirmed as documented behavior):** page
  transitions rotate in perspective about a vertical hinge left of
  screen (out ~128–250ms, in ~300–428ms depending on framework,
  exponential ease); list items feather/stagger ~33–50ms; press
  tilt gives position-sensitive 3D lean on tiles/list items.
  Numbers differ by implementation — **contradiction flagged**;
  pick one documented set, label ours as inspired-by. Apply to
  panel switches and settings navigation, respect reduced motion,
  never delay key input.
- **Live tiles (confirmed):** flat accent rectangles, glanceable
  updating content, flip/cycle animations. Applicable: settings
  live-tile preview + home-screen widget showing language/accent/
  status; original artwork only.
- **Accent palette (confirmed §7):** one system accent drives
  tiles, pressed states, links, cursor; dark/light backgrounds.
  WP8 twenty named accents are the documented palette; W10M
  swatches unnamed. Our extra accents/themes stay labelled
  additions.
- **Typography hierarchy (confirmed):** large light lowercase
  titles, regular body, semibold emphasis, generous whitespace,
  left-aligned ragged text, type color (accent/subtle) instead of
  boxes to show state.

### 10.6 Contradictions and unknowns in this addendum

1. Copy/paste debut: NoDo (WP7 update) vs Mango (WP7.5) marketing
   lists — behavior identical for our purposes.
2. Win8 "no function keys" vs standard-layout option vs
   accessibility OSK — three different keyboards, articles conflate
   them.
3. Turnstile timings differ across Toolkit/XAML/WinJS
   implementations.
4. WP7 accent count/hexes, emoticon inventory/order, language-key
   label, keyboard sound toggle: unknown.
5. Win8 split center-column exact inventory and selector menu
   order: unknown.
6. WP8.1 mic-in-strip: no evidence; treated as absent.
7. Exact key label point sizes all platforms: unpublished.

### 10.7 Implementation spec — keyboard modes (builder-ready)

| Feature | WP7 | WP8 | Lumia W10M | Win8 Touch | Win8 Split | Full PC |
|---|---|---|---|---|---|---|
| Nub | none | none | fixed anchor, hold-engage, L/R setting | none | none | none |
| Cursor fallback | text hold-drag handle (app side); spacebar drag ours | same | nub + spacebar drag + edit panel | `<` `>` arrows + Ctrl | arrows in center (likely) | arrows + Home/End/PgUp/PgDn |
| Font approach | Selawik light/regular, narrow feel via letter-spacing | Selawik | Selawik or system sans light | Selawik regular | Selawik regular | Selawik regular |
| Key label case | uppercase | uppercase | uppercase | lowercase, shift uppercases | lowercase | lowercase/standard labels |
| Strip | words only, bold=commit, swipe more, `+word`, paste icon when clipboard set | words + paste icon | mic + words | autocomplete row (8.1); none in 8.0 replica | same | none/minimal |
| Toolbar | none (emoticon key in bottom row) | none | modern icons or 8.1 circles (our adaptation) | Ctrl + arrows in layout | Ctrl/arrows center | full modifier row |
| Bottom row | `&123` , ☺ space . enter | `&123` ENG/comma ☺ space . enter | `&123` ENG/☺ , space . enter | `&123` Ctrl ☺ space `<` `>` selector | split spacebars, center symbols | Ctrl/Alt/CRONCH-key space arrows |
| Symbol behavior | `&123` page + More arrow page 2, numbers stay; long-press alternates | `&123` + flip; period alternates | `&123`, circled-arrow page 2, top-row long-press numbers | `&123` page; child-key long-press | center numbers + `&123` | dedicated number row + symbols |
| Emoji/emoticon | 2 pages text emoticons, More arrow | color emoji panel | Anniversary panel + ASCII page | smiley picker page | smiley key | smiley key optional |
| Shape writing | no | no | yes | no (Win8.1: no shape writing found) | no | no |
| One-hand/size | no | no | yes S/M/L, move | dock/undock (tablet) | thumb split, resize handle | dock/undock |
| Themes | dark/light + accent | dark/light + 20 accents | dark/light + swatches + our additions | dark/light keyboard faces (likely) | same | same |
| Sound | clicky key sound, system-governed | same | same; vibration ours | system-governed (likely) | same | same |

Builder notes: modes share dictionary/suggestion/swipe engines
where the table allows (swipe only where marked, or as labelled
modern option in other modes); nub code paths must be fully inert
in no-nub modes; Selawik bundling requires OFL license file +
attribution and per-glyph fallback; every "likely/unknown" cell
above is a design decision to label in README, not a fidelity
claim.

### 10.8 Addendum sources

- Microsoft Research, Word Flow shape writing WP8.1:
  https://www.microsoft.com/en-us/research/blog/microsoft-brings-worlds-fastest-texting-windows-phone-8-1/
- Windows blog, Word Flow deep dive:
  https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/
- AnandTech WP8.1 review (keyboard/emoji suggestions):
  https://anandtech.lostweb.net/show/7940/3/
- MSPoweruser W10M keyboard roundup (nub/mic/undock/language flick):
  https://mspoweruser.com/windows-10-mobile-keyboard-feature-roundup/
- Phone Scoop W10M review (nub position/arrows):
  https://www.phonescoop.com/articles/article.php?a=16948&p=all
- Pocket-lint W10M review (size/one-hand/nub):
  https://www.pocket-lint.com/review/136495-windows-10-mobile-review-a-new-hope
- Lumia WP8.1 user guide (layout/suggestions/comma setting):
  https://images-na.ssl-images-amazon.com/images/I/B17greiznCS.pdf
- HTC WP8 manual (caps/suggestions/language key):
  https://deploy.manualzilla.com/doc/5850262/windows%C2%AE-phone-8s-by-htc%C2%AE-user-manual
- LG-C900B WP7 user guide (layout/emoticons/symbols/caps):
  https://ia903100.us.archive.org/20/items/manualzilla-id-7274680/7274680_djvu.txt
- Engadget WP7 review (key faces/popup/sound):
  https://www.engadget.com/2010-10-20-windows-phone-7-review.html
- Microsoft, science behind the WP keyboard (settings/tips):
  https://blogs.windows.com/windowsexperience/2011/04/28/the-science-behind-the-windows-phone-keyboard/
- PhoneArena HTC Radar review (7.5 copy/paste):
  https://www.phonearena.com/reviews/HTC-Radar-Review_id2849
- LaptopMag WP7.5 Mango review (copy/paste/cursor):
  https://www.laptopmag.com/reviews/software/windows-phone-75-mango
- MakeUseOf Windows 8 touch keyboard (Ctrl/arrows/split/standard
  layout option):
  https://www.makeuseof.com/tag/how-to-best-use-or-disable-the-windows-8-touch-keyboard/
- Microsoft Old New Thing (Win8 layout diagram, fake Bing
  suggestions): https://devblogs.microsoft.com/oldnewthing/20140417-00/?p=1213/
- Computerworld Win8 keyboard (full layout toggle, accessibility
  OSK distinction):
  https://www.computerworld.com/article/1379684/windows-8-s-touchscreen-keyboard-is-terrible-here-s-a-better-built-in-option.html
- Microsoft Learn ApplicationBar (ellipsis/menu behavior):
  https://learn.microsoft.com/en-us/previous-versions/windows/apps/ff403190(v=vs.105)
- Windows Developer Blog, WinJS app bar on WP8.1:
  https://blogs.windows.com/windowsdeveloper/2014/04/18/winjs-on-windows-phone-8-1/
- Microsoft Learn Selawik (OFL, weights, code pages):
  https://learn.microsoft.com/ca-es/typography/font-list/selawik
- Segoe family overview (Segoe WP/WP N, Selawik):
  https://en.wikipedia.org/wiki/Segoe
- Metro design language overview:
  https://en.wikipedia.org/wiki/Metro_UI

---

## 11. Project Lumia Archaeology: five-generation QA addendum

**Scope:** comparison of the English QWERTY family using public manuals and observable screenshots. Firmware packages were inventoried separately; no installed keyboard from those packages has been run or measured. No Microsoft binaries, fonts, sounds, screenshots or other assets are bundled in this application. Original CRONCH code remains independent. WP7.8 and WP8.0 references are generation-level, not exact proof of the selected stock build. The W10M target is the 1511-era Lumia 950, not a verified 1709 layout.

### Key map (plain text, 10-unit portrait grid)

Common rows: `q w e r t y u i o p` (ten units); `a s d f g h j k l` (nine units, half-unit margins); `Shift z x c v b n m Backspace` (1.5-unit function keys, 1-unit letters). Shift follows caps/once state; icons are original Canvas drawings. No dedicated number row in historical profile; digits remain on symbols and existing long-press. Portrait dimensions are approximate proposals, not extracted firmware values. WP8.1 landscape visual reference has ~53px key pitch, ~49px faces, ~4px horizontal gap, ~52px row pitch in the published 650px image; therefore the experimental flat layout uses a proportional gap, not a universal pixel count.

| Profile | Bottom row, multi-language normal field | Behavior | Visual tone |
|---|---|---|---|
| Lumia 900 WP7.8 | `&123 smiley space ENG . Enter` | Tap, Quick Correct, text caret drag; no shape writing | Square dark faces, regular lowercase text, literal space label |
| Lumia 520 WP8.0 | `&123 ENG smiley space . Enter` | Tap, Word Flow prediction; no shape writing | Flat neutral dark / white light, wide strip |
| Lumia 930 WP8.1 | `&123 ENG smiley space [,] . Enter` | Shape writing + trace + contextual emoji; optional comma for multiple keyboards | Same flat grid; observed strip contains words, not app-bar controls |
| Lumia 640 WP8.1 U2 | same as WP8.1 | Comparable touch keyboard; U2 manual repeats layout and behavior | No invented U2-specific skin |
| Lumia 950 Windows 10 Mobile | `&123 ENG , space . Enter` (smiley replaces ENG for single-language) | Shape writing, cursor nub, horizontal language swipe | Flat differentiated function keys, accent nub, more compact gaps |

When one language is installed, early profiles remove ENG while keeping emoji and widening space; on W10M with multiple languages the existing language-slot model and CRONCH toolbar maintain emoji access. The older symbol layer uses a shift-like secondary-page label; exact secondary symbol order remains unknown, so keep our independently built full symbol inventory and return key. Comma is always reachable on symbols or period hold; W10M places it before space. WP7.8 guide describes language after space; a 2012 handset photo (7.5, not exact 7.8) corroborates flat black design, but demonstrates an app-specific bottom row, not proof of the normal-field variant. WP8.1 Update 2 manual uses the same diagram and swipe instructions as 8.1 Update; no claim of exact pixel parity. Number, URL/email and per-language layouts retain existing independent Android mappings, including `.com` alternatives.

### Independent QA implementation

In QA1 this was an experimental toggle. Starting with 1.1.15, select a phone mode and Flat style; the profiles are automatic. Modern and desktop styles retain their original behavior. Affected phone modes use four rows, normalized inter-key gaps, the unchanged original CRONCH toolbar (including 8.1 circles and existing tools), original dark/light neutral palettes for early modes, literal old space label, distinct bottom row, historical tap/glide availability, W10M language swipe if multiple languages, and a conservative prediction-aware gap-only tie break in WP8+. Direct hits and swipe-path points are not reassigned; this is not a reconstruction of Microsoft's dynamic hit-target algorithm. A small original, English-only context seed offers manual next-word candidates in WP8+; it runs locally and does not store additional typing history. Existing multilingual dictionaries and CRONCH prediction retain priority. No automatic word replacement policy is changed: the current manual/auto choices remain under the user's control. CRONCH emoji, slang/tech, dictionaries, custom themes, Whisper, clipboard, number-pad `abc`, and user sound/haptics controls are preserved. Existing Metro animations remain in normal modes; the experimental mode avoids unmeasured page-slide and press-scale effects. New selectable **Metro click** is original synthesized short PCM, not an extracted or reconstructed Windows sound. Theme choice is preserved (choose Dark/Light for neutral historic palette; other themes remain original). Legacy and Modern share the same changes and no API-specific dependency was added.

**Still not established:** Exact firmware build geometry, hit target algorithm, font metrics, precise emoji/secondary symbol order, key-repeat timing, original click waveform, accessibility/multilingual variants, animation duration. No speculative code claims these are faithful measurements. Existing cursor/edit tools and physical field handling are preserved as modern extensions. Test with all five profiles in light/dark, one/multiple locales, numeric/email/password, landscape, one-handed widths, swipe spacing and CRONCH/Whisper/clipboard paths; compare real device captures before merging.

Primary references (manufacturer-authored guides and screenshots, mirrored where needed):
- Nokia Lumia 900 2013 user guide, [Windows Phone keyboard section](https://nokia-lumia-900.helpdoc.net/en-us/basics/write-text/use-the-on-screen-keyboard/); period [Lumia 900 review photo](https://www.ubergizmo.com/2012/04/nokia-lumia-900-review/) is 2012 WP7.5 era, corroboration only.
- Nokia Lumia 520 user guide issue 1.0 (2013), [p. 32–35](https://one.nz/MEDIA_ProductCatalog/m11310805_Nokia-lumia520-userguide.pdf#page=32), visually checked p.32; [Microsoft WP8 Word Flow design article](https://blogs.windows.com/windowsexperience/2012/12/06/the-secrets-of-the-windows-phone-8-keyboard/).
- [Microsoft May 2014 Word Flow screenshot](https://blogs.windows.com/devices/2014/05/09/worlds-fastest-texting-word-flow/) and [October 2014 typing tips](https://blogs.windows.com/devices/2014/10/01/swipe-send-best-word-flow-tips-lumia/), [8.1 Update guide p.43–47](https://files.customersaas.com/files/Nokia_Lumia_930_User_manual.pdf#page=43).
- [Lumia 640 Windows Phone 8.1 Update 2 guide p.43–47](https://www.spark.co.nz/content/dam/kb/public/images/ibase/mobile_devices/MicrosoftLumia640/Microsoft%20Lumia%20640%20-%20User%20Manual.pdf#page=43), visually compared p.43 with 8.1.
- [Lumia 950 Windows 10 Mobile guide p.47–51](https://files.customersaas.com/files/Microsoft_Lumia_950_User_manual.pdf#page=47), visually checked p.47. Device build originally inventoried as 10586/1511 catalog family; embedded OSVersion field differs, actual installed version is unverified.


### 1.1.15 promotion
Flat phone profiles are automatic; the Archaeology toggle has been removed. CRONCH toolbars, themes, voice, clipboard and existing correction settings stay intact. In addition to the small contextual English seed, WP8+ can learn bounded, dictionary-known word transitions in the current input field when the existing Learn words preference is enabled; the new ranker uses only memory and clears on field or language change, input finish, or no-personalized-learning fields. This is an independent heuristic, not Microsoft Word Flow source or weights.

Nub reference: the [Windows Central original photo of the W10 preview keyboard](https://www.windowscentral.com/keyboard-windows-10-phone-has-virtual-precision-pointing-stick) visibly places a small accent dot between z/x at their lower boundary, within a key-tone inner face and gutter-tone outer ring (light theme). The 1.1.15 Canvas draws this as proportional circles (~16% pitch accent diameter, ~41% inner and ~64% outer), keeps the anchor fixed at the actual third-row boundary, and retains press-direction feedback and user size/opacity settings. These are perspective-photo estimates, not pixel-exact stock metrics; ring color now follows the chosen theme. No image is bundled.
