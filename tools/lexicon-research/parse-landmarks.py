import zipfile,pathlib,unicodedata,re,json,hashlib,collections
seen={unicodedata.normalize('NFKC',w.strip()).casefold() for w in open('src/assets/words.txt',encoding='utf-8')}
for line in open('corpora/geonames-candidates.tsv',encoding='utf-8'):seen.add(line.split('\t',1)[0].casefold())
p=pathlib.Path('corpora/allCountries.zip');out=pathlib.Path('corpora/geonames-landmarks.tsv')
pat=re.compile(r"^[A-Za-z]+(?:['-][A-Za-z]+)*$")
cand={};counts=collections.Counter()
with zipfile.ZipFile(p) as z,z.open('allCountries.txt') as f:
 for raw in f:
  fs=raw.decode('utf-8','strict').rstrip('\r\n').split('\t')
  if len(fs)!=19 or fs[6] not in ('H','T','L'):continue
  counts[fs[6]]+=1
  # Canonical named natural geography only: hydrology, topographic
  # features and named geographic parks/areas. Not business/house addresses.
  for s in fs[1:3]:
   if not 3<=len(s)<=28 or not pat.fullmatch(s) or not re.search(r'[aeiouy]',s,re.I) or re.search(r'(.)\1\1',s.lower()) or s.count('-')+s.count("'")>2:continue
   k=s.casefold()
   if k not in seen and k not in cand:cand[k]=(s,fs[6])
with out.open('w',encoding='utf-8') as f:
 for s,kind in sorted(cand.values(),key=lambda x:x[0].casefold()):f.write(f'{s}\t{kind}\n')
rec={'source':'GeoNames allCountries.zip (same verified CC BY 4.0 archive)','feature_rows':dict(counts),'fresh_canonical_landmark_names':len(cand),'candidate_sha256':hashlib.file_digest(out.open('rb'),'sha256').hexdigest()}
out.with_suffix('.json').write_text(json.dumps(rec,indent=2)+'\n');print(rec,flush=True)
