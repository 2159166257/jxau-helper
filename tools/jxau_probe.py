#!/usr/bin/env python3
"""汉堡学校 / 江西农业大学教务接口只读探针（仅标准库）。

不登录时只检查公开的学期状态接口：
    python tools/jxau_probe.py

需要验证本人课表、成绩、考试时可传入学号，密码通过环境变量 JXAU_PASSWORD
或交互式输入提供，避免密码出现在命令历史中：
    JXAU_PASSWORD=... python tools/jxau_probe.py --student-id 2026xxxx --dump ./dump

探针只做登录与查询，不修改教务数据，不保存 Cookie 或密码。
"""
from __future__ import annotations

import argparse
import getpass
import http.cookiejar
import json
import os
import sys
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

BASE = "https://jwgl.jxau.edu.cn/"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) QingmiaoCampusProbe/1.0"


class ProbeError(RuntimeError):
    pass


class JxauClient:
    def __init__(self) -> None:
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))

    def request(self, method: str, path: str, query: dict[str, Any] | None = None, cookie: str | None = None) -> Any:
        url = urllib.parse.urljoin(BASE, path.lstrip("/"))
        if query:
            url += ("&" if "?" in url else "?") + urllib.parse.urlencode(query)
        headers = {
            "User-Agent": UA,
            "Accept": "application/json, text/javascript, */*; q=0.01",
            "X-Requested-With": "XMLHttpRequest",
            "Referer": BASE,
        }
        if cookie:
            headers["Cookie"] = cookie
        data = b"" if method == "POST" else None
        req = urllib.request.Request(url, data=data, headers=headers, method=method)
        with self.opener.open(req, timeout=25) as resp:
            raw = resp.read().decode("utf-8", "replace").lstrip("\ufeff")
        if not raw.startswith("{"):
            if any(k in raw for k in ("登录信息丢失", "登录超时", "请重新登录")):
                raise ProbeError("会话已过期")
            raise ProbeError("接口返回了网页而不是 JSON，可能正在维护或接口已变动")
        obj = json.loads(raw)
        if not (obj.get("Result") or obj.get("success") or obj.get("Success")):
            raise ProbeError(str(obj.get("Message") or obj.get("message") or "请求未成功"))
        return obj

    def login(self, username: str, password: str) -> str:
        url = urllib.parse.urljoin(BASE, "User/UserLoginForCline") + "?" + urllib.parse.urlencode(
            {"username": username, "password": password}
        )
        req = urllib.request.Request(
            url,
            data=b"",
            method="POST",
            headers={"User-Agent": UA, "X-Requested-With": "XMLHttpRequest", "Referer": BASE},
        )
        with self.opener.open(req, timeout=25) as resp:
            obj = json.loads(resp.read().decode("utf-8", "replace").lstrip("\ufeff"))
        ok = obj.get("success") or obj.get("Result") or obj.get("Success")
        cookie = "; ".join(f"{c.name}={c.value}" for c in self.jar)
        if not ok or not cookie:
            raise ProbeError(str(obj.get("Message") or "登录未成功：请核对学号与密码"))
        return cookie

    def system_info(self) -> dict[str, Any]:
        return self.request("GET", "SystemService/GetSystemXueqi/")["Data"][0]

    @staticmethod
    def data(obj: dict[str, Any]) -> list[dict[str, Any]]:
        value = obj.get("Data")
        return value if isinstance(value, list) else []


def dump_json(folder: Path, name: str, payload: Any) -> None:
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f"{name}.json").write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="江西农业大学教务接口只读探针")
    parser.add_argument("--student-id", help="本人学号；不提供则只检查公开学期状态")
    parser.add_argument("--dump", type=Path, help="把查询结果写入该目录（JSON，不含密码与 Cookie）")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")
    client = JxauClient()

    info = client.system_info()
    print("公开接口检测成功")
    print(json.dumps(info, ensure_ascii=False, indent=2))
    if not args.student_id:
        return 0

    password = os.environ.get("JXAU_PASSWORD") or getpass.getpass("教务密码（输入不会回显）: ")
    cookie = client.login(args.student_id.strip(), password)
    cookie_name = cookie.split("=", 1)[0]
    xq = info.get("DqXq") or ""
    print(f"\n登录成功，当前学期 {info.get('DqXqqc')}，教学周 {info.get('SkZhou')}")
    jobs: list[tuple[str, str, str, dict[str, Any] | None]] = [
        ("profile", "POST", f"XueJiManage/XueJiManage/GetUserInfo/{urllib.parse.quote(cookie_name, safe='')}", {"Xh": args.student_id.strip()}),
        ("timetable", "POST", f"PaikeManage/KebiaoInfo/GetStudentKebiaoByXq/{urllib.parse.quote(cookie_name, safe='')}", {"xq": xq}),
        ("grades", "POST", f"CJManage/GetXsCjByXh/{urllib.parse.quote(cookie_name, safe='')}", None),
        ("exams", "POST", f"KaoShiAnPaiChaXunManage/GetKaoShiInfo_Student/{urllib.parse.quote(cookie_name, safe='')}", {"xq": xq, "start": 0, "limit": 1000}),
    ]
    for name, method, path, query in jobs:
        try:
            # 不依赖 CookieJar 自动匹配路径，显式带上登录后得到的会话 Cookie。
            obj = client.request(method, path, query or {}, cookie=cookie)
            rows = client.data(obj)
            print(f"- {name}: {len(rows)} 条")
            if args.dump:
                dump_json(args.dump, name, obj)
            if rows and name == "timetable":
                print("  首条课表字段:", ", ".join(rows[0].keys()))
            if rows and name == "grades":
                print("  首条成绩字段:", ", ".join(rows[0].keys()))
            if rows and name == "exams":
                print("  首条考试字段:", ", ".join(rows[0].keys()))
        except Exception as exc:  # 单项失败时继续检查其余接口
            print(f"- {name}: 未取到（{exc}）")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
