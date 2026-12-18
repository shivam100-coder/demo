# ✓ TaskNova — Advanced Todo App

Ek advanced aur powerful Android todo app, **100% offline**. Koi account nahi,
koi internet permission nahi — saara data tumhare phone me hi rehta hai.

## 📥 APK Download

GitHub ke **Releases** section me jao aur latest release se
`TaskNova-v1.0.apk` download karke phone me install karo.
Pehli baar "Install unknown apps" ki permission maang sakta hai — Allow kar do.

Har baar code push hone par GitHub Actions khud naya APK build karke
Release me daal deta hai (`.github/workflows/build-apk.yml`).

## ✨ Features

- **Hinglish quick-add** — `kal 5 baje gym !high` likho, app date, time,
  priority aur category khud samajh jata hai (`aaj / kal / parso`,
  `5 baje / 9:30 am`, `!low / !high / urgent`)
- **Reminders** — due time par notification, phone restart ke baad bhi
- **Repeat tasks** — daily / weekly / monthly, done karte hi agla schedule
- **Subtasks** — checklist with progress bar
- **Search, filters, categories, pin, smart sort**
- **Stats dashboard** — pending / done / overdue, completion %, streak 🔥
- **Focus timer** — 25-minute Pomodoro kisi bhi task ke liye
- **Voice input** 🎤 — bolkar task add karo
- **Dark / light theme** — navy + teal design
- **Home-screen widget** — pending count aur agla task
- **Backup** — JSON export / import, naya phone ho to data saath le jao
- **Undo delete**, duplicate task, overdue highlighting

## 🛠 Tech

- Pure Java (Android framework only, koi external library nahi) — APK bahut chhota
- SQLite offline storage
- Min Android 8.0 (API 26), target Android 15 (API 35)
- Gradle + GitHub Actions se automatic APK build

## 🏗 Khud build karna ho to

Android Studio me project kholo aur Run dabao, ya command line par:

```bash
gradle assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

---

Made with ❤ by Shivam
