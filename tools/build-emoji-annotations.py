#!/usr/bin/env python3
"""Regenerate the offline RGI Emoji 18.0 catalog and CLDR 49 English names.

Usage: python3 tools/build-emoji-annotations.py emoji-test.txt en.xml en-derived.xml
Only official version-pinned inputs listed in docs/EMOJI-CATALOG-PROVENANCE.md.
Preserves the project's existing ASCII/kaomoji section and category API.
"""
import argparse
from collections import Counter, defaultdict
import hashlib
from pathlib import Path
import re
import xml.etree.ElementTree as ET

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('emoji_test', type=Path)
p.add_argument('annotations', type=Path, nargs=2)
p.add_argument('--output', type=Path, default=Path('src/com/cronch/wpkeyboard/EmojiData.kt'))
a = p.parse_args()
expected = {
    'emoji-test.txt': '8f3735cda1f92a779d78af67cf86066bb1f07143dc22f2ac29394d9bc57ab21a',
    'en.xml': '14d0e9bb5003c085250df4ac7bd7ba1e26d92e74174d7a3a2f42dc16e07fb155',
    'en-derived.xml': 'a4a6c1a4c341d94179cb116623c5f44c47400a5bc55da483423ef7430ecf622e',
}
for path, sha in zip([a.emoji_test, *a.annotations], expected.values()):
    actual = hashlib.sha256(path.read_bytes()).hexdigest()
    if actual != sha:
        raise SystemExit(f'Unexpected pinned input {path.name}: {actual}')

def normalize(s):
    return s.replace('\ufe0f', '')

def clean(name):
    name = name.lower().replace('#', ' number sign ').replace('*', ' asterisk ')
    return ' '.join(re.findall(r'[^\W_]+', name, flags=re.UNICODE))

annotations = {}
for path in a.annotations:
    for e in ET.parse(path).iter('annotation'):
        if not e.text or not e.get('cp'):
            continue
        row = annotations.setdefault(normalize(e.get('cp')), {'name': '', 'keywords': set()})
        if e.get('type') == 'tts':
            row['name'] = e.text
        else:
            row['keywords'].update(e.text.split(' | '))

# Map official groups into existing Anniversary-inspired tabs. Components
# are RGI per emoji-test.txt and belong with body/skin/hair entries.
group_to_tab = {
    'Smileys & Emotion': 'smileys', 'Animals & Nature': 'animals',
    'People & Body': 'people', 'Component': 'people',
    'Activities': 'celebrations', 'Objects': 'celebrations',
    'Food & Drink': 'food', 'Travel & Places': 'travel',
    'Symbols': 'symbols', 'Flags': 'symbols',
}
order = ['smileys', 'animals', 'people', 'celebrations', 'food', 'travel', 'symbols']
catalog = defaultdict(list)
legacy = []
counts = Counter()
records = []
group = None
all_glyphs = set()
for line in a.emoji_test.read_text().splitlines():
    if line.startswith('# group: '):
        group = line[len('# group: '):]
    match = re.match(r'([0-9A-F ]+)\s*;\s*(fully-qualified|component)\s*#\s*(\S+)\s+E([\d.]+)\s+(.+)', line)
    if not match:
        continue
    points = [int(x, 16) for x in match.group(1).split()]
    glyph = ''.join(chr(x) for x in points)
    assert glyph == match.group(3) and glyph not in all_glyphs
    all_glyphs.add(glyph)
    assert group in group_to_tab
    catalog[group_to_tab[group]].append(glyph)
    counts[match.group(2)] += 1
    # No reliable hasGlyph on pre-23 Android. Conservative, early Unicode
    # single-base pictographs only (or explicit emoji variation selector).
    if float(match.group(4)) <= 1.0 and (len(points) == 1 or len(points) == 2 and points[-1] == 0xFE0F):
        legacy.append(glyph)
    row = annotations.get(normalize(glyph))
    if row is None or not row['name']:
        raise SystemExit(f'Missing CLDR name for {glyph!r}')
    name = clean(row['name'])
    keys = sorted({clean(k) for k in row['keywords'] if clean(k)} - {name})
    records.append('\t'.join([glyph, name, *keys]))
assert counts == {'fully-qualified': 3963, 'component': 9}, counts
assert len({row.split('\t')[1] for row in records}) == len(records), 'Duplicate normalized CLDR names'
# The two reported missing eyeball glyphs get immediately reachable cells,
# without duplication or a new category. Keep common body glyphs before the
# very large skin-tone variant inventory; preserve relative CLDR group order.
people = catalog['people']
assert '👀' in people and '👁️' in people
is_tone = lambda glyph: any(0x1F3FB <= ord(c) <= 0x1F3FF for c in glyph)
others = [g for g in people if g not in ('👀', '👁️')]
catalog['people'] = ['👀', '👁️'] + [g for g in others if not is_tone(g)] + [g for g in others if is_tone(g)]

def chunks(seq, sep=' '):
    """Limit each JVM string constant (supplementary chars use modified UTF-8)."""
    acc = []
    size = 0
    for value in seq:
        n = len(value.encode('utf-8')) + len(sep)
        if acc and size + n > 10000:
            yield sep.join(acc)
            acc, size = [], 0
        acc.append(value)
        size += n
    if acc:
        yield sep.join(acc)

