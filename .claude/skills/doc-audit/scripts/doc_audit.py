import argparse
import json
import os
import re
import subprocess
import sys
from collections import defaultdict
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[4]

CANON_GLOBS = ["backend/docs/rule/*.md", "backend/docs/ops/*.md"]
CONSUMER_GLOBS = [
    ".claude/skills/*/SKILL.md",
    ".claude/skills/*/references/*.md",
    ".claude/agents/*.md",
    "CLAUDE.md",
    "backend/CLAUDE.md",
    "README.md",
]
REF_ONLY_GLOBS = ["backend/docs/requirements/*.md", "backend/docs/requirements/changes/*.md"]
EXCLUDE_PARTS = {"archive", ".trash", "worktrees", "build", "node_modules", "workspace", "refactor-v1"}
JAVA_ROOT = ROOT / "backend/next"

BUILTIN_SKILLS = {
    "security-review", "code-review", "simplify", "init", "mcp", "model", "effort", "clear", "loop",
    "schedule", "review", "help", "config", "permissions", "hooks", "fast", "compact",
}
STALE_MARKERS = ["개정 전", "개정되지 않았", "아직 이 규칙으로", "TODO", "TBD"]
PATH_WORDS = {"api", "actuator", "admin", "health", "v1"}
IGNORE_FILE = Path(__file__).resolve().parent.parent / "ignore.txt"
SKIP_DIRS = EXCLUDE_PARTS | {".git", ".gradle", "dist", "out", "graphify-out"}
_MD_INDEX = None


def md_index():
    global _MD_INDEX
    if _MD_INDEX is None:
        _MD_INDEX = defaultdict(list)
        for dirpath, dirnames, filenames in os.walk(ROOT):
            dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
            for f in filenames:
                if f.endswith(".md"):
                    _MD_INDEX[f].append(Path(dirpath) / f)
    return _MD_INDEX


