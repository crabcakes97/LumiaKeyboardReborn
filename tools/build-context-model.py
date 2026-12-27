#!/usr/bin/env python3
"""Build aggregate English next-token continuations. Tatoeba CC BY 2.0 FR.
No sentences or author IDs are distributed; counts are from the training partition.
"""
import bz2, collections, hashlib, heapq, json, pathlib, re, sys
source=pathlib.Path(sys.argv[1]); core=pathlib.Path(sys.argv[2]); out=pathlib.Path(sys.argv[3]); report=pathlib.Path(sys.argv[4])
words=[]; wordset=set()
with core.open() as f:
 for _ in range(25025):
  word=f.readline().strip().lower()
  if re.fullmatch("[a-z]+(?:'[a-z]+)?",word) and word not in wordset: words.append(word); wordset.add(word)
ids={w:i+1 for i,w in enumerate(words)}; id2=['']+words
# 15-bit IDs; model is English only, bounded to frequent dictionary words.
shift=15; mask=(1<<shift)-1
counts=[None]+[collections.Counter() for _ in range(5)]
unigrams=collections.Counter()
# Deduplicate normalized sentences, including case/spacing equivalents.
seen=set(); holdout=[]; train=0; raw=0
split=re.compile(r"[.!?;,:\r\n]+")
token=re.compile(r"[a-z]+(?:'[a-z]+)?")
with bz2.open(source,'rt',encoding='utf8',errors='replace') as f:
 for line in f:
  raw+=1
  fields=line.rstrip('\n').split('\t',2)
  if len(fields)!=3 or fields[1]!='eng':continue
  normalized=" ".join(fields[2].lower().replace("’","'").split())
  digest=hashlib.blake2b(normalized.encode(),digest_size=8).digest()
  if digest in seen:continue
  seen.add(digest)
  test=int.from_bytes(digest,'little')%101==0
  if test and len(holdout)>=15000:continue
  if not test:train+=1
  for chunk in split.split(normalized):
   # Do not join across non-word/numeric text. The tokenizer carries only
   # approved dictionary words, and unknown tokens reset backoff.
   hist=[]
   for match in re.finditer(r"[a-z]+(?:'[a-z]+)?|[^a-z\s]+",chunk):
    word=match.group()
    candidate=ids.get(word)
    if candidate is None: hist=[];continue
    if test:
     if hist: holdout.append((tuple(hist[-5:]),candidate))
    else:
     unigrams[candidate]+=1
     key=candidate
     for n,prev in enumerate(reversed(hist[-5:]),1):
      key |= prev << (shift*n)
      counts[n][key]+=1
    hist=(hist+[candidate])[-5:]
print("parsed",raw,"distinct",len(seen),"train",train,"holdout word events",len(holdout),flush=True)
# Context candidates supported by repeat counts. Pick top 8 per context,
# then most-supported contexts per order (bounded model).
caps={1:20000,2:46000,3:44000,4:16000,5:6000}
model={}; sizes={}
for n in range(1,6):
 per=collections.defaultdict(list)
 support=collections.Counter()
 for packed,count in counts[n].items():
  if count < (2 if n<=2 else 3 if n==3 else 4):continue
  prev=packed>>shift;candidate=packed&mask
  support[prev]+=count
  pair=(count,-candidate)
  heap=per[prev]
  if len(heap)<8:heapq.heappush(heap,pair)
  elif pair>heap[0]:heapq.heapreplace(heap,pair)
 selected=heapq.nlargest(caps[n],support,key=lambda k:(support[k],-k))
 sizes[n]=len(selected)
 for encoded in selected:
  arr=[]; x=encoded
  for _ in range(n):arr.append(x&mask); x>>=shift
  ctx=tuple(reversed(arr))
  model[ctx]=[(-c,frequency) for frequency,c in sorted(per[encoded],reverse=True)]
 counts[n]=None
print("contexts",sizes,flush=True)
# Only aggregate continuation counts, not original source sentences.
records=[]
for ctx,items in model.items():
 key=" ".join(id2[k] for k in ctx)
 candidates=" ".join(id2[c]+":"+str(min(freq,65535)) for c,freq in items)
 records.append(key+"\t"+candidates+"\n")
out.parent.mkdir(parents=True,exist_ok=True)
out.write_text("".join(sorted(records)),encoding='ascii')
# Held-out next-word retrieval, typed prefixes and no-prefix.
# Test sentence hash never appeared in training. No raw sentence printed or retained.
totals={n:[0,0,0,0] for n in [0,1,2]}
global_top=[k for k,_ in unigrams.most_common(25025)]
baseline_prefix=collections.defaultdict(list)
for k in global_top:
 for n in (1,2):
  pref=id2[k][:n]
  if len(baseline_prefix[pref])<3:baseline_prefix[pref].append(k)
for hist,candidate in holdout:
 for pref_len in totals:
  if len(id2[candidate])<=pref_len:continue
  prefix=id2[candidate][:pref_len]
  # Compare corpus frequency-only, then context backoff.
  baseline=baseline_prefix.get(prefix,[]) if pref_len else global_top[:3]
  results=[]
  for n in range(len(hist),0,-1):
   for k,_ in model.get(hist[-n:],[]):
    if k not in results and id2[k].startswith(prefix): results.append(k)
  results=(results+ [k for k in baseline if k not in results])[:3]
  r=totals[pref_len];r[0]+=1;r[1]+=candidate==baseline[0] if baseline else 0
  r[2]+=candidate==results[0] if results else 0;r[3]+=candidate in results
report.write_text(json.dumps({
 "data_source":"https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences.tsv.bz2",
 "license":"Tatoeba contributors CC BY 2.0 FR, https://tatoeba.org/en/downloads",
 "raw_rows":raw,"deduplicated":len(seen),"training_sentences":train,
 "heldout_events":len(holdout),"model_contexts":len(model),"context_counts":sizes,
 "candidate_pairs":sum(len(v) for v in model.values()),"model_bytes":out.stat().st_size,
 "source_sha256":hashlib.file_digest(source.open('rb'),'sha256').hexdigest(),
 "model_sha256":hashlib.file_digest(out.open('rb'),'sha256').hexdigest(),
 "holdout_results_columns":["evaluated","unigram_top1","context_top1","context_top3"],
 "heldout_by_prefix_length":totals,
 "limitations":"Synthetic corpus split, vocabulary-restricted; translations may repeat concepts; no physical-device/person-level prediction claim."
},indent=2)+"\n")
print("wrote",out.stat().st_size,totals,flush=True)
