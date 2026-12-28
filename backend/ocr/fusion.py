"""Training-free fuzzy selection; pure Python, no deep learning imports."""
import math, unicodedata
from dataclasses import dataclass

@dataclass(frozen=True)
class Candidate:
    model: str
    text: str
    confidence: float

def normalize(text):
    # Case-insensitive, preserve Vietnamese accents, ignore punctuation.
    text = unicodedata.normalize("NFC", text).casefold()
    return " ".join("".join(c if c.isalnum() or unicodedata.category(c).startswith("M") else " " for c in text).split())

def edit_distance(a,b):
    prev=list(range(len(b)+1))
    for i,x in enumerate(a,1):
        cur=[i]
        for j,y in enumerate(b,1):
            cur.append(min(cur[-1]+1,prev[j]+1,prev[j-1]+(x!=y)))
        prev=cur
    return prev[-1]

def similarity(a,b):
    a,b=normalize(a),normalize(b)
    return 1-edit_distance(a,b)/max(len(a),len(b),1) if a and b else 0.0

def clamp(x):
    x=float(x)
    return min(1.0,max(0.0,x)) if math.isfinite(x) else 0.0

def memberships(x):
    x=clamp(x)
    return (max(0,1-2*x),1-abs(2*x-1),max(0,2*x-1))

def agreement(candidates,i):
    others=[similarity(candidates[i].text,c.text) for j,c in enumerate(candidates) if j!=i]
    return sum(others)/len(others) if others else 0.0

def fuzzy_score(conf, agree, quality, use_conf=True, use_agree=True, use_quality=True):
    # Zero-order Sugeno FIS. All 27 rules from confidence/consensus/quality
    # membership products; on poor crops, increase reliance on agreement.
    # If an input is ablated, remove its rule dimension/renormalize weights.
    cq=memberships(quality) if use_quality else (0,1,0)
    cc=memberships(conf) if use_conf else (0,1,0)
    ca=memberships(agree) if use_agree else (0,1,0)
    num=den=0.
    for i,ci in enumerate(cc):
        for j,aj in enumerate(ca):
            for k,qk in enumerate(cq):
                w=ci*aj*qk
                wc=[.30,.50,.70][k] if use_quality else .50
                wa=1-wc
                wc=wc if use_conf else 0.
                wa=wa if use_agree else 0.
                score=(wc*i/2+wa*j/2)/(wc+wa) if wc+wa else 0.
                num+=w*score; den+=w
    return num/den if den else 0.

def select(candidates,quality,method="fuzzy",calibrate=None):
    """Return selected Candidate, score dictionary. No ground truth is used."""
    candidates=list(candidates)
    if not candidates:
        return Candidate("none","",0.),{}
    cals=calibrate or (lambda name,c:clamp(c))
    scores={}
    for i,c in enumerate(candidates):
        conf=cals(c.model,c.confidence)
        agr=agreement(candidates,i)
        if not normalize(c.text):
            score=-1.0
        elif method=="confidence":
            score=conf
        elif method=="majority":
            # Exact normalized-string vote, then agreement as tie-break.
            score=sum(normalize(c.text)==normalize(x.text) for x in candidates)+agr/10
        elif method.startswith("fuzzy"):
            score=fuzzy_score(conf,agr,quality,method!="fuzzy_no_conf",method!="fuzzy_no_agree",method!="fuzzy_no_quality")
        else: raise ValueError(method)
        scores[c.model]=score
    best=max(candidates,key=lambda c:(scores[c.model],0.0 if method=="fuzzy_no_conf" else cals(c.model,c.confidence),-candidates.index(c)))
    return best,scores

def fit_rank_calibration(records):
    # Fit empirical distributions on VAL only, no ground truth, not probabilities.
    from collections import defaultdict
    out=defaultdict(list)
    for row in records:
        for c in row["candidates"]:
            if normalize(c["text"]): out[c["model"]].append(clamp(c["confidence"]))
    return {k:sorted(v) for k,v in out.items()}

def rank_calibrator(distributions):
    import bisect
    def f(model,value):
        xs=distributions.get(model,[])
        if len(xs)<5: return clamp(value)
        v=clamp(value)
        # Midrank ECDF prevents all tied scores getting rank=1.
        return (bisect.bisect_left(xs,v)+bisect.bisect_right(xs,v))/(2*len(xs))
    return f
