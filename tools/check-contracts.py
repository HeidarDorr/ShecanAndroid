#!/usr/bin/env python3
"""Structural source checks for 0.2.0; not Android compilation or device tests."""
from pathlib import Path
import xml.etree.ElementTree as ET
import re
root=Path(__file__).resolve().parents[1]
checks=0
def check(value, message):
    global checks
    checks += 1
    if not value: raise AssertionError(message)
a='{http://schemas.android.com/apk/res/android}'
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
permissions={p.get(a+'name') for p in manifest.findall('uses-permission')}
expected={'android.permission.INTERNET','android.permission.ACCESS_NETWORK_STATE','android.permission.RECEIVE_BOOT_COMPLETED'}
check(permissions==expected,'Minimal permission set; no foreground-service or notification permissions')
for p in ['WAKE_LOCK','SCHEDULE_EXACT_ALARM','USE_EXACT_ALARM','ACCESS_FINE_LOCATION','QUERY_ALL_PACKAGES','REQUEST_IGNORE_BATTERY_OPTIMIZATIONS','WRITE_SECURE_SETTINGS','FOREGROUND_SERVICE','FOREGROUND_SERVICE_SPECIAL_USE','POST_NOTIFICATIONS']:
    check('android.permission.'+p not in permissions, 'Forbidden/unneeded permission '+p)
app=manifest.find('application')
check(app.get(a+'allowBackup')=='false','Backups disabled')
check(app.get(a+'networkSecurityConfig')=='@xml/network_security_config','TLS config used')
check(app.get(a+'name')=='.ShecanApplication','Kotlin Application registered')
services={s.get(a+'name'):s for s in app.findall('service')}
check('.UpdaterService' not in services,'No permanent Foreground Service')
check(services['.ShecanTileService'].get(a+'permission')=='android.permission.BIND_QUICK_SETTINGS_TILE','Tile protected by system binding permission')
for r in app.findall('receiver'): check(r.get(a+'exported')=='false','Receiver is private')
for path in root.glob('app/src/main/res/**/*.xml'): ET.parse(path); check(True,'XML parses')
sec=ET.parse(root/'app/src/main/res/xml/network_security_config.xml').getroot()
check(sec.find('base-config').get('cleartextTrafficPermitted')=='false','HTTP forbidden')
java={p.name:p.read_text() for p in root.glob('app/src/main/java/**/*.java')}
kotlin={p.name:p.read_text() for p in root.glob('app/src/main/java/**/*.kt')}
all_source='\n'.join(java.values())+'\n'+'\n'.join(kotlin.values())
for pattern in [r'new\s+Timer\s*\(',r'scheduleAtFixedRate\s*\(',r'scheduleWithFixedDelay\s*\(',r'AlarmManager\b',r'newWakeLock\s*\(',r'extends\s+VpnService\b',r'Log\.[vdiew]\s*\(',r'System\.out',r'setHostnameVerifier\s*\(',r'TrustAll',r'Thread\.sleep\s*\(']:
    check(not re.search(pattern,all_source),'No polling, secret logging or TLS bypass: '+pattern)
check('registerDefaultNetworkCallback' in kotlin['ShecanApplication.kt'],'OS default-network callback')
check('enqueueUniqueWork' in kotlin['ShecanApplication.kt'],'Unique one-shot WorkManager jobs')
check('OneTimeWorkRequestBuilder' in kotlin['ShecanApplication.kt'],'One-time WorkManager requests')
check('PeriodicWorkRequest' not in all_source,'No periodic WorkManager job')
check('NetworkCallback' in kotlin['ShecanApplication.kt'],'Event-driven network observer')
check('NET_CAPABILITY_VALIDATED' not in all_source,'No hard validation gate')
check('HttpsURLConnection' in kotlin['ShecanUpdateWorker.kt'],'HTTPS worker')
check('Reply.parse(code' in kotlin['ShecanUpdateWorker.kt'],'Response body parsed; HTTP 200 alone not success')
check('readBytesLimited(4096' in kotlin['ShecanUpdateWorker.kt'],'Bounded response body')
check('Store.reserveRequest' in kotlin['ShecanUpdateWorker.kt'],'Persistent minimum request gap')
check('enqueueDelayed' in kotlin['ShecanUpdateWorker.kt'],'Server/request delay scheduling')
check('AES/GCM/NoPadding' in java['Vault.java'] and 'AndroidKeyStore' in java['Vault.java'],'Keystore encrypted credential')
check('encrypted_url_v1' not in java['Diagnostics.java'],'No credential exported')
check('hub.toggleOn()' in java['ShecanTileService.java'],'Tile reads shared desired state')
print(f'PASS: {checks} structural checks; {len(java)} Java and {len(kotlin)} Kotlin production sources; XML resources parsed.')
print('Scope: source structure only; not Android API resolution, manifest merge, Lint, emulator or device validation.')
