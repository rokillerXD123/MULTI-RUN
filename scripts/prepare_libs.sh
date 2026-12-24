#!/usr/bin/env bash
# Builds two small libraries from source.
#
# BlackBox's app depends on them, but their original download location (JCenter) is gone,
# so we download the source and build them as local Gradle modules (libs/*).
# settings.gradle.kts includes libs/floatingview and libs/catloadinglibrary when they exist,
# and build.gradle.kts maps the old Maven coordinates to these modules.
#
# No "pipefail" on purpose: grep finding nothing to rewrite is fine.
set -eu

git clone --depth 1 https://github.com/BathWarmth/EnFloatingView ef
git clone --depth 1 https://github.com/Rogero0o/CatLoadingView cat

mkdir -p libs/floatingview libs/catloadinglibrary
cp -r ef/floatingview/src libs/floatingview/src
cp -r cat/catloadinglibrary/src libs/catloadinglibrary/src

# Both were written for the old Android "support" library; rewrite them to AndroidX.
grep -rl "android.support" libs/floatingview/src libs/catloadinglibrary/src | xargs -r sed -i \
  -e 's/android\.support\.annotation\./androidx.annotation./g' \
  -e 's/android\.support\.v4\.view\.ViewCompat/androidx.core.view.ViewCompat/g' \
  -e 's/android\.support\.v4\.content\./androidx.core.content./g' \
  -e 's/android\.support\.v4\.app\.Fragment/androidx.fragment.app.Fragment/g' \
  -e 's/android\.support\.v7\.app\./androidx.appcompat.app./g' \
  -e 's/android\.support\.v7\.widget\./androidx.appcompat.widget./g'

cp scripts/templates/lib.gradle libs/floatingview/build.gradle
cp scripts/templates/lib.gradle libs/catloadinglibrary/build.gradle
echo "helper libraries ready in libs/"
