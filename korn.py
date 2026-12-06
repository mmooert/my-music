import json, urllib.request, io
from PIL import Image
def j(u): return json.load(urllib.request.urlopen(u))
want=['korn','life is peachy','follow the leader','issues','untouchables','see you on the other side']
r=j('https://itunes.apple.com/search?term=korn&entity=album&attribute=artistTerm&limit=200&country=us')['results']
aid=[a for a in r if a.get('artistName','').lower()=='korn'][0]['artistId']
albums=[a for a in j(f'https://itunes.apple.com/lookup?id={aid}&entity=album&limit=200&country=us')['results'] if a.get('wrapperType')=='collection']
print([a['collectionName'] for a in albums])
got=[]
for w in want:
    for a in albums:
        if a['collectionName'].lower().split(' (')[0].strip()==w:
            u=a['artworkUrl100'].replace('100x100bb','600x600bb')
            if u not in got: got.append(u); break
for a in sorted(albums,key=lambda a:-a.get('trackCount',0)):
    if len(got)>=4: break
    u=a['artworkUrl100'].replace('100x100bb','600x600bb')
    if u not in got: got.append(u)
print(got[:4]); assert len(got)>=4
c=Image.new('RGB',(1000,1000))
for i,u in enumerate(got[:4]):
    im=Image.open(io.BytesIO(urllib.request.urlopen(u).read())).convert('RGB').resize((500,500))
    c.paste(im,((i%2)*500,(i//2)*500))
c.save('korn_collage.jpg',quality=90)
