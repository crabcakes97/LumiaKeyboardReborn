# Unicode emoji catalog, private 1.1.23

The offline picker is generated from the Unicode Consortium's stable Emoji 18.0 test data and CLDR 49 English annotations (verified December 27, 2026). Official release listing: https://unicode.org/releases/ — UTS #51 v18.0 (2026-08-28), Unicode Standard 18.0.0 (2026-09-16), CLDR 49 (2026-10-22). Official technical report: https://www.unicode.org/reports/tr51/.

## Pinned inputs and license

- https://www.unicode.org/Public/18.0.0/emoji/emoji-test.txt — SHA-256 `8f3735cda1f92a779d78af67cf86066bb1f07143dc22f2ac29394d9bc57ab21a`, header Version 18.0, date 2026-04-30.
- https://raw.githubusercontent.com/unicode-org/cldr/release-49/common/annotations/en.xml — SHA-256 `14d0e9bb5003c085250df4ac7bd7ba1e26d92e74174d7a3a2f42dc16e07fb155`.
- https://raw.githubusercontent.com/unicode-org/cldr/release-49/common/annotationsDerived/en.xml — SHA-256 `a4a6c1a4c341d94179cb116623c5f44c47400a5bc55da483423ef7430ecf622e`.
- https://www.unicode.org/license.txt — Unicode License V3; full notice in [UNICODE-CLDR-LICENSE.txt](UNICODE-CLDR-LICENSE.txt), matching the CLDR input copyright © 1991–2026 Unicode, Inc. No OEM artwork, emoji font, proprietary sticker or Microsoft assets included. Unicode characters are rendered by Android’s installed font fallback.

Generation command (from repository root): `python3 tools/build-emoji-annotations.py emoji-test.txt en.xml en-derived.xml`. Generator verifies pinned SHA-256, excludes minimally-qualified/unqualified duplicates and includes all 3,963 fully-qualified entries + 9 RGI components (standalone skin/hair), for **3,972 unique RGI sequences**. All 3,972 have CLDR 49 English names and keyword annotations; normalized names are unique. `EmojiCatalogTest.kt` tests exact equality against the official input if passed its local path. No source downloads happen in the app.

The original eight tabs and Favorites are retained: Smileys 172, Animals/Nature 161, People 2,439, Celebrations/Objects 353, Food/Plants 132, Transportation/Places 221, Symbols/Flags 494, plus original ASCII faces. People begins with 👀 and 👁️. Other base glyphs are presented before skin-tone variants; relative official order is preserved inside each subgroup. Existing CRONCH suggestion rules remain unchanged. Additional typed aliases: eyes/eyeballs → 👀; eye/eyeball → 👁️.

## UI diagnosis and verification boundary

The earlier source already contained 👀 and 👁️ in People, many rows down. It used a shared mutable text paint to call `hasGlyph`, while headers/other styles could change its typeface, and regenerated every category filter after updating Favorites. The previous right-edge 20dp scrollbar gesture also overlapped the last column. These are concrete source issues, but the specific device report is not reproduced. The new picker shares one `Typeface.DEFAULT` paint for emoji glyph probing and drawing; API≥23 filters using `Paint.hasGlyph`, with a conservative single-base VS16 fallback only, no broken ZWJ/flag/tone splitting. On API<23 where `hasGlyph` is absent, a conservative 1,012 early single-base sequence fallback avoids advertising complex modern glyphs. Device support varies even for early Unicode. Favorites preserves ASCII faces; immutable category glyph filtering remains cached across Favorites edits, scroll model cached, and only visible grid rows are drawn. The scrollbar owns its own 16dp gutter (bounded to at most 25% of available width) and drawing/tapping use matching cell width, so all columns remain reachable.

The catalog covers standardized Unicode RGI Emoji 18.0, not OEM-only stickers, private-use symbols or device-specific proprietary extensions. It cannot guarantee an older device font can draw every standardized glyph. Host source/geometry tests are not an Android-device glyph or touch test.
