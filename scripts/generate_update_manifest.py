#!/usr/bin/env python3
"""生成江农helper 内置更新器消费的静态清单 update.json 与 GitHub Release 发布说明。

静态清单随 GitHub Release 资产一起上传（latest/download/update.json），
App 端优先请求该静态 JSON（不占用 api.github.com 60次/小时 的 IP 配额），
解析失败或版本过低时再回退 GitHub Releases API。
"""
from __future__ import annotations

import hashlib
import re
import sys
from pathlib import Path
import json


def extract_notes(changelog_path: Path, version: str, max_items: int = 20) -> list[str]:
    notes: list[str] = []
    if not changelog_path.is_file():
        return notes
    in_section = False
    for raw in changelog_path.read_text(encoding="utf-8").splitlines():
        s = raw.strip()
        if s.startswith("## "):
            if in_section:
                break
            if f"v{version}" in s:
                in_section = True
                continue
            continue
        if in_section and s.startswith("- "):
            text = s[2:].replace("**", "").replace("`", "").strip()
            if not text or text.startswith("验证：") or text.startswith("CI："):
                continue
            notes.append(text)
        if len(notes) >= max_items:
            break
    return notes[:max_items]


def short_dialog_note(text: str, max_len: int = 96) -> str:
    """从 CHANGELOG 要点提取适合 App 更新弹窗展示的精炼一句话。"""
    head = text.split("：", 1)[0].strip()
    # 去掉括号内的代码文件清单等开发细节
    head = re.sub(r"（[^（）]*(?:\.kt|\.py|\.yml)[^（）]*）", "", head).strip(" （）")
    if len(head) >= 4 and len(text) > len(head):
        # 若冒号后首句很短且标题本身也足够说明，优先标题 + 冒号后首短语
        rest = text.split("：", 1)[1].strip()
        first_phrase = re.split(r"[，；。]", rest, maxsplit=1)[0].strip()
        first_phrase = re.sub(r"（[^（）]*(?:\.kt|\.py)[^（）]*）", "", first_phrase).strip()
        cand = f"{head}：{first_phrase}" if len(first_phrase) <= 34 else head
    else:
        cand = head
    if len(cand) > max_len:
        cand = cand[:max_len].rstrip("，、； ") + "…"
    return cand


def main(argv: list[str]) -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    # 参数：versionName versionCode apkPath tag outJson [repo] [releaseNotesMd]
    if len(argv) < 6:
        print(
            "usage: generate_update_manifest.py <versionName> <versionCode> <apkPath> <tag> <outJson> [repo] [releaseNotesMd]",
            file=sys.stderr,
        )
        return 2
    version = argv[1].lstrip("v")
    version_code = int(argv[2])
    apk = Path(argv[3])
    tag = argv[4]
    out = Path(argv[5])
    repo = argv[6] if len(argv) > 6 and argv[6] else "2159166257/jxau-helper"
    notes_md = Path(argv[7]) if len(argv) > 7 and argv[7] else None

    if not apk.is_file() or apk.stat().st_size <= 0:
        raise SystemExit(f"APK not found or empty: {apk}")
    sha256 = hashlib.sha256(apk.read_bytes()).hexdigest()
    size = apk.stat().st_size
    notes = extract_notes(Path("CHANGELOG.md"), version)
    if not notes:
        notes = [f"江农helper v{version} 正式发布版，详见 CHANGELOG。"]

    manifest = {
        "versionCode": version_code,
        "versionName": version,
        "url": f"https://github.com/{repo}/releases/download/{tag}/{apk.name}",
        "size": size,
        "sha256": sha256,
        "notes": [short_dialog_note(n) for n in notes],
    }
    out.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    if notes_md is not None:
        md_lines = [
            f"## 江农helper v{version}",
            "",
            "### 本版更新",
            "",
        ]
        md_lines += [f"- {n}" for n in notes]
        md_lines += [
            "",
            "### 安装与校验",
            "",
            f"- 安装包：`{apk.name}`（已签名 Release，证书与 v2.5.1 起一致，可直接覆盖升级）",
            f"- 大小：`{size}` 字节",
            f"- SHA-256：`{sha256}`",
            "- 签名：APK Signature Scheme v2 / v3；静态更新清单 `update.json` 已随本 Release 上传。",
        ]
        notes_md.write_text("\n".join(md_lines) + "\n", encoding="utf-8")

    print(out.read_text(encoding="utf-8"))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
