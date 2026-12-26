#!/usr/bin/env python3
"""Extend assets/words.txt from 1,000,000 to exactly 2,000,000.

Honest tiers only, no padding or generated junk:
  1. GeoNames cities15000 alternate names, single token
     (CC BY 4.0, geonames.org) - proper nouns / place names.
  2. FrequencyWords en_full attested count >= 2 (MIT).
  3. Morphology inflections of known bases, kept only when the
     form is attested in FrequencyWords (count >= 1).
  4. FrequencyWords attested count == 1, filtered wordlike
     (letters, vowel/y, length 3-24, no tripled letter),
     shortest first.
Dedupe case-insensitive, canonical case from first tier kept.
First 1,000,000 lines are preserved byte-for-byte, so the
frequency tier and Legacy head are unchanged.
"""
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent
TARGET = 2_000_000

words_path = ROOT / "assets/words.txt"
lines = words_path.read_text(encoding="utf-8").splitlines()
assert len(lines) == 1_000_000, len(lines)
seen = {w.lower() for w in lines}
out = list(lines)
counts = {}


def add(tier, word):
    if len(out) >= TARGET:
        return False
    w = word.strip()
    if not w or len(w) > 28:
        return True
    key = w.lower()
    if key in seen:
        return True
    seen.add(key)
    out.append(w)
    counts[tier] = counts.get(tier, 0) + 1
    return len(out) < TARGET


# Tier 1: GeoNames alternate names (proper nouns), population order
# is the file order of cities15000 (roughly by population desc in
# the source dump used for the 1M build).
cities = ROOT / "build/dict-src/cities15000.txt"
for line in cities.read_text(encoding="utf-8", errors="ignore").splitlines():
    f = line.split("\t")
    if len(f) <= 3:
        continue
    for name in f[3].split(","):
        w = name.strip()
        if (w and " " not in w and len(w) >= 2
                and all(c.isalpha() or c in "'-" for c in w)
                and w[-1] not in "'-"):
            if not add("geonames-alternates", w):
                break

# FrequencyWords attested forms.
alpha = re.compile(r"^[a-z][a-z'’\-]*[a-z]$|^[a-z]$")


def wordlike(w):
    return (bool(alpha.match(w)) and len(w) <= 28
            and any(c in "aeiouy" for c in w))


freq = {}
for line in (ROOT / "build/dict-src/en_full.txt").read_text(
        errors="ignore").splitlines():
    p = line.split()
    if len(p) == 2 and p[1].isdigit():
        freq[p[0].lower()] = int(p[1])

# Tier 2: attested count >= 2, most frequent first.
for w, c in sorted(freq.items(), key=lambda kv: -kv[1]):
    if c < 2:
        break
    if wordlike(w):
        if not add("frequencywords-count>=2", w):
            break

# Tier 3: morphology of known bases, attested forms only.
def inflections(base):
    forms = set()
    if len(base) < 3 or not base.isalpha() or not base.islower():
        return forms
    forms.add(base + "s")
    forms.add(base + "es")
    if base.endswith("y") and base[-2] not in "aeiou":
        forms.add(base[:-1] + "ies")
        forms.add(base[:-1] + "ied")
        forms.add(base[:-1] + "ily")
    if base.endswith("e"):
        forms.add(base[:-1] + "ing")
        forms.add(base + "d")
        forms.add(base[:-1] + "able")
    forms.add(base + "ing")
    forms.add(base + "ed")
    forms.add(base + "er")
    forms.add(base + "ers")
    forms.add(base + "est")
    forms.add(base + "ly")
    forms.add(base + "ness")
    forms.add(base + "ment")
    forms.add(base + "ments")
    forms.add(base + "ity")
    forms.add(base + "ities")
    forms.add(base + "tion")
    forms.add(base + "tions")
    forms.add(base + "able")
    forms.add(base + "ably")
    forms.add(base + "ful")
    forms.add(base + "fully")
    forms.add(base + "less")
    forms.add(base + "lessly")
    forms.add(base + "ish")
    forms.add(base + "ism")
    forms.add(base + "ist")
    forms.add(base + "ists")
    forms.add(base + "ize")
    forms.add(base + "ized")
    forms.add(base + "izing")
    forms.add(base + "ise")
    forms.add(base + "ised")
    forms.add(base + "isation")
    forms.add(base + "ization")
    if (len(base) >= 3 and base[-1] not in "aeiouwxy"
            and base[-2] in "aeiou" and base[-3] not in "aeiou"):
        forms.add(base + base[-1] + "ing")
        forms.add(base + base[-1] + "ed")
        forms.add(base + base[-1] + "er")
        forms.add(base + base[-1] + "est")
    return forms


bases = [w for w in list(seen) if w.isalpha() and w.islower()]
for base in bases:
    if len(out) >= TARGET:
        break
    for form in sorted(inflections(base)):
        if form in freq and wordlike(form):
            if not add("morphology-attested", form):
                break

# Tier 4: attested count == 1, filtered, shortest first.
singles = [w for w, c in freq.items()
           if c == 1 and 3 <= len(w) <= 24 and wordlike(w)
           and not re.search(r"(.)\1\1", w)]
for w in sorted(singles, key=lambda w: (len(w), w)):
    if not add("frequencywords-count1-filtered", w):
        break

assert len(out) == TARGET, (len(out), counts)
words_path.write_text("\n".join(out) + "\n", encoding="utf-8")
print("total", len(out), "bytes", words_path.stat().st_size)
for tier, n in counts.items():
    print(tier, n)
