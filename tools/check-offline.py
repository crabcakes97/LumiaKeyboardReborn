#!/usr/bin/env python3
"""Conservative offline release gate. Run before both editions are built."""
from pathlib import Path
import re, xml.etree.ElementTree as ET
root=ET.parse('AndroidManifest.xml').getroot()
ns='{http://schemas.android.com/apk/res/android}'
perms={x.get(ns+'name') for x in root.findall('uses-permission')}
assert 'android.permission.INTERNET' not in perms
assert root.find('application').get(ns+'allowBackup')=='false'
src=Path('src/com/cronch/wpkeyboard')
for f in src.glob('*.kt'):
 text=f.read_text()
 assert not re.search(r'\b(HttpURLConnection|HttpsURLConnection|openConnection|Socket\s*\(|createSpeechRecognizer\s*\(|VoiceModelsStore\.download)\b', text), f
helper=(src/'HelperActivity.kt').read_text()
assert 'createOnDeviceSpeechRecognizer' in helper
assert 'isOnDeviceRecognitionAvailable' in helper
assert 'startActivityForResult(intent, REQ_VOICE)' not in helper
assert 'isNetworkConnectionRequired' in (src/'WpKeyboardService.kt').read_text()
print('Offline source gate passed: no INTERNET, no direct runtime network clients, no unrestricted system recognizer, no app cloud backup.')
