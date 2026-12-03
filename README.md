# 源论坛 Android 客户端

[源论坛（ycoo.net）](https://ycoo.net) 的第三方 Android 客户端。Jetpack Compose + Material3，黑白极简配色。

数据走站点现成的移动 JSON 接口（`api/mobile/index.php`），少量只能用网页的功能用 WebView 兜底。
接口说明见仓库同级 `ycoo-api/API.md`。

## 功能

- 首页：最新主题信息流 + 热门榜
- 社区：分区 → 版块 → 版块页（分类/排序/精华/子版块/分页）
- 帖子：楼层、富文本正文（HTML→Compose）、隐藏内容、附件、图片、悬赏/付费提示、只看楼主、倒序
- 互动：发帖 / 回帖（表情、多图上传）、点赞、收藏 / 取消
- 我的：我的主题 / 回复 / 收藏 / 版块收藏 / 提醒 / 私信 / 公共消息、个人资料、签到、积分排行
- 搜索（xunsearch）、深链（站内链接跳原生页）

## 构建

需要 JDK 17 + Android SDK（platform 35、build-tools 35）。

```bash
./gradlew assembleDebug     # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # release 使用 debug 签名，仅供测试安装
```

也可用 GitHub Actions：推送到 `main` 自动构建，在 Actions 的 Artifacts 里下载 APK。

## 说明

- 登录密码只在登录请求时使用，不保存在本地；登录凭证以 Cookie 形式保存在本机。
- 无官方授权，仅供学习交流，请遵守站点规则。
