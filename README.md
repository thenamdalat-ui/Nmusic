# Sonora Hi-Fi — Ứng Dụng Nghe Nhạc Lossless Cho Android

Ứng dụng Android gốc (**Kotlin + Jetpack Compose + Media3 ExoPlayer**) với giao diện **Warm Obsidian & Champagne Gold**, hỗ trợ phát nhạc lossless cục bộ và stream trực tiếp từ **Google Drive**, **Telegram Bot / bài đăng công khai**, hoặc **URL trực tiếp**.

## Tính năng chính
- **Media3 ExoPlayer 1.4.1 + `MediaSessionService`**: phát nền, điều khiển màn hình khoá, thông báo hệ thống, tai nghe Bluetooth, tự tạm dừng khi rút tai nghe. Hỗ trợ **FLAC, WAV (16/24/32-bit PCM), ALAC, AIFF, M4A, OGG, OPUS, MP3**.
- **Google Drive trực tiếp trên điện thoại**: dán link chia sẻ tệp lẻ (`drive.google.com/file/d/...`) — dùng `OkHttpDataSource` có `CookieJar` để vượt xác nhận tệp lớn (>100 MB) và tua mượt bằng HTTP `Range`. Hỗ trợ quét thư mục Drive khi cấu hình Google Drive API Key (tuỳ chọn).
- **Telegram**:
  - Phân tích link bài đăng công khai (`t.me/channel/123`).
  - **Hộp thư Telegram Bot**: dán Bot Token từ `@BotFather` trong mục Cài đặt, forward file `.flac`/`.wav`/`.mp3` vào bot và bấm **Đồng bộ từ Bot**. Hỗ trợ Local Bot API URL cho file lớn >20 MB.
- **Equalizer phần cứng (Android AudioFX)**: tự gắn `Equalizer`, `BassBoost` và `LoudnessEnhancer` vào phiên âm thanh của ExoPlayer với 8 preset (*Flat, Warm Tube, Vocal, Jazz, Classical, Bass Boost, Late Night, Electronic*).
- **Lời bài hát đồng bộ (`.lrc`)**: tự cuộn theo nhạc, chạm dòng lời để tua, chỉnh sửa ngay trong app.
- **Nhập nhạc cục bộ**: trình chọn tệp SAF (đọc tag FLAC `STREAMINFO`/`VORBIS_COMMENT`/`PICTURE` & WAV header) + quét kho nhạc trên máy (`MediaStore`).
- **Đi kèm sẵn 2 bản mẫu WAV 24-bit lossless** và 4 ảnh bìa độ phân giải cao.

## Cài đặt & Build
- Cài trực tiếp file APK: `app/build/outputs/apk/debug/app-debug.apk` (hoặc bản sao `Sonora-Lossless-debug.apk` ở thư mục gốc).
- Hoặc mở thư mục `sonora-android` bằng **Android Studio** / chạy `gradle assembleDebug` (cần JDK 17/21 & Android SDK 35).
