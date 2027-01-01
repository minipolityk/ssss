# Asystent do dokumentów — projekt Android

To jest projekt startowy Android Studio oparty na dotychczasowym HTML-u. Zachowuje interfejs, historię, notatki, PDF i dodaje natywny most Kotlin/JavaScript oraz wybór pliku GGUF.

## Otwieranie

1. Rozpakuj ZIP.
2. Otwórz folder `AsystentAndroid` w Android Studio.
3. Zainstaluj Android SDK 35, NDK i CMake 3.22.1 (Android Studio zwykle zaproponuje instalację brakujących składników).
4. Zsynchronizuj Gradle i uruchom na urządzeniu z Androidem 8 lub nowszym, architektura arm64.
5. Przy pierwszej kompilacji CMake pobierze źródła `llama.cpp` z GitHuba. Wymaga to internetu i może potrwać.

## Model

W aplikacji otwórz Ustawienia → Wczytaj model GGUF i wskaż lokalny plik `.gguf`. Plik jest kopiowany do prywatnego katalogu aplikacji. Wstępnie celuj w mały model instrukcyjny 0.5B–1.5B, kwantyzacja Q4_K_M. Nie zaczynaj od 7B/14B na tablecie z Helio G99.

## Ważne ograniczenia tej wersji

- To jest pierwszy natywny szkielet integracji, nie przetestowany APK.
- `llama.cpp` jest pobierany i kompilowany podczas budowania projektu. Wersje API C++ zmieniają się; jeśli upstream zmieni API, może być potrzebna drobna poprawka kompilacji.
- Generowanie jest obecnie synchroniczne wewnątrz wątku roboczego i zwraca odpowiedź po zakończeniu. Strumieniowanie tokenów oraz prawdziwe anulowanie w trakcie generowania wymagają kolejnego etapu.
- Format promptu w przykładzie jest zgodny z rodziną modeli używających znaczników ChatML; dla innego modelu należy ustawić właściwy chat template.
- Głos TTS wykorzystuje na razie systemowy mechanizm Web Speech/Android. Sherpa-onnx nie jest jeszcze dołączony.
- PDF.js / Marked / DOMPurify i font Sora są w obecnym HTML pobierane z CDN, więc pełny tryb offline wymaga skopiowania ich plików do assets.
- Android WebView otrzymuje most JavaScript; instaluj tę aplikację wyłącznie z zaufanego źródła i nie ładuj w niej obcych stron.

## Architektura

- `app/src/main/assets/index.html` — istniejący interfejs
- `MainActivity.kt` — WebView, tryb immersive, wybór modelu
- `NativeEngine.kt` — deklaracje JNI
- `native-lib.cpp` — ładowanie GGUF i generowanie przez llama.cpp
- `CMakeLists.txt` — pobieranie i budowanie llama.cpp

Nie ma żadnych kluczy API ani zewnętrznych usług generowania odpowiedzi.

## Budowanie APK przez GitHub Actions

W repozytorium GitHub dodaj cały katalog projektu, a następnie otwórz zakładkę Actions i uruchom workflow `Build Android APK`. Po zakończeniu pobierz artefakt `asystent-debug-apk`. Workflow sam instaluje Gradle 8.9 oraz wymagane narzędzia Android SDK/NDK.
