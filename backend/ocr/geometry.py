import numpy as np
from PIL import Image,ImageOps
from .fusion import clamp

def bbox(poly):
    p=np.asarray(poly,dtype=float)
    return [float(p[:,0].min()),float(p[:,1].min()),float(p[:,0].max()),float(p[:,1].max())]

def crop(image,poly):
    # Rectify quadrilateral when possible; fallback to clipped AABB.
    import cv2
    a=np.asarray(poly,dtype=np.float32)
    # minAreaRect for detector polygons of >4 vertices.
    if len(a)!=4: a=cv2.boxPoints(cv2.minAreaRect(a))
    center=a.mean(axis=0)
    a=a[np.argsort(np.arctan2(a[:,1]-center[1],a[:,0]-center[0]))]
    a=np.roll(a,-np.argmin(a.sum(axis=1)),axis=0)
    w=max(2,round(max(np.linalg.norm(a[1]-a[0]),np.linalg.norm(a[2]-a[3]))))
    h=max(2,round(max(np.linalg.norm(a[2]-a[1]),np.linalg.norm(a[3]-a[0]))))
    dst=np.float32([[0,0],[w-1,0],[w-1,h-1],[0,h-1]])
    mat=cv2.getPerspectiveTransform(a,dst)
    arr=cv2.warpPerspective(np.asarray(image),mat,(w,h),borderMode=cv2.BORDER_REPLICATE)
    if h>w*1.6: arr=np.rot90(arr)
    return Image.fromarray(arr.copy())

def quality(image):
    # Size-normalized contrast and Laplacian variance; bounded heuristic.
    import cv2
    g=np.asarray(ImageOps.grayscale(image).resize((max(8,min(256,round(48*image.width/max(image.height,1)))),48)))
    sharp=float(cv2.Laplacian(g,cv2.CV_64F).var())
    contrast=float(np.std(g))
    return clamp(.6*sharp/(sharp+120)+.4*contrast/(contrast+25))

def title_indices(boxes):
    """Deterministic geometric heuristic, not a trained semantic classifier.
    Anchor on prominent line, then recursively add nearby similarly-sized,
    horizontally aligned boxes. No folder title or OCR text is consulted.
    """
    if not boxes: return []
    def h(b): return max(1,b[3]-b[1])
    def w(b): return max(1,b[2]-b[0])
    anchor=max(range(len(boxes)),key=lambda i:h(boxes[i])*w(boxes[i])**.5)
    selected={anchor}
    for _ in range(3):
        added=set()
        for i,b in enumerate(boxes):
            if i in selected: continue
            for j in selected:
                a=boxes[j]; overlap=max(0,min(a[2],b[2])-max(a[0],b[0]))/min(w(a),w(b))
                gap=max(0,max(a[1],b[1])-min(a[3],b[3]))
                baseline=abs((a[1]+a[3]-b[1]-b[3])/2)
                xgap=max(0,max(a[0],b[0])-min(a[2],b[2]))
                ratio=h(b)/h(boxes[anchor])
                if .45<=ratio<=2.1 and ((overlap>=.2 and gap<=.9*max(h(a),h(b))) or (baseline<.45*max(h(a),h(b)) and xgap<.8*max(h(a),h(b)))):
                    added.add(i);break
        if not added: break
        selected.update(added)
    # group by approximate row; sort within row left to right
    med=np.median([h(boxes[i]) for i in selected])
    return sorted(selected,key=lambda i:(round((boxes[i][1]+boxes[i][3])/2/max(med*.65,1)),boxes[i][0]))
