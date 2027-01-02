; Instalator „Phone Backup by Paker” – NSIS 3, kodowanie UTF-8
Unicode true
ManifestDPIAware true
!define APPNAME "Phone Backup by Paker"
!define EXE "Phone Backup by Paker.exe"
!ifndef VERSION
  !define VERSION "1.13.14"
!endif
!ifndef SRCDIR
  !define SRCDIR "dist\win-unpacked"
!endif
!define UNINSTKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PakerPhoneBackup"

OutFile "PhoneBackup-Setup-${VERSION}.exe"
InstallDir "$PROGRAMFILES64\Phone Backup by Paker"
InstallDirRegKey HKLM "${UNINSTKEY}" "InstallLocation"
RequestExecutionLevel admin
SetCompressor /SOLID lzma
SetCompressorDictSize 64
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${APPNAME}"
VIAddVersionKey "FileDescription" "Instalator ${APPNAME}"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Copyright © 2026 PakerSoft (pakersoft.com) – licencja GPL v3"
VIAddVersionKey "CompanyName" "Paker"

!include "MUI2.nsh"
!include "x64.nsh"
!include "FileFunc.nsh"
!include "LogicLib.nsh"
!include "nsDialogs.nsh"
!include "skroty.nsh"
!include "wznowienie.nsh"

!define MUI_ICON "icon.ico"
!define MUI_UNICON "icon.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "header.bmp"
!define MUI_ABORTWARNING
!define MUI_LANGDLL_REGISTRY_ROOT "HKLM"
!define MUI_LANGDLL_REGISTRY_KEY "Software\Paker\PhoneBackup"
!define MUI_LANGDLL_REGISTRY_VALUENAME "InstallerLanguage"

!define MUI_WELCOMEPAGE_TITLE "$(T_WELCOME)"
!define MUI_WELCOMEPAGE_TEXT "$(T_WELCOME_TEXT)"

!define MUI_PAGE_CUSTOMFUNCTION_SHOW WelcomeAnimShow
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE WelcomeAnimLeave
!insertmacro MUI_PAGE_WELCOME
Page custom LangPageShow LangPageLeave

; ───── animowany ekran powitalny (4 klatki, kolejność tam i z powrotem) ─────
Var AnimIdx
Var AnimImg
Function WelcomeAnimShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\wa1.bmp" "welcome-1.bmp"
  File "/oname=$PLUGINSDIR\wa2.bmp" "welcome-2.bmp"
  File "/oname=$PLUGINSDIR\wa3.bmp" "welcome-3.bmp"
  File "/oname=$PLUGINSDIR\wa4.bmp" "welcome-4.bmp"
  StrCpy $AnimIdx 0
  StrCpy $AnimImg ""
  ; Play only when Windows allows client-area animation.
  Push $0
  Push $1
  System::Call 'user32::SystemParametersInfoW(i 0x1042, i 0, *i .r0, i 0)i.r1'
  ${If} $1 != 0
  ${AndIf} $0 != 0
    ${NSD_CreateTimer} WelcomeAnimTick 200
  ${EndIf}
  Pop $1
  Pop $0
FunctionEnd
Function WelcomeAnimTick
  Push $0
  IntOp $AnimIdx $AnimIdx + 1
  ${If} $AnimIdx >= 6
    ${NSD_KillTimer} WelcomeAnimTick
    StrCpy $AnimIdx 0
  ${EndIf}
  ${If} $AnimIdx > 3
    IntOp $0 7 - $AnimIdx
  ${Else}
    IntOp $0 $AnimIdx + 1
  ${EndIf}
  ${If} $AnimImg != ""
    ${NSD_FreeImage} $AnimImg
  ${EndIf}
  ${NSD_SetStretchedImage} $mui.WelcomePage.Image "$PLUGINSDIR\wa$0.bmp" $AnimImg
  Pop $0
FunctionEnd
Function WelcomeAnimLeave
  ${NSD_KillTimer} WelcomeAnimTick
FunctionEnd

!insertmacro MUI_PAGE_LICENSE "license.txt"
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES

