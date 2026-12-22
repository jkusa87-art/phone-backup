# Phone Backup by Paker

[English](README.en.md)

**Kopia zapasowa telefonu z Androidem przez debugowanie USB (ADB) – prosto z przeglądarki.**
*Back up an Android phone over USB debugging (ADB) – right in your browser.*

👉 **https://jkusa87-art.github.io/phone-backup/**

📖 **[Instrukcja dla początkujących – krok po kroku ze zrzutami ekranu](INSTRUKCJA.md)**

## Co kopiuje (wersja 1, bez roota)

- **Zdjęcia, filmy i pliki** – DCIM, Pictures, Movies, Download, Documents, Music, nagrania (Recordings, MIUI/sound_recorder) – do wybranego folderu na dysku. Kopia jest przyrostowa: kolejne uruchomienie kopiuje tylko nowe i zmienione pliki.
- **Kontakty** – do pliku `.vcf` (systemowy eksport vCard, ze zdjęciami), przywracanie przez import `.vcf` na telefonie.
- **Aplikacje** – pliki APK (base + split) pobranych aplikacji, instalacja na drugim telefonie (`pm install-create/write/commit`). **Bez danych aplikacji** – Android nie pozwala ich odczytać bez roota.
- **SMS-y i historia połączeń** – przez małą aplikację pomocniczą na telefonie (patrz niżej): pliki `sms.xml` i `calls.xml` w formacie zgodnym z „SMS Backup & Restore”. Strona sama wgrywa aplikację kablem, nadaje uprawnienia i uruchamia ją. Przy przywracaniu **na telefonie trzeba zatwierdzić** chwilową zmianę domyślnej aplikacji SMS.
- **WhatsApp** – lokalna kopia czatów (`Databases`, `Backups`) i opcjonalnie multimedia z `Android/media/com.whatsapp/WhatsApp`. Przywracanie: wgrać kopię, zanim pierwszy raz otworzysz WhatsAppa na nowym telefonie.

Czego nie skopiuje: haseł (użyj synchronizacji Menedżera haseł Google lub eksportu CSV), danych aplikacji, MMS-ów i RCS (zostają w kopii Google).

## Jak używać

1. Włącz w telefonie **Opcje programisty → Debugowanie USB** (Xiaomi – do przywracania aplikacji także **Instaluj przez USB**).
2. Podłącz telefon kablem z transmisją danych. Jeśli masz uruchomione ADB, zamknij je: `adb kill-server`.
3. Otwórz stronę w Chrome/Edge/Operze na komputerze, kliknij **Połącz z telefonem** i zezwól na debugowanie.
4. Wybierz folder na kopię, zaznacz, co skopiować, i kliknij **Zrób kopię zapasową**.
5. Przywracanie: podłącz telefon docelowy, wskaż folder z kopią (z plikiem `backup.json`) i kliknij **Przywróć zaznaczone**.

Telefony autoryzowane już w [Debloat Pro](https://jkusa87-art.github.io/debloat-pro/) nie pytają ponownie o zgodę – obie strony używają tego samego klucza ADB zapisanego w przeglądarce.

## Aplikacja na Androida (osobna, bez komputera)

Folder [`android/`](android/) to aplikacja **Phone Backup by Paker** (Kotlin, bez zewnętrznych bibliotek, APK ok. 55 KB) – ta sama, której strona używa do SMS-ów i połączeń, ale działająca też samodzielnie:

- **kontakty** → `contacts.vcf`, **połączenia** → `calls.xml`, **SMS-y** → `sms.xml` (formaty zgodne z „SMS Backup & Restore”), **WhatsApp** → kopia folderów `Databases`, `Backups` (opcjonalnie `Media`),
- zapis do `Pobrane/PhoneBackupByPaker/<model>_<data>` albo do dowolnego folderu (karta SD, chmura),
- przywracanie z wybranego folderu, bez duplikatów; SMS-y wymagają chwilowego ustawienia aplikacji jako domyślnej do SMS.

Oficjalne wydania APK: [GitHub Releases](https://github.com/jkusa87-art/phone-backup/releases/latest). Do aktualizacji aplikacji wymagany jest dotychczasowy podpis. Plik pomocniczy w katalogu strony może pochodzić ze starszej wersji. Budowanie: `cd android && ./gradlew assembleRelease`.

**WhatsApp:** pliki `msgstore*.crypt14/15` są zaszyfrowane kluczem WhatsAppa – aplikacja kopiuje je bez zmian, a po przywróceniu odczyta je sam WhatsApp (na ten sam numer). Czatów nie da się „podejrzeć” poza WhatsAppem. Na Androidzie 11+ system wymaga jednorazowego wskazania folderu `Android/media/com.whatsapp`.

## Jak to działa

Jedna strona HTML bez zależności: ADB przez WebUSB (rdzeń z Debloat Pro) rozszerzony o protokół **ADB SYNC** (`LIST`/`LIS2`, `STAT`/`STA2`, `RECV`, `SEND`) z kontrolą przepływu, zapis na dysk przez File System Access API. Dane płyną tylko między telefonem a komputerem.

## Licencja

GNU GPL v3.0 – zobacz plik [LICENSE.txt](LICENSE.txt). Nazwa „Phone Backup by Paker” i grafiki nie są objęte GPL.

© 2026 PakerSoft (pakersoft.com)

## Bezpieczeństwo przywracania

Archiwum ZIP musi mieć bezpieczne, jednoznaczne ścieżki i zmieścić się w limitach rozpakowania; XML jest sprawdzany przed zapisem SMS i połączeń. Istniejące pliki WhatsApp nie są nadpisywane. Wynik przywracania rozróżnia zapisane, duplikaty oraz niepotwierdzone operacje. Przy częściowym błędzie zachowaj kopię i sprawdź stan docelowy przed ponowieniem. Kopie XML/VCF/ZIP nadal nie są szyfrowane: przechowuj je w chronionym miejscu. Testy sprzętowe i migracja kluczy starszych testowych APK nie zostały potwierdzone.
