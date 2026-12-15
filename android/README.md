# Phone Backup by Paker – aplikacja na Androida

Kopia i przywracanie kontaktów, historii połączeń, SMS-ów i czatów WhatsApp. Kotlin, bez zewnętrznych bibliotek (tylko Android SDK), minSdk 24, GPL-3.0.

## Budowanie

    cd android
    ./gradlew assembleRelease        # APK: app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest      # testy formatu XML

Własny klucz podpisu: skopiuj `keystore.properties.przyklad` do `keystore.properties` (nie wrzucaj do repozytorium). Bez niego APK jest podpisany kluczem testowym.

## Tryb automatyczny (używa go strona Phone Backup i Debloat Pro)

    adb shell pm grant pl.paker.phonebackup android.permission.READ_SMS     # też READ_CALL_LOG, WRITE_CALL_LOG, READ_CONTACTS
    adb shell am start -n pl.paker.phonebackup/.MainActivity --es auto backup
    # wynik: /sdcard/Android/data/pl.paker.phonebackup/files/export/{sms.xml,calls.xml,contacts.vcf} + status.json
    adb shell am start -n pl.paker.phonebackup/.MainActivity --es auto restore
    # wejście: .../files/import/{sms.xml,calls.xml}

## Formaty

`sms.xml` i `calls.xml` mają format „SMS Backup & Restore” (`<smses>`/`<sms .../>`, `<calls>`/`<call .../>`), więc można je wymieniać z tą aplikacją. MMS i RCS nie są kopiowane.

## Uwagi do Sklepu Play

SMS i dziennik połączeń to uprawnienia ograniczone – Google wymaga formularza deklaracji i zgody na użycie jako aplikacja do kopii zapasowych. Wersja do instalacji ręcznej i przez stronę nie ma tego ograniczenia.
