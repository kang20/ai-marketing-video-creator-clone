import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
SOURCE = os.path.join(HERE, "glossary.md")
TARGET = os.path.join(HERE, "glossary-wordbook.json")
TAG = "ytcreator"
MAX_WORD = 60


def read_terms(path):
    section = None
    terms = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            heading = re.match(r"^##\s+(.+)$", line)
            if heading:
                section = heading.group(1).strip()
                continue
            if not line.startswith("|") or section is None:
                continue
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if len(cells) != 3 or cells[0] == "용어" or set(cells[0]) <= set("-: "):
                continue
            term, english, definition = cells
            if term and english:
                terms.append((section, term, english, definition))
    return terms


def item(word, source, target, explanation, section, created_at):
    if len(word) > MAX_WORD:
        sys.exit(f"단어장에 넣을 수 없는 길이다({MAX_WORD}자 초과): {word}")
    return {
        "id": None,
        "word": word,
        "sourceLanguage": source,
        "targetLanguage": target,
        "phonetic": None,
        "explanation": explanation,
        "tags": [TAG, section],
        "createdAt": created_at,
    }


def main():
    created_at = int(os.path.getmtime(SOURCE) * 1000)
    words = []
    for section, term, english, definition in read_terms(SOURCE):
        words.append(item(f"{english}({term})", "en", "ko", definition, section, created_at))
    with open(TARGET, "w", encoding="utf-8", newline="\n") as f:
        json.dump(words, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print(f"{len(words)}개 항목 → {os.path.basename(TARGET)}")


if __name__ == "__main__":
    main()
