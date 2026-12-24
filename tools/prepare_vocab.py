"""Build offline exam vocabulary from ECDICT, WordNet and attributed Tatoeba sentences."""
import argparse,bz2,csv,json,pathlib,sys,collections,re,zipfile
from itertools import chain
ROOT=pathlib.Path(__file__).resolve().parents[1]
OUT=ROOT/"app/src/main/assets"
def num(s): return int(s or 0)
def rank(row):
    # Missing frequency does not prove low-frequency usage; BNC is a fallback.
    return num(row["frq"]) or num(row["bnc"]) or 9999999
def tokens(s):return tuple(re.findall(r"[a-z]+(?:['-][a-z]+)*",s.lower()))
def clean(s):
    return (s or "").replace("\\n","\n").strip()
def load_books(path,gre_mode):
    rows=list(csv.DictReader(path.open(encoding="utf-8-sig",newline="")))
    out={}
    for key,tag in (("high_school","gk"),("gre","gre")):
        items={r["word"].strip().casefold():r for r in rows if tag in r["tag"].split() and clean(r["translation"])}
        raw=len(items)
        if key=="high_school":
            items={w:r for w,r in items.items() if "zk" not in r["tag"].split()}
        else:
            if gre_mode=="global": items={w:r for w,r in items.items() if not 0<num(r["frq"])<=5000}
            else:
                # Remove 5,000 of the original GRE entries by available corpus-frequency rank.
                items=dict(sorted(items.items(),key=lambda p:(rank(p[1]),p[0]))[5000:])
        out[key]=dict(sorted(items.items(),key=lambda p:(rank(p[1]),p[0])))
        print(key,raw,"->",len(items))
    return out

# Treat only recognized ECDICT inflections as exact lexical alternatives.
def forms(row):
    word=row["word"].strip().lower()
    a={tokens(word)}
    for pair in row.get("exchange","").split("/"):
        if ":" in pair:
            k,v=pair.split(":",1)
            if k in ("p","d","i","3","r","t","s"):
                for x in v.split(","):a.add(tokens(x))
    return {x for x in a if x and len(x)<=5}
BAD=re.compile(r"\b(?:fuck\w*|shit\w*|bitch\w*|rape\w*|sex\w*|porn\w*|nigger\w*|suicide\w*|murder\w*|kill\w*|nazi\w*|terroris\w*)\b",re.I)
def acceptable(s):
    t=tokens(s)
    return 4<=len(t)<=25 and len(s)<=190 and bool(re.match(r"^[A-Za-z]",s)) and not BAD.search(s) and not re.search(r"https?://|[<>\[\]{}]|\\",s)
def score(s,exact,source,author=""):
    t=tokens(s)
    return (abs(len(t)-10)+ (0 if exact else 5)+(0 if s[0].isupper() else 2)+(0 if s.endswith((".","!","?")) else 1)
            +(2 if '?' in s or '!' in s else 0)+(3 if re.search(r"\b(?:Tom|Mary)\b",s) else 0)
            +(2 if source=="wordnet" else 0)+(0 if author=="CK" else 1))

def make_examples(rows,tatoeba,wn):
    by_form=collections.defaultdict(set); nforms=set()
    for word,r in rows.items():
        for f in forms(r):by_form[f].add(word);nforms.add(len(f))
    best={}
    def consider(s,source,author="",sid=""):
        s=s.strip()
        if not acceptable(s):return
        t=tokens(s)
        matches=set()
        for size in nforms:
            for i in range(len(t)-size+1):matches.update(by_form.get(t[i:i+size],()))
        for word in matches:
            exact=any(t[i:i+len(tokens(word))]==tokens(word) for i in range(len(t)-len(tokens(word))+1))
            sc=score(s,exact,source,author)
            # Deterministic tie-break, keep verbatim sentence for attribution.
            v=(sc,s,source,author,sid)
            if word not in best or v<best[word]:best[word]=v
    if wn:
        with zipfile.ZipFile(wn) as z:
            (OUT/"WORDNET-LICENSE.txt").write_bytes(z.read("wordnet/LICENSE"))
            for name in ("noun","verb","adj","adv"):
                for line in z.read("wordnet/data."+name).decode("utf-8").splitlines():
                    if "|" not in line:continue
                    gloss=line.split("|",1)[1]
                    for ex in re.findall(r'"([^"]+)"',gloss):consider(ex,"wordnet","Princeton WordNet 3.0")
    if tatoeba:
        with bz2.open(tatoeba,"rt",encoding="utf-8") as f:
            for line in f:
                arr=line.rstrip("\n").split("\t")
                if len(arr)<6 or arr[1]!="eng" or not arr[3] or arr[3]=="\\N":continue
                consider(arr[2],"tatoeba",arr[3],arr[0])
    return best
def main():
    p=argparse.ArgumentParser()
    p.add_argument("ecdict",type=pathlib.Path)
    p.add_argument("--tatoeba",type=pathlib.Path,required=True,help="English detailed TSV (bz2)")
    p.add_argument("--wordnet",type=pathlib.Path,required=True)
    p.add_argument("--gre-mode",choices=("global","focus"),default="global")
    p.add_argument("--cached-examples",type=pathlib.Path)
    args=p.parse_args()
    books=load_books(args.ecdict,args.gre_mode)
    rows={w:r for b in books.values() for w,r in b.items()}
    if args.cached_examples and args.cached_examples.exists():
        ex=json.loads(args.cached_examples.read_text())
    else:
        ex=make_examples(rows,args.tatoeba,args.wordnet)
        if args.cached_examples:args.cached_examples.write_text(json.dumps(ex,ensure_ascii=False))
    for key,book in books.items():
        data=[]
        for w,r in book.items():
            _,example,src,author,sid=ex.get(w,(0,"","","",""))
            data.append({"word":r["word"].strip(),"phonetic":clean(r["phonetic"]),"zh":clean(r["translation"]),"en":clean(r["definition"]),"example":example,"source":src,"author":author,"sentence_id":sid})
        (OUT/(key+".json")).write_text(json.dumps(data,ensure_ascii=False,separators=(",",":")),encoding="utf-8")
        count=sum(bool(x["example"]) for x in data)
        print(key, len(data), "examples",count,"missing",len(data)-count)
        (pathlib.Path("/tmp")/("missing_"+key+".txt")).write_text("\n".join(x["word"] for x in data if not x["example"]))
if __name__=="__main__":main()
