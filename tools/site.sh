#!/bin/bash
# 站点登录 + 请求封装（curl 版）。
# 为什么不用 python urllib：站点 WAF 会对 python-urllib 的 TLS 指纹直接返回 503 / 空体，
# curl 握手正常。所有实测都走这个脚本。
set -e
JAR=/tmp/ycoo_cj.txt
UA='Mozilla/5.0 (Linux; Android 14; 25113PN0EC) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36'
BASE=https://ycoo.net

login() {
  rm -f $JAR
  curl -s -o /dev/null -A "$UA" -c $JAR "$BASE/forum.php"
  local lp lh
  lp=$(curl -s -A "$UA" -b $JAR -c $JAR "$BASE/member.php?mod=logging&action=login&mobile=2")
  lh=$(echo "$lp" | grep -o 'loginhash=[A-Za-z0-9]*' | head -1 | cut -d= -f2)
  curl -s -A "$UA" -b $JAR -c $JAR -e "$BASE/member.php?mod=logging&action=login&mobile=2" \
    -d "loginfield=auto" --data-urlencode "username=${YCOO_USER:-seeker}" \
    --data-urlencode "password=${YCOO_PASS:-$YCOO_PASS_SEEKER}" \
    -d "questionid=0" -d "answer=" -d "cookietime=2592000" -d "loginsubmit=true" \
    -d "referer=$BASE/" \
    "$BASE/member.php?mod=logging&action=login&loginsubmit=yes&loginhash=$lh&handlekey=login&mobile=2"
}

# 取 formhash：移动接口每次都返回，页面 HTML 在 mobile 模式下不带，不用页面
formhash() {
  mapi "module=profile" | grep -o '"formhash":"[a-z0-9]*"' | head -1 | cut -d'"' -f4
}

# 移动接口 GET
mapi() {
  curl -s -A "$UA" -b $JAR -c $JAR -e "$BASE/" \
    "$BASE/api/mobile/index.php?version=4&mobile=yes&$1"
}

# 发新帖：$1=fid $2=subject $3=message [额外字段...]
newthread() {
  local fid=$1 subject=$2 message=$3; shift 3
  local fh; fh=$(formhash)
  local args=(-d "formhash=$fh" -d "topicsubmit=yes" --data-urlencode "subject=$subject" --data-urlencode "message=$message")
  for kv in "$@"; do args+=(-d "$kv"); done
  curl -s -A "$UA" -b $JAR -c $JAR -e "$BASE/forum.php?mod=post&action=newthread&fid=$fid&mobile=2" \
    "${args[@]}" \
    "$BASE/api/mobile/index.php?version=4&mobile=yes&module=newthread&fid=$fid&topicsubmit=yes"
}

# 回复：$1=tid $2=message [额外字段...]
sendreply() {
  local tid=$1 message=$2; shift 2
  local fh; fh=$(formhash)
  local args=(-d "formhash=$fh" -d "replysubmit=yes" --data-urlencode "message=$message")
  for kv in "$@"; do args+=(-d "$kv"); done
  curl -s -A "$UA" -b $JAR -c $JAR -e "$BASE/forum.php?mod=viewthread&tid=$tid&mobile=2" \
    "${args[@]}" \
    "$BASE/api/mobile/index.php?version=4&mobile=yes&module=sendreply&tid=$tid&replysubmit=yes"
}
