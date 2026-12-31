#!/usr/bin/env python3
"""Refresh the bundled contributor roster and avatars from GitHub.

Run from the repository root before building. Set GITHUB_TOKEN to use the
Actions token (or a personal token) so the API rate limit is not exhausted.
"""
import json
import os
import shutil
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

API = "https://api.github.com"
ASSET_DIR = Path("app/src/main/assets")
JSON_PATH = ASSET_DIR / "github_contributors.json"
AVATAR_DIR = ASSET_DIR / "github_contributors" / "avatars"
MAX_CONTRIBUTORS = 100


def request(url, accept=None, token=None, binary=False):
    headers = {
        "User-Agent": "Strata-contributors-bot",
        "Accept": accept or "application/vnd.github+json",
    }
    if token:
        headers["Authorization"] = "Bearer " + token
    last_error = None
    for attempt in range(5):
        try:
            req = urllib.request.Request(url, headers=headers)
            with urllib.request.urlopen(req, timeout=30) as response:
                data = response.read()
                return data if binary else data.decode("utf-8")
        except urllib.error.HTTPError as error:
            last_error = error
            if error.code in (403, 429) and attempt < 4:
                wait = int(error.headers.get("Retry-After", "2"))
                time.sleep(max(wait, 1))
                continue
            if error.code >= 500 and attempt < 4:
                time.sleep(2 * (attempt + 1))
                continue
            raise
        except Exception as error:  # network hiccup, retry with backoff
            last_error = error
            if attempt < 4:
                time.sleep(2 * (attempt + 1))
                continue
            raise
    raise last_error


def main():
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    repo = os.environ.get("GITHUB_REPOSITORY") or "disbishxb/Strata"
    contributors = []
    page = 1
    while len(contributors) < MAX_CONTRIBUTORS:
        url = f"{API}/repos/{urllib.parse.quote(repo)}/contributors?per_page=100&anon=0&page={page}"
        try:
            data = json.loads(request(url, token=token))
        except urllib.error.HTTPError as error:
            if error.code == 204 or error.code == 404:
                break
            raise
        if not isinstance(data, list) or not data:
            break
        contributors.extend(data)
        if len(data) < 100:
            break
        page += 1
    contributors = [c for c in contributors[:MAX_CONTRIBUTORS] if c.get("type", "User") != "Bot" and not c.get("login", "").endswith("[bot]")]
    if not contributors:
        print("No contributors returned; keeping existing assets", file=sys.stderr)
        return 0

    AVATAR_DIR.mkdir(parents=True, exist_ok=True)
    for old in AVATAR_DIR.iterdir():
        if old.is_file():
            old.unlink()
    roster = []
    for contributor in sorted(contributors, key=lambda c: (-int(c.get("contributions", 0)), c.get("login", "").lower())):
        login = contributor.get("login")
        if not login:
            continue
        profile = {}
        try:
            profile = json.loads(request(f"{API}/users/{urllib.parse.quote(login)}", token=token))
        except Exception as error:
            print(f"Could not read profile for {login}: {error}", file=sys.stderr)
        avatar_url = profile.get("avatar_url") or contributor.get("avatar_url")
        asset_path = None
        if avatar_url:
            try:
                joined = avatar_url + ("&" if "?" in avatar_url else "?") + "s=160"
                req = urllib.request.Request(joined, headers={"User-Agent": "Strata-contributors-bot"})
                with urllib.request.urlopen(req, timeout=30) as response:
                    content_type = response.headers.get("Content-Type", "").split(";")[0].strip().lower()
                    image = response.read()
                extension = {"image/png": "png", "image/jpeg": "jpg", "image/webp": "webp", "image/gif": "gif"}.get(content_type, "png")
                name = f"{login.lower()}.{extension}"
                (AVATAR_DIR / name).write_bytes(image)
                asset_path = f"github_contributors/avatars/{name}"
            except Exception as error:
                print(f"Could not download avatar for {login}: {error}", file=sys.stderr)
        roster.append({
            "login": login,
            "name": (profile.get("name") or login).strip(),
            "profileUrl": profile.get("html_url") or f"https://github.com/{login}",
            "avatarAssetPath": asset_path,
            "contributions": int(contributor.get("contributions", 0)),
        })

    JSON_PATH.parent.mkdir(parents=True, exist_ok=True)
    JSON_PATH.write_text(json.dumps(roster, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Updated {JSON_PATH} with {len(roster)} contributors")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
