## Phone Backup by Paker 1.10.5

- Zabezpieczenie importu ZIP: zakaz wyjścia poza folder, niejednoznacznych ścieżek, duplikatów i przekroczenia limitów rozpakowania; nie usuwa poprzedniej kopii podczas nieudanego importu.
- SMS i połączenia: walidacja całego XML przed zapisem, rozpoznawanie duplikatów SMS po adresie i pełnym tekście; osobne liczenie zapisów, duplikatów i operacji niepotwierdzonych.
- WhatsApp: przywracanie wyłącznie pasujących katalogów wybranego pakietu; brak automatycznego usuwania i nadpisywania istniejących plików.
- ADB: nowe chronione wejście AdbActivity; niesprawdzone wywołania starego wejścia wymagają potwierdzenia na urządzeniu.
- Weryfikacja podpisu APK względem poprzedniego oficjalnego wydania i versionCode; SHA-256 dla pliku pomocniczego strony.
- Kopie nadal nie są szyfrowane. Przed przywracaniem zachowaj oddzielną kopię. Stare APK podpisane kluczem testowym mogą nie pozwolić na aktualizację produkcyjną; program nie odinstaluje ich automatycznie.
