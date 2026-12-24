# assets/supersu

本地 Git 跟踪以下四个文件。未获再分发授权时，公开导出的本目录仅保留本文档。

官方 **SuperSU v2.82-SR5**（ARMv7 / 32 位）原样文件，供离线安装使用。

来源：`SR5-SuperSU-v2.82-SR5-20171001224502.zip`

- `su`、`supolicy`、`libsupol.so` 来自压缩包的 `armv7/`
- `Superuser.apk` 来自压缩包的 `common/`

| 文件 | SHA-256 |
| --- | --- |
| `su` | `764f3ae9846a4ef85572fce4780abfffee60171e57dd7c259f025428a2e9e30e` |
| `supolicy` | `e0bb821a3f7acc2f83abb7cd2c223b431d8efefffa728cd533086ef18f9182a0` |
| `libsupol.so` | `3aff9306f10b60e35a9253785cde739ad4a07015e4a639c122a8593ccfe6b328` |
| `Superuser.apk` | `2c7be9795a408d6fc74bc7286658dfe12252824867c3a2b726c1f3c78cee918b` |

安装时 `su` 会被复制到 `/system/xbin/su`、`/system/xbin/daemonsu` 和 `/system/bin/.ext/.su`。

这些文件不适用本仓库的 MIT License，详见仓库根目录的 `THIRD_PARTY_NOTICES.md`。