def ignored_names():
    if not IGNORE_FILE.exists():
        return set()
    return {l.strip() for l in IGNORE_FILE.read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")}


def owner(path):
    parts = Path(path).parts
    return "/".join(parts[:3]) if parts[:2] == (".claude", "skills") else path


def files(globs):
    out = []
    for g in globs:
        for p in sorted(ROOT.glob(g)):
            if p.is_file() and not (set(p.relative_to(ROOT).parts) & EXCLUDE_PARTS):
                out.append(p)
    return out


def rel(p):
    return p.relative_to(ROOT).as_posix()


def read(p):
    return p.read_text(encoding="utf-8", errors="replace")


def strip_code_fences(text):
    lines, inside = [], False
    for line in text.splitlines():
        if line.lstrip().startswith("```"):
            inside = not inside
            lines.append("")
            continue
        lines.append("" if inside else line)
    return lines


def headings(p):
    return [re.sub(r"^#+\s*", "", l).strip() for l in read(p).splitlines() if l.startswith("#")]


def known_skills():
    names = set(BUILTIN_SKILLS)
    for base in [ROOT / ".claude/skills", Path.home() / ".claude/skills"]:
        if base.exists():
            names |= {d.name for d in base.iterdir() if d.is_dir()}
    plugins = Path.home() / ".claude/plugins"
    if plugins.exists():
        names |= {d.name for d in plugins.rglob("skills/*") if d.is_dir()}
        names |= {d.stem for d in plugins.rglob("commands/*.md")}
    return names


def java_index():
    declared, imported = set(), set()
    if not JAVA_ROOT.exists():
        return declared, imported
    for p in JAVA_ROOT.rglob("*.java"):
        if "build" in p.parts:
            continue
        text = read(p)
        declared.add(p.stem)
        declared |= set(re.findall(r"\b(?:class|record|enum|interface|@interface)\s+([A-Z]\w*)", text))
        imported |= set(re.findall(r"^import\s+(?:static\s+)?[\w.]*\.([A-Z]\w*)", text, re.M))
    return declared, imported


def check_refs(docs, report):
    skills = known_skills()
    agents = {p.stem for p in (ROOT / ".claude/agents").glob("*.md")}
    for p in docs:
        for n, line in enumerate(strip_code_fences(read(p)), 1):
            for target in re.findall(r"\]\(([^)\s]+)\)", re.sub(r"`[^`]*`", "", line)):
                if re.match(r"^(https?:|mailto:|#)", target):
                    continue
                path = unquote(target.split("#")[0])
                path = re.sub(r":\d+$", "", path)
                if path and not (p.parent / path).exists() and not (ROOT / path).exists():
                    report["broken"].append((rel(p), n, f"링크 대상 없음: {target}"))
            for doc, section in re.findall(r"([\w.\-가-힣]+\.md)\)?\s*\"([^\"]{1,40})\"", line):
                cands = md_index().get(doc, [])
                if not cands:
                    continue
                if not any(any(section in h for h in headings(c)) for c in cands):
                    report["broken"].append((rel(p), n, f'절 없음: {doc} "{section}"'))
            for name in re.findall(r"`/([a-z][\w-]*)(?=[`\s])", line):
                if name not in skills and name not in PATH_WORDS:
                    report["broken"].append((rel(p), n, f"스킬 없음: /{name}"))
            for name in re.findall(r"subagent_type=\"([\w-]+)\"", line):
                if name not in agents and name not in {"fork", "Explore", "Plan", "general-purpose"}:
                    report["broken"].append((rel(p), n, f"에이전트 없음: {name}"))


def check_identifiers(docs, report):
    declared, imported = java_index()
    if not declared:
        return
    skip = ignored_names()
    found = defaultdict(list)
    for p in docs:
        for n, line in enumerate(strip_code_fences(read(p)), 1):
            if "→" in line:
                continue
            for token in re.findall(r"`([^`\s]+)`", line):
                head = token.split(".")[0].split("(")[0].lstrip("@")
                if not re.fullmatch(r"[A-Z][a-z]+[A-Z]\w*", head):
                    continue
                if "Xxx" in head or head.startswith(("Xxx", "Some")):
                    continue
                if head not in declared and head not in imported and head not in skip:
                    found[head].append(f"{rel(p)}:{n}")
    for head, where in sorted(found.items(), key=lambda kv: -len(kv[1])):
        shown = ", ".join(where[:4]) + (f" 외 {len(where) - 4}곳" if len(where) > 4 else "")
        report["identifier"].append((where[0].rsplit(":", 1)[0], 0, f"{head} — {len(where)}곳: {shown}"))


def norm(line):
    line = re.sub(r"\]\([^)]*\)", "]", line)
    line = re.sub(r"[`*_>|#\-\[\]()]", " ", line)
    return re.sub(r"\s+", " ", line).strip()


def shingles(text, k=3):
    words = text.split()
    return {" ".join(words[i:i + k]) for i in range(max(0, len(words) - k + 1))}


def check_duplicates(canon, consumers, report, threshold):
    index = defaultdict(set)
    canon_lines = []
    for p in canon:
        for n, line in enumerate(strip_code_fences(read(p)), 1):
            t = norm(line)
            if len(t) < 30:
                continue
            sh = shingles(t)
            if len(sh) < 4:
                continue
            i = len(canon_lines)
            canon_lines.append((rel(p), n, sh))
            for s in sh:
                index[s].add(i)
    seen_consumer = defaultdict(list)
    for p in consumers:
        for n, line in enumerate(strip_code_fences(read(p)), 1):
            t = norm(line)
            if len(t) < 30:
                continue
            sh = shingles(t)
            if len(sh) < 4:
                continue
            seen_consumer[frozenset(sh)].append((rel(p), n))
            hits = defaultdict(int)
            for s in sh:
                for i in index.get(s, ()):
                    hits[i] += 1
            best = max(hits.items(), key=lambda kv: kv[1], default=None)
            if not best:
                continue
            i, common = best
            cp, cn, csh = canon_lines[i]
            score = common / len(sh | csh)
            if score >= threshold:
                report["duplicate"].append((rel(p), n, f"정본과 겹침 {score:.0%}: {cp}:{cn}"))
    for key, where in seen_consumer.items():
        owners = {owner(w[0]) for w in where}
        if len(owners) > 1:
            first = where[0]
            for w in where[1:]:
                if owner(w[0]) != owner(first[0]):
                    report["duplicate"].append((w[0], w[1], f"다른 스킬·에이전트와 같은 줄: {first[0]}:{first[1]}"))


def check_stale(docs, report):
    for p in docs:
        for n, line in enumerate(strip_code_fences(read(p)), 1):
            bare = re.sub(r"`[^`]*`", "", line)
            for m in STALE_MARKERS:
                if m in bare:
                    report["stale"].append((rel(p), n, f"낡음 표시 '{m}'"))


def git(*args):
    r = subprocess.run(["git", *args], cwd=ROOT, capture_output=True)
    return r.stdout.decode("utf-8", errors="replace")


def still_alive(token, declared, imported, java_text, java_stems):
    if token.startswith("@") or " " in token or "Xxx" in token:
        return True
    if token.startswith("*") and re.fullmatch(r"\*[A-Z]\w+", token):
        return any(s.endswith(token[1:]) for s in java_stems)
    head = token.split(".")[0].split("(")[0]
    if re.fullmatch(r"[A-Z][a-z]+[A-Z]\w*", head):
        return head in declared or head in imported
    if re.search(r"\.\w{1,5}$", token) and ("/" in token or token.endswith(".md")):
        clean = re.sub(r"[{}*<>]", "", token)
        return clean != token or (ROOT / clean).exists() or any(ROOT.glob(f"**/{Path(clean).name}"))
    return True


def check_changed(changed, docs, report, base):
    corpus = {rel(p): read(p) for p in docs}
    declared, imported = java_index()
    java_files = [p for p in JAVA_ROOT.rglob("*.java") if "build" not in p.parts] if JAVA_ROOT.exists() else []
    java_stems = {p.stem for p in java_files}
    for c in changed:
        c = c.replace("\\", "/")
        name = Path(c).name
        generic = name in {"SKILL.md", "CLAUDE.md", "README.md"}
        needle = c if generic else name
        for d, text in corpus.items():
            if d != c and (needle in text or (name == "SKILL.md" and f"/{Path(c).parent.name}" in text)):
                report["follow"].append((d, 0, f"{c} 를 참조한다 — 변경을 따라가야 하는지 확인"))
        diff = git("diff", base, "--", c)
        if not diff:
            continue
        removed = [l[1:] for l in diff.splitlines() if l.startswith("-") and not l.startswith("---")]
        now = (ROOT / c).read_text(encoding="utf-8", errors="replace") if (ROOT / c).exists() else ""
        gone_headings, gone_tokens = set(), set()
        for l in removed:
            if l.startswith("#"):
                h = re.sub(r"^#+\s*", "", l).strip()
                if h and h not in now:
                    gone_headings.add(h)
            for tok in re.findall(r"`([^`]{3,60})`", l):
                if tok not in now and not still_alive(tok, declared, imported, None, java_stems):
                    gone_tokens.add(tok)
        for d, text in corpus.items():
            if d == c or "doc-audit" in d or "/changes/" in d:
                continue
            for n, line in enumerate(text.splitlines(), 1):
                for h in gone_headings:
                    if needle in line and f'"{h}' in line:
                        report["unreflected"].append((d, n, f'{c} 에서 사라진 절 "{h}" 를 가리킨다'))
                for tok in gone_tokens:
                    if re.search(r"(?<![\w.])" + re.escape(tok) + r"(?![\w])", line):
                        report["unreflected"].append((d, n, f"{c} 에서 빠졌고 코드에도 없는 '{tok}' 를 아직 쓴다"))


TITLES = {
    "unreflected": "미반영 — 바뀐 문서에서 사라진 이름 · 절을 아직 쓴다",
    "follow": "따라가야 할 후보 — 바뀐 문서를 참조한다",
    "broken": "깨진 참조",
    "identifier": "코드에 없는 이름 (의심 — 이름이 바뀌었거나 외부 타입일 수 있다)",
    "duplicate": "중복 — 정본을 다시 적었거나 스킬·에이전트끼리 겹친다",
    "stale": "낡음 표시",
}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--changed", nargs="*", default=[], help="바뀐 파일(저장소 기준 경로)")
    ap.add_argument("--base", default="HEAD", help="--changed 의 비교 기준")
    ap.add_argument("--only", nargs="*", default=list(TITLES), choices=list(TITLES))
    ap.add_argument("--threshold", type=float, default=0.6)
    ap.add_argument("--json", action="store_true")
    a = ap.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")

    canon, consumers, refonly = files(CANON_GLOBS), files(CONSUMER_GLOBS), files(REF_ONLY_GLOBS)
    all_docs = canon + consumers + refonly
    report = defaultdict(list)
    if a.changed and ({"unreflected", "follow"} & set(a.only)):
        check_changed(a.changed, all_docs, report, a.base)
    if "broken" in a.only:
        check_refs(all_docs, report)
    if "identifier" in a.only:
        check_identifiers(canon + consumers, report)
    if "duplicate" in a.only:
        check_duplicates(canon, consumers, report, a.threshold)
    if "stale" in a.only:
        check_stale(canon + consumers, report)

    if a.json:
        print(json.dumps({k: [{"file": f, "line": n, "msg": m} for f, n, m in report.get(k, [])] for k in a.only}, ensure_ascii=False, indent=2))
        return
    total = 0
    for k in a.only:
        items = report.get(k, [])
        if not items:
            continue
        total += len(items)
        print(f"## {TITLES[k]} ({len(items)})")
        for f, n, m in items:
            print(f"- {f}{':' + str(n) if n else ''} — {m}")
        print()
    print(f"합계 {total}건")


if __name__ == "__main__":
    main()
