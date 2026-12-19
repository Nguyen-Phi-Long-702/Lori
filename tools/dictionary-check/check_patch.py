"""Kiểm tra dữ liệu bản vá từ điển (DictionaryPatch + DictionaryPatchData) với dictionary.db đóng gói trong APK.

Chạy ở thư mục gốc dự án:
    python tools/dictionary-check/check_patch.py
Lỗi (thoát mã 1): dòng CONTENT_FIXES/WRONG_CARDS có giá trị cũ không khớp DB; dòng nhắm vào từ không tồn tại, trùng mục, hoặc từ đã có nghĩa trong DB (sẽ thành nghĩa thừa); từ loại lạ; word_id mồ côi trong word_definitions không khớp ORPHAN_WORD_IDS của DictionaryPatch.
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
ORPHAN_IDS = re.compile(r'ORPHAN_WORD_IDS = "([^"]+)"')
FIXES = re.compile(r'\{"(\w+)",\s*"(\d+)",\s*"(\w+)",\s*(null|"[^"]*"),\s*"([^"]*)"\}')
WRONG = re.compile(r'\{"(\d+)",\s*"([^"]+)"\}')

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
    # Nghĩa "." bị DictionaryPatch gỡ nên không tính là đã có nghĩa
    has_definition = db.execute(
        "SELECT COUNT(*) FROM word_definitions wd JOIN words w ON w.id=wd.word_id "
        "JOIN definitions d ON d.id=wd.definition_id "
        "WHERE w.lang_code='en' AND w.word=? AND d.definition<>'.'", (word,)).fetchone()[0]
    if has_definition:
        errors.append(f"{word}: DB đã có nghĩa, bản vá sẽ thêm nghĩa thừa")

duplicates = len(rows) - len({(w, m) for w, _, m in rows})
if duplicates:
    errors.append(f"{duplicates} dòng trùng (cùng từ, cùng nghĩa)")

data_text = SOURCES[1].read_text(encoding="utf-8")
fixes = FIXES.findall(data_text)
for table, row_id, column, old, new in fixes:
    row = db.execute(f"SELECT {column} FROM {table} WHERE id=?", (row_id,)).fetchone()
    expected = None if old == "null" else old[1:-1]
    if row is None or row[0] != expected:
        errors.append(f"{table}.{column} id {row_id}: DB đang là {row and row[0]!r}, bản vá chờ {expected!r}")
wrongs = WRONG.findall(data_text)
for row_id, meaning in wrongs:
    if not db.execute("SELECT COUNT(*) FROM topic_words WHERE id=? AND meaning=?", (row_id, meaning)).fetchone()[0]:
        errors.append(f"topic_words id {row_id}: không có nghĩa {meaning!r}")
print(f"CONTENT_FIXES: {len(fixes)} dòng; WRONG_CARDS: {len(wrongs)} dòng")

missing = [w for (w,) in db.execute(
    "SELECT word FROM words WHERE lang_code='en' AND id NOT IN (SELECT word_id FROM word_definitions) ORDER BY word")]
remaining = [w for w in missing if w not in patched]
print(f"Mục chưa có nghĩa trong DB đóng gói: {len(missing)}; được bản vá xử lý: {len(missing) - len(remaining)}; còn lại: {len(remaining)}")
print("Còn lại:", ", ".join(remaining) if remaining else "(không)")

patch_ids = {int(x) for x in ORPHAN_IDS.search(SOURCES[0].read_text(encoding="utf-8")).group(1).split(",")}
db_ids = {row[0] for row in db.execute(
    "SELECT DISTINCT word_id FROM word_definitions WHERE word_id NOT IN (SELECT id FROM words)")}
if db_ids != patch_ids:
    errors.append(f"word_id mồ côi trong DB {sorted(db_ids)} khác ORPHAN_WORD_IDS {sorted(patch_ids)}")

if errors:
    print("\nLỖI:")
    print("\n".join(" - " + e for e in errors))
    sys.exit(1)
print("OK")
