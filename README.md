# Ijara daftari

APK yig'ish: GitHub'da yangi **private** repo oching, shu papkadagi hamma narsani (`.github` papkasi bilan) yuklang.
Actions bo'limida "APK" ishi tugagach, `ijara-daftari-apk` ni yuklab oling.

- `app/ijara.keystore` o'chirilmasin va almashtirilmasin: yangi APK eskisining ustiga shu kalit bilan o'rnatiladi, aks holda daftar o'chib ketadi.
- Dasturning o'zi: `app/src/main/assets/index.html`. SMS qismi: `Sms.java`.

## Ikki telefonda ishlash (xohlasangiz)

1. console.firebase.google.com da yangi loyiha oching.
2. Authentication > Sign-in method: **Email/Password** ni yoqing.
3. **Realtime Database** yarating (Firestore emas). Rules bo'limiga `database.rules.json` ichidagini qo'yib, Publish bosing.
4. Project settings > Web app qo'shing. `apiKey` va `databaseURL` ni `app/src/main/assets/firebase-config.js` ga yozing.
5. APK qayta yig'ilgach: birinchi telefonda "Yangi akkaunt ochish", ikkinchisida "Bor akkauntga kirish".
