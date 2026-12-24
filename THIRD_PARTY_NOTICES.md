# 第三方组件声明

本项目原创源码和文档使用 MIT License（见 [LICENSE](LICENSE)）。以下第三方二进制不在此许可范围内。本地 Git 跟踪下列四个文件。未获再分发授权时，公开副本中只保留来源与校验记录。文件摘要用于比对内容，不能证明来源或再分发授权。

## SuperSU v2.82-SR5

`assets/supersu/` 下的以下文件原样取自 Chainfire 发布的官方 SuperSU v2.82-SR5 刷机包
（`SR5-SuperSU-v2.82-SR5-20171001224502.zip`）：

| 文件 | 来源 | SHA-256 |
| --- | --- | --- |
| `assets/supersu/su` | `armv7/su` | `764f3ae9846a4ef85572fce4780abfffee60171e57dd7c259f025428a2e9e30e` |
| `assets/supersu/supolicy` | `armv7/supolicy` | `e0bb821a3f7acc2f83abb7cd2c223b431d8efefffa728cd533086ef18f9182a0` |
| `assets/supersu/libsupol.so` | `armv7/libsupol.so` | `3aff9306f10b60e35a9253785cde739ad4a07015e4a639c122a8593ccfe6b328` |
| `assets/supersu/Superuser.apk` | `common/Superuser.apk` | `2c7be9795a408d6fc74bc7286658dfe12252824867c3a2b726c1f3c78cee918b` |

- SuperSU 由 **Chainfire** 开发，版权归其作者所有。
- 本项目与 Chainfire / SuperSU 官方无关联，也不对其授权作任何额外声明。
- 未确认再分发权限前，请勿公开这些文件或包含它们的 APK。构建脚本不会自动下载这些文件。
- 本地文件、Git 跟踪文件和 APK 内容可能不同，发布前请分别核对。

## 启动图标和品牌标识

`res/drawable-*/ic_launcher.png` 为应用启动图标。项目的 MIT 许可不授予任何第三方商标、车标或品牌图形的使用权。公开源码或分发安装包前，请确认相关权利或换用有明确授权的素材。本项目与领克、吉利及其关联公司无官方隶属或背书关系。

## Android

本项目只调用 Android 系统 API，不包含 AOSP 源码。Android 是 Google LLC 的商标。
