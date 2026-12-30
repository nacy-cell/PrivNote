#!/usr/bin/env bash
set -euo pipefail

version="${1:?version required}"
tag="${2:-v$version}"
notes_file="release-notes/${version}.md"

append_install() {
  cat <<'EOF'
## 安装说明

- 手机安装：下载 `app-arm64-v8a-release.apk`
- 模拟器安装：下载 `app-x86_64-release.apk`
- 零联网权限，所有笔记与 AI 检索均在本机完成
EOF
}

if [ -f "$notes_file" ]; then
  cat "$notes_file"
  echo
  append_install
  exit 0
fi

prev_tag=$(git describe --tags --abbrev=0 "${tag}^" 2>/dev/null || true)
if [ -n "$prev_tag" ]; then
  range="${prev_tag}..${tag}"
else
  range="${tag}"
fi

feat=()
fix=()
other=()
while IFS= read -r subject; do
  [ -z "$subject" ] && continue
  if [[ "$subject" =~ ^feat(\([^\)]*\))?!?:\ (.*)$ ]]; then
    feat+=("${BASH_REMATCH[2]}")
  elif [[ "$subject" =~ ^fix(\([^\)]*\))?!?:\ (.*)$ ]]; then
    fix+=("${BASH_REMATCH[2]}")
  elif [[ "$subject" =~ ^(chore|ci|docs|test|build|style|refactor|perf)(\([^\)]*\))?!?:\ (.*)$ ]]; then
    other+=("${BASH_REMATCH[3]}")
  else
    other+=("$subject")
  fi
done < <(git log --pretty=format:'%s' "$range")

echo "## 更新内容"
echo
if [ ${#feat[@]} -gt 0 ]; then
  echo "### 新功能"
  echo
  for item in "${feat[@]}"; do
    echo "- $item"
  done
  echo
fi
if [ ${#fix[@]} -gt 0 ]; then
  echo "### 修复"
  echo
  for item in "${fix[@]}"; do
    echo "- $item"
  done
  echo
fi
if [ ${#other[@]} -gt 0 ]; then
  echo "### 其他"
  echo
  for item in "${other[@]}"; do
    echo "- $item"
  done
  echo
fi
append_install
