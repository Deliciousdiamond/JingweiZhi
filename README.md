<div align="center">
  <img src="docs/icon-preview.png" width="132" alt="经纬志应用图标">
  <h1>经纬志 · Atlas of Here</h1>
  <p>输入你的公网 IP，输出脚下这片土地的百科。<br><b>Material 3 风格</b>自绘界面、<b>纯 Java + Android 框架 API</b>（无 Gradle、无 AndroidX、无第三方 UI 库），APK 约 540 KB。</p>
  <p>
    <a href="https://github.com/Deliciousdiamond/JingweiZhi/releases/latest"><img alt="GitHub Release" src="https://img.shields.io/github/v/release/Deliciousdiamond/JingweiZhi?display_name=tag&sort=semver&style=flat-square&label=release"></a>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
    <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/license-MIT-blue?style=flat-square"></a>
    <img alt="No Gradle" src="https://img.shields.io/badge/build-aapt%20%2B%20javac%20%2B%20d8-lightgrey?style=flat-square">
  </p>
</div>

> 最新安装包见 [Releases](https://github.com/Deliciousdiamond/JingweiZhi/releases/latest)（`JingweiZhi-1.0.1.apk`，Android 8.0+）。源码使用 MIT 许可证；百科内容与图片版权归原作者/平台所有。

## 功能

- **检测公网 IP**：依次尝试 ipwho.is（中文地名）、ipinfo.io、api.ip.sb；中国 IP 可再用 pconline 补全中文省/市；无需定位权限。
- **当地百科**：以省/市/国家为线索，从百度百科抓取词条摘要、结构化资料卡与封面图；主卡片直接展示完整摘要与六项重点档案，阅读页展示全部词条、全部资料卡与网络定位信息。
- **三级地方志**：城市志、省域志、国家志自动去重（如新加坡这类城市国家只保留一条）；相关词条校验会过滤同名人物、球队、书籍等误匹配。
- **离线国家档案**：内置 250 个国家和地区的名称、旗帜、首都、人口、面积、语言、货币、区号等数据；断网或百科接口故障时仍能给出「国家/地区/城市 + 离线资料」页面。
- **备用百科源**：百度百科对非中国大陆出口 IP 有时不可达或返回 `errno`，此时自动改用中文维基百科（MediaWiki API）。港澳台不启用备用源：百科不可用时只展示内置档案与本地导语，保持内地规范表述。
- **动画**：雷达扫描 + 旋转经纬网球加载页、圆形揭开转场、极光流动背景、可旋转的本地位置地球、脉冲定位点、本地时间日轨、指南针、信号柱、数字滚动、IP 乱码还原、Ken Burns 图片渐显等。
- **Material 3**：大字号排版、圆角卡片层级、色调按钮/标签、Ripple 反馈、分类色板随大洲变化（亚洲青岚 / 欧洲鸢尾 / 北美暮霞 / 南美雨林 / 非洲日冕 / 大洋洲潮汐 / 南极极光），共 7 套色调方案，每套含 primary / secondary / tertiary 三组角色色。
- **不截断**：地名、运营商名、资料卡字段与百科段落全部完整展示；字段自动换行，两列卡片自动等高，标签行与来源链接横向滚动，长页面纵向滚动；首页的百科长摘要在卡片内部的滚动栏中展示（最大高度 336dp，超出时出现滑动提示）。
- **阅读页**：封面大图、折叠顶栏、阅读进度线、完整词条、资料卡、网络定位、来源链接与分享。
- **隐私**：只申请 `INTERNET` 与 `ACCESS_NETWORK_STATE`；不申请定位、通讯录、存储等权限。位置来自公网 IP 推断，会注明「城市级估算」。

## 界面速览

- **首页**：极光头图 + 动态地球 + IP 胶囊卡 → 时间胶囊 → 本地时刻（实时走时 + 24 小时日轨）→ 基础信息（坐标罗盘卡 / 网络归属卡 + 等高的两列资料格）→ 百科（封面、摘要、基础档案、阅读按钮）→ 国家/地区概览（人口面积滚动计数）→ 重新探测与来源说明。
- **阅读页**：全宽封面 + 速览 + 各词条全文 + 资料卡 + 网络定位 + 来源。

## 数据来源与声明

| 用途 | 来源 |
|---|---|
| IP 归属地（中文） | [ipwho.is](https://ipwho.is/)；备用 [ipinfo.io](https://ipinfo.io/)、[ip.sb](https://ip.sb/)、[pconline IP 查询](https://whois.pconline.com.cn/) |
| 中文百科（主） | [百度百科词条卡片开放接口](https://baike.baidu.com/)（非官方、无 SLA；仅抓取摘要/资料卡/封面） |
| 中文百科（备） | [中文维基百科 MediaWiki API](https://zh.wikipedia.org/) |
| 国家/地区离线数据 | [mledoze/countries](https://github.com/mledoze/countries)（ODbL）、[umpirsky/country-list](https://github.com/umpirsky/country-list) 等 CLDR 中文列表、[世界银行公开人口数据](https://data.worldbank.org/)（最新可得年份） |
| 繁简转换 | [OpenCC TSCharacters](https://github.com/BYVoid/OpenCC)（Apache-2.0，单字映射，已写入 `T2S.java`） |
| 图标 | [Material Design Icons](https://github.com/google/material-design-icons)（Apache-2.0，圆角集合） |

百科摘要与图片版权归原作者/平台所有；应用只做摘录展示并始终提供原文链接。国家资料仅作概览，人口为世界银行最新可得年份，可能与最新官方数字有差异。港澳台按中国省级区域呈现：五星红旗、地区概览、台湾用「省会」、港澳不设首都字段；百度百科查询台湾时优先使用「台湾省」词条。

## 许可证

- 应用代码：**MIT**（[LICENSE](LICENSE)）。
- 内置图标、繁简映射、国家离线数据等第三方资源的许可证与署名见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)（含 Apache-2.0、ODbL-1.0、Unicode License v3 副本）。

## 构建

需要 JDK 17（`javac -source 8 -target 8`）、Android SDK Build-Tools 34、Android Platform 29 的 `android.jar`、`zip`，以及本地签名密钥。仓库不包含 SDK 与密钥。详见 [BUILDING.md](BUILDING.md)。

```bash
cp .env.example .env      # 编辑 KEYSTORE_PASS 等
./scripts/generate-keystore.sh   # 若还没有密钥
./build.sh                # 产物：build/JingweiZhi-1.0.1.apk
```

构建完成后可用 `COPY_TO="/你的/下载目录/JingweiZhi-1.0.1.apk" ./build.sh` 同时复制一份到手机可访问的位置。

## 工程结构

```
app/src/com/deliciousdiamond/jingweizhi/
  MainActivity.java      首页（加载层、内容层、扫描/揭开动画、实时时钟、刷新、分享）
  ArticleActivity.java   长文阅读页（封面、阅读进度、词条全文、资料卡）
  AtlasApp.java          Application
  data/                  定位、百度百科、维基百科、缓存与数据模型
  ui/                    Material 3 样式、极光/地球/雷达/日轨/指南针/信号等自绘视图
  util/                  格式化、繁简转换、诊断
app/assets/countries.json  离线国家资料（由 tools/build_countries.py 生成）
tools/                   构建国家资料、图标与 JVM 逻辑测试
```

## 质量验证

- `tools/jvmtest/LogicTest.java`：在桌面 JVM 上验证繁简转换、省级名称规范、港澳台字段与导语、缓存版本、真实百度百科抓取（深圳/台北/香港/东京/纽约/巴塞罗那）以及维基百科备用源的校验规则。结果通过（`RESULT failures=0`）。
- APK：`aapt dump badging` 确认版本 `1.0.1`（versionCode 2）、权限仅 INTERNET/ACCESS_NETWORK_STATE；`apksigner verify` 通过（v2/v3）。
- 诊断开关：`files/atlas-debug.flag` 仅启用本地日志（不上传）；`files/atlas-shot.flag` 启用应用自绘截图（QA 用）。两者默认均不存在；发布状态不写日志、不自动滚动、不自动跳页。

## 已知限制

- IP 定位是城市级估算，移动网络可能显示运营商出口城市；请不要把它当精确地址。
- 百度百科接口为公开非官方接口，可能限流或返回 `errno`；接口摘要上限约 400 字，应用会标注「摘录」并链接全文。若出口 IP 位于海外，自动切换维基百科；两者都不可用时显示离线档案。
- 应用未集成离线全文百科；无网络时只能展示离线国家资料与缓存的上一次结果。
- 界面锁定竖屏，以保证动画与排版效果。
