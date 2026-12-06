import json, os, sys, time, urllib.request, urllib.parse
KEY = os.environ.get('ACOUSTID_KEY', '').strip()
if not KEY:
    print('NO KEY: the ACOUSTID_KEY secret is missing or empty'); sys.exit(1)

def post(url, data):
    req = urllib.request.Request(url, data=urllib.parse.urlencode(data).encode(), headers={'User-Agent': 'my-music/1.0'})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read())

def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'my-music/1.0'})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()

items = json.load(open('fps.json'))  # run 2
os.makedirs('covers', exist_ok=True)
found = {}
for it in items:
    try:
        r = post('https://api.acoustid.org/v2/lookup', {'client': KEY, 'meta': 'recordings releasegroups compress',
                                                       'duration': it['d'], 'fingerprint': it['fp']})
    except Exception as e:
        print('err', it['id'], e, flush=True); time.sleep(1); continue
    time.sleep(0.4)
    if r.get('status') != 'ok':
        print('api error', r, flush=True)
        if r.get('error', {}).get('code') in (4, 5, 6): sys.exit(1)   # bad key
        continue
    best = None
    for res in sorted(r.get('results', []), key=lambda x: -x.get('score', 0)):
        if res.get('score', 0) < 0.85: break
        for rec in res.get('recordings', []):
            if rec.get('title') and rec.get('artists'):
                best = (res['score'], rec); break
        if best: break
    if not best:
        continue
    score, rec = best
    artist = ''.join(a['name'] + a.get('joinphrase', '') for a in rec['artists']).strip()
    rgs = rec.get('releasegroups', [])
    rgs.sort(key=lambda g: (bool(g.get('secondarytypes')), g.get('type') not in ('Album', 'Single', 'EP')))
    got_cover, album = False, ''
    for g in rgs[:4]:
        try:
            img = get(f"https://coverartarchive.org/release-group/{g['id']}/front-500")
            open(f"covers/{it['id']}.jpg", 'wb').write(img)
            got_cover, album = True, g.get('title', '')
            break
        except Exception:
            continue
    found[it['id']] = {'name': it['name'], 'title': rec['title'], 'artist': artist, 'score': round(score, 2),
                       'album': album, 'cover': got_cover}
    print('ok', it['id'], it['name'], '->', artist, '-', rec['title'], '| cover' if got_cover else '| no cover', flush=True)
json.dump(found, open('found.json', 'w'), ensure_ascii=False, indent=1)
print('MATCHED', len(found), 'of', len(items), '| with cover', sum(1 for f in found.values() if f['cover']))