!define MUI_FINISHPAGE_TITLE "$(T_FINISH)"
!define MUI_FINISHPAGE_TEXT "$(T_FINISH_TEXT)"
!define MUI_FINISHPAGE_RUN ""
!define MUI_FINISHPAGE_RUN_TEXT "$(T_RUN)"
!define MUI_FINISHPAGE_RUN_FUNCTION RunAsUser
!define MUI_PAGE_CUSTOMFUNCTION_SHOW FinishImgShow
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!define LP_FULL
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Polish"
!insertmacro MUI_LANGUAGE "German"
!insertmacro MUI_LANGUAGE "French"
!insertmacro MUI_LANGUAGE "Spanish"
!insertmacro MUI_LANGUAGE "Italian"
!insertmacro MUI_LANGUAGE "PortugueseBR"
!insertmacro MUI_LANGUAGE "Dutch"
!insertmacro MUI_LANGUAGE "Czech"
!insertmacro MUI_LANGUAGE "Slovak"
!insertmacro MUI_LANGUAGE "Ukrainian"
!insertmacro MUI_LANGUAGE "Russian"
!insertmacro MUI_LANGUAGE "Turkish"
!insertmacro MUI_LANGUAGE "SimpChinese"
!include "langpage.nsh"
!insertmacro MUI_RESERVEFILE_LANGDLL

