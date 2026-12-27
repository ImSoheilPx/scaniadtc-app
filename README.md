# Scania DTC · Android

اپ بومی Kotlin و Jetpack Compose برای Android 8 به بالا. پروژه را از پوشه android در Android Studio باز کنید. JDK 21 و SDK 36 لازم است.

```sh
cd android
./gradlew testDirectDebugUnitTest testPlayDebugUnitTest assembleDirectDebug
```

API روی https://scania.pxcommunity.ir/api/ است. نشست با Android Keystore محافظت می‌شود. دانلودهای کاربر پس از بررسی SHA-256 در فضای خصوصی دستگاه قرار می‌گیرند. SQLite اطلاعات آفلاین، یادداشت‌ها و تاریخچه را برای هر حساب جدا نگه می‌دارد. دستیار محلی از وزن‌های آموخته‌شده از کاتالوگ و بازیابی متن استفاده می‌کند.

برچسب نسخه مانند v0.2.0 باعث ساخت و انتشار APK امضاشده در Actions می‌شود. کلید PKCS12 با نام مستعار scaniadtc از ANDROID_KEYSTORE_B64 و ANDROID_KEYSTORE_PASSWORD خوانده می‌شود. نصب نسخه بعدی به رضایت کاربر و تطابق امضا وابسته است.

## Release channels
Direct APK includes opt-in GitHub updates. Play AAB removes the installer, its permission and the external subscription link. Keep the existing Scania DTC certificate for direct upgrades. Configure Play App Signing in Play Console before store distribution. CI checks the signing fingerprint, upgrades from v0.2.0 and opens the login screen on Android 16.

## Offline retrieval v2

The app reuses the downloaded IDF and system weights with bounded term frequency, document length, query coverage and term proximity. Exact codes take priority. Suggestions are catalog matches, not a diagnosis. No user symptoms or notes are sent to a remote model. Users can choose 5, 12 or 25 suggestions, all-term matching, trilingual synonyms and match explanations. Display settings persist on device. Clearing history keeps notes and saved codes.

Confirmed term matches are stored in encrypted preferences per account on the device, with a limit of 200 codes. They can boost relevant matches by up to 35% and can be removed from settings.
