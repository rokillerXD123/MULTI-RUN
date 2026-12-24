#!/usr/bin/env bash
# Gives the app its name ("Multi Run") and its own package id, so it installs next to
# a normal BlackBox instead of replacing it.
set -eu

grep -rl 'name="app_name"' BlackBox/app/src/main/res | xargs -r sed -i -E 's#(<string name="app_name"[^>]*>)[^<]*(</string>)#\1Multi Run\2#'
sed -i -E "s/^(\s*)applicationId\s*=?\s*[\"'][^\"']*[\"']/\1applicationId \"com.multirun.app\"/" BlackBox/app/build.gradle
echo "app renamed to Multi Run (com.multirun.app)"
