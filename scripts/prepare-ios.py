#!/usr/bin/env python3
"""Package the shared offline UI; never edit Android sources for iOS-specific copy."""
from pathlib import Path
import shutil
import re
root = Path(__file__).resolve().parent.parent
out = root / 'ios/FormStrength/Web'
if out.exists(): shutil.rmtree(out)
shutil.copytree(root / 'app/src/main/assets', out)
for name in ['store.js', 'bridge.js']:
    shutil.copy(root / 'ios/FormStrength' / name, out / ('ios-' + name))
p = out / 'index.html'
s = p.read_text().replace('src="/', 'src="./').replace('href="/', 'href="./')
s = s.replace('<head>', '<head><meta http-equiv="Content-Security-Policy" content="default-src \'self\' file:; script-src \'self\' file:; style-src \'self\' file: \'unsafe-inline\'; img-src \'self\' file: data:; connect-src \'none\'; object-src \'none\'; base-uri \'none\'; form-action \'none\'"/>')
s = s.replace('<script defer="" src="./food-reference.js">', '<script defer src="./ios-store.js"></script><script defer src="./ios-bridge.js"></script><script defer="" src="./food-reference.js">')
s = s.replace('Health Connect', 'Apple Health').replace('Android 1.9.1', 'iOS 1.9.1')
s = s.replace("private SQLite database", "private, protected local records file")
s = s.replace('use Android Settings → Apps → Form &amp; Strength → Storage → Clear storage, or uninstall', 'delete the app in iPhone Settings → General → iPhone Storage (offloading keeps app data)')
s = s.replace('revoke Apple Health access in Android settings', 'revoke read access in the Health app')
s = s.replace('Android 14+', 'an iPhone with Apple Health')
s = s.replace('Your Gemini key stays in Android Keystore on this phone.', 'Gemini is not available in this iOS build.')
s = s.replace('GOOGLE HEALTH CONNECT', 'APPLE HEALTH')
s = s.replace('This is a Apple Health connection, not a direct Google Fit or band login.', 'This reads Apple Health records, not a direct band login.')
s = s.replace('Permission off means access was denied. No data shared means access exists but the source has no record in this window. Zero is shown only when actually reported. Older history is subject to Apple Health’s access limits.', 'Apple keeps read permissions private. Empty readings can mean no source data or declined read access. Review permissions in the Health app. Zero is shown only when actually reported.')
s = s.replace('Synced aggregates are cached privately on this phone with dates, source labels and timestamps. Revoked metrics are cleared from that cache.', 'Synced aggregates stay in memory until the app reloads; they are queried again on the next sync. iOS does not disclose declined read permissions.')
s = re.sub(r'(<details[^>]*id="privacySettings"[^>]*><summary>.*?</summary>)<p class="hint">.*?</p>', r'\1<p class="hint">Your records stay in a private, protected file on this iPhone. No app account, ads, analytics or server uploads. Core logging works offline. Automatic cloud backup is excluded for this records folder; use Export to choose where to save a backup. Health readings stay in memory and are excluded from exported files. This iOS build does not connect to Gemini or send meal photos. Delete the app to remove its local records; offloading keeps records. Exported files are separate copies.</p>', s)
s = s.replace('Connect your key using the Android dialog, encrypted on this phone and excluded from backups. You approve each meal sent to Google. API charges and availability depend on your project.', 'Gemini and meal photos are not available in this first iOS build. Offline meal estimates and manual food logging work without a key.')
s = s.replace('Your own Google AI Studio key is entered in an Android dialog, encrypted on this phone and excluded from backups. You approve each meal sent to Google. API charges and availability depend on your project.', 'Gemini and meal photos are not available in this iOS build. Use offline meal estimates or label values.')
s = s.replace('Remove your Gemini key through Connections; revoke read access in the Health app.', 'Revoke read access in the Health app.')
s = s.replace('an iPhone with Apple Health required.', 'Requires an iPhone with Apple Health.')
s = re.sub(r'<p class="hint">Your records stay in.*?</p>', '<p class="hint">Your records stay in a private, protected local file on this iPhone. No app account, ads, analytics or server uploads. Core logging works offline. The records folder is excluded from automatic cloud backup. Health readings stay in memory and are excluded from exported files. Gemini and meal photos are unavailable in this iOS build. Delete the app to remove local records; offloading keeps them. Exported files are separate copies.</p>', s)
p.write_text(s)
# Apply platform terminology only to generated copies, preserving Android source.
for asset in out.glob('*.js'):
    if asset.name.startswith('ios-'): continue
    js = asset.read_text().replace('Health Connect', 'Apple Health')
    js = re.sub(r'\bAndroid\b', 'iPhone', js).replace('iPhone 14+ required', 'Apple Health unavailable')
    if asset.name == 'home-hub.js':
        js = js.replace("connectionState.aiConfigured?'Gemini key configured':'Your Gemini key required'", "'Not available on iOS'")
    if asset.name == 'iterations.js':
        js = js.replace("document.addEventListener('visibilitychange',", "document.addEventListener('nativepause',()=>{if(player){account();player.running=false;paintPlayer();}});document.addEventListener('visibilitychange',")
    asset.write_text(js)
# Keep form controls at 16px to avoid Safari focus zoom on iPhone.
css = out / 'theme.css'
with css.open('a') as f: f.write('\n/* iPhone form controls */\ninput,select,textarea{font-size:16px}\n')
print('Prepared iOS bundled Web resources')
