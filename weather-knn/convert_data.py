#!/usr/bin/env python3
"""Convert the Mauritius meteo dataset (Python-repr history files) into a single JSON file."""
import ast, json, glob, os, sys

src = sys.argv[1] if len(sys.argv) > 1 else "../mauritius-dataset-meteo-master/data"
out = sys.argv[2] if len(sys.argv) > 2 else "data/dataset.json"

records = []
for f in sorted(glob.glob(os.path.join(src, "history", "*.json"))):
    try:
        d = ast.literal_eval(open(f, encoding="utf-8").read())
        records.extend(d)
    except Exception as e:
        print("skip", f, e)
try:
    records.extend(json.load(open(os.path.join(src, "latest.json"), encoding="utf-8")))
except Exception as e:
    print("latest:", e)

os.makedirs(os.path.dirname(out) or ".", exist_ok=True)
with open(out, "w", encoding="utf-8") as fh:
    json.dump(records, fh, ensure_ascii=False)
print("Wrote", len(records), "records to", out)
PY