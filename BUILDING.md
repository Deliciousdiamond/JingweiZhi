# 构建指南

「经纬志」不依赖 Gradle、Kotlin、AndroidX 或第三方库，用纯 Java 与 Android 框架 API 直接生成签名 APK。

## 需要什么

| 工具 | 用途 |
|---|---|
| JDK 17（`javac -source 8 -target 8`） | `javac`、`keytool`、`d8`、`apksigner` 的运行时 |
| Android SDK Build-Tools 34.0.0 | `aapt`、`d8`、`zipalign`、`apksigner`、`core-lambda-stubs.jar` |
| Android Platform 29 的 `android.jar` | 编译与目标 API 29 |
| `zip`、`bash` | 打包与构建脚本 |

应用 minSdk 26（Android 8.0+），targetSdk 29。

## 1. 准备签名密钥

只需一次。**不要把密钥或密码提交到 Git。**

```bash
cp .env.example .env
# 编辑 .env，把 KEYSTORE_PASS 改成自己的强密码（至少 6 位）
./scripts/generate-keystore.sh
```

脚本在 `keystore/release.jks` 生成 PKCS12 密钥库（别名 `release`），并拒绝覆盖已有文件。也可使用自己的密钥：

```bash
export KEYSTORE="/path/to/your.jks"
export KEY_ALIAS="your-alias"
export KEYSTORE_PASS="..."
```

密钥决定以后能否覆盖升级同一个应用，请妥善保管本地副本。

## 2. 配置工具路径

`.env` 示例：

```bash
KEYSTORE_PASS=change-me
ANDROID_JAR=/path/to/android-sdk/platforms/android-29/android.jar
BUILD_TOOLS=/path/to/android-sdk/build-tools/34.0.0
# 可选：自定义签名
# KEYSTORE=keystore/release.jks
# KEY_ALIAS=release
# KEY_PASS=
# 仅 ARM64 主机需要（见下文）
# WRAPPER_DIR=/path/to/wrappers
```

也可以全部通过环境变量传入：`ANDROID_JAR`、`BUILD_TOOLS`、`LAMBDA_STUBS`、`KEYSTORE`、`KEY_ALIAS`、`KEYSTORE_PASS`、`KEY_PASS`、`OUT`、`COPY_TO`。

## 3. 构建

```bash
./build.sh
# 产物：build/JingweiZhi-1.0.1.apk 与 .sha256
```

同时复制到手机下载目录：

```bash
COPY_TO="/sdcard/Download/DSH-Go/JingweiZhi-1.0.1.apk" ./build.sh
```

`build.sh` 会：
1. 用 `aapt` 生成 `R.java`（包含 `app/assets`）；
2. 用 `javac`（Java 8 语法）编译；
3. 用 `d8` 生成 dex；
4. 用 `aapt` 打包资源与资产，并加入 `classes.dex`；
5. `zipalign` 对齐，`apksigner` 以 v1/v2/v3 签名并校验；
6. 写出 APK 和 SHA-256 校验文件。

## 4. 验证与安装

```bash
apksigner verify --verbose --print-certs build/JingweiZhi-1.0.1.apk
aapt dump badging build/JingweiZhi-1.0.1.apk | head -12
# 把 APK 复制到手机后，用文件管理器打开安装（允许安装未知来源应用）
```

升级安装会保留本地缓存与诊断开关文件；签名必须与旧版一致。

## 在 ARM64 主机上构建

官方 Build-Tools 中的 `aapt` 与 `zipalign` 是 x86_64 二进制。在 ARM64 Linux（如 Android 手机上的 proot 环境）中，需要安装 `qemu-user-static` 与 x86_64 兼容库，并用包装脚本：

```bash
#!/bin/sh
export LD_LIBRARY_PATH="/usr/x86_64-linux-gnu/lib:${LD_LIBRARY_PATH:-}"
exec qemu-x86_64-static -L /usr/x86_64-linux-gnu /path/to/build-tools/aapt "$@"
```

`zipalign` 同理。把包装脚本目录设为 `WRAPPER_DIR`，`build.sh` 会把它放在 `BUILD_TOOLS` 之前查找；`d8` 与 `apksigner` 是调用 JDK 的脚本，不需要模拟。

## 重新生成资源（可选）

```bash
python3 tools/build_countries.py   # 生成 app/assets/countries.json（需要 tools/.cache 中的原始数据）
python3 tools/build_assets.py      # 从缓存 SVG 生成矢量图标与启动图标
```

`tools/build_countries.py` 需要 `tools/.cache/` 下的 mledoze/countries、umpirsky 中文列表、世界银行人口数据与 `language-codes-3b2.csv`；这些大文件未提交，可按脚本注释中的来源重新下载。

## 逻辑测试（可选）

`tools/jvmtest/LogicTest.java` 是一个桌面 JVM 测试，需要 `org.json` jar 和 Android 的 `android.jar`（用 `android.text` 的最小桩替换 `Html`）。把 `org.json` 放到 `tools/.cache/testlib/json.jar`，然后：

```bash
# 先构建一次，生成 build/classes
mkdir -p /tmp/jwt && javac -encoding UTF-8 \
  -cp build/classes:tools/.cache/testlib/json.jar:$ANDROID_JAR \
  -d /tmp/jwt tools/jvmtest/android/text/*.java tools/jvmtest/LogicTest.java
java -cp /tmp/jwt:build/classes:tools/.cache/testlib/json.jar:$ANDROID_JAR LogicTest
```

测试包含真实百度百科网络请求（深圳/台北/香港/东京/纽约/巴塞罗那）；离线时相关在线断言会失败，其余离线断言仍会执行。

## 常见报错

- `aapt: cannot execute: required file not found`：在 ARM64 上直接执行了 x86 版 aapt，配置 `WRAPPER_DIR`。
- `Unable to find method metafactory`：`LAMBDA_STUBS` 没有指向 `core-lambda-stubs.jar`。
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`：同包名但签名不同，先备份/卸载旧版。
- 百科为空：检查出口网络是否能访问 `baike.baidu.com`；应用会自动尝试维基百科备用源。可临时在 `Android/data/com.deliciousdiamond.jingweizhi/files/` 放一个空文件 `atlas-debug.flag`，重启应用后读取同目录 `atlas-debug.log` 排查（仅本地保存，不会上传）。
