#!/usr/bin/env python3
"""Pack unique, attested Modern supplemental entries; no baseline word changes."""
import hashlib
import pathlib
import re
import struct
import sys
import unicodedata

TOKEN = re.compile(r"^[A-Za-z]+(?:['-][A-Za-z]+)*$")

def equivalent(word):
    return unicodedata.normalize("NFKC", word).casefold()

def main(core_file, additional_file, blob_file, offsets_file):
    with open(core_file, encoding="utf-8") as core:
        baseline = {equivalent(line.strip()) for line in core if line.strip()}
    seen = set()
    words = []
    for line in pathlib.Path(additional_file).read_text(encoding="utf-8").splitlines():
        assert 3 <= len(line) <= 28 and TOKEN.fullmatch(line), ("invalid supplemental token", line)
        key = equivalent(line)
        assert key not in baseline and key not in seen, ("duplicate supplemental token", line)
        seen.add(key)
        words.append(line)
    assert len(words) <= 3_000_000
    words.sort(key=str.lower)
    assert all(a.lower() < b.lower() for a, b in zip(words, words[1:]))
    offset = 0
    with open(blob_file, "wb") as blob, open(offsets_file, "wb") as offsets:
        offsets.write(struct.pack(">I", 0))
        for word in words:
            data = word.encode("ascii")
            blob.write(data)
            offset += len(data)
            offsets.write(struct.pack(">I", offset))
    print("supplemental:", len(words), "entries;", offset, "blob bytes;", 4*(len(words)+1), "offset bytes")

if __name__ == "__main__":
    main(*sys.argv[1:])
