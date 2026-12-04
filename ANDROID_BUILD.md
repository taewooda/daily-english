# 안드로이드 설치 파일 제작 안내

이 프로젝트는 웹앱을 안드로이드 앱으로 감싸는 구성을 포함합니다.

## 현재 포함한 구성
- Android 앱 식별자: `com.dailyenglish.study`
- 앱 이름: `하루 한 문장`
- 웹 화면 빌드 결과를 Android 앱에 포함

## APK를 실제로 만들려면
Android SDK와 Gradle이 설치된 환경에서 아래 순서로 진행합니다.

1. `npm run build`
2. `npx cap sync android`
3. `cd android && ./gradlew assembleDebug`

완료되면 `android/app/build/outputs/apk/debug/app-debug.apk`에 설치 파일이 생성됩니다.

> 현재 실행 환경에는 Android SDK/Gradle이 설치되어 있지 않아 APK 바이너리 생성 단계는 수행할 수 없습니다.
