import json, os, re, time, unicodedata, urllib.request, urllib.parse

def norm(s):
    s = unicodedata.normalize('NFKD', s.lower())
    s = ''.join(c for c in s if not unicodedata.combining(c))
    return re.sub(r'[^a-z0-9Ͱ-ϿЀ-ӿ぀-ヿ一-鿿]', '', s)

JUNK = r'(official|lyric|lyrics|letra|audio|video|visuali[sz]er|music video|hd|hq|4k|8d|12d|slowed|reverb|sped up|speed up|remaster(ed)?|\d{4} remaster|best part|looped|tiktok|version|mv|full|cc)'
def clean(name):
    s = re.sub(r'\[.*?\]', ' ', name)
    s = re.sub(r'\((?:[^)]*' + JUNK + r'[^)]*)\)', ' ', s, flags=re.I)
    s = re.sub(r'\b' + JUNK + r'\b', ' ', s, flags=re.I)
    s = re.sub(r'[_|~+]', ' ', s)
    return re.sub(r'\s+', ' ', s).strip(' -')

def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'my-music-covers/1.0'})
    with urllib.request.urlopen(req, timeout=20) as r:
        return r.read()

def accept(name, artist_tag, r_artist, r_title):
    ra = norm(r_artist)
    rt = norm(re.sub(r'\(.*?\)|\[.*?\]| - .*', '', r_title))
    hay = norm(name + ' ' + artist_tag)
    nn = norm(clean(name))
    return len(ra) >= 2 and ra in hay and len(rt) >= 2 and rt in nn

def deezer(q, name, art):
    d = json.loads(get('https://api.deezer.com/search?limit=15&q=' + urllib.parse.quote(q)))
    for r in d.get('data', []):
        if accept(name, art, r['artist']['name'], r['title']):
            return r['album']['cover_big'], r['artist']['name'], r['title'], r['album']['title']

def itunes(q, name, art):
    d = json.loads(get('https://itunes.apple.com/search?entity=song&limit=15&term=' + urllib.parse.quote(q)))
    for r in d.get('results', []):
        if accept(name, art, r.get('artistName', ''), r.get('trackName', '')):
            return r['artworkUrl100'].replace('100x100', '600x600'), r['artistName'], r['trackName'], r.get('collectionName', '')

items = json.load(open('list.json'))
os.makedirs('covers', exist_ok=True)
found = {}
for it in items:
    name, art = it['name'], it['artist']
    c = clean(name)
    q = c if (not art or norm(art) in norm(name)) else art + ' ' + c
    hit = None
    for fn in (deezer, itunes):
        try:
            hit = fn(q, name, art)
        except Exception as e:
            print('err', fn.__name__, it['id'], e)
        if fn is itunes: time.sleep(3)
        if hit: break
    time.sleep(0.15)
    if not hit: continue
    url, a, t, al = hit
    try:
        open(f"covers/{it['id']}.jpg", 'wb').write(get(url))
        found[it['id']] = {'artist': a, 'title': t, 'album': al}
        print('ok', it['id'], name, '->', a, '-', t)
    except Exception as e:
        print('img err', it['id'], e)
json.dump(found, open('found.json', 'w'), ensure_ascii=False, indent=1)
print('FOUND', len(found), 'of', len(items))
