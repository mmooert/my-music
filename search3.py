import json, os, re, time, unicodedata, difflib, urllib.request, urllib.parse
def norm(s):
    s=unicodedata.normalize('NFKC',s or ''); s=unicodedata.normalize('NFKD',s.lower())
    s=''.join(c for c in s if not unicodedata.combining(c))
    return re.sub(r'[^a-z0-9Ѐ-ӿ぀-ヿ一-鿿]','',s)
def get(u):
    req=urllib.request.Request(u,headers={'User-Agent':'my-music/3.0'})
    with urllib.request.urlopen(req,timeout=20) as r: return r.read()
def tsim(a,b):
    a,b=norm(re.sub(r'\(.*?\)','',a)),norm(b)
    return (len(b)>=3 and (b in a or a in b)) or difflib.SequenceMatcher(None,a,b).ratio()>=0.6
def asim(a,b): a,b=norm(a),norm(b); return bool(b) and (b in a or a in b)
def deezer_song(t,a):
    q=urllib.parse.quote((a+' '+t).strip())
    d=json.loads(get('https://api.deezer.com/search?limit=25&q='+q)).get('data',[])
    for r in d:  # title and artist both fit
        if tsim(r['title'],t) and (not a or asim(r['artist']['name'],a)): return r
    for r in d:  # title fits (no artist known)
        if not a and tsim(r['title'],t): return r
def itunes_song(t,a):
    q=urllib.parse.quote((a+' '+t).strip())
    d=json.loads(get('https://itunes.apple.com/search?entity=song&limit=25&term='+q)).get('results',[])
    for r in d:
        if tsim(r.get('trackName',''),t) and (not a or asim(r.get('artistName',''),a)): return r
    for r in d:
        if not a and tsim(r.get('trackName',''),t): return r
def deezer_artist(a):
    d=json.loads(get('https://api.deezer.com/search/artist?limit=5&q='+urllib.parse.quote(a))).get('data',[])
    for r in d:
        if asim(r['name'],a):
            top=json.loads(get(f"https://api.deezer.com/artist/{r['id']}/top?limit=1")).get('data',[])
            if top: return top[0]['album']['cover_xl'], r['name']
jobs=json.load(open('jobs3.json')); os.makedirs('covers3',exist_ok=True); found={}
for j in jobs:
    hit=None
    try:
        if j['mode']=='song':
            r=deezer_song(j['t'],j['a'])
            if r: hit=(r['album']['cover_xl'] or r['album']['cover_big'], r['artist']['name'], r['title'], 'deezer')
            else:
                time.sleep(2.5); r=itunes_song(j['t'],j['a'])
                if r: hit=(r['artworkUrl100'].replace('100x100','600x600'), r['artistName'], r['trackName'], 'itunes')
        if not hit and j['a']:
            h=deezer_artist(j['a'])
            if h: hit=(h[0], h[1], '', 'artist')
    except Exception as e: print('err',j['id'],e,flush=True)
    time.sleep(0.3)
    if not hit: print('none',j['name'],flush=True); continue
    try:
        open(f"covers3/{j['id']}.jpg",'wb').write(get(hit[0]))
        found[j['id']]={'name':j['name'],'artist':hit[1],'title':hit[2],'how':hit[3]}
        print('ok',j['id'],j['name'],'->',hit[1],'-',hit[2],'('+hit[3]+')',flush=True)
    except Exception as e: print('img err',j['id'],e,flush=True)
json.dump(found,open('found3.json','w'),ensure_ascii=False,indent=1)
print('FOUND',len(found),'of',len(jobs))
