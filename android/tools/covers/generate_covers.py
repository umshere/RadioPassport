#!/usr/bin/env python3
"""Deterministic Elsewhere sleeve press. Requires Pillow; run from repo root.

  python3 android/tools/covers/generate_covers.py --round r1
  python3 android/tools/covers/generate_covers.py
  python3 android/tools/covers/test_generate_covers.py

Each cover is rendered at 512px, seeded by its slug, then saved as optimized
WebP. The final invocation updates drawable-nodpi and the labelled sheet.
"""
from __future__ import annotations

import argparse
import math
import random
from pathlib import Path
from PIL import Image, ImageColor, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/res/drawable-nodpi"
SHEET = Path(__file__).resolve().parent
N = 512
INK = "#0C0B09"; BONE = "#E8DFD0"; GOLD = "#C6A56A"; TEAL = "#7EB8B4"
EMBER = "#E07840"; RED = "#C73A3A"; HONEY = "#E3B76B"; VIOLET = "#A79BEC"
WINE = "#783F38"; MOSS = "#375345"; SAND = "#E6D8B9"; PLUM = "#1B1530"
UMBER = "#241C16"; PINK = "#E84C8C"
PALETTE = {"ink": INK, "bone": BONE, "gold": GOLD, "teal": TEAL, "ember": EMBER,
           "lacquer": RED, "honey": HONEY, "violet": VIOLET, "wine": WINE,
           "moss": MOSS, "sand": SAND, "plum": PLUM, "umber": UMBER, "pink": PINK}
GENRES = ["pop", "rock", "electronic", "jazz", "hiphop-rnb", "oldies", "classical", "folk",
          "film", "eclectic", "country", "metal", "latin", "punk", "christian", "trance"]

def font(size: int, serif=False):
    candidates = (["/System/Library/Fonts/Supplemental/Georgia.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf"]
                  if serif else ["/System/Library/Fonts/Supplemental/Arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"])
    for path in candidates:
        try: return ImageFont.truetype(path, size)
        except OSError: pass
    return ImageFont.load_default()

def polygon(d, pts, fill): d.polygon(pts, fill=fill)
def line(d, pts, fill, width=3): d.line(pts, fill=fill, width=width, joint="curve")
def ellipse(d, box, fill=None, outline=None, width=2): d.ellipse(box, fill=fill, outline=outline, width=width)

def grid(d, box, step, color, width=1):
    """Draw a regular mathematical grid clipped naturally by the supplied bounds."""
    x0,y0,x1,y1=box
    for x in range(x0,x1,step): line(d,[(x,y0),(x,y1)],color,width)
    for y in range(y0,y1,step): line(d,[(x0,y),(x1,y)],color,width)

