# Phone Backup by Paker – aplikacja na Androida

Kopia i przywracanie kontaktów, historii połączeń, SMS-ów i czatów WhatsApp. Kotlin, bez zewnętrznych bibliotek (tylko Android SDK), minSdk 24, GPL-3.0.

## Budowanie

    cd android
    ./gradlew assembleRelease        # APK: app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest      # testy formatu XML

Własny klucz podpisu: skopiuj `keystore.properties.przyklad` do `keystore.properties` (nie wrzucaj do repozytorium). Bez niego APK jest podpisany kluczem testowym.

## Tryb automatyczny (używa go strona Phone Backup i Debloat Pro)

    adb shell pm grant pl.paker.phonebackup android.permission.READ_SMS     # też READ_CALL_LOG, WRITE_CALL_LOG, READ_CONTACTS
    adb shell am start -n pl.paker.phonebackup/.AdbActivity --es auto backup
    # wynik: /sdcard/Android/data/pl.paker.phonebackup/files/export/{sms.xml,calls.xml,contacts.vcf} + status.json
    adb shell am start -n pl.paker.phonebackup/.AdbActivity --es auto restore
    # wejście: .../files/import/{sms.xml,calls.xml}

## Formaty

`sms.xml` i `calls.xml` mają format „SMS Backup & Restore” (`<smses>`/`<sms .../>`, `<calls>`/`<call .../>`), więc można je wymieniać z tą aplikacją. MMS i RCS nie są kopiowane.

## Uwagi do Sklepu Play

SMS i dziennik połączeń to uprawnienia ograniczone – Google wymaga formularza deklaracji i zgody na użycie jako aplikacja do kopii zapasowych. Wersja do instalacji ręcznej i przez stronę nie ma tego ograniczenia.

## Kopia na koncie Google (Dysk Google)

W sekcji „Gdzie zapisać” wybierz „Konto Google (Dysk Google)”. Aplikacja zapisuje całą kopię jako jeden plik ZIP i oddaje go
Dyskowi Google (okno „Zapisz na Dysku” – wybierasz konto i folder). Na innym telefonie zaloguj to samo konto Google, stuknij
„Wczytaj kopię z konta Google…” i wskaż ten plik ZIP w oknie wyboru plików (Dysk jest na liście). Aplikacja rozpakuje kopię
i pozwoli ją przywrócić. Nie używa żadnych kluczy API ani bibliotek Google – wysyłkę robi aplikacja Dysk Google.
Tymczasowe pliki (ZIP do wysłania i rozpakowana kopia) leżą w folderze aplikacji i są nadpisywane przy kolejnej kopii.

Od wersji 1.10.5 automatyczne polecenia ADB przechodzą przez chronioną AdbActivity. Stary adres MainActivity wymaga potwierdzenia na ekranie.