LangString APPTITLE ${LANG_POLISH} "Kopia telefonu by Paker"
LangString T_WELCOME ${LANG_POLISH} "Kopia telefonu by Paker"
LangString T_WELCOME_TEXT ${LANG_POLISH} "Przeniesie wszystko z telefonu na komputer.$\r$\n$\r$\nZdjęcia, filmy, nagrania, dokumenty i inne pliki. SMS-y, kontakty, połączenia, aplikacje i WhatsApp."
LangString T_FINISH_TEXT ${LANG_POLISH} "Kopia telefonu by Paker.$\r$\n$\r$\nPodłącz telefon kablem."
LangString T_RUN ${LANG_POLISH} "Uruchom Kopia telefonu by Paker"
LangString M_SHORTCUT ${LANG_POLISH} "przeniesie wszystko z telefonu na komputer"
LangString APPTITLE ${LANG_ENGLISH} "Phone Backup by Paker"
LangString T_WELCOME ${LANG_ENGLISH} "Phone Backup by Paker"
LangString T_WELCOME_TEXT ${LANG_ENGLISH} "Moves everything from phone to computer.$\r$\n$\r$\nPhotos, videos, recordings, documents and other files. SMS, contacts, calls, apps and WhatsApp."
LangString T_FINISH_TEXT ${LANG_ENGLISH} "Phone Backup by Paker.$\r$\n$\r$\nConnect your phone with a cable."
LangString T_RUN ${LANG_ENGLISH} "Run Phone Backup by Paker"
LangString M_SHORTCUT ${LANG_ENGLISH} "moves everything from phone to computer"
LangString APPTITLE ${LANG_GERMAN} "Handy-Backup by Paker"
LangString T_WELCOME ${LANG_GERMAN} "Handy-Backup by Paker"
LangString T_WELCOME_TEXT ${LANG_GERMAN} "Überträgt alles vom Handy auf den PC.$\r$\n$\r$\nFotos, Videos, Aufnahmen, Dokumente und andere Dateien. SMS, Kontakte, Anrufe, Apps und WhatsApp."
LangString T_FINISH_TEXT ${LANG_GERMAN} "Handy-Backup by Paker.$\r$\n$\r$\nVerbinde dein Handy per Kabel."
LangString T_RUN ${LANG_GERMAN} "Handy-Backup by Paker starten"
LangString M_SHORTCUT ${LANG_GERMAN} "überträgt alles vom Handy auf den PC"
LangString APPTITLE ${LANG_FRENCH} "Sauvegarde du téléphone by Paker"
LangString T_WELCOME ${LANG_FRENCH} "Sauvegarde du téléphone by Paker"
LangString T_WELCOME_TEXT ${LANG_FRENCH} "Transfère tout du téléphone vers l’ordinateur.$\r$\n$\r$\nPhotos, vidéos, enregistrements, documents et autres fichiers. SMS, contacts, appels, applications et WhatsApp."
LangString T_FINISH_TEXT ${LANG_FRENCH} "Sauvegarde du téléphone by Paker.$\r$\n$\r$\nBranchez le téléphone avec un câble."
LangString T_RUN ${LANG_FRENCH} "Lancer Sauvegarde du téléphone by Paker"
LangString M_SHORTCUT ${LANG_FRENCH} "transfère tout du téléphone vers l’ordinateur"
LangString APPTITLE ${LANG_SPANISH} "Copia del móvil by Paker"
LangString T_WELCOME ${LANG_SPANISH} "Copia del móvil by Paker"
LangString T_WELCOME_TEXT ${LANG_SPANISH} "Pasa todo del móvil al ordenador.$\r$\n$\r$\nFotos, vídeos, grabaciones, documentos y otros archivos. SMS, contactos, llamadas, apps y WhatsApp."
LangString T_FINISH_TEXT ${LANG_SPANISH} "Copia del móvil by Paker.$\r$\n$\r$\nConecta el móvil con un cable."
LangString T_RUN ${LANG_SPANISH} "Ejecutar Copia del móvil by Paker"
LangString M_SHORTCUT ${LANG_SPANISH} "pasa todo del móvil al ordenador"
LangString APPTITLE ${LANG_ITALIAN} "Backup del telefono by Paker"
LangString T_WELCOME ${LANG_ITALIAN} "Backup del telefono by Paker"
LangString T_WELCOME_TEXT ${LANG_ITALIAN} "Porta tutto dal telefono al computer.$\r$\n$\r$\nFoto, video, registrazioni, documenti e altri file. SMS, contatti, chiamate, app e WhatsApp."
LangString T_FINISH_TEXT ${LANG_ITALIAN} "Backup del telefono by Paker.$\r$\n$\r$\nCollega il telefono con il cavo."
LangString T_RUN ${LANG_ITALIAN} "Avvia Backup del telefono by Paker"
LangString M_SHORTCUT ${LANG_ITALIAN} "porta tutto dal telefono al computer"
LangString APPTITLE ${LANG_PORTUGUESEBR} "Backup do celular by Paker"
LangString T_WELCOME ${LANG_PORTUGUESEBR} "Backup do celular by Paker"
LangString T_WELCOME_TEXT ${LANG_PORTUGUESEBR} "Passa tudo do telemóvel para o computador.$\r$\n$\r$\nFotos, vídeos, gravações, documentos e outros ficheiros. SMS, contactos, chamadas, apps e WhatsApp."
LangString T_FINISH_TEXT ${LANG_PORTUGUESEBR} "Backup do celular by Paker.$\r$\n$\r$\nLigue o telemóvel com um cabo."
LangString T_RUN ${LANG_PORTUGUESEBR} "Executar Backup do celular by Paker"
LangString M_SHORTCUT ${LANG_PORTUGUESEBR} "passa tudo do telemóvel para o computador"
LangString APPTITLE ${LANG_DUTCH} "Telefoonback-up by Paker"
LangString T_WELCOME ${LANG_DUTCH} "Telefoonback-up by Paker"
LangString T_WELCOME_TEXT ${LANG_DUTCH} "Zet alles van je telefoon op de computer.$\r$\n$\r$\nFoto’s, video’s, opnamen, documenten en andere bestanden. Sms, contacten, oproepen, apps en WhatsApp."
LangString T_FINISH_TEXT ${LANG_DUTCH} "Telefoonback-up by Paker.$\r$\n$\r$\nSluit je telefoon aan met een kabel."
LangString T_RUN ${LANG_DUTCH} "Telefoonback-up by Paker starten"
LangString M_SHORTCUT ${LANG_DUTCH} "zet alles van je telefoon op de computer"
LangString APPTITLE ${LANG_CZECH} "Záloha telefonu by Paker"
LangString T_WELCOME ${LANG_CZECH} "Záloha telefonu by Paker"
LangString T_WELCOME_TEXT ${LANG_CZECH} "Přenese vše z telefonu do počítače.$\r$\n$\r$\nFotky, videa, nahrávky, dokumenty a další soubory. SMS, kontakty, hovory, aplikace a WhatsApp."
LangString T_FINISH_TEXT ${LANG_CZECH} "Záloha telefonu by Paker.$\r$\n$\r$\nPřipojte telefon kabelem."
LangString T_RUN ${LANG_CZECH} "Spustit Záloha telefonu by Paker"
LangString M_SHORTCUT ${LANG_CZECH} "přenese vše z telefonu do počítače"
LangString APPTITLE ${LANG_SLOVAK} "Záloha telefónu by Paker"
LangString T_WELCOME ${LANG_SLOVAK} "Záloha telefónu by Paker"
LangString T_WELCOME_TEXT ${LANG_SLOVAK} "Prenesie všetko z telefónu do počítača.$\r$\n$\r$\nFotky, videá, nahrávky, dokumenty a ďalšie súbory. SMS, kontakty, hovory, aplikácie a WhatsApp."
LangString T_FINISH_TEXT ${LANG_SLOVAK} "Záloha telefónu by Paker.$\r$\n$\r$\nPripojte telefón káblom."
LangString T_RUN ${LANG_SLOVAK} "Spustiť Záloha telefónu by Paker"
LangString M_SHORTCUT ${LANG_SLOVAK} "prenesie všetko z telefónu do počítača"
LangString APPTITLE ${LANG_UKRAINIAN} "Резервна копія телефона by Paker"
LangString T_WELCOME ${LANG_UKRAINIAN} "Резервна копія телефона by Paker"
LangString T_WELCOME_TEXT ${LANG_UKRAINIAN} "Перенесе все з телефона на комп’ютер.$\r$\n$\r$\nФото, відео, записи, документи та інші файли. SMS, контакти, дзвінки, програми та WhatsApp."
LangString T_FINISH_TEXT ${LANG_UKRAINIAN} "Резервна копія телефона by Paker.$\r$\n$\r$\nПід’єднайте телефон кабелем."
LangString T_RUN ${LANG_UKRAINIAN} "Запустити Резервна копія телефона by Paker"
LangString M_SHORTCUT ${LANG_UKRAINIAN} "перенесе все з телефона на комп’ютер"
LangString APPTITLE ${LANG_RUSSIAN} "Резервная копия телефона by Paker"
LangString T_WELCOME ${LANG_RUSSIAN} "Резервная копия телефона by Paker"
LangString T_WELCOME_TEXT ${LANG_RUSSIAN} "Перенесёт всё с телефона на компьютер.$\r$\n$\r$\nФото, видео, записи, документы и другие файлы. SMS, контакты, звонки, приложения и WhatsApp."
LangString T_FINISH_TEXT ${LANG_RUSSIAN} "Резервная копия телефона by Paker.$\r$\n$\r$\nПодключите телефон кабелем."
LangString T_RUN ${LANG_RUSSIAN} "Запустить Резервная копия телефона by Paker"
LangString M_SHORTCUT ${LANG_RUSSIAN} "перенесёт всё с телефона на компьютер"
LangString APPTITLE ${LANG_TURKISH} "Telefon Yedekleme by Paker"
LangString T_WELCOME ${LANG_TURKISH} "Telefon Yedekleme by Paker"
LangString T_WELCOME_TEXT ${LANG_TURKISH} "Telefondaki her şeyi bilgisayara taşır.$\r$\n$\r$\nFotoğraflar, videolar, kayıtlar, belgeler ve diğer dosyalar. SMS, kişiler, aramalar, uygulamalar ve WhatsApp."
LangString T_FINISH_TEXT ${LANG_TURKISH} "Telefon Yedekleme by Paker.$\r$\n$\r$\nTelefonu kabloyla bağlayın."
LangString T_RUN ${LANG_TURKISH} "Telefon Yedekleme by Paker uygulamasını çalıştır"
LangString M_SHORTCUT ${LANG_TURKISH} "telefondaki her şeyi bilgisayara taşır"
LangString APPTITLE ${LANG_SIMPCHINESE} "手机备份 by Paker"
LangString T_WELCOME ${LANG_SIMPCHINESE} "手机备份 by Paker"
LangString T_WELCOME_TEXT ${LANG_SIMPCHINESE} "把手机内容全部传到电脑.$\r$\n$\r$\n照片、视频、录音、文档和其他文件. 短信、联系人、通话、应用和 WhatsApp."
LangString T_FINISH_TEXT ${LANG_SIMPCHINESE} "手机备份 by Paker.$\r$\n$\r$\n用数据线连接手机."
LangString T_RUN ${LANG_SIMPCHINESE} "运行 手机备份 by Paker"
LangString M_SHORTCUT ${LANG_SIMPCHINESE} "把手机内容全部传到电脑"
Name "$(APPTITLE)"
BrandingText "$(APPTITLE) ${VERSION}"
LangString T_FINISH ${LANG_POLISH} "Gotowe"
LangString T_FINISH ${LANG_ENGLISH} "Done"
LangString M_X64 ${LANG_POLISH} "Ten program wymaga 64-bitowego Windows 10 lub 11."
LangString M_X64 ${LANG_ENGLISH} "This program requires 64-bit Windows 10 or 11."