def halftone(im, box, color, step=13, radius=2, angle=0, opacity=255):
    """Clipped print dots; offset angle creates deliberate overprint."""
    layer = Image.new("RGBA", im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(layer)
    x0,y0,x1,y1=box
    for y in range(y0, y1, step):
        for x in range(x0, x1, step):
            d.ellipse((x-radius,y-radius,x+radius,y+radius), fill=ImageColor.getrgb(color)+(opacity,))
    mask=Image.new("L", im.size); ImageDraw.Draw(mask).rectangle(box, fill=255)
    im.alpha_composite(Image.composite(layer, Image.new("RGBA", im.size), mask))

def grain(im, seed, amount=1700):
    rng=random.Random(seed); pix=im.load()
    for _ in range(amount):
        x=rng.randrange(N); y=rng.randrange(N); r,g,b,a=pix[x,y]
        v=rng.choice((-8,-5,5,8)); pix[x,y]=(max(0,min(255,r+v)),max(0,min(255,g+v)),max(0,min(255,b+v)),a)

def base(color): return Image.new("RGBA", (N,N), color)

def art(slug, idx):
    seed=sum((i+1)*ord(c) for i,c in enumerate(slug)); rng=random.Random(seed)
    im=base(INK); d=ImageDraw.Draw(im)
    # The silhouettes and pattern grammar are deliberately authored per sleeve.
    if slug == "pop":
        im=base(PLUM); d=ImageDraw.Draw(im)
        ellipse(d,(-142,-70,400,470),HONEY); ellipse(d,(-95,-18,348,420),PINK)
        polygon(d,[(275,-30),(560,18),(360,550),(72,500)],RED)
        halftone(im,(22,32,287,436),INK,12,2); d=ImageDraw.Draw(im)
        line(d,[(0,430),(175,342),(512,430)],BONE,7)
    elif slug == "rock":
        im=base(INK); d=ImageDraw.Draw(im)
        # A cropped neck crashes into a broad, halftone guitar body.
        polygon(d,[(-100,220),(118,136),(301,206),(247,498),(92,580),(-80,490)],WINE)
        ellipse(d,(-20,279,145,445),INK,outline=BONE,width=5)
        polygon(d,[(350,-80),(460,-28),(222,590),(110,548)],BONE)
        polygon(d,[(385,-48),(410,-38),(175,566),(149,555)],GOLD)
        for i in range(9):
            t=i/8; x=362-205*t; y=0+520*t
            line(d,[(x-36,y-8),(x+80,y+38)],INK,5)
            line(d,[(x-31,y-11),(x+86,y+34)],RED,2)
        for x,y,r in [(90,105,47),(150,380,28),(35,285,13)]: ellipse(d,(x-r,y-r,x+r,y+r),None,EMBER,4)
        halftone(im,(0,225,165,500),BONE,10,2,opacity=155)
    elif slug == "electronic":
        im=base("#101C20"); d=ImageDraw.Draw(im)
        grid(d,(36,22,512,512),34,"#25454A",1)
        pts=[]
        for x in range(-5,520,3):
            y=250+70*math.sin(x*.031)+33*math.sin(x*.093)
            pts.append((x,int(y)))
        line(d,pts,TEAL,6); line(d,[(x,y-8) for x,y in pts],GOLD,2)
        for x in range(46,490,72): ellipse(d,(x-5,70,x+5,80),EMBER)
        polygon(d,[(0,410),(512,343),(512,512),(0,512)],"#17272A")
    elif slug == "jazz":
        im=base("#202019"); d=ImageDraw.Draw(im)
        # Oversized trumpet bell, cropped at the right edge.
        polygon(d,[(69,246),(300,226),(350,165),(553,86),(553,252),(350,324),(300,282),(64,292)],RED)
        polygon(d,[(60,238),(292,218),(342,157),(545,78),(545,244),(342,316),(292,274),(55,284)],GOLD)
        ellipse(d,(285,196,356,298),BONE); ellipse(d,(304,215,343,280),WINE)
        line(d,[(48,247),(290,247)],BONE,13); line(d,[(142,245),(142,188),(161,188)],BONE,8)
        for x in (166,207,248): line(d,[(x,231),(x,204)],RED,5)
        halftone(im,(0,0,210,205),BONE,15,2)
        d=ImageDraw.Draw(im); polygon(d,[(0,366),(512,314),(512,346),(0,398)],WINE)
    elif slug == "hiphop-rnb":
        im=base("#241C16"); d=ImageDraw.Draw(im)
        # Offset vinyl makes room for the tonearm and a dense sound-system equalizer.
        ellipse(d,(-150,44,330,524),"#12100D")
        for r in range(76,251,12): ellipse(d,(90-r,284-r,90+r,284+r),None,"#574632",2)
        ellipse(d,(38,232,142,336),GOLD); ellipse(d,(73,267,107,301),INK)
        # turntable tonearm with pink-red registration shadow
        line(d,[(354,60),(412,82),(382,206),(292,280)],PINK,11)
        line(d,[(349,55),(406,78),(376,202),(286,276)],BONE,7)
        for i,h in enumerate([64,108,82,138,96,121,74]):
            x=45+i*28; polygon(d,[(x,480-h),(x+16,480-h),(x+16,480),(x,480)],TEAL if i%2 else EMBER)
    elif slug == "oldies":
        im=base("#E0D3B7"); d=ImageDraw.Draw(im)
        # Broadcast receiver dial: horizontal frequency scale, not another record.
        polygon(d,[(0,0),(512,0),(512,512),(0,512)],"#354237")
        polygon(d,[(0,0),(512,0),(512,106),(0,166)],SAND)
        for y in range(196,405,26): line(d,[(34,y),(478,y-19)],"#786849",2)
        for x in range(48,481,20):
            line(d,[(x,183),(x-4,214 if x%4 else 228)],BONE if x%4 else HONEY,2)
        polygon(d,[(144,187),(164,187),(293,375),(273,375)],RED)
        ellipse(d,(238,326,342,430),HONEY); ellipse(d,(258,346,322,410),UMBER)
        # Inset speaker grille and thin anodized frame.
        for y in range(32,148,14): line(d,[(42,y),(470,y)],"#B8A985",2)
        line(d,[(22,174),(488,174)],BONE,4)
    elif slug == "classical":
        im=base(SAND); d=ImageDraw.Draw(im)
        # Warm score paper with elastic staff lines and inked noteheads.
        for y in (145,163,181,199,217):
            pts=[(x,int(y+9*math.sin(x/66+y))) for x in range(-10,535,5)]; line(d,pts,UMBER,3)
        for x,y in [(60,198),(137,171),(213,225),(297,153),(372,190),(452,165)]:
            ellipse(d,(x-14,y-10,x+14,y+10),UMBER)
            line(d,[(x+12,y),(x+12,y-105)],UMBER,4)
        polygon(d,[(0,0),(150,0),(0,280)],WINE)
        for r in range(1,6): line(d,[(0,285+r*14),(512,285+r*14)],"#B8A77F",1)
    elif slug == "folk":
        im=base("#26352A"); d=ImageDraw.Draw(im)
        line(d,[(40,520),(212,333),(302,225),(455,52)],SAND,13)
        for x,y,ang in [(112,440,-1),(192,357,1),(260,276,-1),(338,195,1),(395,120,-1)]:
            # carved leaf pairs
            for side in (-1,1):
                ox=x+side*42; oy=y-side*26
                ellipse(d,(ox-35,oy-18,ox+35,oy+18),MOSS if side<0 else WINE,outline=SAND,width=2)
                line(d,[(x,y),(ox,oy)],SAND,2)
        halftone(im,(300,0,512,218),HONEY,14,2,opacity=180)
        d=ImageDraw.Draw(im); polygon(d,[(0,0),(145,0),(0,145)],HONEY)
    elif slug == "film":
        im=base(PLUM); d=ImageDraw.Draw(im)
        # Filmstrip frame and an angled beam with a hard-edged sun.
        polygon(d,[(0,0),(192,0),(512,365),(512,512),(384,512),(0,140)],"#392342")
        polygon(d,[(0,0),(120,0),(512,425),(512,512),(463,512),(0,64)],"#715144")
        for y in range(24,512,58):
            for x in (22,474): ellipse(d,(x,y,x+17,y+17),HONEY)
        ellipse(d,(255,214,385,344),EMBER); ellipse(d,(276,235,365,324),HONEY)
        line(d,[(203,0),(203,512)],BONE,4); line(d,[(0,203),(512,203)],BONE,4)
    elif slug == "eclectic":
        im=base("#D9C9AA"); d=ImageDraw.Draw(im)
        polygon(d,[(0,0),(260,0),(110,235),(0,235)],RED)
        ellipse(d,(192,48,492,348),TEAL); ellipse(d,(267,123,417,273),INK)
        polygon(d,[(0,265),(257,265),(257,512),(0,512)],VIOLET)
        polygon(d,[(256,256),(512,256),(512,512)],HONEY)
        polygon(d,[(65,304),(209,448),(65,448)],PLUM)
        for x in range(286,512,17): line(d,[(x,287),(x,512)],"#A57D3D",2)
        halftone(im,(0,0,245,225),INK,12,2,opacity=155)
    elif slug == "country":
        im=base("#A7633F"); d=ImageDraw.Draw(im)
        for i in range(7):
            y=72+i*18; line(d,[(0,y),(512,y+int(12*math.sin(i)))],"#C78456",2)
        ellipse(d,(248,120,418,290),HONEY)
        for y in range(150,280,24): line(d,[(270,y),(395,y)],EMBER,5)
        polygon(d,[(0,302),(512,276),(512,512),(0,512)],MOSS)
        line(d,[(0,346),(512,324)],UMBER,9)
        for x in range(38,530,70): line(d,[(x,319),(x,421)],UMBER,7)
        line(d,[(0,398),(512,376)],SAND,5)
    elif slug == "metal":
        im=base("#15151A"); d=ImageDraw.Draw(im)
        polygon(d,[(0,0),(148,0),(512,396),(512,512),(427,512)],"#3B3C43")
        polygon(d,[(0,88),(75,0),(350,512),(266,512)],"#24252B")
        polygon(d,[(340,-20),(377,0),(0,502),(0,444)],BONE)
        polygon(d,[(375,0),(402,0),(30,512),(0,512)],RED)
        polygon(d,[(512,120),(512,190),(125,512),(67,512)],"#77777B")
        halftone(im,(0,0,200,185),BONE,11,2,opacity=180)
    elif slug == "latin":
        im=base(WINE); d=ImageDraw.Draw(im)
        cx,cy=250,260
        for i in range(16):
            a=2*math.pi*i/16; x=cx+145*math.cos(a); y=cy+145*math.sin(a)
            ellipse(d,(x-42,y-16,x+42,y+16),[HONEY,TEAL,EMBER,SAND][i%4])
        ellipse(d,(cx-52,cy-52,cx+52,cy+52),INK); ellipse(d,(cx-26,cy-26,cx+26,cy+26),HONEY)
        for a in range(0,360,15):
            rad=math.radians(a); line(d,[(cx+70*math.cos(rad),cy+70*math.sin(rad)),(cx+200*math.cos(rad),cy+200*math.sin(rad))],"#9A5A47",2)
    elif slug == "punk":
        im=base("#DDD2BD"); d=ImageDraw.Draw(im)
        # Collaged torn strips, harsh black photocopy and offset hot pink.
        strips=[([(-10,58),(410,24),(512,58),(500,132),(118,166),(-5,128)],INK),
                ([(4,192),(512,147),(518,227),(368,270),(-8,256)],PINK),
                ([(-10,344),(177,300),(520,341),(512,414),(62,455),(-5,418)],INK)]
        for pts,c in strips:
            polygon(d,pts,c); pts2=[(x+5,y+7) for x,y in pts]; polygon(d,pts2,RED if c==INK else BONE)
        for y in (63,198,340):
            for x in range(-5,520,20): line(d,[(x,y),(x+8,y+33)],BONE if y!=198 else INK,3)
        for i in range(14):
            x=rng.randrange(512); y=rng.randrange(512); line(d,[(x,y),(x+rng.randrange(-34,35),y+18)],UMBER,2)
    elif slug == "christian":
        im=base("#22202A"); d=ImageDraw.Draw(im)
        # Asymmetric lit lancet and engraved radial hatch marks.
        polygon(d,[(132,512),(132,242),(138,180),(184,116),(254,55),(318,118),(364,183),(370,242),(370,512)],"#6A6049")
        polygon(d,[(165,512),(165,240),(174,184),(222,126),(254,100),(286,126),(333,184),(337,240),(337,512)],"#D3B779")
        polygon(d,[(204,512),(204,241),(208,198),(254,145),(295,198),(300,241),(300,512)],"#342C2C")
        for x in range(0,512,17): line(d,[(254,0),(x,145)],"#81745C",1)
        line(d,[(254,183),(254,357)],BONE,9); line(d,[(215,241),(293,241)],BONE,8)
    else: # trance
        im=base("#11131D"); d=ImageDraw.Draw(im)
        # Moire rosette: two frequencies, one shifted plate.
        for phase,color,width in [(0,TEAL,2),(0.11,VIOLET,2)]:
            for i in range(84):
                a=2*math.pi*i/84+phase; pts=[]
                for j in range(181):
                    t=j/180*2*math.pi
                    r=122+42*math.sin(11*t+a*3)+22*math.sin(17*t-a*2)
                    pts.append((int(256+r*math.cos(t)),int(256+r*math.sin(t))))
                line(d,pts,color,width)
        ellipse(d,(224,224,288,288),INK,outline=HONEY,width=3)
    # A true genre name is the cover's typographic voice. Placement, scale,
    # face, ink and rotation are deliberately different on every sleeve.
    titles = {
        "pop": ("POP", 22, 26, 78, BONE, -5, True),
        "rock": ("ROCK", 18, 24, 48, HONEY, -13, False),
        "electronic": ("ELECTRONIC", 24, 28, 30, BONE, 0, False),
        "jazz": ("JAZZ", 20, 22, 58, BONE, 0, True),
        "hiphop-rnb": ("R&B", 350, 24, 48, BONE, 8, False),
        "oldies": ("OLDIES", 24, 30, 48, INK, 0, True),
        "classical": ("CLASSICAL", 20, 426, 38, WINE, 0, True),
        "folk": ("FOLK", 22, 22, 48, HONEY, 4, True),
        "film": ("FILM", 24, 26, 52, BONE, 0, False),
        "eclectic": ("ECLECTIC", 278, 438, 27, INK, 0, False),
        "country": ("COUNTRY", 22, 24, 42, BONE, -3, True),
        "metal": ("METAL", 332, 24, 44, BONE, 38, False),
        "latin": ("LATIN", 20, 24, 44, SAND, 0, True),
        "punk": ("PUNK", 22, 16, 52, INK, -7, False),
        "christian": ("CHRISTIAN", 16, 20, 31, BONE, 0, True),
        "trance": ("TRANCE", 24, 430, 42, TEAL, 0, False),
    }
    word,x,y,sz,ink,angle,serif=titles[slug]
    type_layer=Image.new("RGBA",(N,N),(0,0,0,0)); td=ImageDraw.Draw(type_layer)
    # Two-colour letterpress on selected sleeves echoes the misregistered plates.
    shadow={"pop":"#C73A3A","jazz":"#C73A3A","folk":"#1B1530","film":"#C73A3A",
            "eclectic":"#C73A3A","metal":"#C73A3A","punk":"#E84C8C"}.get(slug)
    f=font(sz,serif)
    if shadow: td.text((x+3,y+3),word,font=f,fill=shadow)
    td.text((x,y),word,font=f,fill=ink,stroke_width=0)
    if angle:
        type_layer=type_layer.rotate(angle,resample=Image.Resampling.BICUBIC,center=(x+90,y+32))
    im.alpha_composite(type_layer)
    # Slight paper tooth across every image; seed and technique are repeatable.
    grain(im,seed,4600)
    return im.convert("RGB")

def main():
    p=argparse.ArgumentParser(); p.add_argument("--round",choices=["r1","final"]); args=p.parse_args()
    ims=[]
    for i,slug in enumerate(GENRES):
        img=art(slug,i); ims.append(img)
        if args.round != "r1":
            OUT.mkdir(parents=True,exist_ok=True)
            img.save(OUT/f"genre_{slug.replace('-', '_')}.webp", "WEBP", quality=82, method=6)
    sheet=Image.new("RGB",(4*300,4*334),"#0C0B09"); d=ImageDraw.Draw(sheet)
    for i,(slug,img) in enumerate(zip(GENRES,ims)):
        x=(i%4)*300+18; y=(i//4)*334+10
        sheet.paste(img.resize((264,264),Image.Resampling.LANCZOS),(x,y))
        d.text((x,y+272),slug.upper(),font=font(18),fill=BONE)
    filename="contact-sheet-r1.png" if args.round=="r1" else "contact-sheet.png"
    sheet.save(SHEET/filename,optimize=True)
    print(f"Rendered {len(ims)} covers to {SHEET/filename}")
    if args.round != "r1": print(f"WebP total: {sum(p.stat().st_size for p in OUT.glob('genre_*.webp'))} bytes")

if __name__=="__main__": main()
