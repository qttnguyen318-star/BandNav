# Sinh 11 biểu tượng ngã rẽ (trắng trên nền trong suốt) + icon app. Chạy: python3 make_icons.py
from PIL import Image, ImageDraw
import math
S = 96; K = 4; W = S*K
def canvas(): 
    im = Image.new("RGBA", (W, W), (0,0,0,0)); return im, ImageDraw.Draw(im)
def line(d, pts, w=9):
    pts=[(x*K,y*K) for x,y in pts]
    d.line(pts, fill="white", width=w*K, joint="curve")
    for x,y in (pts[0],pts[-1]): d.ellipse([x-w*K/2,y-w*K/2,x+w*K/2,y+w*K/2], fill="white")
def head(d, tip, ang, size=20):
    # tam giác mũi tên tại tip, hướng ang (độ, 0 = lên, theo chiều kim đồng hồ)
    a=math.radians(ang); fx,fy=math.sin(a),-math.cos(a); px,py=-fy,fx
    tx,ty=tip; base=(tx-fx*size, ty-fy*size)
    pts=[(tx,ty),(base[0]+px*size*.8,base[1]+py*size*.8),(base[0]-px*size*.8,base[1]-py*size*.8)]
    d.polygon([(x*K,y*K) for x,y in pts], fill="white")
def save(name, im): im.resize((S,S), Image.LANCZOS).save(f"src/common/{name}.png")

def straight():
    im,d=canvas(); line(d,[(48,86),(48,30)]); head(d,(48,8),0,24); return im
def turn(ang_end, bend_x, sharp=False):
    # đi lên rồi gấp sang trái/phải
    im,d=canvas(); sx=48; ex=bend_x
    if ang_end==90 or ang_end==-90:
        line(d,[(sx,88),(sx,52),(ex,52)] if False else [(48,88),(48,50),(ex,50)])
        head(d,(ex+(14 if ang_end>0 else -14),50),ang_end,24)
    return im
def slight(sign, ang):
    im,d=canvas(); mx=48+sign*22
    line(d,[(48,88),(48,56),(mx,28)]); head(d,(mx+sign*6,22),sign*ang,24); return im
def sharp(sign):
    im,d=canvas(); x0=34 if sign>0 else 62
    line(d,[(x0,90),(x0,34),(x0+sign*30,62)]); head(d,(x0+sign*40,72),180-sign*50,22); return im
def uturn():
    im,d=canvas(); line(d,[(66,88),(66,36)]); 
    pts=[(66,36)]+[(48+18*math.cos(math.radians(t)),36-18*math.sin(math.radians(t))) for t in range(0,181,12)]+[(30,36),(30,64)]
    line(d,pts); head(d,(30,80),180,22); return im
def roundabout():
    im,d=canvas(); line(d,[(48,92),(48,70)]); cx,cy,r=48,44,18
    d.ellipse([(cx-r)*K,(cy-r)*K,(cx+r)*K,(cy+r)*K], outline="white", width=8*K)
    line(d,[(66,44),(80,30)],7); head(d,(86,22),45,20); return im
def merge():
    im,d=canvas(); line(d,[(30,88),(30,60),(48,34)]); line(d,[(66,88),(66,60),(48,34)]); line(d,[(48,34),(48,24)]); head(d,(48,6),0,22); return im
def arrive():
    im,d=canvas(); line(d,[(32,90),(32,10)],8); d.polygon([(x*K,y*K) for x,y in [(34,12),(80,26),(34,44)]], fill="white"); return im

save("m0", straight())
save("m1", turn(-90, 12)); save("m2", turn(90, 84))
save("m3", slight(-1,45)); save("m4", slight(1,45))
save("m5", sharp(-1)); save("m6", sharp(1))
save("m7", uturn()); save("m8", roundabout()); save("m9", merge()); save("m10", arrive())
# icon app 96x96: nền tím, mũi tên trắng
ic=Image.new("RGBA",(S,S),(150,110,220,255)); a=Image.open("src/common/m2.png"); ic.alpha_composite(a); ic.save("src/common/icon.png")
