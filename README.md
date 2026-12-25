# Liquid Music

Android music app (Kotlin, Jetpack Compose, Media3) with an Apple Music style glass UI.
Songs stream from [Audius](https://audius.co). Credit the artists.

## Features
Search and trending, play/pause, next/previous, seek, shuffle, repeat (all/one),
favourites, playlists, background playback with notification controls.

## APK banane ka tarika

### GitHub se (laptop pe kuch install nahi karna)
1. github.com pe naya repository banao.
2. Zip extract karke `LiquidMusic` folder ke andar ka saara content upload/push karo.
3. `.github` folder hidden hota hai. Agar upload na ho, to GitHub pe
   "Add file > Create new file" se `.github/workflows/build-apk.yml` banao aur content paste karo.
4. "Actions" tab > "Build APK" > run poora hone do.
5. Run ke neeche "LiquidMusic-apk" download karo, unzip karke APK phone me install karo.

### Android Studio se
Folder open karo, Gradle sync hone do, phone connect karke Run dabao.

## Music source badalna
`Data.kt` me sirf `Api` object badalna hai.
