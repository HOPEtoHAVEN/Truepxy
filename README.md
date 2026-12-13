# Truexpy — Android APK wrapper

Yeh tumhari `Truexpy_V43_Stability.html` ko ek chhota, native Android app mein wrap karta
hai. Koi Capacitor/Cordova nahi, koi extra UI framework nahi — sirf ek plain `WebView`
jo seedha yeh HTML load karta hai. Isse APK bahut lightweight (few hundred KB se kam) aur
open hone mein fast rehta hai.

## Kya-kya already set hai

- **Fast cold start**: Safe Browsing ka first-run data-fetch disabled hai, dark
  background theme (koi white flash nahi), hardware acceleration ON.
- **Secure context**: HTML ko `file://` se nahi, balki ek real `https://` virtual
  origin (`androidx.webkit`) se serve kiya jata hai — kyunki tumhare vault/engine
  code mein `crypto.subtle` use hota hai, jo `file://` origin par kaam hi nahi karta.
  Isko hata dena app todd dega.
- **File upload** (`<input type=file>` — attachments bhejne ke liye) — native file
  picker se kaam karta hai, bina kisi change ke.
- **File download** (Telegram se media/doc download) — maine HTML mein ek chhota sa
  patch kiya hai (`offerDownload` function mein) jo, jab app ke andar chal raha ho,
  file ko seedha phone ke **Downloads** folder mein save kar deta hai (MediaStore ke
  through). Normal browser mein yeh HTML waise hi chalta rahega, kuch nahi tootega.
- **External links** (jaise `my.telegram.org/apps`) phone ke normal browser mein
  khulte hain, app ke andar nahi.
- Ek dedicated signing key already bana diya hai (`app/truexpy-release.keystore.jks`)
  taaki har future build same signature se sign ho — isse naya APK purane ke upar
  **update** ke tarah install ho sakta hai, uninstall karne ki zaroorat nahi.

## Sabse aasan tareeka: GitHub Actions (automatic build)

Main khud tumhare GitHub account mein push nahi kar sakta (yahan se GitHub access
nahi hai), lekin maine ek workflow (`.github/workflows/build-apk.yml`) bana diya hai
jo **GitHub ke apne servers par automatically APK build karke Release mein daal
deta hai** — jaise hi tum `main` branch par push karoge.

1. GitHub par ek naya repo banao (public ya private, dono chalega) — e.g. `truexpy`.
2. Is poore folder ko us repo mein push karo:
   ```
   cd truexpy-apk
   git init
   git add .
   git commit -m "Truexpy Android app"
   git branch -M main
   git remote add origin https://github.com/<tumhara-username>/truexpy.git
   git push -u origin main
   ```
3. GitHub par repo ke "Actions" tab mein jaake build chalte hue dekho (2-4 minute
   lagte hain). Jab complete ho jaye, repo ke "Releases" section mein `.apk` file
   mil jayegi — wahi se phone pe download karke install kar sakte ho.
4. Jab bhi HTML mein koi change karke push karoge, naya APK khud-ba-khud ban ke
   release ho jayega.

Phone pe install karne ke liye: `.apk` download karo, apne file manager/browser ko
"install unknown apps" permission do, fir tap karke install karo.

## Agar apne computer pe Android Studio se banana ho

1. [Android Studio](https://developer.android.com/studio) install karo.
2. Is `truexpy-apk` folder ko "Open" karo (File → Open).
3. Android Studio khud Gradle sync kar lega (pehli baar thoda time lagega, internet
   chahiye SDK components ke liye).
4. Build → Generate Signed Bundle / APK → APK, aur existing keystore select karo:
   - Keystore path: `app/truexpy-release.keystore.jks`
   - Password / key password: `truexpy-release-2026`
   - Key alias: `truexpy`
5. APK `app/release/` mein mil jayega.

## Agar HTML file update karni ho

Bas `app/src/main/assets/truexpy.html` ko replace kar do apni nayi version se — agar
usme bhi downloads blob se hote hain to upar wala `offerDownload` patch dobara lagana
padega (ya bata do, main laga dunga), warna sab kuch same rahega.

## Note

`truexpy-release.keystore.jks` password yahan README mein likha hai sirf isliye
kyunki yeh app sirf tumhare personal use ke liye hai (Play Store pe nahi ja raha).
Agar kabhi isko wider distribute karo, naya private keystore bana lena aur password
kahin safe jagah rakhna, repo mein nahi.
