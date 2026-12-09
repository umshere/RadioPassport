from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance

ROOT = Path(__file__).resolve().parents[3]
ART = Path(__file__).resolve().parent
SRC = ART / 'src-NOT-COMMITTED'
OUT = ROOT / 'app/src/main/res/drawable-nodpi'
SLUGS = ['pop','rock','electronic','jazz','hiphop-rnb','oldies','classical','folk','film','eclectic','country','metal','latin','punk','christian','trance']

def prepare(slug):
    im = Image.open(SRC / f'{slug}.png').convert('RGB')
    w,h=im.size
    side=min(w,h)
    im=im.crop(((w-side)//2,(h-side)//2,(w+side)//2,(h+side)//2))
    im=im.resize((512,512),Image.Resampling.LANCZOS)
    im=im.filter(ImageFilter.UnsharpMask(radius=0.65,percent=55,threshold=4))
    return im

def dest(slug): return OUT / f'genre_{slug.replace("-", "_")}.webp'

def encode(slug):
    im=prepare(slug)
    chosen=None
    for q in range(86,44,-1):
        p=dest(slug)
        im.save(p,'WEBP',quality=q,method=6)
        size=p.stat().st_size
        if 30_000 <= size <= 60_000:
            chosen=(q,size); break
        if size < 60_000 and (chosen is None or abs(size-45_000)<abs(chosen[1]-45_000)):
            chosen=(q,size)
    if not chosen:
        chosen=(q,dest(slug).stat().st_size)
    if not 30_000 <= chosen[1] <= 60_000:
        raise RuntimeError(f'{slug}: could not satisfy 30-60 KB target; got {chosen[1]} bytes at q{chosen[0]}')
    return chosen

def sheet(path):
    tile=256; label_h=30; pad=18; gap=18
    width=pad*2+4*(tile)+3*gap
    height=pad*2+4*(tile+label_h)+3*gap
    canvas=Image.new('RGB',(width,height),(12,11,9))
    d=ImageDraw.Draw(canvas)
    try: font=ImageFont.truetype('/System/Library/Fonts/Supplemental/Arial.ttf',15)
    except OSError: font=ImageFont.load_default()
    for i,slug in enumerate(SLUGS):
        x=pad+(i%4)*(tile+gap); y=pad+(i//4)*(tile+label_h+gap)
        im=prepare(slug).resize((tile,tile),Image.Resampling.LANCZOS)
        canvas.paste(im,(x,y))
        label=slug.upper().replace('-','-')
        d.text((x,y+tile+5),label,fill=(232,223,208),font=font)
    canvas.save(path,optimize=True)

if __name__=='__main__':
    for slug in SLUGS:
        q,n=encode(slug)
        print(f'{slug}: q{q} {n/1000:.1f} KB')
    total=sum(dest(s).stat().st_size for s in SLUGS)
    print(f'TOTAL: {total/1000:.1f} KB')
    sheet(ART/'contact-sheet.png')
