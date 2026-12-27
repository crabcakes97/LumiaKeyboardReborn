import gzip,re,hashlib,json,pathlib,sys,time
p=pathlib.Path(sys.argv[1]);out=pathlib.Path(sys.argv[2])
pattern=re.compile(rb"[A-Za-z]+(?:['-][A-Za-z]+)*$")
last=None;count=vol=0;rows=0;results=0
# Historical OCR is noisy; require a spelling to recur in multiple distinct
# volumes in 1950+ material. No arbitrary generated morphology.
def emit(f):
 global results
 if last is None or count<12 or vol<6:return
 w=last
 if not 3<=len(w)<=28 or not pattern.fullmatch(w):return
 if not re.search(rb'[aeiouy]',w,re.I) or re.search(rb'(.)\1\1',w.lower()):return
 if sum(c in b"-'" for c in w)>2:return
 if sum(65<=c<=90 for c in w)>1 and not w.isupper():return
 f.write(w.decode('ascii')+'\t'+str(vol)+'\t'+str(count)+'\n');results+=1
with gzip.open(p,'rb') as s,out.open('w',encoding='utf-8') as f:
 for row in s:
  fields=row.rstrip(b'\r\n').split(b'\t')
  if len(fields)!=4:continue
  w,year,mc,vc=fields
  if w!=last:emit(f);last=w;count=vol=0
  rows+=1
  if b'1950'<=year<=b'2019':
   try:count+=int(mc);vol+=int(vc)
   except ValueError:pass
 emit(f)
receipt={'source':p.name,'sha256':hashlib.file_digest(p.open('rb'),'sha256').hexdigest(),'bytes':p.stat().st_size,'rows':rows,'candidate_forms':results,'criteria':'1950–2019, occurrences >=12, summed volume counts >=6, bounded Latin single-token shape'}
out.with_suffix('.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt),flush=True)
