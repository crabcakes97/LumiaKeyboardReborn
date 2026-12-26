#!/usr/bin/env python3
"""Generate the local emoji-name index from Unicode CLDR release-47 English XML."""
import re, sys, pathlib, xml.etree.ElementTree as ET
src=pathlib.Path("src/com/cronch/wpkeyboard/EmojiData.kt")
s=src.read_text().split("\n// BEGIN GENERATED CLDR ANNOTATIONS")[0]
glyphs=set(" ".join(re.findall(r'"""(.*?)"""',s,re.S)).split())
bases=re.search(r'private val toneBases = list\("([^"]+)"\)',s).group(1).split()
tones=re.findall(r'"([^"]+)"',re.search(r'private val tones = listOf\((.*?)\)',s).group(1))
glyphs.update(b+t for b in bases for t in tones)
normalize=lambda x:x.replace("\ufe0f","")
rows={}
for filename in sys.argv[1:]:
 for e in ET.parse(filename).iter("annotation"):
  if e.text and e.get("cp"):
   key=normalize(e.get("cp"))
   row=rows.setdefault(key,{"name":"","keywords":set()})
   if e.get("type")=="tts": row["name"]=e.text
   else: row["keywords"].update(e.text.split(" | "))
def clean(name):
 name=name.lower().replace("#"," number sign ").replace("*"," asterisk ")
 return " ".join(re.findall(r'[^\W_]+',name,flags=re.UNICODE))
data=[]
missing=[]
for g in sorted(glyphs):
 row=rows.get(normalize(g))
 if not row or not row["name"]: missing.append(g); continue
 name=clean(row["name"])
 keys=sorted(set(clean(k) for k in row["keywords"] if clean(k))-{name})
 data.append("\t".join([g,name]+keys))
if missing: raise SystemExit(f"unmapped glyphs {missing}")
chunks=[]; chunk=[]
for line in data:
 if sum(len(x.encode())+1 for x in chunk)+len(line.encode())>12000:
  chunks.append(chunk); chunk=[]
 chunk.append(line)
if chunk: chunks.append(chunk)
out='\n// BEGIN GENERATED CLDR ANNOTATIONS\n// Unicode CLDR release-47; Unicode License V3 in docs/UNICODE-CLDR-LICENSE.txt.\nobject EmojiAnnotations {\n    private val rows = listOf(\n'
for c in chunks: out+='        """\n'+'\n'.join(c)+'\n        """,\n'
out+='''    )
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
        result
    }
}
'''
src.write_text(s+out)
print(f"Mapped {len(data)} glyphs")