LangString T_FINISH ${LANG_GERMAN} "Fertig"
LangString M_X64 ${LANG_GERMAN} "Dieses Programm benötigt Windows 10 oder 11 (64 Bit)."
LangString T_FINISH ${LANG_FRENCH} "Terminé"
LangString M_X64 ${LANG_FRENCH} "Ce programme nécessite Windows 10 ou 11 en 64 bits."
LangString T_FINISH ${LANG_SPANISH} "Listo"
LangString M_X64 ${LANG_SPANISH} "Este programa requiere Windows 10 u 11 de 64 bits."
LangString T_FINISH ${LANG_ITALIAN} "Fine"
LangString M_X64 ${LANG_ITALIAN} "Questo programma richiede Windows 10 o 11 a 64 bit."
LangString T_FINISH ${LANG_PORTUGUESEBR} "Concluído"
LangString M_X64 ${LANG_PORTUGUESEBR} "Este programa requer Windows 10 ou 11 de 64 bits."
LangString T_FINISH ${LANG_DUTCH} "Klaar"
LangString M_X64 ${LANG_DUTCH} "Dit programma vereist 64-bits Windows 10 of 11."
LangString T_FINISH ${LANG_CZECH} "Hotovo"
LangString M_X64 ${LANG_CZECH} "Tento program vyžaduje 64bitový Windows 10 nebo 11."
LangString T_FINISH ${LANG_SLOVAK} "Hotovo"
LangString M_X64 ${LANG_SLOVAK} "Tento program vyžaduje 64-bitový Windows 10 alebo 11."
LangString T_FINISH ${LANG_UKRAINIAN} "Готово"
LangString M_X64 ${LANG_UKRAINIAN} "Для програми потрібна 64-бітна Windows 10 або 11."
LangString T_FINISH ${LANG_RUSSIAN} "Готово"
LangString M_X64 ${LANG_RUSSIAN} "Для программы нужна 64-разрядная Windows 10 или 11."
LangString T_FINISH ${LANG_TURKISH} "Bitti"
LangString M_X64 ${LANG_TURKISH} "Bu program 64 bit Windows 10 veya 11 gerektirir."
LangString T_FINISH ${LANG_SIMPCHINESE} "完成"
LangString M_X64 ${LANG_SIMPCHINESE} "本程序需要 64 位 Windows 10 或 11。"

