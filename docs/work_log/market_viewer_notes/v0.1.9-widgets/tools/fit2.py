import sys, math
from fontTools.ttLib import TTFont
f=TTFont(sys.argv[1]); cmap=f.getBestCmap(); hm=f['hmtx']; upm=f['head'].unitsPerEm
def em(t): return sum(hm[cmap[ord(c)]][0] for c in t)/upm
def sym(t,sp): return (em(t)*1.03 - 0.014*len(t))*sp
def med(t,sp): return em(t)*sp
WL=["VOO","QQQ","IBKR","NVDA","SPCX","AMD","AAPL","GOOG","AMZN","META","TSLA"]
# content: 0 glyph+price+%, 1 glyph+price, 2 tinted price, 3 tinted whole-dollar
def sess(c,sp):
    g=0.8*sp+2
    return {0:g+med("668.42",sp)+3+med("+0.14%",sp),1:g+med("668.42",sp),2:med("668.42",sp),3:med("668",sp)}[c]
# level: content, symbol, session, price, capFont, cap, capH, sparkW, sparkH, g1,g2,g3
S=[(0,14,10.5,13,10,48,15.5,28,16,4,6,6),(1,14,10.5,13,10,48,15.5,28,16,4,6,6),(2,14,10.5,13,10,48,15.5,28,16,4,6,6),
   (2,13,10,12.5,9.5,44,15,28,16,3,4,4),(2,12,9.5,12,9,40,15,28,16,2,3,3),(2,11,9,11,8.5,35,14,24,15,2,2,3),(3,10.5,9.5,10.5,9,33,14,20,14,2,2,3)]
def M(large,W):
    col0=(68 if W>=290 else 62) if large else (64 if W>=290 else 60)
    sp0=(58 if W>=330 else 50) if large else (56 if W>=330 else 48)
    p=14 if large else 13.5
    return [(0,15,11.5,p,0,col0,0,sp0,0,6,8,8),(1,15,11.5,p,0,col0,0,sp0,0,6,8,8),(2,15,11.5,p,0,col0,0,sp0,0,6,8,8),
            (2,14,11,p-.5,0,col0-4,0,sp0,0,6,6,6),(2,13,10.5,p-1,0,col0-8,0,44,0,4,6,6),(2,13,10,p-1,0,col0-10,0,40,0,4,4,4)]
def run(size,W,wl=WL,noprint=False):
    h=(12 if W<155 else 13) if size=='S' else (12 if W<290 else 13)
    inner=W-2*h
    levels=S if size=='S' else M(size=='L',W)
    for i,l in enumerate(levels):
        c,ss,se,pr,cf,cap,ch,sw,sh,g1,g2,g3=l
        col=max(cap,med("669.37",pr)) if size=='S' else cap
        sc=0 if noprint else math.ceil(sess(c,se))
        gg1=0 if noprint else g1
        slot=inner-sc-gg1-g2-sw-g3-col
        need=max(sym(t,ss) for t in wl)
        if slot>=need: return dict(L=i,inner=inner,h=h,sessCol=sc,symSlot=round(slot,1),need=round(need,1),spark=sw,col=round(col,1),sym=ss,sess=se,price=pr)
    return None
for size,ds in {'S':[168,196,152,132,200,240],'M':[336,344,396,312,268],'L':[336,344,396,312,268]}.items():
    for W in ds:
        print(size,W,run(size,W)," | no-print:",run(size,W,noprint=True)['L'])
