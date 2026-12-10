#!/usr/bin/env python3
"""Structural regression checks, deliberately not an APK or device test."""
from pathlib import Path
import hashlib
import xml.etree.ElementTree as ET
import re
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/ir/personal/shecan'
res=root/'app/src/main/res'
count=0
def check(test, why):
    global count
    count+=1
    if not test: raise AssertionError(why)
a='{http://schemas.android.com/apk/res/android}'
t='{http://schemas.android.com/tools}'
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
provider=manifest.find('application/provider')
check(provider is not None, 'App Startup merge provider retained')
meta=provider.find('meta-data')
check(meta.get(a+'name')=='androidx.work.WorkManagerInitializer' and meta.get(t+'node')=='remove', 'buildfix 2 retained')
icon=ET.parse(res/'mipmap-anydpi-v26/ic_launcher.xml').getroot()
check(icon.find('background').get(a+'drawable')=='@drawable/ic_launcher_background', 'not system black')
check(icon.find('foreground').get(a+'drawable')=='@drawable/ic_launcher_foreground', 'original artwork foreground')
check(icon.find('monochrome').get(a+'drawable')=='@drawable/ic_launcher_monochrome', 'dedicated themed glyph')
bg=ET.parse(res/'drawable/ic_launcher_background.xml').getroot()
g=bg.find('gradient')
check(g is not None, 'full bleed background')
for key in ['startColor','centerColor','endColor']:
    value=g.get(a+key)
    check(bool(re.fullmatch(r'#[0-9A-Fa-f]{6}',value)), 'opaque background color')
    check(value.upper() not in ['#000000','#010101'], 'no black surround')
foreground=ET.parse(res/'drawable/ic_launcher_foreground.xml').getroot()
check(foreground.find('bitmap').get(a+'src')=='@drawable/shecan_windows_icon', 'Windows pixels are used')
check((res/'drawable-nodpi/shecan_windows_icon.png').read_bytes()[:8]==b'\x89PNG\r\n\x1a\n', 'valid PNG signature')
reply=(src/'core/Reply.java').read_text()
check('Evidence.IPV4_LITERAL' in reply and 's.equals("ok")' in reply, 'missing Windows response variants covered')
worker=(src/'ShecanUpdateWorker.kt').read_text()
check('Reply.parse(code, body' in worker, 'production worker uses tested parser')
check('failures >= 4' in worker and 'enqueueDelayed(c, delay, failures)' in worker, 'bounded retry ordinal is forwarded')
check('Store.generation(applicationContext) == generation' in worker, 'late-generation guard')
check('cm.activeNetwork == network' in worker, 'stale-network guard')
check('override fun onStopped()' in worker and 'activeConnection?.disconnect()' in worker, 'cancel cleanup')
check('FailureCategory.RESPONSE_UNKNOWN' in worker and 'Phase.RESPONSE_ERROR' in worker, 'unknown response distinct from connection failure')
check('body.contains' not in worker and 'body.contains' not in reply, 'no substring success heuristic')
check('takeLast(32)' in worker, 'bounded safe history')
application=(src/'ShecanApplication.kt').read_text()
check('@JvmOverloads fun enqueue(' in application, 'Java command interop retained')
check('inputData.getInt("failures", 0)' in application, 'budget survives deferred worker')
check('SHECAN' not in ''.join(re.findall(r'System\.out[^\n]*',worker)), 'no production println')
diagnostics=(src/'Diagnostics.java').read_text()
for field in ['last_error_category','last_response_shape','last_content_type_category','last_response_bytes','worker_result_history']:
    check('"'+field+'"' in diagnostics,'diagnostic category '+field)
check('h.refresh();' in diagnostics, 'diagnostics refresh shared state')
check('encrypted_url_v1' not in diagnostics and 'Vault.load' not in diagnostics,'no secret export path')
check('scheduler_may_use_bounded_wake_locks' in diagnostics, 'does not claim framework uses no wake locks')
gradle=(root/'app/build.gradle.kts').read_text()
check('versionName = "0.2.1"' in gradle and 'versionCode = 3' in gradle, 'version bumped')
check('release(37)' in gradle and 'minorApiLevel = 0' in gradle, 'SDK 37.0 fix retained')
check('android.useAndroidX=true' in (root/'gradle.properties').read_text(),'AndroidX enabled')
check('ShecanAndroid-0.2.1-debug.apk' in (root/'codemagic.yaml').read_text(),'CI artifact version matches')
print(f'PASS: {count} runtimefix3 structural checks.')
print('Scope: source/resource contracts only; not Android compilation, Lint, rendering or device tests.')
