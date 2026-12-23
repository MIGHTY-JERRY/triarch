#!/usr/bin/env bash
# Downloads fonts + chess pieces and restores the signing key. Run once before building
# (GitHub Actions does this automatically). Needs: bash, curl, python3, base64.
set -euo pipefail
cd "$(dirname "$0")/.."
RES=app/src/main/res
mkdir -p "$RES/font" "$RES/drawable" build/svg

G=https://raw.githubusercontent.com/google/fonts/main/ofl
curl -fsSL -o "$RES/font/anton_regular.ttf"   "$G/anton/Anton-Regular.ttf"
curl -fsSL -o "$RES/font/barlow_regular.ttf"  "$G/barlow/Barlow-Regular.ttf"
curl -fsSL -o "$RES/font/barlow_medium.ttf"   "$G/barlow/Barlow-Medium.ttf"
curl -fsSL -o "$RES/font/barlow_semibold.ttf" "$G/barlow/Barlow-SemiBold.ttf"
curl -fsSL -o "$RES/font/barlow_bold.ttf"     "$G/barlow/Barlow-Bold.ttf"

L=https://raw.githubusercontent.com/lichess-org/lila/master/public/piece/cburnett
for c in w b; do for p in K Q R B N P; do
  curl -fsSL -o "build/svg/$c$p.svg" "$L/$c$p.svg"
done; done
python3 tools/convert_pieces.py build/svg "$RES/drawable"

if ! { base64 -d app/friends.jks.b64 > app/friends.jks 2>/dev/null && \
       keytool -list -keystore app/friends.jks -storepass triarch >/dev/null 2>&1; }; then
  echo "signing key missing or unreadable -> generating a new one"
  rm -f app/friends.jks
  keytool -genkeypair -keystore app/friends.jks -alias triarch -keyalg RSA -keysize 2048 \
    -validity 36500 -storepass triarch -keypass triarch -dname "CN=Triarch, O=Jashan, C=IN"
fi
echo "assets ready"