; Uruchomienie programu na koncie użytkownika (bez uprawnień administratora) – przez Eksploratora.
Function RunAsUser
  Exec '"$WINDIR\explorer.exe" "$INSTDIR\${EXE}"'
FunctionEnd

Var FinImg
Function FinishImgShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\fin.bmp" "welcome.bmp"
  ${NSD_SetStretchedImage} $mui.FinishPage.Image "$PLUGINSDIR\fin.bmp" $FinImg
FunctionEnd

Section "Program" SecMain
  SectionIn RO
  SetShellVarContext all
  ; zamknij działającą wersję (aktualizacja)
  !insertmacro PakerZapiszPrace "Phone Backup by Paker"
  nsExec::Exec 'taskkill /im "${EXE}" /f'
  Sleep 400
  ; folder instalacji zawsze kończy się na „Phone Backup by Paker” – odinstalowanie nie usunie cudzych plików
  ${GetFileName} "$INSTDIR" $0
  ${If} $0 != "Phone Backup by Paker"
    StrCpy $INSTDIR "$INSTDIR\Phone Backup by Paker"
  ${EndIf}
  SetOutPath "$INSTDIR"
  ; stary interfejs usuwany, by nie zostały nieużywane pliki po aktualizacji
  Delete "$INSTDIR\Uninstall Phone Backup by Paker.exe"
  Delete "$DESKTOP\Phone Backup by Paker.lnk"
  File /r /x "*.pdb" "${SRCDIR}\*.*"
  File "license.txt"
  WriteUninstaller "$INSTDIR\Odinstaluj.exe"

  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}" "" "$INSTDIR\${EXE}"
  Delete "$SMPROGRAMS\Kopia telefonu by Paker.lnk"
  Delete "$SMPROGRAMS\Phone Backup by Paker.lnk"
  Delete "$SMPROGRAMS\Handy-Backup by Paker.lnk"
  Delete "$SMPROGRAMS\Sauvegarde du téléphone by Paker.lnk"
  Delete "$SMPROGRAMS\Copia del móvil by Paker.lnk"
  Delete "$SMPROGRAMS\Backup del telefono by Paker.lnk"
  Delete "$SMPROGRAMS\Backup do celular by Paker.lnk"
  Delete "$SMPROGRAMS\Telefoonback-up by Paker.lnk"
  Delete "$SMPROGRAMS\Záloha telefonu by Paker.lnk"
  Delete "$SMPROGRAMS\Záloha telefónu by Paker.lnk"
  Delete "$SMPROGRAMS\Резервна копія телефона by Paker.lnk"
  Delete "$SMPROGRAMS\Резервная копия телефона by Paker.lnk"
  Delete "$SMPROGRAMS\Telefon Yedekleme by Paker.lnk"
  Delete "$SMPROGRAMS\手机备份 by Paker.lnk"
  CreateShortCut "$SMPROGRAMS\$(APPTITLE).lnk" "$INSTDIR\${EXE}" "" "$INSTDIR\${EXE}" 0 SW_SHOWNORMAL "" "$(M_SHORTCUT)"

  WriteRegStr HKLM "${UNINSTKEY}" "DisplayName" "$(APPTITLE)"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayIcon" "$INSTDIR\${EXE},0"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKLM "${UNINSTKEY}" "Publisher" "pakersoft.com"
  WriteRegStr HKLM "${UNINSTKEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "${UNINSTKEY}" "UninstallString" '"$INSTDIR\Odinstaluj.exe"'
  WriteRegStr HKLM "${UNINSTKEY}" "QuietUninstallString" '"$INSTDIR\Odinstaluj.exe" /S'
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoModify" 1
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  WriteRegDWORD HKLM "${UNINSTKEY}" "EstimatedSize" "$0"

  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd

