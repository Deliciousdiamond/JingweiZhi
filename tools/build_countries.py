#!/usr/bin/env python3
"""Build the compact offline country dataset shipped in assets/countries.json.

Sources (downloaded into tools/.cache by fetch_data.py):
  * mledoze/countries (ODbL) for ISO codes, capital, area, languages, currencies, idd
  * umpirsky/country-list, language-list, currency-list (CLDR-derived) for zh_CN names
  * World Bank API SP.POP.TOTL for the latest population figures
"""
import csv
import io
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(ROOT, ".cache")
OUT = os.path.join(ROOT, "..", "app", "assets", "countries.json")

REGION_ZH = {
    "Asia": "亚洲", "Europe": "欧洲", "Africa": "非洲",
    "Americas": "美洲", "Oceania": "大洋洲", "Antarctic": "南极洲",
}
REGION_CODE = {
    "Asia": "AS", "Europe": "EU", "Africa": "AF", "Oceania": "OC", "Antarctic": "AN",
}
CONTINENT_ZH = {
    "AS": "亚洲", "EU": "欧洲", "AF": "非洲", "NA": "北美洲", "SA": "南美洲",
    "OC": "大洋洲", "AN": "南极洲",
}
NORTH_AMERICA_SUBREGIONS = {"North America", "Central America", "Caribbean"}
SUBREGION_ZH = {
    "Australia and New Zealand": "澳大利亚与新西兰",
    "Caribbean": "加勒比地区",
    "Central America": "中美洲",
    "Central Asia": "中亚",
    "Central Europe": "中欧",
    "Eastern Africa": "东非",
    "Eastern Asia": "东亚",
    "Eastern Europe": "东欧",
    "Melanesia": "美拉尼西亚",
    "Micronesia": "密克罗尼西亚",
    "Middle Africa": "中非",
    "North America": "北美洲",
    "Northern Africa": "北非",
    "Northern Europe": "北欧",
    "Polynesia": "波利尼西亚",
    "South America": "南美洲",
    "South-Eastern Asia": "东南亚",
    "Southeast Europe": "东南欧",
    "Southern Africa": "南部非洲",
    "Southern Asia": "南亚",
    "Southern Europe": "南欧",
    "Western Africa": "西非",
    "Western Asia": "西亚",
    "Western Europe": "西欧",
}
COUNTRY_ZH_OVERRIDE = {
    "HK": "中国香港",
    "MO": "中国澳门",
    "TW": "中国台湾",
    "PS": "巴勒斯坦",
    "CD": "刚果（金）",
    "CG": "刚果（布）",
    "SZ": "斯威士兰",
    "XK": "科索沃",
}
# Common capital names in Chinese. Anything not listed falls back to the English name.
CAPITAL_ZH = {
    "CN": "北京", "US": "华盛顿", "JP": "东京", "GB": "伦敦", "FR": "巴黎", "DE": "柏林",
    "IT": "罗马", "ES": "马德里", "CA": "渥太华", "AU": "堪培拉", "NZ": "惠灵顿",
    "KR": "首尔", "KP": "平壤", "SG": "新加坡", "MY": "吉隆坡", "TH": "曼谷", "VN": "河内",
    "PH": "马尼拉", "ID": "雅加达", "IN": "新德里", "PK": "伊斯兰堡", "BD": "达卡",
    "LK": "科伦坡", "NP": "加德满都", "RU": "莫斯科", "UA": "基辅", "TR": "安卡拉",
    "SA": "利雅得", "AE": "阿布扎比", "QA": "多哈", "IL": "耶路撒冷", "EG": "开罗",
    "ZA": "比勒陀利亚、开普敦、布隆方丹", "NG": "阿布贾", "KE": "内罗毕", "ET": "亚的斯亚贝巴",
    "BR": "巴西利亚", "AR": "布宜诺斯艾利斯", "CL": "圣地亚哥", "PE": "利马", "CO": "波哥大",
    "MX": "墨西哥城", "CU": "哈瓦那", "SE": "斯德哥尔摩", "NO": "奥斯陆", "DK": "哥本哈根",
    "FI": "赫尔辛基", "NL": "阿姆斯特丹", "BE": "布鲁塞尔", "CH": "伯尔尼", "AT": "维也纳",
    "PL": "华沙", "CZ": "布拉格", "HU": "布达佩斯", "GR": "雅典", "PT": "里斯本",
    "IE": "都柏林", "IS": "雷克雅未克", "RO": "布加勒斯特", "BG": "索非亚", "RS": "贝尔格莱德",
    "HR": "萨格勒布", "KZ": "阿斯塔纳", "UZ": "塔什干", "MN": "乌兰巴托", "KH": "金边",
    "LA": "万象", "MM": "内比都", "BN": "斯里巴加湾市", "TL": "帝力", "FJ": "苏瓦",
    "PG": "莫尔兹比港", "IR": "德黑兰", "IQ": "巴格达", "SY": "大马士革", "JO": "安曼",
    "LB": "贝鲁特", "KW": "科威特城", "OM": "马斯喀特", "BH": "麦纳麦", "YE": "萨那",
    "AF": "喀布尔", "HK": "", "MO": "", "TW": "台北", "BY": "明斯克", "LT": "维尔纽斯",
    "LV": "里加", "EE": "塔林", "SI": "卢布尔雅那", "SK": "布拉迪斯拉发", "CY": "尼科西亚",
    "MT": "瓦莱塔", "LU": "卢森堡", "MC": "摩纳哥", "AD": "安道尔城", "SM": "圣马力诺",
    "LI": "瓦杜兹", "VA": "梵蒂冈城", "AL": "地拉那", "BA": "萨拉热窝", "ME": "波德戈里察",
    "MK": "斯科普里", "MD": "基希讷乌", "GE": "第比利斯", "AM": "埃里温", "AZ": "巴库",
    "TM": "阿什哈巴德", "KG": "比什凯克", "TJ": "杜尚别", "BT": "廷布", "MV": "马累",
    "SC": "维多利亚", "MU": "路易港", "MG": "塔那那利佛", "MZ": "马普托", "ZM": "卢萨卡",
    "ZW": "哈拉雷", "BW": "哈博罗内", "NA": "温得和克", "AO": "罗安达", "TZ": "多多马",
    "UG": "坎帕拉", "RW": "基加利", "BI": "基特加", "CD": "金沙萨", "CG": "布拉柴维尔",
    "CM": "雅温得", "CI": "亚穆苏克罗", "GH": "阿克拉", "SN": "达喀尔", "ML": "巴马科",
    "NE": "尼亚美", "TD": "恩贾梅纳", "SD": "喀土穆", "SS": "朱巴", "LY": "的黎波里",
    "TN": "突尼斯", "DZ": "阿尔及尔", "MA": "拉巴特", "MR": "努瓦克肖特", "SO": "摩加迪沙",
    "DJ": "吉布提", "ER": "阿斯马拉", "GA": "利伯维尔", "GQ": "马拉博", "CF": "班吉",
    "SL": "弗里敦", "LR": "蒙罗维亚", "TG": "洛美", "BJ": "波多诺伏", "BF": "瓦加杜古",
    "GM": "班珠尔", "GW": "比绍", "GN": "科纳克里", "CV": "普拉亚", "ST": "圣多美",
    "PA": "巴拿马城", "CR": "圣何塞", "NI": "马那瓜", "HN": "特古西加尔巴", "SV": "圣萨尔瓦多",
    "GT": "危地马拉城", "BZ": "贝尔莫潘", "DO": "圣多明各", "HT": "太子港", "JM": "金斯敦",
    "TT": "西班牙港", "BB": "布里奇敦", "BS": "拿骚", "EC": "基多", "VE": "加拉加斯",
    "GY": "乔治敦", "SR": "帕拉马里博", "UY": "蒙得维的亚", "PY": "亚松森", "BO": "苏克雷",
    "CR2": "", "KI": "南塔拉瓦", "MH": "马朱罗", "FM": "帕利基尔", "PW": "梅莱凯奥克",
    "NR": "亚伦", "TV": "富纳富提", "WS": "阿皮亚", "TO": "努库阿洛法", "VU": "维拉港",
    "SB": "霍尼亚拉", "CK": "阿瓦鲁阿", "NU": "阿洛菲",
}
# mledoze uses terminologic ISO 639-3 codes; the CLDR list is keyed by ISO 639-1/2.
LANG_ALIAS = {
    "zho": "zh", "deu": "de", "fra": "fr", "ces": "cs", "ell": "el", "fas": "fa",
    "hye": "hy", "isl": "is", "kat": "ka", "mkd": "mk", "mri": "mi", "msa": "ms",
    "mya": "my", "nld": "nl", "ron": "ro", "slk": "sk", "sqi": "sq", "prs": "fa",
}
LANG_ZH_EXTRA = {
    "ber": "柏柏尔文", "cnr": "黑山文", "nrf": "诺曼文", "crs": "塞舌尔克里奥尔文",
    "pov": "几内亚比绍克里奥尔文", "bjz": "伯利兹克里奥尔文", "kck": "卡兰加文",
    "khi": "科伊桑文", "kwn": "宽加利文", "mey": "哈桑尼亚阿拉伯文", "ndc": "恩道文",
    "nfr": "纳法安拉文", "nzs": "新西兰手语", "pih": "皮特凯恩-诺福克文", "smi": "萨米文",
    "toi": "赞比亚通加文", "zdj": "科摩罗文", "zib": "津巴布韦手语", "bwg": "巴韦文",
    "cal": "卡罗琳文", "hgm": "海奥姆文", "khi": "科伊桑文", "bar": "巴伐利亚文",
    "ckb": "中库尔德文", "fil": "菲律宾文", "gil": "吉尔伯特文", "gsw": "瑞士德文",
    "hif": "斐济印地文", "jam": "牙买加克里奥尔文", "loz": "洛兹文", "lua": "卢巴文",
    "mfe": "毛里求斯克里奥尔文", "niu": "纽埃文", "nso": "北索托文", "pap": "帕皮阿门托文",
    "pau": "帕劳文", "rar": "拉罗汤加文", "tet": "德顿文", "tkl": "托克劳文", "tpi": "托克皮辛文",
    "tvl": "图瓦卢文", "arc": "阿拉米文", "div": "迪维希文", "dzo": "宗卡文",
}


