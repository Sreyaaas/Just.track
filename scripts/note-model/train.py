import csv, random, re, struct, base64, math, sys
import numpy as np
from scipy.sparse import csr_matrix
from sklearn.linear_model import LogisticRegression
sys.path.insert(0, "."); from curated import KINDS

D = 1 << 14
CAP = int(next((a[4:] for a in sys.argv if a.startswith("cap=")), 400))
WW = float(next((a[3:] for a in sys.argv if a.startswith("ww=")), 0.3))
random.seed(7)

def norm(s):
    s = re.sub(r"[^a-z0-9]+", " ", s.lower()).strip()
    return [t for t in s.split() if not t.isdigit()]

def fnv(s):
    h = 0x811C9DC5
    for b in s.encode("utf-8"):
        h ^= b
        h = (h * 0x01000193) & 0xFFFFFFFF
    return h

def feats(text):
    toks = norm(text)
    out = {}
    def add(f):
        i = fnv(f) % D
        out[i] = out.get(i, 0) + 1
    for t in toks:
        add("w|" + t)
        p = "<" + t + ">"
        for n in (3, 4, 5):
            for i in range(len(p) - n + 1):
                add("c|" + p[i:i + n])
    for a, b in zip(toks, toks[1:]):
        add("b|" + a + "_" + b)
    z = math.sqrt(sum(v * v for v in out.values())) or 1.0
    return {k: v / z for k, v in out.items()}

def typo(s):
    if len(s) < 5: return s
    i = random.randrange(1, len(s) - 1)
    r = random.random()
    if r < .33: return s[:i] + s[i + 1:]
    if r < .66: return s[:i] + s[i + 1] + s[i] + s[i + 2:]
    return s[:i] + s[i] + s[i:]

WIKI = {
    "food": ["dishes.csv", "dishes2.csv"], "snacks": ["snacks.csv"], "health": ["drugs_in.csv"],
    "drinks": ["drinks.csv"], "clothes": ["clothing.csv"], "sports": ["sportsequip.csv"],
    "household": ["homeapp.csv", "furniture.csv", "tools.csv"], "tech": ["phones.csv", "electronics.csv"],
    "groceries": ["vegetable.csv", "spices.csv"], "toiletry": ["cosmetics.csv"],
}
def wiki(fn):
    out = []
    for row in list(csv.reader(open(fn, encoding="utf-8")))[1:]:
        l = row[0].strip()
        if re.fullmatch(r"[A-Za-z][A-Za-z0-9 '&.-]{2,28}", l) and len(l.split()) <= 3:
            out.append(l)
    return out

