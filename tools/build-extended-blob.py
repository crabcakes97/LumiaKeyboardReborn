#!/usr/bin/env python3
"""Prebuild the extended dictionary blob at build time.

Mirrors ExtendedLexicon.build + WordList init exactly:
frequency head = first 25,025 lines, deduped lowercase;
extended = the rest, minus head words, sorted by lowercase,
deduped by lowercase, UTF-8 blob + big-endian int offsets.
Process start then skips sorting/encoding ~2M words.
"""
import struct
import sys

FREQ_TIER = 25_025


def main(words_path, blob_path, offsets_path):
    with open(words_path, encoding="utf-8") as f:
        words = [line.strip() for line in f]
    words = [w for w in words if w]
    seen_freq = set()
    for w in words[:FREQ_TIER]:
        seen_freq.add(w.lower())
    extended = [w for w in words[FREQ_TIER:]
                if w.lower() not in seen_freq]
    extended.sort(key=lambda w: w.lower())
    deduped = []
    last = None
    for w in extended:
        lower = w.lower()
        if lower != last:
            deduped.append(w)
            last = lower
    blob = bytearray()
    offsets = []
    for w in deduped:
        offsets.append(len(blob))
        blob += w.encode("utf-8")
    offsets.append(len(blob))
    with open(blob_path, "wb") as f:
        f.write(blob)
    with open(offsets_path, "wb") as f:
        f.write(struct.pack(">%dI" % len(offsets), *offsets))
    print(f"extended blob: {len(deduped)} entries, "
          f"{len(blob)} blob bytes, {len(offsets) * 4} offset bytes")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])