def load(name):
    with open(os.path.join(CACHE, name), encoding="utf-8") as f:
        return json.load(f)


def clean(s):
    return re.sub(r"\s+", " ", (s or "").strip())


def calling_code(idd):
    if not idd:
        return ""
    root = idd.get("root") or ""
    suffixes = idd.get("suffixes") or []
    if not root:
        return ""
    if len(suffixes) == 1:
        return root + suffixes[0]
    if len(suffixes) == 2:
        candidate = root + suffixes[0]
        if len(candidate) <= 5:
            return candidate
    return root


def flag(code):
    code = (code or "").upper()
    if len(code) != 2 or not code.isalpha():
        return ""
    return chr(0x1F1E6 + ord(code[0]) - 65) + chr(0x1F1E6 + ord(code[1]) - 65)


def main():
    countries = load("countries_en.json")
    country_zh = load("country_zh.json")
    language_zh = load("language_zh.json")
    currency_zh = load("currency_zh.json")
    population = load("population_latest.json")

    # ISO 639-2/B -> alpha-2 fallback mapping.
    csv_text = open(os.path.join(CACHE, "language-codes-3b2.csv"), encoding="utf-8").read()
    alpha3_to_alpha2 = {}
    for row in csv.DictReader(io.StringIO(csv_text)):
        alpha3_to_alpha2.setdefault(row["alpha3-b"], row["alpha2"])

    lang_alias_b = {
        "deu": "ger", "fra": "fre", "ces": "cze", "ell": "gre", "fas": "per", "hye": "arm",
        "isl": "ice", "kat": "geo", "mkd": "mac", "mri": "mao", "msa": "may", "mya": "bur",
        "nld": "dut", "ron": "rum", "slk": "slo", "sqi": "alb", "zho": "chi", "prs": "per",
    }

    def language_name(code, english):
        for key in (code, LANG_ALIAS.get(code), lang_alias_b.get(code)):
            if not key:
                continue
            if key in language_zh:
                return language_zh[key]
            if key in LANG_ZH_EXTRA:
                return LANG_ZH_EXTRA[key]
            a2 = alpha3_to_alpha2.get(key)
            if a2 and a2 in language_zh:
                return language_zh[a2]
        return english or code

    SPECIAL_REGIONS = {
        "HK": {"kind": "sar", "name": "中国香港", "official": "中华人民共和国香港特别行政区", "capital": "", "flag": "\U0001F1E8\U0001F1F3"},
        "MO": {"kind": "sar", "name": "中国澳门", "official": "中华人民共和国澳门特别行政区", "capital": "", "flag": "\U0001F1E8\U0001F1F3"},
        "TW": {"kind": "tw", "name": "中国台湾", "official": "中国台湾地区", "capital": "台北",
               "flag": "\U0001F1E8\U0001F1F3", "en": "Taiwan, China", "oen": "Taiwan, China"},
    }
    out = {}
    for c in countries:
        code = c.get("cca2")
        if not code:
            continue
        cca3 = c.get("cca3") or ""
        zho = (c.get("translations") or {}).get("zho") or {}
        name = COUNTRY_ZH_OVERRIDE.get(code) or country_zh.get(code) or zho.get("common") or c.get("name", {}).get("common")
        official = zho.get("official") or name
        if code in ("HK", "MO") and code in COUNTRY_ZH_OVERRIDE:
            official = zho.get("official") or name
        caps = c.get("capital") or []
        if code in CAPITAL_ZH:
            cap = CAPITAL_ZH[code]
        else:
            cap = "、".join(clean(x) for x in caps)
        raw_langs = c.get("languages") or {}
        langs = []
        for lc, en in raw_langs.items():
            zh = language_name(lc, en)
            if zh and zh not in langs:
                langs.append(zh)
        currencies = c.get("currencies") or {}
        curr_parts, curr_codes, curr_symbols = [], [], []
        for cc, info in currencies.items():
            cc_zh = currency_zh.get(cc) or (info.get("name") if isinstance(info, dict) else str(info))
            curr_parts.append(cc_zh)
            curr_codes.append(cc)
            if isinstance(info, dict) and info.get("symbol"):
                curr_symbols.append(info["symbol"])
        pop_entry = population.get(cca3)
        pop_year, pop = (pop_entry[0], pop_entry[1]) if pop_entry else (None, None)
        if c.get("region") == "Americas":
            rc = "NA" if c.get("subregion") in NORTH_AMERICA_SUBREGIONS else "SA"
        else:
            rc = REGION_CODE.get(c.get("region"), "")
        spec = SPECIAL_REGIONS.get(code)
        if spec:
            name = spec["name"]
            official = spec["official"]
            cap = spec["capital"]
        entry = {
            "n": clean(name),
            "o": clean(official),
            "en": clean(c.get("name", {}).get("common") or ""),
            "oen": clean(c.get("name", {}).get("official") or ""),
            "c": clean(cap),
            "rc": rc,
            "r": CONTINENT_ZH.get(rc, REGION_ZH.get(c.get("region"), c.get("region") or "")),
            "s": SUBREGION_ZH.get(c.get("subregion"), c.get("subregion") or ""),
            "a": c.get("area"),
            "p": pop,
            "py": pop_year,
            "l": langs[:8],
            "cur": "、".join(curr_parts),
            "cc": curr_codes[0] if curr_codes else "",
            "cs": curr_symbols[0] if curr_symbols else "",
            "dial": calling_code(c.get("idd")),
            "ioc": cca3,
            "f": (spec["flag"] if spec else flag(code)),
        }
        if spec:
            entry["k"] = spec["kind"]
            if spec.get("en"):
                entry["en"] = spec["en"]
            if spec.get("oen"):
                entry["oen"] = spec["oen"]
        out[code] = {k: v for k, v in entry.items() if v not in (None, "", [], {})}

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
    print("wrote", os.path.normpath(OUT), len(out), "countries", os.path.getsize(OUT), "bytes")
    missing_pop = [k for k, v in out.items() if "p" not in v]
    print("countries without population:", len(missing_pop), missing_pop[:20])
    missing_lang = [k for k, v in out.items() if not v.get("l")]
    print("countries without languages:", len(missing_lang), missing_lang[:30])
    missing_cur = [k for k, v in out.items() if not v.get("cur")]
    print("countries without currency:", len(missing_cur), missing_cur[:20])
    for k in ("CN", "US", "JP", "SG", "DE", "ZA", "HK", "TW"):
        print(k, json.dumps(out.get(k), ensure_ascii=False))


if __name__ == "__main__":
    main()
