import json, urllib.request, io
from PIL import Image
want=['Korn','Life Is Peachy','Follow the Leader','Issues']
d=json.load(urllib.request.urlopen('https://api.deezer.com/search/album?q=artist:%22korn%22&limit=100'))
got={}
for a in d['data']:
    if a['artist']['name'].lower()!='korn': continue
    t=a['title'].strip()
    for w in want:
        if t.lower()==w.lower() and w not in got: got[w]=a['cover_xl']
print(got)
c=Image.new('RGB',(1000,1000))
for i,w in enumerate(want):
    im=Image.open(io.BytesIO(urllib.request.urlopen(got[w]).read())).convert('RGB').resize((500,500))
    c.paste(im,((i%2)*500,(i//2)*500))
c.save('korn_collage.jpg',quality=90)
