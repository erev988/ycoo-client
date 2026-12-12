# tools/

`site.sh` 是站点实测辅助脚本（登录 / 发帖 / 回复 / 取 formhash）。

**为什么用 curl 而不是 python-urllib**：站点 WAF 会对 python-urllib 的 TLS 指纹
直接返回 503 或空响应体，curl 的握手正常。诊断登录问题时先怀疑这一点，
而不是密码或限流。

用法：
```bash
set -a; . /bothub/workspace/ycoo-tools/.release-signing.env; set +a
bash -c '. tools/site.sh; login >/dev/null; echo $(formhash)'
```