; po cichej aktualizacji z programu (/S /RUN) – uruchom nową wersję na koncie użytkownika
Function .onInstSuccess
  ${GetParameters} $R0
  ClearErrors
  ${GetOptions} $R0 "/RUN" $R1
  ${IfNot} ${Errors}
    Exec '"$WINDIR\explorer.exe" "$INSTDIR\${EXE}"'
  ${EndIf}
FunctionEnd

Function .onInit
  Call LangParse
  ${IfNot} ${RunningX64}
    MessageBox MB_ICONSTOP "$(M_X64)"
    Abort
  ${EndIf}
  SetRegView 64
FunctionEnd

Function un.onInit
  !insertmacro MUI_UNGETLANGUAGE
  SetRegView 64
FunctionEnd

Section "Uninstall"
  SetShellVarContext all
  nsExec::Exec 'taskkill /im "${EXE}" /f'
  Sleep 300
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}"
  DeleteRegKey HKLM "Software\Paker\PhoneBackup"
  !insertmacro PakerUsunSkroty "$INSTDIR\${EXE}" all
  Delete "$SMPROGRAMS\Kopia telefonu by Paker.lnk"
  Delete "$SMPROGRAMS\Phone Backup by Paker.lnk"
  Delete "$SMPROGRAMS\Handy-Backup by Paker.lnk"
  Delete "$SMPROGRAMS\Sauvegarde du téléphone by Paker.lnk"
  Delete "$SMPROGRAMS\Copia del móvil by Paker.lnk"
  Delete "$SMPROGRAMS\Backup del telefono by Paker.lnk"
  Delete "$SMPROGRAMS\Backup do celular by Paker.lnk"
  Delete "$SMPROGRAMS\Telefoonback-up by Paker.lnk"
  Delete "$SMPROGRAMS\Záloha telefonu by Paker.lnk"
  Delete "$SMPROGRAMS\Záloha telefónu by Paker.lnk"
  Delete "$SMPROGRAMS\Резервна копія телефона by Paker.lnk"
  Delete "$SMPROGRAMS\Резервная копия телефона by Paker.lnk"
  Delete "$SMPROGRAMS\Telefon Yedekleme by Paker.lnk"
  Delete "$SMPROGRAMS\手机备份 by Paker.lnk"
  !include "uninstall-files.nsh"
  Delete "$INSTDIR\Odinstaluj.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKLM "${UNINSTKEY}"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd
