# AuroraPDF

> **Your files, glowing clean — offline.**

AuroraPDF is a free, open-source Android app that fixes everyday file problems
right on your phone — no upload, no account, no ads, no internet needed.

## Features

| Tool | What it does |
|---|---|
| **Merge PDF** | Pick several PDFs and join them into one, in the order you choose |
| **Compress PDF** | Shrink a PDF so it fits an upload limit |
| **Image to PDF** | Turn one or more photos into a single PDF |
| **Compress Image** | Shrink a photo to an exact size, e.g. under 200 KB |
| **Resize Image** | Change an image's width and height |
| **Bangla Tools** | Roman Bangla (Avro phonetic) → বাংলা Unicode, and Bijoy → Unicode |

Everything runs 100% on-device. Your files never leave your phone.

## Get the app

1. Go to **Actions** on this repo, open the latest successful run, and download
   the `AuroraPDF-debug-apk` artifact — or
2. Download the APK from the latest **Release**.

Built automatically by GitHub Actions on every push (`./gradlew assembleDebug`,
JDK 17).

## Build it yourself

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Requires Android SDK 34 and JDK 17. No other setup. (The binary
`gradle-wrapper.jar` is not committed; GitHub Actions fetches the official
one, and locally you can run `gradle wrapper` once or download it from
gradle/gradle v8.5.0 if you prefer `./gradlew`.)

## How PDF merge / compress works

Android has no built-in PDF reader, so AuroraPDF renders each PDF page with
`PdfRenderer` and rebuilds the document with `PdfDocument`. This keeps the
app dependency-free and offline, but very complex vector pages are rebuilt as
images, so fine print can look slightly softer after a merge or compress.

## Privacy

No analytics, no tracking, no network permission. The app cannot send your
files anywhere, because it never asks for internet access.

## License

MIT — see [LICENSE](LICENSE).
