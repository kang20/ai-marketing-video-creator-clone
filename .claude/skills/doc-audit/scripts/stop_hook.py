import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
STATE = ROOT / ".claude" / ".doc-audit-state.json"
WATCH_GLOBS = [
    "backend/docs/rule/*.md",
    "backend/docs/ops/*.md",
    ".claude/skills/*/SKILL.md",
    ".claude/skills/*/references/*.md",
    ".claude/agents/*.md",
    "CLAUDE.md",
    "backend/CLAUDE.md",
    "README.md",
    "backend/next/settings.gradle.kts",
    "backend/next/**/build.gradle.kts",
]
JAVA_GLOB = "backend/next/**/src/main/java/**/*.java"
SKIP = {"build", ".trash", "worktrees", "refactor-v1"}


def snapshot():
    docs = {}
    for g in WATCH_GLOBS:
        for p in ROOT.glob(g):
            if p.is_file() and not (set(p.relative_to(ROOT).parts) & SKIP):
                docs[p.relative_to(ROOT).as_posix()] = p.stat().st_mtime
    java = sorted(
        p.relative_to(ROOT).as_posix()
        for p in ROOT.glob(JAVA_GLOB)
        if "build" not in p.parts
    )
    return {"docs": docs, "java": java}


def main():
    try:
        payload = json.load(sys.stdin)
    except Exception:
        payload = {}
    now = snapshot()
    if not STATE.exists():
        STATE.write_text(json.dumps(now), encoding="utf-8")
        return
    try:
        before = json.loads(STATE.read_text(encoding="utf-8"))
    except Exception:
        before = {"docs": {}, "java": []}
    STATE.write_text(json.dumps(now), encoding="utf-8")
    if payload.get("stop_hook_active"):
        return

    changed = sorted(p for p, m in now["docs"].items() if before.get("docs", {}).get(p) != m)
    removed_java = sorted(set(before.get("java", [])) - set(now["java"]))
    if not changed and not removed_java:
        return

    lines = ["[doc-audit 자동 탐지] 이번 턴에 감시 대상이 바뀌었다."]
    if changed:
        lines.append("바뀐 문서: " + ", ".join(changed))
    if removed_java:
        lines.append("사라지거나 이름이 바뀐 Java: " + ", ".join(Path(p).stem for p in removed_java))
    lines.append(
        "/doc-audit 스킬을 '자동 탐지' 모드로 따른다 — 탐지만 하고 아무것도 고치지 않는다. "
        "찾은 것이 없으면 한 줄로 알리고 끝낸다. 있으면 목록을 보여 주고 반영할지 사용자에게 묻는다."
    )
    print(json.dumps({"decision": "block", "reason": "\n".join(lines)}, ensure_ascii=False))


if __name__ == "__main__":
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if os.environ.get("DOC_AUDIT_OFF") != "1":
        main()