labels = sorted(KINDS)
train, test = [], []
for k in labels:
    items = sorted(set(x.lower() for x in KINDS[k]))
    random.shuffle(items)
    cut = max(2, len(items) // 8)
    held, keep = items[:cut], items[cut:]
    if "--all" in sys.argv: keep = items
    test += [(h, k) for h in held]
    for it in keep:
        train += [(it, k)] * 3 + [(typo(it), k), (typo(it), k)]
wc = 0
wtrain = []
for k, fns in WIKI.items():
    pool = sorted(set(l for fn in fns for l in wiki(fn)))
    random.shuffle(pool)
    for l in pool[:CAP]:
        wtrain.append((l, k)); wc += 1
n_cur = len(train)
train += wtrain
print("train", len(train), "wiki", wc, "held", len(test))

def mat(rows):
    data, ind, ptr = [], [], [0]
    for t, _ in rows:
        f = feats(t)
        ind += list(f); data += list(f.values()); ptr.append(len(ind))
    return csr_matrix((data, ind, ptr), shape=(len(rows), D))

X = mat(train); y = np.array([labels.index(k) for _, k in train])
clf = LogisticRegression(C=20, max_iter=3000, multi_class="multinomial")
sw = np.array([1.0] * n_cur + [WW] * (len(train) - n_cur))
clf.fit(X, y, sample_weight=sw)

W = clf.coef_; B = clf.intercept_
scales = np.abs(W).max(axis=1) / 127.0
Q = np.round(W / scales[:, None]).astype(np.int8)

def predict(text):
    f = feats(text)
    s = B.copy()
    for i, v in f.items():
        s += Q[:, i] * scales * v
    p = np.exp(s - s.max()); p /= p.sum()
    j = int(p.argmax()); return labels[j], float(p[j])

ok = sum(predict(t)[0] == k for t, k in test)
print(f"held-out curated accuracy: {ok}/{len(test)} = {ok/len(test):.1%}")

REAL = [("logitec mx master", "tech"), ("logitech mx master 3s", "tech"), ("biriyani", "food"), ("chicken biriyani with rahul", "food"),
        ("orange lays", "snacks"), ("scissors", "household"), ("masking tape", "household"), ("scissors and masking tape", "household"),
        ("shampoo", "toiletry"), ("toothpaste", "toiletry"), ("dolo 650 tablets", "health"), ("pharmacy", "health"),
        ("uber to office", "transport"), ("rapido", "transport"), ("petrol", "fuel"), ("swiggy dinner", "food"),
        ("zepto vegetables", "groceries"), ("boat earbuds", "tech"), ("type c charger", "tech"), ("jio recharge", "recharge"),
        ("pvr movie", "entertainment"), ("netflix", "entertainment"), ("flight to goa", "travel"), ("oyo room", "travel"),
        ("nike shoes", "clothes"), ("gym fees", "sports"), ("turf booking", "sports"), ("pedigree", "pets"),
        ("bike service", "car"), ("birthday gift", "gifts"), ("udemy course", "education"), ("cold coffee", "drinks"),
        ("sugarcane juice", "drinks"), ("tray of eggs", "eggs"), ("12 eggs", "eggs"), ("haircut", "health"),
        ("aa batteries", "household"), ("led bulb", "household"), ("fevicol", "household"), ("a4 sheets", "stationery"),
        ("printout", "stationery"), ("kindle", "tech"), ("samsung ssd", "tech"), ("sony wh1000xm5", "tech"), ("crocin", "health"),
        ("dettol handwash", "toiletry"), ("harpic", "household"), ("momos", "food"), ("pani puri", "snacks"), ("dairy milk", "snacks"),
        ("electricity bill", "bills"), ("irctc", "travel"), ("metro card recharge", "transport"), ("cult fit", "sports")]
ok = 0
for t, k in REAL:
    p, c = predict(t)
    ok += p == k
    if p != k: print(f"  MISS {t!r}: got {p} {c:.2f}, want {k}")
print(f"real notes: {ok}/{len(REAL)}")
low = [t for t, k in REAL if predict(t)[1] < 0.5]
print("below 0.5 confidence:", low)

if "--all" in sys.argv:
    buf = bytearray(b"JTNC")
    buf += struct.pack("<iii", 1, len(labels), D)
    for l in labels:
        e = l.encode(); buf += struct.pack("<B", len(e)) + e
    buf += struct.pack(f"<{len(labels)}f", *scales.astype(np.float32))
    buf += struct.pack(f"<{len(labels)}f", *B.astype(np.float32))
    buf += Q.tobytes()  # row-major: kind, then feature
    b64 = base64.b64encode(bytes(buf)).decode()
    parts = [b64[i:i + 60000] for i in range(0, len(b64), 60000)]
    with open("NoteModelData.kt", "w") as f:
        f.write("package com.justtrack.app.domain\n\n// Generated by the note-kind trainer: do not edit. See NoteKinds.kt.\n")
        f.write("internal object NoteModelData {\n    val parts = arrayOf(\n")
        for p in parts: f.write(f'        "{p}",\n')
        f.write("    )\n}\n")
    print("model bytes", len(buf), "kotlin parts", len(parts))
    for t in ["logitec mx master", "scissors", "biriyani"]:
        print("probe", t, predict(t))
random.seed(99)
seen = [(it.lower(), k) for k in labels for it in KINDS[k]]
ty = [(typo(typo(t)), k) for t, k in random.sample(seen, 600)]
ok = sum(predict(t)[0] == k for t, k in ty)
print(f"double-typo of known items: {ok}/{len(ty)} = {ok/len(ty):.1%}")
