#!/usr/bin/env bash
# 生成仅保存在本地的发布签名密钥；已存在时拒绝覆盖。
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi
KEYSTORE="${KEYSTORE:-keystore/release.jks}"
KEY_ALIAS="${KEY_ALIAS:-release}"
if [ -z "${KEYSTORE_PASS:-}" ]; then
  echo "error: 请先在 .env 中设置 KEYSTORE_PASS（至少 6 位）" >&2
  exit 1
fi
if [ -f "$KEYSTORE" ]; then
  echo "error: 密钥库已存在，拒绝覆盖：$KEYSTORE" >&2
  exit 1
fi
mkdir -p "$(dirname "$KEYSTORE")"
keytool -genkeypair -v -keystore "$KEYSTORE" -storetype PKCS12 \
  -alias "$KEY_ALIAS" -keyalg RSA -keysize 4096 -validity 10000 \
  -storepass "$KEYSTORE_PASS" -keypass "${KEY_PASS:-$KEYSTORE_PASS}" \
  -dname "CN=Jingwei Zhi, OU=Mobile, O=DeliciousDiamond, L=Shenzhen, ST=Guangdong, C=CN"
chmod 600 "$KEYSTORE"
echo "生成完成：$KEYSTORE（别名 $KEY_ALIAS）。请备份密钥库和密码，丢失后无法覆盖升级。"
