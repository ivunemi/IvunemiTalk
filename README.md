# IvunemiTalk

Unofficial Android client for Telegram maintained by [ivunemi](https://github.com/ivunemi). Android application ID `com.ivunemi.talk`.

## Development status

The source baseline is Telegram 9.6.6 (2023). The 13.1.1 Full APK is a comparison target only. This branch has not passed an Android build or device test.

The inherited code includes ghost mode, message filters, history settings and configurable message marks. IvunemiTalk supplies its own local history implementation in place of the unavailable upstream submodule. It handles text edits, formatting, replies, reactions and locally available attachments. Secret chats and expiring messages are excluded from this history adapter. The inherited settings enable history by default. Review privacy settings before using a real account. AyuSync is an external service, separate from ivunemi.

## Building

Use JDK 17, the Gradle 7.5.1 wrapper, Android platform 33, build tools 33.0.1, NDK 21.4.7075529 and CMake 3.10.2.

1. Obtain your own Telegram credentials at [my.telegram.org](https://my.telegram.org). Create an untracked `API_KEYS` file at the project root with integer `APP_ID`, double-quoted `APP_HASH`, and optional `MAPS_V2_API`.
2. Register `com.ivunemi.talk` in your Firebase project and put its configuration at `TMessagesProj/google-services.json`.
3. Run `sh gradlew :TMessagesProj:assembleBetaDebug` to build an ARM debug APK.
4. For release builds use your own `TMessagesProj/config/ivunemitalk.jks` and set `SIGNING_KEY_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_STORE_PASSWORD` in the local keys file. Run `sh gradlew :TMessagesProj:assembleAfatRelease`. Never use signing material from upstream history.

## Credits

Derived from [AyuGram4A](https://github.com/AyuGram/AyuGram4A) by Radolyn and contributors and [Telegram for Android](https://github.com/DrKLO/Telegram). See [LICENSE](LICENSE) and source notices.


- **[exteraGram](https://github.com/exteraSquad/exteraGram)**
- [Telegraher](https://github.com/nikitasius/Telegraher)
- [Cherrygram](https://github.com/arsLan4k1390/Cherrygram)
- [Nagram](https://github.com/NextAlone/Nagram)
- [Telegram FOSS](https://github.com/Telegram-FOSS-Team/Telegram-FOSS)
