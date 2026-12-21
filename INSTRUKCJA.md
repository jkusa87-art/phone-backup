# Phone Backup by Paker – instrukcja dla początkujących

Ta instrukcja pokazuje krok po kroku, jak skopiować zawartość telefonu z Androidem na komputer i przenieść ją na ten sam albo nowy telefon. Nie trzeba niczego instalować i nie potrzebujesz chmury.

👉 Strona: **https://jkusa87-art.github.io/phone-backup/**

---

## Co skopiujesz

- **Zdjęcia i filmy** z aparatu, zrzuty ekranu, pobrane pliki, dokumenty, muzykę i nagrania,
- **kontakty**, czyli jeden plik `.vcf`, który otworzy każdy telefon, Gmail i Outlook,
- **aplikacje** (pliki instalacyjne), żeby zainstalować je na nowym telefonie bez Sklepu Play,
- **WhatsAppa**: kopię czatów oraz zdjęcia, filmy i notatki głosowe z czatów.

Czego **nie** skopiujesz, opisano [niżej](#czego-ta-wersja-nie-skopiuje).

## Czego potrzebujesz

- **Komputera** z przeglądarką **Chrome, Edge albo Opera** (Firefox i Safari nie działają).
- **Kabla USB, który przesyła dane.** Najlepiej oryginalnego od telefonu. Kabel „tylko do ładowania” nie zadziała.
- **Wolnego miejsca na dysku** co najmniej tyle, ile zajmują zdjęcia w telefonie. Strona to pokaże.
- Telefonu naładowanego **co najmniej do 30%**. Kopia kilku GB zdjęć trwa kilkanaście minut.

---

## Krok 1. Włącz „Debugowanie USB” w telefonie

![Krok 1 – debugowanie USB](docs/img/01-debugowanie.webp)

1. Otwórz w telefonie **Ustawienia → Informacje o telefonie**.
2. **Stuknij 7 razy** w **Numer wersji** (albo **Numer kompilacji**), aż pojawi się „Jesteś programistą”. Telefon może poprosić o PIN.
3. Wejdź w **Opcje programisty** i włącz **Debugowanie USB**.
4. Podłącz telefon kablem do komputera.

Gdzie to jest u różnych producentów:

| Telefon | Gdzie stuknąć 7 razy | Gdzie są Opcje programisty |
|---|---|---|
| **Samsung** | Ustawienia → Telefon – informacje → Informacje o oprogramowaniu → **Numer wersji** | Ustawienia → na samym dole **Opcje programisty** |
| **Xiaomi, Redmi, POCO** | Ustawienia → O telefonie → **Wersja MIUI / HyperOS** | Ustawienia → Ustawienia dodatkowe → **Opcje programisty** |
| **Inne** (Pixel, Motorola, Nokia, OPPO…) | Ustawienia → Informacje o telefonie → **Numer kompilacji** | Ustawienia → System → **Opcje programisty** |

**Xiaomi, Redmi, POCO:** do przywracania aplikacji na telefon włącz dodatkowo w Opcjach programisty **Instaluj przez USB**.

---

## Krok 2. Połącz telefon

1. Kliknij na stronie **rysunek telefonu** (przycisk **Połącz**).
2. W okienku przeglądarki wybierz swój telefon i kliknij **Połącz**.
3. **Spójrz na telefon.** Przy pytaniu **„Zezwolić na debugowanie USB?”** zaznacz **„Zawsze zezwalaj”** i stuknij **Zezwól**.

![Krok 2 – połączony telefon](docs/img/02-polacz.webp)

Po połączeniu zobaczysz model telefonu i wolne miejsce, a strona sama sprawdzi, co jest w telefonie. **Tylko czyta, niczego nie zmienia.**

> Jeśli telefon był już łączony z [Debloat Pro](https://jkusa87-art.github.io/debloat-pro/) w tej przeglądarce, nie zapyta ponownie o zgodę.

---

## Krok 3. Zrób kopię zapasową na dysk

### 1. Wybierz folder

Kliknij **Wybierz folder na kopię…**. Domyślnie kopia trafia do **Pobrane → Kopie telefonów**, a w środku powstaje podfolder z nazwą telefonu i datą, np. `samsung SM-G780G 2026-12-10`.

**Przy pierwszej kopii:** w okienku, które otworzy się w folderze Pobrane, kliknij **Nowy folder**, nazwij go `Kopie telefonów`, wejdź do niego i kliknij **Wybierz folder**. Przeglądarka zapyta, czy strona może zapisywać w tym folderze. Kliknij **Zezwól** albo **Edytuj pliki**. Strona zapamięta ten wybór.

Kopię można też zrobić na dysk zewnętrzny albo na dysk D:.

### 2. Zaznacz, co skopiować

![Krok 3 – wybór danych](docs/img/03-kopia.webp)

- **Zdjęcia, filmy i pliki** – przy każdym folderze widać liczbę plików i rozmiar. Puste foldery są wyszarzone. Opcje **pomiń miniatury** i **pomiń pliki z kosza** zostaw zaznaczone, bo to zbędne śmieci.
- **Kontakty** – liczba kontaktów zapisanych w telefonie i na kontach.
- **Aplikacje (pliki APK)** – rozwiń **Wybierz aplikacje**, jeśli nie chcesz kopiować wszystkich. **Uwaga:** kopiowane są same aplikacje, bez zalogowania, ustawień i postępów w grach. Na nowym telefonie trzeba się w nich zalogować ponownie.
- **WhatsApp** – kopia czatów i, jeśli zaznaczysz, zdjęcia i filmy z czatów.

### 3. WhatsApp: najpierw świeża kopia w telefonie

![WhatsApp](docs/img/04-whatsapp.webp)

Strona pokazuje datę ostatniej kopii czatów. Jeśli jest starsza niż doba, pojawi się pomarańczowe ostrzeżenie. Wtedy:

1. Otwórz na telefonie **WhatsApp → Ustawienia → Czaty → Kopia zapasowa czatów**.
2. Stuknij **Utwórz kopię** i poczekaj do końca.
3. Na stronie kliknij **Sprawdź telefon ponownie**.

### 4. Kliknij „Zrób kopię zapasową”

Poczekaj, aż pasek dojdzie do końca. **Nie odłączaj kabla i nie zamykaj karty.** Jeśli coś przerwie kopię (np. odłączony kabel), uruchom ją jeszcze raz w tym samym folderze. Kopia jest **przyrostowa**, więc skopiuje tylko to, czego jeszcze nie ma. Tak samo działa kolejna kopia za miesiąc: zapisuje tylko nowe zdjęcia.

W folderze kopii pojawi się plik `backup.json` z opisem kopii. **Nie usuwaj go**, bo jest potrzebny do przywracania.

Jeśli przyszedłeś tu z Debloat Pro, kliknij na końcu **← Wróć do Debloat Pro**.

---

## Krok 4. Przywróć na ten sam lub nowy telefon

![Krok 4 – przywracanie](docs/img/05-przywracanie.webp)

1. Odłącz stary telefon i **podłącz nowy**. Na nowym też włącz Debugowanie USB (krok 1).
2. Połącz go w kroku 2.
3. Kliknij **Wybierz folder z kopią…** i wskaż folder z kopią, czyli ten z plikiem `backup.json`, albo folder nad nim.
4. Zaznacz, co przywrócić, i kliknij **Przywróć zaznaczone**.

Co warto wiedzieć:

- **Kontakty** – jeśli import nie otworzy się sam, otwórz na telefonie **Kontakty → Ustawienia → Importuj** i wybierz plik `PhoneBackup_kontakty.vcf` z folderu **Pobrane**.
- **Aplikacje** instalują się jak ze Sklepu Play i będą się normalnie aktualizować. Jeśli nowy telefon ma inny procesor, część aplikacji może się nie zainstalować. Wtedy pobierz je ze Sklepu Play.
- **WhatsApp** – przywróć kopię **zanim pierwszy raz otworzysz WhatsAppa** na nowym telefonie. Potem zainstaluj WhatsAppa, zaloguj się **tym samym numerem** i wybierz **Przywróć**.

---

## Czego ta wersja nie skopiuje

![Czego nie skopiuje](docs/img/06-czego-nie.webp)

- **Hasła** – Android nie pozwala ich odczytać przez USB. Zaloguj się na nowym telefonie tym samym kontem Google, a hasła z Menedżera haseł Google wrócą same. Możesz je też wyeksportować: **Ustawienia → Google → Menedżer haseł → Ustawienia → Eksportuj hasła**. Plik CSV przechowuj bezpiecznie i usuń go po imporcie.
- **Dane aplikacji** (zalogowanie, ustawienia, postępy w grach) – bez roota są niedostępne. Wiele aplikacji ma własną kopię w chmurze.
- **SMS-y i historia połączeń** – w przygotowaniu. Na razie użyj kopii Google: **Ustawienia → Google → Kopia zapasowa**.
- **WhatsApp z szyfrowaną kopią** (pliki `.crypt15`) – kopia się przeniesie, ale WhatsApp poprosi o hasło albo 64-cyfrowy klucz. Bez niego czatów nie da się odczytać. Przywrócić można tylko na ten sam numer telefonu.
- **Dane w folderach `Android/data`** innych aplikacji.

---

## Najczęstsze problemy

**Przeglądarka nie widzi telefonu albo pisze, że jest zajęty.**
- Spróbuj innego kabla (oryginalnego) i innego portu USB, najlepiej z tyłu komputera.
- Odblokuj ekran telefonu.
- Zamknij programy, które łączą się z telefonem: Samsung Smart Switch, Mi PC Suite, Android Studio, scrcpy, Debloat Pro Connector. Jeśli masz ADB, wpisz `adb kill-server`.
- Jeśli telefon jest otwarty w Debloat Pro w innej karcie, kliknij tam **Rozłącz**.

**Nie pojawia się pytanie o zgodę na telefonie.**
- Odłącz i podłącz kabel ponownie, z odblokowanym ekranem. W Opcjach programisty możesz wybrać **Cofnij autoryzacje debugowania USB** i spróbować jeszcze raz.

**Nie mogę wybrać folderu Pobrane.**
- Chrome nie pozwala zapisywać bezpośrednio w głównym folderze Pobrane. Utwórz w nim podfolder, np. `Kopie telefonów`, i wybierz ten podfolder.

**Kopia się przerwała.**
- Uruchom ją ponownie w tym samym folderze. Skopiuje tylko brakujące pliki.

**Xiaomi: aplikacje nie chcą się zainstalować.**
- Włącz w Opcjach programisty **Instaluj przez USB**. Wymaga karty SIM i konta Mi.

**Czy moje zdjęcia trafiają do internetu?**
- Nie. Dane płyną tylko kablem między telefonem a Twoim komputerem. Strona nie ma żadnego serwera.

---

Gdy skończysz, możesz wyłączyć **Debugowanie USB** w Opcjach programisty.

Pytania i błędy: [zgłoszenia na GitHubie](https://github.com/jkusa87-art/phone-backup/issues).

© 2026 PakerSoft (pakersoft.com) · licencja GPL-3.0
