#!/bin/bash
# AAB 에 올리기용 열쇠로 서명한다. 사용: KEY_B64, KEY_PASSWORD 를 환경에 두고  sign.sh 입력.aab 출력.aab
set -euo pipefail
K=$(mktemp); trap 'rm -f "$K"' EXIT
printf '%s' "$KEY_B64" | tr -d ' \r\n' | base64 -d > "$K"
export KEY_PASSWORD
ALIAS=$(keytool -J-Duser.language=en -list -v -keystore "$K" -storetype PKCS12 -storepass:env KEY_PASSWORD | sed -n 's/^Alias name: //p' | head -1)
[ -n "$ALIAS" ] || { echo "열쇠나 비밀번호가 맞지 않아요"; exit 1; }
jarsigner -keystore "$K" -storetype PKCS12 -storepass:env KEY_PASSWORD -sigalg SHA256withRSA -digestalg SHA-256 -signedjar "$2" "$1" "$ALIAS"
jarsigner -verify "$2" | grep -q "jar verified" && echo "서명 완료: $2"
