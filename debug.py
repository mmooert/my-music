import json, os, urllib.request, urllib.parse, urllib.error
KEY = os.environ.get('ACOUSTID_KEY', '').strip()
print('key length', len(KEY))
items = {i['id']: i for i in json.load(open('fps.json'))}
for i in (24, 77):
    it = items[i]
    for meta in ('recordings', 'recordings releasegroups compress'):
        data = urllib.parse.urlencode({'client': KEY, 'meta': meta, 'duration': it['d'], 'fingerprint': it['fp']}).encode()
        req = urllib.request.Request('https://api.acoustid.org/v2/lookup', data=data, headers={'User-Agent': 'my-music/1.0'})
        try:
            r = json.loads(urllib.request.urlopen(req, timeout=30).read())
        except urllib.error.HTTPError as e:
            r = {'http': e.code, 'body': e.read().decode()[:300]}
            print('   ERROR BODY:', r['body'])
        except Exception as e:
            r = {'exception': str(e)}
        res = r.get('results', [])
        print(it['name'], '| meta', meta, '| status', r.get('status'), r.get('error'), '| results', len(res),
              '| top', [(round(x.get('score', 0), 2), len(x.get('recordings', []) or [])) for x in res[:3]])
        if res and res[0].get('recordings'):
            rec = res[0]['recordings'][0]
            print('   ->', rec.get('title'), [a.get('name') for a in rec.get('artists', [])])
