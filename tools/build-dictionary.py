#!/usr/bin/env python3
"""Build Lumia Keyboard Reborn dictionaries from permissive sources.

Inputs (downloaded separately into build/dict-src/, not shipped):
  en_full.txt          FrequencyWords (MIT) word+count corpus
  aosp_{en,es,fr,de,pt,it}.txt
                       AOSP LatinIME combined wordlists (Apache 2.0),
                       decoded from dictionaries/*.combined.gz
  wamerican-huge/ wbritish-huge/ wcanadian-huge/ wamerican-insane/
                       SCOWL 2020.12.07 via Debian packages
                       (SCOWL permissive license, Kevin Atkinson)
  cities15000.txt, countryInfo.txt
                       GeoNames (CC BY 4.0, attribution in README)
No Urban Dictionary or Webster/Merriam-Webster content is used:
definitions and headword lists from those are copyrighted/terms-
restricted. Slang headwords are curated in Logic.kt from general
knowledge, terms only, no copied definitions.

English output: existing 200k frequency order kept first, then
AOSP, SCOWL huge (US/GB/CA), GeoNames places, validated
morphology, SCOWL insane, FrequencyWords attested (count>=3),
deduped case-insensitively, capped at exactly 1,000,000.
Language packs: AOSP by frequency + existing FrequencyWords pack,
deduped, capped 50,000 each.
"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "build" / "dict-src"
ASSETS = ROOT / "assets"
TARGET = 1_000_000
WORD = re.compile(r"^[A-Za-zÀ-ÖØ-öø-ÿ][A-Za-zÀ-ÖØ-öø-ÿ'’\-]{0,27}$")

def ok(w):
    return bool(WORD.match(w)) and not w.endswith(("'", "-", "’"))

def parse_aosp(path):
    out = []
    for line in path.read_text(encoding="utf-8", errors="ignore").splitlines():
        line = line.strip()
        if not line.startswith("word="):
            continue
        parts = line.split(",")
        w = parts[0][5:]
        f = 0
        for p in parts[1:]:
            if p.startswith("f=") and p[2:].isdigit():
                f = int(p[2:])
        if ok(w):
            out.append((w, f))
    out.sort(key=lambda t: -t[1])
    return out

def main():
    existing = (ASSETS / "words.txt").read_text(encoding="utf-8").splitlines()
    assert len(existing) == 200_000, len(existing)
    en_full = {}
    for line in (SRC / "en_full.txt").read_text(encoding="utf-8", errors="ignore").splitlines():
        p = line.split()
        if len(p) == 2 and p[1].isdigit():
            en_full[p[0].lower()] = int(p[1])

    seen = set()
    out = []
    counts = {}
    def add(words, tier):
        n = 0
        for w in words:
            if len(out) >= TARGET:
                break
            w = w.strip()
            if not ok(w):
                continue
            k = w.lower()
            if k in seen:
                continue
            seen.add(k); out.append(w); n += 1
        counts[tier] = counts.get(tier, 0) + n
        print(f"{tier}: +{n} total={len(out)}")

    add(existing, "existing-frequency-200k")
    aosp_en = parse_aosp(SRC / "aosp_en.txt")
    add([w for w, _ in aosp_en], "aosp-latinime-en")
    for pkg, name in [("wamerican-huge", "american-english-huge"),
                      ("wbritish-huge", "british-english-huge"),
                      ("wcanadian-huge", "canadian-english-huge")]:
        words = (SRC / pkg / "usr/share/dict" / name).read_text(
            encoding="utf-8", errors="ignore").splitlines()
        # Quality order inside SCOWL tier: corpus-attested first.
        words.sort(key=lambda w: -en_full.get(w.lower(), 0))
        add(words, f"scowl-{name}")
    # GeoNames places: city name/asciiname single token, by population;
    # country + capital names (single token) canonical case.
    cities = []
    for line in (SRC / "cities15000.txt").read_text(encoding="utf-8", errors="ignore").splitlines():
        f = line.split("\t")
        if len(f) > 14:
            pop = int(f[14]) if f[14].isdigit() else 0
            for cand in (f[1], f[2]):
                if " " not in cand:
                    cities.append((cand, pop))
    cities.sort(key=lambda t: -t[1])
    add([w for w, _ in cities], "geonames-cities")
    countries = []
    for line in (SRC / "countryInfo.txt").read_text(encoding="utf-8", errors="ignore").splitlines():
        if line.startswith("#"):
            continue
        f = line.split("\t")
        if len(f) > 5:
            for cand in (f[4], f[5]):
                if " " not in cand:
                    countries.append(cand)
    add(countries, "geonames-countries")
    # Morphology: inflections of known bases, kept only when the
    # generated form is attested in the FrequencyWords corpus
    # (count>=2) or SCOWL insane. No invented strings ship.
    insane = set()
    insane_words = (SRC / "wamerican-insane/usr/share/dict/american-english-insane") \
        .read_text(encoding="utf-8", errors="ignore").splitlines()
    insane = {w.lower() for w in insane_words}
    def forms(w):
        w = w.lower()
        if len(w) < 3 or not w.isalpha():
            return
        yield w + "s"; yield w + "es"; yield w + "ed"; yield w + "ing"
        yield w + "er"; yield w + "est"; yield w + "ly"
        yield w + "ness"; yield w + "ment"; yield w + "ments"
        yield w + "ity"; yield w + "ities"; yield w + "tion"
        yield w + "tions"; yield w + "able"; yield w + "ible"
        yield w + "ful"; yield w + "less"; yield w + "ish"
        yield w + "ism"; yield w + "ist"; yield w + "ists"
        yield w + "ize"; yield w + "ized"; yield w + "izing"
        yield w + "ise"; yield w + "ised"; yield w + "ising"
        if w.endswith("e"):
            yield w[:-1] + "ing"; yield w + "d"; yield w[:-1] + "able"
        if w.endswith("y") and w[-2] not in "aeiou":
            yield w[:-1] + "ies"; yield w[:-1] + "ied"
            yield w[:-1] + "ier"; yield w[:-1] + "iest"
            yield w[:-1] + "ily"; yield w[:-1] + "iness"
        if len(w) >= 3 and w[-1] not in "aeiouwxy" and w[-2] in "aeiou" \
                and w[-3] not in "aeiou":
            yield w + w[-1] + "ed"; yield w + w[-1] + "ing"
            yield w + w[-1] + "er"; yield w + w[-1] + "est"
    morph = set()
    for base in list(seen):
        for form in forms(base):
            if form not in seen and (en_full.get(form, 0) >= 2 or form in insane):
                morph.add(form)
    add(sorted(morph, key=lambda w: -en_full.get(w, 0)), "morphology-validated")
    insane_words.sort(key=lambda w: -en_full.get(w.lower(), 0))
    add(insane_words, "scowl-american-insane")
    attested = [w for w, c in en_full.items()
                if c >= 3 and ok(w) and any(v in w for v in "aeiouy")]
    attested.sort(key=lambda w: -en_full[w])
    add(attested, "frequencywords-attested>=3")
    print("TOTAL", len(out), counts)
    if len(out) < TARGET:
        print("SHORTFALL", TARGET - len(out)); sys.exit(1)
    (ASSETS / "words.txt").write_text("\n".join(out) + "\n", encoding="utf-8")

    # Language packs: AOSP frequency order + existing pack, 50k cap.
    for lang in ["es", "fr", "de", "pt", "it"]:
        pack_seen, pack = set(), []
        cand = [w.lower() for w, _ in parse_aosp(SRC / f"aosp_{lang}.txt")]
        cand += (ASSETS / f"words_{lang}.txt").read_text(encoding="utf-8").splitlines()
        for w in cand:
            w = w.strip().lower()
            if ok(w) and w not in pack_seen:
                pack_seen.add(w); pack.append(w)
            if len(pack) >= 50_000:
                break
        (ASSETS / f"words_{lang}.txt").write_text(
            "\n".join(pack) + "\n", encoding="utf-8")
        print(f"pack {lang}: {len(pack)}")

if __name__ == "__main__":
    main()
