#!/usr/bin/env bash
# Puts the orbit and starscript sources into the project, drops the build-time download from
# maven.meteordev.org and removes Meteor's GitHub files. Changes nothing unless both sources are verified.
set -euo pipefail

ORBIT_GIT="${ORBIT_GIT:-https://github.com/MeteorDevelopment/orbit}"
STAR_GIT="${STAR_GIT:-https://github.com/MeteorDevelopment/starscript}"
MAVEN="${MAVEN:-https://maven.meteordev.org/releases}"

die() { echo "HATA: $*" >&2; echo "Hicbir sey degistirilmedi. Bu ekranin goruntusunu gonder." >&2; exit 1; }

[ -f build.gradle.kts ] || die "proje klasorunde degilsin"
grep -q 'libs\.orbit' build.gradle.kts || die "bu islem zaten yapilmis gorunuyor"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# find_source <git> <version> <published jar> <name> : leaves the matching checkout in $TMP/<name>
find_source() {
  local git_url="$1" version="$2" jar_url="$3" name="$4"
  echo "== $name $version indiriliyor"
  git clone -q "$git_url" "$TMP/$name" || die "$name deposu indirilemedi"
  curl -fsSL "$jar_url" -o "$TMP/$name.jar" || die "$name jar dosyasi indirilemedi"

  # classes of the published library, without inner classes
  unzip -Z1 "$TMP/$name.jar" | grep '\.class$' | grep -v 'info\.class$' | sed 's/\$.*//; s/\.class$//' | sort -u > "$TMP/$name.want"

  # newest commit of that version whose files fit the published jar best: every source file must be in
  # the jar; a few extra jar classes are fine (a second class inside one file)
  local commit best="" best_extra=4 extra missing
  for commit in $(git -C "$TMP/$name" rev-list HEAD); do
    git -C "$TMP/$name" grep -qF -e "'$version'" -e "\"$version\"" -e "=$version" "$commit" -- '*.gradle' '*.kts' '*.properties' '*.toml' 2>/dev/null || continue
    git -C "$TMP/$name" ls-tree -r --name-only "$commit" -- src/main/java | grep '\.java$' | grep -v 'info\.java$' \
      | sed 's|^src/main/java/||; s|\.java$||' | sort -u > "$TMP/$name.have" || true
    [ -s "$TMP/$name.have" ] || continue
    missing=$(comm -13 "$TMP/$name.want" "$TMP/$name.have" | wc -l)
    extra=$(comm -23 "$TMP/$name.want" "$TMP/$name.have" | wc -l)
    if [ "$missing" -eq 0 ] && [ "$extra" -lt "$best_extra" ]; then best="$commit"; best_extra="$extra"; fi
  done
  if [ -n "$best" ]; then
    git -C "$TMP/$name" checkout -q "$best"
    echo "   eslesen surum bulundu: ${best:0:10} (fazladan sinif: $best_extra)"
    echo "$name $version $best" >> "$TMP/sources.txt"
    return 0
  fi
  die "$name $version icin birebir eslesen kaynak bulunamadi"
}

find_source "$ORBIT_GIT" 0.2.4 "$MAVEN/meteordevelopment/orbit/0.2.4/orbit-0.2.4.jar" orbit
find_source "$STAR_GIT" 0.2.5 "$MAVEN/org/meteordev/starscript/0.2.5/starscript-0.2.5.jar" starscript

# both are verified, only now change the project
mkdir -p licenses
for name in orbit starscript; do
  cp -r "$TMP/$name/src/main/java/." src/main/java/
  cp "$TMP/$name/LICENSE" "licenses/$name-LICENSE"
done
cp "$TMP/sources.txt" licenses/SOURCES.txt

sed -i '/jij(libs\.orbit)/d; /jij(libs\.starscript)/d' build.gradle.kts
sed -i '/^    maven {$/{N;/name = "meteor-maven"/{N;N;d}}' build.gradle.kts
sed -i '/^# Orbit (/d; /^# Starscript (/d; /^orbit = /d; /^starscript = /d' gradle/libs.versions.toml

rm -rf .github/FUNDING.yml .github/ISSUE_TEMPLATE .github/categories.yml .github/pull_request_template.md CONTRIBUTING.md

if grep -q 'meteordev\.org' build.gradle.kts; then die "build dosyasi beklenen sekilde degismedi"; fi
echo "TAMAM"
