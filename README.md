# Phone Backup by Paker

**Kopia zapasowa telefonu z Androidem przez debugowanie USB (ADB) – prosto z przeglądarki.**
*Back up an Android phone over USB debugging (ADB) – right in your browser.*

👉 **https://jkusa87-art.github.io/phone-backup/**

📖 **[Instrukcja dla początkujących – krok po kroku ze zrzutami ekranu](INSTRUKCJA.md)**

## Co kopiuje (wersja 1, bez roota)

- **Zdjęcia, filmy i pliki** – DCIM, Pictures, Movies, Download, Documents, Music, nagrania (Recordings, MIUI/sound_recorder) – do wybranego folderu na dysku. Kopia jest przyrostowa: kolejne uruchomienie kopiuje tylko nowe i zmienione pliki.
- **Kontakty** – do pliku `.vcf` (systemowy eksport vCard, ze zdjęciami), przywracanie przez import `.vcf` na telefonie.
- **Aplikacje** – pliki APK (base + split) pobranych aplikacji, instalacja na drugim telefonie (`pm install-create/write/commit`). **Bez danych aplikacji** – Android nie pozwala ich odczytać bez roota.
- **WhatsApp** – lokalna kopia czatów (`Databases`, `Backups`) i opcjonalnie multimedia z `Android/media/com.whatsapp/WhatsApp`. Przywracanie: wgrać kopię, zanim pierwszy raz otworzysz WhatsAppa na nowym telefonie.

Czego nie skopiuje: haseł (użyj synchronizacji Menedżera haseł Google lub eksportu CSV), danych aplikacji, SMS-ów i historii połączeń (planowane – przez aplikację pomocniczą).

## Jak używać

1. Włącz w telefonie **Opcje programisty → Debugowanie USB** (Xiaomi – do przywracania aplikacji także **Instaluj przez USB**).
2. Podłącz telefon kablem z transmisją danych. Jeśli masz uruchomione ADB, zamknij je: `adb kill-server`.
3. Otwórz stronę w Chrome/Edge/Operze na komputerze, kliknij **Połącz z telefonem** i zezwól na debugowanie.
4. Wybierz folder na kopię, zaznacz, co skopiować, i kliknij **Zrób kopię zapasową**.
5. Przywracanie: podłącz telefon docelowy, wskaż folder z kopią (z plikiem `backup.json`) i kliknij **Przywróć zaznaczone**.

Telefony autoryzowane już w [Debloat Pro](https://jkusa87-art.github.io/debloat-pro/) nie pytają ponownie o zgodę – obie strony używają tego samego klucza ADB zapisanego w przeglądarce.

## Jak to działa

Jedna strona HTML bez zależności: ADB przez WebUSB (rdzeń z Debloat Pro) rozszerzony o protokół **ADB SYNC** (`LIST`/`LIS2`, `STAT`/`STA2`, `RECV`, `SEND`) z kontrolą przepływu, zapis na dysk przez File System Access API. Dane płyną tylko między telefonem a komputerem.

## Licencja

GNU GPL v3.0 – zobacz plik [LICENSE](LICENSE). Nazwa „Phone Backup by Paker” i grafiki nie są objęte GPL.

© 2026 jkusa87-art
