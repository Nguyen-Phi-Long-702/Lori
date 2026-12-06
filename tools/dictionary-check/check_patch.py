"""Kiểm tra dữ liệu bản vá từ điển (DictionaryPatch + DictionaryPatchData) với dictionary.db đóng gói trong APK.

Chạy ở thư mục gốc dự án:
    python tools/dictionary-check/check_patch.py
Lỗi (thoát mã 1): dòng nhắm vào từ không tồn tại, trùng mục, hoặc từ đã có nghĩa trong DB (sẽ thành nghĩa thừa); từ loại lạ.
Cuối cùng in các mục tiếng Anh VẪN chưa có nghĩa sau bản vá.
"""
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DB = ROOT / "app/src/main/assets/databases/dictionary.db"
SOURCES = [
    ROOT / "app/src/main/java/com/example/lori/data/local/DictionaryPatch.java",
    ROOT / "app/src/main/java/com/example/lori/data/local/DictionaryPatchData.java",
]
ROW = re.compile(r'\{"([^"]+)",\s*"([A-Z])",\s*"([^"]+)"\}')
POS = set("NVADEPXCSOZM")

rows = []
for source in SOURCES:
    found = ROW.findall(source.read_text(encoding="utf-8"))
    print(f"{source.name}: {len(found)} dòng")
    rows += found

db = sqlite3.connect(f"file:{DB}?mode=ro", uri=True)
errors = []
patched = set()
for word, pos, meaning in rows:
    patched.add(word)
    if pos not in POS:
        errors.append(f"từ loại lạ {pos!r}: {word}")
    count = db.execute("SELECT COUNT(*) FROM words WHERE lang_code='en' AND word=?", (word,)).fetchone()[0]
    if count != 1:
        errors.append(f"{word}: có {count} mục trong words (cần đúng 1)")
        continue
    has_definition = db.execute(
        "SELECT COUNT(*) FROM word_definitions wd JOIN words w ON w.id=wd.word_id "
        "WHERE w.lang_code='en' AND w.word=?", (word,)).fetchone()[0]
    if has_definition:
        errors.append(f"{word}: DB đã có nghĩa, bản vá sẽ thêm nghĩa thừa")

duplicates = len(rows) - len({(w, m) for w, _, m in rows})
if duplicates:
    errors.append(f"{duplicates} dòng trùng (cùng từ, cùng nghĩa)")

missing = [w for (w,) in db.execute(
    "SELECT word FROM words WHERE lang_code='en' AND id NOT IN (SELECT word_id FROM word_definitions) ORDER BY word")]
remaining = [w for w in missing if w not in patched]
print(f"Mục chưa có nghĩa trong DB đóng gói: {len(missing)}; được bản vá xử lý: {len(missing) - len(remaining)}; còn lại: {len(remaining)}")
print("Còn lại:", ", ".join(remaining) if remaining else "(không)")

if errors:
    print("\nLỖI:")
    print("\n".join(" - " + e for e in errors))
    sys.exit(1)
print("OK")
