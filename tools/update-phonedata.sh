#!/usr/bin/env bash
# 更新内置的 phone.dat 号段归属地数据。
#
# 用法：
#   tools/update-phonedata.sh            下载、校验并覆盖 app/src/main/assets/phone.dat
#   tools/update-phonedata.sh --check    只下载和校验，不改仓库
#
# 依赖：bash、curl、od、awk。
# 脚本只做结构校验；完整校验由单元测试 PhoneDatValidateTest 完成，
# 提交前请运行 ./gradlew :app:testDebugUnitTest，并复查与具体归属地相关的断言。
set -euo pipefail

url="${PHONEDATA_URL:-https://raw.githubusercontent.com/xluohome/phonedata/master/phone.dat}"
license_url="${PHONEDATA_LICENSE_URL:-https://raw.githubusercontent.com/xluohome/phonedata/master/LICENSE}"
check_only=0
if [ "${1:-}" = "--check" ]; then
  check_only=1
fi

root="$(cd "$(dirname "$0")/.." && pwd)"
asset="$root/app/src/main/assets/phone.dat"
license_file="$root/third_party/phonedata/LICENSE"
tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT

fail() {
  echo "$1" >&2
  exit 1
}

le32() {
  # 把 8 位十六进制（4 字节小端）转成十进制
  local hex="$1"
  printf '%d' $(( 16#${hex:0:2} + 16#${hex:2:2} * 256 + 16#${hex:4:2} * 65536 + 16#${hex:6:2} * 16777216 ))
}

update_doc() {
  local path="$1" pattern="$2" replacement="$3"
  if [ ! -f "$path" ]; then
    echo "找不到 $path，跳过" >&2
    return
  fi
  if ! grep -Eq "$pattern" "$path"; then
    echo "$path 里找不到需要更新的文本（模式：$pattern），请手动检查" >&2
    return
  fi
  local out
  out="$(mktemp)"
  sed -E "s/$pattern/$replacement/" "$path" > "$out"
  mv "$out" "$path"
  echo "已更新 $path"
}

echo "下载 $url"
curl -fsSL --retry 3 -o "$tmp" "$url"

size="$(wc -c < "$tmp" | tr -d ' ')"
version="$(head -c 4 "$tmp")"
case "$version" in
  [0-9][0-9][0-9][0-9]) ;;
  *) fail "版本号不是 4 位数字：$version" ;;
esac

# firstIndexOffset：文件偏移 4 处的 4 字节小端整数
first_index_offset="$(le32 "$(od -An -tx1 -j4 -N4 "$tmp" | tr -d ' \n')")"

if [ "$first_index_offset" -lt 8 ] || [ "$first_index_offset" -gt "$size" ]; then
  fail "索引区偏移超出文件范围：$first_index_offset"
fi
index_bytes=$(( size - first_index_offset ))
if [ $(( index_bytes % 9 )) -ne 0 ]; then
  fail "索引区长度不是 9 的整数倍"
fi
index_count=$(( index_bytes / 9 ))
if [ "$index_count" -lt 100000 ]; then
  fail "号段记录过少：$index_count"
fi

# 抽样检查号段升序与记录偏移；全量校验交给单元测试
step=$(( index_count / 200 ))
if [ "$step" -lt 1 ]; then
  step=1
fi
previous=-1
i=0
while [ "$i" -lt "$index_count" ]; do
  offset=$(( first_index_offset + i * 9 ))
  prefix="$(le32 "$(od -An -tx1 -j "$offset" -N4 "$tmp" | tr -d ' \n')")"
  record_offset="$(le32 "$(od -An -tx1 -j $(( offset + 4 )) -N4 "$tmp" | tr -d ' \n')")"
  if [ "$prefix" -lt "$previous" ]; then
    fail "索引区未按号段升序排列"
  fi
  if [ "$record_offset" -lt 8 ] || [ "$record_offset" -ge "$first_index_offset" ]; then
    fail "记录偏移越界：$record_offset"
  fi
  previous=$prefix
  i=$(( i + step ))
done

if command -v sha256sum > /dev/null 2>&1; then
  sha="$(sha256sum "$tmp" | cut -d' ' -f1)"
elif command -v shasum > /dev/null 2>&1; then
  sha="$(shasum -a 256 "$tmp" | cut -d' ' -f1)"
else
  sha="(未计算)"
fi
echo "版本 $version，号段记录 $index_count 条，SHA-256 $sha"

if [ "$check_only" -eq 1 ]; then
  echo "仅检查模式，未修改仓库文件"
  exit 0
fi

cp "$tmp" "$asset"
echo "已更新 $asset"

if curl -fsSL --retry 2 -o "$license_file" "$license_url"; then
  echo "已更新 $license_file"
else
  echo "上游许可文件下载失败，保留原有文件" >&2
fi

count_text="$(printf '%s' "$index_count" | awk '{
  n = $0; out = ""
  while (length(n) > 3) { out = "," substr(n, length(n) - 2) out; n = substr(n, 1, length(n) - 3) }
  print n out
}')"
year="20${version:0:2}"
month="${version:2:2}"

update_doc "$root/THIRD_PARTY_NOTICES.md" '版本 [0-9]{4}，[0-9,]+ 条' "版本 $version，$count_text 条"
update_doc "$root/README.md" '当前数据版本 [0-9]{4}（[0-9]{4} 年 [0-9]{2} 月）' "当前数据版本 $version（$year 年 $month 月）"

echo "完成。提交前请运行 ./gradlew :app:testDebugUnitTest，并复查与具体归属地相关的断言。"
