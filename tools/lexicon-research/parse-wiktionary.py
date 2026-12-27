import json,pathlib,re,hashlib,unicodedata,collections,os
p=pathlib.Path('corpora/kaikki-English.jsonl');out=pathlib.Path('corpora/wiktionary-candidates.tsv')
base={unicodedata.normalize('NFKC',w.strip()).casefold() for w in open('src/assets/words.txt',encoding='utf-8')}
pat=re.compile(r"^[A-Za-z]+(?:['-][A-Za-z]+)*$")
bad={'misspelling','error','incorrect','offensive','derogatory','racist','slur','vulgar','obscene','romanization','transliteration'}
kinds={'noun','verb','adj','adv','name','pron','interj','conj','prep','det','num','particle','intj'}
words={};rows=0;rejected=collections.Counter()
def add(w,kind,origin):
 if not isinstance(w,str) or not 3<=len(w)<=28 or not pat.fullmatch(w) or not re.search(r'[aeiouy]',w,re.I) or re.search(r'(.)\1\1',w.lower()) or w.count('-')+w.count("'")>2:return
 k=unicodedata.normalize('NFKC',w).casefold()
 if k in base:return
 old=words.get(k)
 # Prefer attested headword over an inflection, lexical entries over names.
 score=(origin=='headword',kind!='name')
 if old is None or score>old[0]:words[k]=(score,w,kind,origin)
with p.open('rb') as f:
 for line in f:
  rows+=1
  x=json.loads(line)
  if x.get('lang_code') not in ('en',None) or x.get('lang') not in ('English',None):continue
  kind=x.get('pos','')
  if kind not in kinds:rejected['nonword_pos']+=1;continue
  senses=x.get('senses',[])
  tags={str(t).lower() for s in senses for t in s.get('tags',[])}
  if tags & bad or any('misspell' in t or 'slur' in t for t in tags):rejected['tagged_noise_or_offensive']+=1;continue
  w=x.get('word');add(w,kind,'headword')
  for form in x.get('forms',[]):
   tags={str(t).lower() for t in form.get('tags',[])}
   if not tags or tags&bad or any('romanization' in t or 'misspell' in t for t in tags):continue
   add(form.get('form'),kind,'attested_form')
with out.open('w',encoding='utf-8') as f:
 for _,word,kind,origin in sorted(words.values(),key=lambda t:t[1].casefold()):
  f.write(f'{word}\t{kind}\t{origin}\n')
rec={'source':'https://kaikki.org/dictionary/English/kaikki.org-dictionary-English.jsonl','license':'Wiktionary CC BY-SA (4.0) or GFDL; derivative data attributed under CC BY-SA 4.0','source_bytes':p.stat().st_size,'source_sha256':hashlib.file_digest(p.open('rb'),'sha256').hexdigest(),'rows_read':rows,'new_candidate_count':len(words),'rejected':dict(rejected),'criteria':'English word or attested form; single Latin token; exclude tagged misspellings, transcriptions and offensive/slur forms; no definitions retained','sha256':hashlib.file_digest(out.open('rb'),'sha256').hexdigest()}
out.with_suffix('.json').write_text(json.dumps(rec,indent=2)+'\n');print(rec,flush=True)
