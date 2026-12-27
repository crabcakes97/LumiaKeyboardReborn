import concurrent.futures,pathlib,subprocess,string
root=pathlib.Path(__file__).resolve().parent
def run(letter):
 n=f'googlebooks-eng-all-1gram-20120701-{letter}.gz';p=root/'corpora'/n
 t=pathlib.Path(str(p)+'.part');out=root/'corpora'/f'{letter}-candidates.tsv'
 if not p.exists():
  r=subprocess.run(['curl','--fail','--silent','--show-error','--location','--max-time','1800','-o',str(t),'https://storage.googleapis.com/books/ngrams/books/'+n])
  if r.returncode:print(letter,'download failed',r.returncode,flush=True);return
  t.rename(p)
 r=subprocess.run(['python3',str(root/'parse-ngram.py'),str(p),str(out)])
 print(letter,'finished',r.returncode,flush=True)
with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
 list(pool.map(run,string.ascii_lowercase[1:]))
