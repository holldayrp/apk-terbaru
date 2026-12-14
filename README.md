# WebView Browser

A modern, fast, and lightweight Android web browser built with **Kotlin** and **Jetpack Compose**, rewritten from the original monolithic Java WebView implementation into a clean, maintainable MVVM architecture.

## Features

- **Smart Address & Search Bar**: Automatically navigates to entered URLs (`http://` or `https://`), prefixes valid web domains, or executes a web search on Google.
- **Full Navigation Controls**: Back navigation with history detection, instant reload, and home shortcut.
- **Custom Home Page**: Long-press the home button anytime to set the current website as your custom start page.
- **User Agent Switcher**: Seamlessly switch between Default Android Mobile, Desktop (Chrome on Windows), iPhone (Safari on iOS), or enter any custom User-Agent string.
- **Comprehensive Site Data Cleanup**: One-tap website data purging with confirmation dialog—clears cache, cookies, local DOM storage, form data, and session history.
- **File Upload Support**: Full support for HTML5 file inputs (`<input type="file">`) via Android Activity Result contracts.
- **External Intent & Download Routing**: Gracefully handles non-HTTP schemes (`tel:`, `mailto:`, `whatsapp:`, `intent:`) and forwards downloads to external download handlers.
- **Material Design 3 & Edge-to-Edge**: Modern M3 color scheme, smooth loading progress bar, custom adaptive app icons, and full edge-to-edge system insets handling.

## Architecture

- **UI Layer**: Jetpack Compose with Material 3 components and custom themed layouts.
- **State Management**: `WebViewModel` utilizing Kotlin Coroutines, `StateFlow`, and `SharedFlow` for decoupled, reactive event handling.
- **Web Layer**: Modern `android.webkit.WebView` wrapped inside Compose `AndroidView` with configured `WebViewClient`, `WebChromeClient`, and `CookieManager`.
- **Build System**: Android Gradle Plugin 9.1.1, Gradle 9.3.1, Kotlin, targeting Android SDK 36.

## Building

```bash
./gradlew assembleDebug
```
The compiled APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
