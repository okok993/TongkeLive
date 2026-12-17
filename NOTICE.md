# 致谢与参考来源

同刻直播（Tongke Live）
Copyright (C) 2026 okok993

本项目按 **GPL-3.0-or-later** 发布，完整条款见 [LICENSE](LICENSE)。

## 参考的开源项目

| 项目 | 许可 | 参考内容 |
|---|---|---|
| [Fy1ng/Fy1Sync](https://github.com/Fy1ng/Fy1Sync) | GPL-3.0-or-later | 双路直播自动对齐、悬浮小窗、框选主播摄像头等产品方向；虎牙 WUP 与抖音握手签名的实现说明（`huyaWup.ts`、`douyinSigner.ts`）。本项目为独立的 Kotlin/Compose 实现，未复制其源码。 |
| [biliup/biliup](https://github.com/biliup/biliup) | MIT | 虎牙 TarsV3 `getCdnTokenInfoEx` WUP 协议，Kotlin 重写见 `app/src/main/java/com/okbk/duallive/HuyaWup.kt`。 |
| [jwwsjlm/douyinLive](https://github.com/jwwsjlm/douyinLive) | MIT | 抖音 webcast WebSocket 握手签名，Kotlin 重写见 `DouyinSigner.kt`。 |
| [ihmily/DouyinLiveRecorder](https://github.com/ihmily/DouyinLiveRecorder) | GPL-3.0 | 抖音网页 `a_bogus` 查询签名算法（`src/ab_sign.py`），Kotlin 重写见 `BogusSigner.kt`。 |

各源文件头部注释记录了对应的参考出处。

## 第三方依赖

AndroidX、Jetpack Compose、Media3、OkHttp、Java-WebSocket、kotlinx-coroutines、Brotli 等依赖各自遵循其许可，由 Gradle 从公开仓库获取，未随本仓库分发。

## 说明

本应用通过各直播平台的公开网页与接口解析直播地址和弹幕，仅供个人学习与观看，请遵守各平台条款。应用不保存账号密码，登录 Cookie 只加密保存在本机。
