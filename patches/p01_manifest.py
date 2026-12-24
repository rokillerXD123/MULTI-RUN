"""Patch 01 - the manifest of the host app.

Adds everything the Multi Run overlay needs:
  * the "display over other apps" and foreground-service permissions
  * DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, which newer AndroidX libraries check
    (without it, apps such as Chess.com log "OneTrust snapshot failed")
  * our appComponentFactory, so our code runs first in every process
  * the overlay components: bubble service, helper activities, content providers
"""
import re

from .common import PatchError, app_manifest, read, write

NAME = "manifest"
REQUIRED = True
MARK = "com.multirun.bubble.BubbleService"

PERMISSIONS = (
    '<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>\n    '
    '<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>\n    '
)

DYNAMIC_RECEIVER = (
    '<permission android:name="${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" android:protectionLevel="signature"/>\n    '
    '<uses-permission android:name="${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"/>\n    '
)

COMPONENTS = (
    '<service android:name="com.multirun.bubble.BubbleService" android:exported="false"/>\n'
    '        <activity android:name="com.multirun.bubble.BubbleActivity" android:label="Multi Run Bubble" android:exported="true" android:theme="@android:style/Theme.NoDisplay">\n'
    '            <intent-filter>\n'
    '                <action android:name="android.intent.action.MAIN"/>\n'
    '                <category android:name="android.intent.category.LAUNCHER"/>\n'
    '            </intent-filter>\n'
    '        </activity>\n'
    '        <activity android:name="com.multirun.bubble.RenameActivity" android:exported="false" android:taskAffinity="" android:excludeFromRecents="true" android:theme="@android:style/Theme.Translucent.NoTitleBar"/>\n'
    '        <activity android:name="com.multirun.bubble.GhostActivity" android:exported="false" android:taskAffinity="" android:excludeFromRecents="true" android:theme="@android:style/Theme.NoDisplay"/>\n'
    '        <provider android:name="com.multirun.bubble.BubbleInit" android:authorities="${applicationId}.bubbleinit" android:exported="false"/>\n'
    '        <service android:name="com.multirun.bubble.KeepAliveService" android:process=":black" android:exported="false"/>\n'
    '        <provider android:name="com.multirun.bubble.BlackKeepAlive" android:authorities="${applicationId}.keepalive" android:process=":black" android:exported="false"/>\n    '
)

FACTORY = 'android:appComponentFactory="com.multirun.bubble.MultiRunFactory"'


def apply() -> str:
    path = app_manifest()
    s = read(path)
    if MARK in s:
        return "already applied"

    s = s.replace("<application", PERMISSIONS + "<application", 1)

    if "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" not in s:
        s = s.replace("<application", DYNAMIC_RECEIVER + "<application", 1)

    if "xmlns:tools=" not in s:
        s = s.replace("<manifest", '<manifest xmlns:tools="http://schemas.android.com/tools"', 1)

    m = re.search(r"<application\b[^>]*>", s, re.S)
    if not m:
        raise PatchError("no <application> tag in the manifest")
    tag = m.group(0)
    new = tag
    if "android:appComponentFactory" in new:
        new = re.sub(r'android:appComponentFactory="[^"]*"', FACTORY, new)
    else:
        new = new.replace("<application", "<application " + FACTORY, 1)
    if 'tools:replace="' in new:
        new = re.sub(
            r'tools:replace="([^"]*)"',
            lambda mm: 'tools:replace="' + mm.group(1) + ',android:appComponentFactory"',
            new,
            1,
        )
    else:
        new = new.replace("<application", '<application tools:replace="android:appComponentFactory"', 1)
    s = s.replace(tag, new, 1)

    s = s.replace("</application>", COMPONENTS + "</application>", 1)
    write(path, s)
    return "permissions, component factory and overlay components added"
