import json, os, re, time, unicodedata, urllib.request, urllib.parse
from concurrent.futures import ThreadPoolExecutor

def norm(s):
    s = unicodedata.normalize('NFKD', (s or '').lower())
    s = ''.join(c for c in s if not unicodedata.combining(c))
    return re.sub(r'[^a-z0-9Ͱ-ϿЀ-ӿ぀-ヿ一-鿿]', '', s)

JUNK = r'(official|lyric|lyrics|letra|audio|video|visuali[sz]er|music video|hd|hq|4k|8d|12d|slowed|reverb|sped up|speed up|remaster(ed)?|\d{4} remaster|best part|looped|tiktok|version|mv|full|cc|bass boosted|nightcore)'
def clean(name):
    s = re.sub(r'\[.*?\]', ' ', name or '')
    s = re.sub(r'\((?:[^)]*' + JUNK + r'[^)]*)\)', ' ', s, flags=re.I)
    s = re.sub(r'\b' + JUNK + r'\b', ' ', s, flags=re.I)
    s = re.sub(r'[_|~+]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip(' -')

def get(url, tries=3):
    for k in range(tries):
        try:
            req = urllib.request.Request(url, headers={'User-Agent': 'my-music-covers/2.0'})
            with urllib.request.urlopen(req, timeout=20) as r:
                return r.read()
        except Exception as e:
            if k == tries - 1: raise
            time.sleep(1.5 * (k + 1))

def accept(it, r_artist, r_title):
    ra = norm(r_artist)
    rt = norm(re.sub(r'\(.*?\)|\[.*?\]| - .*', '', r_title))
    hay = norm(it['name'] + ' ' + it.get('artist', '') + ' ' + it.get('title', ''))
    names = norm(clean(it['name'])) + '|' + norm(clean(it.get('title', '')))
    return len(ra) >= 2 and ra in hay and len(rt) >= 2 and rt in names

def query(it):
    base = clean(it.get('title') or it['name'])
    art = it.get('artist', '')
    return base if (not art or norm(art) in norm(base)) else art + ' ' + base

def deezer(it):
    d = json.loads(get('https://api.deezer.com/search?limit=15&q=' + urllib.parse.quote(query(it))))
    for r in d.get('data', []):
        if accept(it, r['artist']['name'], r['title']):
            return r['album']['cover_xl'] or r['album']['cover_big'], r['artist']['name'], r['title']

def itunes(it):
    d = json.loads(get('https://itunes.apple.com/search?entity=song&limit=15&term=' + urllib.parse.quote(query(it))))
    for r in d.get('results', []):
        if accept(it, r.get('artistName', ''), r.get('trackName', '')):
            return r['artworkUrl100'].replace('100x100', '600x600'), r['artistName'], r['trackName']

items = json.load(open('list.json'))
os.makedirs('covers', exist_ok=True)
found = {}

def save(it, hit):
    url, a, t = hit
    try:
        open(f"covers/{it['id']}.jpg", 'wb').write(get(url))
        found[it['id']] = {'artist': a, 'title': t}
        print('ok', it['id'], it['name'], '->', a, '-', t, flush=True)
    except Exception as e:
        print('img err', it['id'], e, flush=True)

def try_deezer(it):
    try:
        h = deezer(it)
    except Exception as e:
        print('dz err', it['id'], e, flush=True); h = None
    if h: save(it, h)
    return h

# Deezer allows many requests at once: 6 at a time is fast and safe
with ThreadPoolExecutor(6) as ex:
    res = list(ex.map(try_deezer, items))
misses = [it for it, h in zip(items, res) if not h]
print('deezer found', len(items) - len(misses), 'trying iTunes for', len(misses), flush=True)
for it in misses:  # iTunes is stricter, so one at a time
    try:
        h = itunes(it)
        if h: save(it, h)
    except Exception as e:
        print('it err', it['id'], e, flush=True)
    time.sleep(2.2)
json.dump(found, open('found.json', 'w'), ensure_ascii=False, indent=1)
print('FOUND', len(found), 'of', len(items))
