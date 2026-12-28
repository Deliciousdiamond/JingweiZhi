# 第三方组件与数据声明 / Third-Party Notices

本项目的**源代码**以 MIT 许可证发布（见 [LICENSE](LICENSE)）。以下随附资源/数据来自第三方，遵循各自许可证；其许可证不因本项目的 MIT 许可而改变。

## 图标

- **Material Design Icons（Rounded 集合）** — © Google，Apache License 2.0。
  来源：<https://github.com/google/material-design-icons> / npm `@material-design-icons/svg`。
  本项目将其中的 SVG 路径转换为 Android VectorDrawable（`app/res/drawable/ic_*.xml`）。
  许可证副本：[licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。

## 繁简转换表

- **OpenCC `TSCharacters.txt`** — © BYVoid / OpenCC contributors，Apache License 2.0。
  来源：<https://github.com/BYVoid/OpenCC>。
  本项目提取其中的单字映射并生成 `app/src/.../util/T2S.java`。
  许可证副本：[licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)。

## 国家/地区离线数据

- **mledoze/countries** — © mledoze and contributors，Open Database License (ODbL) 1.0。
  来源：<https://github.com/mledoze/countries>。
  `app/assets/countries.json` 包含由该数据集派生的 ISO 代码、首都、面积、语言、货币、区号等字段；该数据库及其派生数据库按 ODbL 1.0 提供。
  许可证副本：[licenses/ODbL-1.0.txt](licenses/ODbL-1.0.txt)。
- **umpirsky/country-list、language-list、currency-list** — MIT License。
  来源：<https://github.com/umpirsky/country-list>、<https://github.com/umpirsky/language-list>、<https://github.com/umpirsky/currency-list>。
  用于中文（zh_CN）名称映射；这些列表衍生自 Unicode CLDR。
- **Unicode CLDR 中文名称数据** — Unicode License v3。
  来源：<https://cldr.unicode.org/>；许可证副本：[licenses/Unicode-3.0.txt](licenses/Unicode-3.0.txt)。
- **World Bank Open Data（SP.POP.TOTL 人口指标）** — CC BY 4.0。
  来源：<https://data.worldbank.org/indicator/SP.POP.TOTL>。`countries.json` 中的 `p`/`py` 字段来自该数据，标签中注明「世界银行」与年份。

## 运行时获取的内容（不随仓库或 APK 分发）

- **百度百科**（<https://baike.baidu.com/>）：应用运行时按其公开词条卡片接口获取摘要、资料卡与封面图，并展示「百度百科」来源与原文链接。文字与图片版权归百度百科及原作者所有。
- **中文维基百科**（<https://zh.wikipedia.org/>）：当百度百科不可达时的备用源，运行时通过 MediaWiki API 获取条目摘要与缩略图；文字通常以 CC BY-SA 4.0 提供，图片遵循 Wikimedia Commons 各自许可。应用展示「维基百科」来源与原文链接。
- **IP 归属地服务**：ipwho.is、ipinfo.io、api.ip.sb、whois.pconline.com.cn，仅在运行时接收公网 IP 查询结果，不随项目分发其数据。

## 商标与隶属关系

「百度百科」「维基百科」「GitHub」等名称与标识归各自权利人所有。本项目为独立开发，与上述平台无隶属、合作或背书关系；不包含任何官方 API Key 或私有凭据。

## 应用内嵌定位/调试说明

APK 中的诊断日志与 QA 截图功能默认关闭，仅在应用专属外部目录存在显式标记文件时启用，数据只保存在本机，不会上传。
