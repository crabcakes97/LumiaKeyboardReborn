"""Build exactly up to 3M distinct supplemental tokens, without invented strings."""
from pathlib import Path
import json,hashlib,unicodedata,collections,re,gzip,random
ROOT=Path(__file__).resolve().parent
CORPORA=ROOT/'corpora';SRC=ROOT/'src';OUT=SRC/'lexicon';OUT.mkdir(exist_ok=True)
TARGET=3_000_000
def key(w):return unicodedata.normalize('NFKC',w).casefold()
baseline_lines=(SRC/'assets/words.txt').read_text(encoding='utf-8').splitlines()
assert len(baseline_lines)==2_000_000 and len({w.lower() for w in baseline_lines})==2_000_000
base={key(w) for w in baseline_lines};seen=set(base);selected=[];counts=collections.Counter()
def add(w,source):
 if len(selected)>=TARGET:return
 k=key(w)
 if k in seen:return
 assert re.fullmatch(r"[A-Za-z]+(?:['-][A-Za-z]+)*",w) and 3<=len(w)<=28
 selected.append((w,source));seen.add(k);counts[source]+=1
# Prioritize the curated English dictionary and attested word forms, not
# automatically included book-scan tokens. Proper names are distinguished.
curated=[]
for line in (CORPORA/'wiktionary-candidates.tsv').open(encoding='utf-8'):
 w,kind,origin=line.rstrip('\n').split('\t')
 curated.append((w,kind,origin))
curated.sort(key=lambda t:(t[1]=='name',t[2]!='headword',t[0].casefold()))
for w,kind,origin in curated:
 add(w,'wiktionary_proper_name' if kind=='name' else 'wiktionary_'+origin)
# Canonical populated place/admin names before their aliases.
aliases=[]
for line in (CORPORA/'geonames-candidates.tsv').open(encoding='utf-8'):
 w,tier,pop,kind=line.rstrip('\n').split('\t');tier=int(tier)
 if tier>=3:add(w,'geonames_populated_canonical' if kind=='P' else 'geonames_admin_canonical')
 else:aliases.append((w,kind))
# Canonical natural locations before multilingual aliases. No arbitrary IDs.
for line in (CORPORA/'geonames-landmarks.tsv').open(encoding='utf-8'):
 w,kind=line.rstrip('\n').split('\t');add(w,{'H':'geonames_water','T':'geonames_landform','L':'geonames_area'}[kind])
for w,kind in aliases:add(w,'geonames_place_alias')
assert len(selected)<=TARGET
assert len({key(w) for w,_ in selected})==len(selected)
assert not ({key(w) for w,_ in selected}&base)
selected.sort(key=lambda t:t[0].lower())
assert all(a[0].lower()<b[0].lower() for a,b in zip(selected,selected[1:]))
p=OUT/'english-supplemental.txt'
with p.open('w',encoding='utf-8') as f, gzip.open(OUT/'english-supplemental-provenance.tsv.gz','wt',encoding='utf-8') as prov:
 for w,source in selected:
  f.write(w+'\n');prov.write(w+'\t'+source+'\n')
# Secondary Google Books evidence, NOT permission to add noisy OCR tokens.
selected_keys={key(w) for w,s in selected if s.startswith('wiktionary_')}
corroborated=set();shards=[]
for receipt in sorted(CORPORA.glob('[a-z]-candidates.json')):
 sh=json.loads(receipt.read_text());shards.append(sh)
 for line in receipt.with_suffix('.tsv').open(encoding='utf-8'):
  w,v,c=line.rstrip('\n').split('\t');k=key(w)
  if int(v)>=100 and int(c)>=200 and k in selected_keys:corroborated.add(k)
receipt={'core_lines':len(baseline_lines),'core_lower_unique':len({w.lower() for w in baseline_lines}),'core_nfkc_casefold_unique':len(base),'core_sha256':hashlib.file_digest((SRC/'assets/words.txt').open('rb'),'sha256').hexdigest(),'supplemental_entries':len(selected),'combined_lexicon_entries':len(baseline_lines)+len(selected),'supplemental_unique_normalized':len(selected),'new_overlap_with_core_normalized':0,'new_internal_normalized_duplicates':0,'source_breakdown':dict(counts),'secondary_ngram_shards':len(shards),'wiktionary_forms_high_volume_ngram_corroborated':len(corroborated),'dictionary_tokens_no_raw_ngram_only':True,'source_bytes':p.stat().st_size,'supplemental_sha256':hashlib.file_digest(p.open('rb'),'sha256').hexdigest(),'mmapped_blob_bytes':sum(len(w) for w,_ in selected),'offset_bytes':4*(len(selected)+1),'apk_uncompressed_increment_bytes':sum(len(w) for w,_ in selected)+4*(len(selected)+1),'provenance_sha256':hashlib.file_digest((OUT/'english-supplemental-provenance.tsv.gz').open('rb'),'sha256').hexdigest(),'source_receipts':{'wiktionary':json.loads((CORPORA/'wiktionary-candidates.json').read_text()),'geonames':json.loads((CORPORA/'geonames-candidates.json').read_text()),'landmarks':json.loads((CORPORA/'geonames-landmarks.json').read_text()),'ngram_shards':shards},'qualification':'Additional entries include curated dictionary forms and geographical proper names; not millions of ordinary English words. Original core, frequency order and other language packs untouched.'}
(SRC/'docs'/'SUPPLEMENTAL-LEXICON-AUDIT.json').write_text(json.dumps(receipt,indent=2)+'\n')
print(json.dumps({k:v for k,v in receipt.items() if k!='source_receipts'},indent=2),flush=True)
