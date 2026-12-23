#!/usr/bin/env python3
"""The street behind the curtain: light with folds, a garbage truck facing left, the driver's arm. Drawn here, nothing borrowed."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
OUT=str(Path(__file__).resolve().parent.parent/"app/src/main/res/drawable-nodpi")+"/"
rng=np.random.default_rng(7); S=3
# light on cloth: 900 x 833, warm, folds, soft at every edge
W,H=900,833; x=np.linspace(0,1,W); f=np.zeros(W)
p=0
while p<1:
    w=rng.uniform(.035,.085); k=np.clip((x-p)/w,0,1); f+=np.where((x>=p)&(x<p+w),np.sin(np.pi*k)**.8*rng.uniform(.6,1),0); p+=w
f=.40+.60*f/f.max()
y=np.linspace(0,1,H)[:,None]
fold=np.stack([np.interp(x+.012*np.sin(3*t+1)*t,x,f) for t in y[:,0]])
ss=lambda u:np.clip(u,0,1)**2*(3-2*np.clip(u,0,1))
edge=ss(x/.03)*ss((1-x)/.05)*ss(y/.10)*ss((1-y)/.07)
pool=.62+.38*np.exp(-(((x-.45)/.55)**2+((y-.62)/.6)**2))
a=fold*edge*pool
weave=1+.035*np.sign(np.sin(x*W*np.pi/2))*np.sign(np.sin(y*H*np.pi/2)); a=np.clip(a*weave,0,1)
col=np.zeros((H,W,4),np.uint8); col[...,0]=255; col[...,1]=(226+14*pool).clip(0,255); col[...,2]=(172+30*pool).clip(0,255); col[...,3]=(a*235).astype(np.uint8)
Image.fromarray(col).save(OUT+'street_light.png',optimize=True)
# the truck: 2300 x 760, faces left. White = body.
TW,TH=2300,760; im=Image.new('L',(TW*S,TH*S),0); d=ImageDraw.Draw(im)
P=lambda pts,c=255:d.polygon([(int(a*S),int(b*S)) for a,b in pts],fill=c)
R=lambda x0,y0,x1,y1,r=0,c=255:d.rounded_rectangle([int(x0*S),int(y0*S),int(x1*S),int(y1*S)],int(r*S),fill=c)
C=lambda cx,cy,r,c=255:d.ellipse([int((cx-r)*S),int((cy-r)*S),int((cx+r)*S),int((cy+r)*S)],fill=c)
# cab
P([(118,150),(150,92),(190,78),(520,78),(548,96),(560,150),(560,620),(70,620),(62,560),(66,430),(84,330)])
R(40,560,120,640,14); R(60,610,640,650,8)                       # bumper, frame
P([(150,320),(172,176),(186,150),(228,150),(228,320)],0)           # windscreen seen from the side
P([(252,150),(420,150),(438,166),(438,320),(252,320)],0)           # side window
R(96,120,120,300,8); R(80,170,112,262,10)                          # mirror
C(330,226,44); P([(268,322),(286,280),(312,262),(352,262),(392,286),(410,322)]); P([(290,214),(368,196),(374,212),(286,230)]) # driver, cap
R(250,300,300,322,4)
# stack and gap
R(586,20,612,600,8); P([(586,24),(566,4),(588,0),(612,24)]); R(578,120,620,300,10); R(560,560,680,640,6)
# body with ribs, a rounded hopper behind
P([(672,60),(1900,44),(1968,60),(2090,150),(2150,300),(2160,520),(2120,610),(672,610)])
for r in range(760,1880,148): R(r,30,r+16,612,3)
R(700,610,2140,644,4); R(2150,360,2200,560,14); C(2175,350,20)
for cx in(250,900,1060,1780): C(cx,668,92)
m=im.resize((TW,TH),Image.LANCZOS).filter(ImageFilter.GaussianBlur(2.2)); z=np.zeros((TH,TW,4),np.uint8); z[...,3]=np.asarray(m); Image.fromarray(z).save(OUT+'street_truck.png',optimize=True)
# the arm: 200 x 420, shoulder at (100,400), hand up
AW,AH=220,430; im=Image.new('L',(AW*S,AH*S),0); d=ImageDraw.Draw(im)
def cap(a,b,r0,r1):
    a,b=np.array(a,float),np.array(b,float); v=(b-a)/np.linalg.norm(b-a); n=np.array([-v[1],v[0]]); P([a+n*r0,b+n*r1,b-n*r1,a-n*r0]); C(*a,r0); C(*b,r1)
cap((110,400),(107,262),25,20); cap((107,262),(109,118),20,13)     # sleeve, forearm
R(88,214,129,229,5)                                               # cuff
h=lambda x,y:(110+(x-110)*.76,125+(y-165)*.76)                    # the hand is as big as his head
P([h(*q) for q in [(80,164),(70,104),(86,80),(134,78),(150,102),(138,164)]]); C(*h(110,120),36*.76); C(*h(109,158),27*.76)
for q,r,r0,r1 in [((86,100),(70,42),12,9.5),((103,90),(97,22),12.5,10),((121,90),(125,24),12.5,10),((137,102),(154,48),11.5,9),((86,140),(42,104),14,10)]: cap(h(*q),h(*r),r0*.76,r1*.76)
m=im.resize((AW,AH),Image.LANCZOS).filter(ImageFilter.GaussianBlur(1.8)); z=np.zeros((AH,AW,4),np.uint8); z[...,3]=np.asarray(m); Image.fromarray(z).save(OUT+'street_arm.png',optimize=True)
