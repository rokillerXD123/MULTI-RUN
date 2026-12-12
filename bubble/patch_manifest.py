import re

p = 'BlackBox/app/src/main/AndroidManifest.xml'
s = open(p).read()

perms = ('<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>\n    '
         '<uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>\n    ')
s = s.replace('<application', perms + '<application', 1)

if 'xmlns:tools=' not in s:
    s = s.replace('<manifest', '<manifest xmlns:tools="http://schemas.android.com/tools"', 1)

m = re.search(r'<application\b[^>]*>', s, re.S)
tag = m.group(0)
new = tag
factory = 'android:appComponentFactory="com.multirun.bubble.MultiRunFactory"'
if 'android:appComponentFactory' in new:
    new = re.sub(r'android:appComponentFactory="[^"]*"', factory, new)
else:
    new = new.replace('<application', '<application ' + factory, 1)
if 'tools:replace="' in new:
    new = re.sub(r'tools:replace="([^"]*)"',
                 lambda mm: 'tools:replace="' + mm.group(1) + ',android:appComponentFactory"', new, 1)
else:
    new = new.replace('<application', '<application tools:replace="android:appComponentFactory"', 1)
s = s.replace(tag, new, 1)

comp = ('<service android:name="com.multirun.bubble.BubbleService" android:exported="false"/>\n'
        '        <activity android:name="com.multirun.bubble.BubbleActivity" android:label="Multi Run Bubble" android:exported="true" android:theme="@android:style/Theme.NoDisplay">\n'
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.MAIN"/>\n'
        '                <category android:name="android.intent.category.LAUNCHER"/>\n'
        '            </intent-filter>\n'
        '        </activity>\n'
        '        <activity android:name="com.multirun.bubble.RenameActivity" android:exported="false" android:taskAffinity="" android:excludeFromRecents="true" android:theme="@android:style/Theme.Translucent.NoTitleBar"/>\n'
        '        <provider android:name="com.multirun.bubble.BubbleInit" android:authorities="${applicationId}.bubbleinit" android:exported="false"/>\n    ')
s = s.replace('</application>', comp + '</application>', 1)

open(p, 'w').write(s)
print(re.search(r'<application\b[^>]*>', s, re.S).group(0))
