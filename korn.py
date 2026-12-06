import json, urllib.request, io
from PIL import Image
def j(u): return json.load(urllib.request.urlopen(u))
want=['korn','life is peachy','follow the leader','issues','untouchables','see you on the other side']
aid=max([a for a in j('https://api.deezer.com/search/artist?q=korn')['data'] if a['name'].lower()=='korn'],key=lambda a:a['nb_fan'])['id']
albums=j(f'https://api.deezer.com/artist/{aid}/albums?limit=200')['data']
print([a['title'] for a in albums])
got=[]
for w in want:
    for a in albums:
        if a['title'].lower().split(' (')[0].strip()==w and a['cover_xl'] not in got: got.append(a['cover_xl']); break
for a in albums:
    if len(got)>=4: break
    if a.get('record_type')=='album' and a['cover_xl'] not in got: got.append(a['cover_xl'])
print(got[:4])
assert len(got)>=4
c=Image.new('RGB',(1000,1000))
for i,u in enumerate(got[:4]):
    im=Image.open(io.BytesIO(urllib.request.urlopen(u).read())).convert('RGB').resize((500,500))
    c.paste(im,((i%2)*500,(i//2)*500))
c.save('korn_collage.jpg',quality=90)