# Keep ASCII and category definitions from the original source; generated data
# is replaced in place so re-running this script is deterministic.
s = a.output.read_text()
start = s.index('    // Classic ASCII faces')
end = s.index('\n// BEGIN GENERATED CLDR ANNOTATIONS')
body = s[start:end]
header = '''package com.cronch.wpkeyboard

/**
 * Offline Unicode 18.0 RGI emoji catalog, generated from the official
 * fully-qualified entries plus RGI components, with CLDR 49 English names.
 * Unicode License V3 and exact input hashes in docs/EMOJI-CATALOG-PROVENANCE.md.
 * Device font support can differ; no OEM artwork or stickers are bundled.
 */
object EmojiData {
    data class Category(val id: String, val label: String, val emojis: List<String>)
    const val unicodeVersion = "18.0"
    const val rgiCount = 3972
    private fun glyphs(vararg chunks: String): List<String> =
        chunks.flatMap { it.trim().split(' ') }.filter { it.isNotEmpty() }

'''
for var in order:
    header += f'    private val {var} by lazy {{ glyphs(\n'
    for c in chunks(catalog[var]):
        header += '        """' + c + '""",\n'
    header += '    ) }\n\n'
header += '    private val legacyFallback by lazy { glyphs(\n'
for c in chunks(legacy):
    header += '        """' + c + '""",\n'
header += '    ).toSet() }\n\n'
# old declaration uses activities + objects and symbols + flags; regenerate exact categories
body = body.replace('(activities + objects).distinct()', 'celebrations').replace('(symbols + flags).distinct()', 'symbols')
body = body.replace('val categories: List<Category> = listOf(', 'val categories: List<Category> by lazy { listOf(')
body = body.replace('Category("ascii", "ASCII emoticons", asciiFaces)\n    )\n', 'Category("ascii", "ASCII emoticons", asciiFaces)\n    ) }\n')
body = body.replace('val sectionIds: List<String> = listOf("favorites") + categories.map { it.id }', 'val sectionIds: List<String> by lazy { listOf("favorites") + categories.map { it.id } }')
assert 'activities + objects' not in body and 'symbols + flags' not in body
# Keep this insertion idempotent so generator also accepts its previous output.
if '    private val asciiSet' in body:
    body = body[:body.index('    private val asciiSet')] + '}\n'
body = body.rstrip()[:-1] + '''    private val asciiSet by lazy { asciiFaces.toSet() }
    fun isAsciiFace(glyph: String): Boolean = glyph in asciiSet

    /** `hasGlyph` must be the same Paint/typeface used to draw the emoji.
     * A single base with VS16 can still be displayed by a text fallback
     * when the font has the base but doesn't advertise the variation glyph.
     * Never strip selectors from complex ZWJ/flag/keycap/tone sequences. */
    fun canShow(glyph: String, sdk: Int, hasGlyph: (String) -> Boolean): Boolean {
        if (isAsciiFace(glyph)) return true
        if (sdk < 23) return glyph in legacyFallback
        if (hasGlyph(glyph)) return true
        return glyph.endsWith("\\uFE0F") && glyph.codePointCount(0, glyph.length) == 2 &&
            hasGlyph(glyph.dropLast(1))
    }
}

/** Shared drawing/hit-test geometry: scrollbar owns an exclusive gutter,
 * not the rightmost cells. The last column must be tappable at narrow sizes. */
object EmojiGridGeometry {
    fun cellAreaWidth(totalWidth: Float, requestedGutter: Float): Float =
        (totalWidth - requestedGutter.coerceIn(0f, maxOf(0f, totalWidth / 4f))).coerceAtLeast(0f)
    fun columnAt(x: Float, totalWidth: Float, requestedGutter: Float, cols: Int): Int? {
        if (cols <= 0) return null
        val cells = cellAreaWidth(totalWidth, requestedGutter)
        if (cells <= 0f || x < 0f || x >= cells) return null
        return (x / (cells / cols)).toInt().coerceIn(0, cols - 1)
    }
}
'''
# Retain original stable API. Add explicit aliases for the two user-reported
# glyphs without disturbing CRONCH or other handwritten preference rules.
result = header + body + '\n// BEGIN GENERATED CLDR ANNOTATIONS\n// Unicode CLDR release-49, Unicode License V3 in docs/UNICODE-CLDR-LICENSE.txt.\nobject EmojiAnnotations {\n    private val rows = listOf(\n'
for c in chunks(sorted(records), '\n'):
    result += '        """\n' + c + '\n        """,\n'
result += '''    )
    private val records by lazy {
        rows.flatMap { it.trim().lineSequence().map { row -> row.trim().split('\\t') }.toList() }
    }
    val namesByGlyph: Map<String, String> by lazy {
        records.associate { it[0] to it[1] }
    }
    val aliases: Map<String, String> by lazy {
        val result = LinkedHashMap<String, String>()
        val keywordCandidates = HashMap<String, MutableSet<String>>()
        for (row in records) {
            val glyph = row[0]; val name = row[1]
            result.putIfAbsent(name, glyph)
            result.putIfAbsent(name.replace(" ", ""), glyph)
            result["emoji " + name] = glyph
            for (word in row.drop(2)) keywordCandidates.getOrPut(word) { mutableSetOf() }.add(glyph)
        }
        for ((key, candidates) in keywordCandidates)
            if (candidates.size == 1) result.putIfAbsent(key, candidates.first())
        result["eyes"] = "👀"
        result["eyeballs"] = "👀"
        result["eye"] = "👁️"
        result["eyeball"] = "👁️"
        result
    }
}
'''
a.output.write_text(result)
print(f'RGI catalog: {len(all_glyphs)} unique sequences; {counts}; CLDR names: {len(records)}; conservative pre-23 fallback {len(legacy)}.')
print({tab: len(catalog[tab]) for tab in order})
