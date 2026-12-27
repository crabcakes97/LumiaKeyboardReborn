import zipfile,pathlib,unicodedata,re,json,hashlib,collections,sys
base=pathlib.Path('src/assets/words.txt');seen={unicodedata.normalize('NFKC',w.strip()).casefold() for w in base.open(encoding='utf-8')}
p=pathlib.Path('corpora/allCountries.zip');out=pathlib.Path('corpora/geonames-candidates.tsv')
pat=re.compile(r"^[A-Za-z]+(?:['-][A-Za-z]+)*$")
candidates={};count=collections.Counter()
def add(s,tier,pop,kind):
 if not 3<=len(s)<=28 or not pat.fullmatch(s) or not re.search(r'[aeiouy]',s,re.I) or re.search(r'(.)\1\1',s.lower()) or s.count('-')+s.count("'")>2:return
 # GeoNames proper names, not claimed to be general English words.
 key=unicodedata.normalize('NFKC',s).casefold()
 if key in seen:return
 score=(tier,pop)
 old=candidates.get(key)
 if old is None or score>old[:2]:candidates[key]=(tier,pop,s,kind)
with zipfile.ZipFile(p) as z:
 with z.open('allCountries.txt') as f:
  for raw in f:
   fields=raw.decode('utf-8','strict').rstrip('\r\n').split('\t')
   if len(fields)!=19:continue
   kind=fields[6]
   if kind not in ('P','A'):continue
   count[kind]+=1
   pop=int(fields[14] or 0)
   # Canonical names before alternate names, populated places
   # before administrative areas; population breaks ties.
   t=4 if kind=='P' else 3
   add(fields[1],t,pop,kind);add(fields[2],t,pop,kind)
   for w in fields[3].split(','):
    add(w,t-2,pop,kind)
print('rows',count,'unique new candidates',len(candidates),flush=True)
with out.open('w',encoding='utf-8') as f:
 for tier,pop,w,kind in sorted(candidates.values(),key=lambda x:(-x[0],-x[1],x[2].casefold())):
  f.write(f'{w}\t{tier}\t{pop}\t{kind}\n')
rec={'source':'https://download.geonames.org/export/dump/allCountries.zip','license':'CC BY 4.0','archive_sha256':hashlib.file_digest(p.open('rb'),'sha256').hexdigest(),'archive_bytes':p.stat().st_size,'feature_rows':dict(count),'new_candidates':len(candidates),'criteria':'P populated place / A administrative area, name/asciiname/alternate, single ASCII Latin token, no equivalent baseline entry; names not general English words','candidate_sha256':hashlib.file_digest(out.open('rb'),'sha256').hexdigest()}
out.with_suffix('.json').write_text(json.dumps(rec,indent=2)+'\n');print(rec,flush=True)
