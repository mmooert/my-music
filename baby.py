import json, urllib.request
r=json.load(urllib.request.urlopen('https://itunes.apple.com/search?term=britney+spears+baby+one+more+time&entity=album&limit=25&country=us'))['results']
for a in r: print(a['artistName'],'|',a['collectionName'])
a=[a for a in r if a['artistName'].lower()=='britney spears' and a['collectionName'].lower().startswith('...baby one more time')][0]
open('baby.jpg','wb').write(urllib.request.urlopen(a['artworkUrl100'].replace('100x100bb','600x600bb')).read())
