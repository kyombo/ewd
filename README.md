# BetHub for Android

Jetpack Compose Android app (Android 8.0+). Your betting sites inside one app, with money
tracking, limits, AI stakes, a Live watch tab (watch live games inside the app + Telegram risk
alerts) and an attractive login.

## Get the APK from GitHub (no computer setup needed)
1. Create a new GitHub repository and upload everything in this folder (keep the hidden
   `.github` folder, `app`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`).
2. Open the **Actions** tab. **Build Android APK** runs on every push (or press **Run workflow**).
   It takes about 5 minutes.
3. Open the finished run and download the artifact **BetHub-apk**. Unzip it: `app-release.apk`.
4. Copy the APK to your phone and open it. Allow "Install unknown apps" for your file manager
   or browser when Android asks. The APK is signed with the debug key, so it installs directly.

## What is inside
- Login / create account (PBKDF2 hashed passwords, each user has separate data)
- Home: today / month totals, budget and daily-limit bars, quick log (stake / win), per-site table
- Bets history by month, delete entries, CSV export (share sheet)
- Sites: betPawa, Fortebet, 1xBet and live TV sites open in-app and stay open; add or delete any site
- Live: Watch here + Add stream site (SelectSport or any site), fullscreen video, watched bets,
  win-chance estimate, Telegram alerts
- Stakes: quarter-Kelly suggestion and a comparison of Flat, Fixed %, Kelly, Martingale, D'Alembert, Fibonacci
- Settings: limits, bankroll, Telegram bot

## Not in this first Android version
AI picks (football-data / Claude), "Send matches to AI picks", News to bets and automatic reading
of scores and the Cash out button from betting pages. Score and minute are updated by hand.
