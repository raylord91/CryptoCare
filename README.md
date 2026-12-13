# CryptoCare

**Archivio sanitario personale e familiare cifrato localmente, offline-first e Privacy by Design per Android.**

![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%2B%20%7C%20Target%2036)-005596?style=flat-square)
![Language](https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-006B4E?style=flat-square)
![Privacy](https://img.shields.io/badge/Architettura-100%25%20Locale%20%26%20AES--256--GCM-0B1A28?style=flat-square)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](LICENSE)

---

## Panoramica

**CryptoCare** (`it.cryptocare`) è un'applicazione Android nativa sviluppata in **Kotlin** e **Jetpack Compose** per conservare in sicurezza sul proprio dispositivo i dati sanitari personali e dell'intero nucleo familiare — senza cloud proprietari, senza account esterni e con pieno controllo sui consensi e sulla portabilità clinica.

> **Avvertenza Regolatoria e Finalità Didattica — Regolamento (UE) 2017/745 (MDR)**  
> CryptoCare è un **progetto open source a scopo esclusivamente didattico e dimostrativo**, strutturato come archivio personale passivo cifrato sul dispositivo. Non è un dispositivo medico, non effettua diagnosi, triage né valutazioni cliniche e non sostituisce il **Fascicolo Sanitario Elettronico (FSE 2.0)** né i servizi di emergenza sanitaria (**112 / 118**). L'**autore declina ogni responsabilità ed è espressamente esonerato da qualsiasi uso scorretto**, improprio o non conforme alle finalità illustrative dell'applicazione.

### Documentazione
- **[Manuale Utente](docs/MANUALE_UTENTE.md)** — guida passo-passo all'uso dell'app, sblocco, cartella sanitaria, emergenza 112, assistente offline e backup `.enc`.
- **[Scheda Tecnica](docs/SCHEDA_TECNICA.md)** — specifiche crittografiche (AES-256-GCM, PBKDF2, RSA-OAEP), architettura MVVM, interoperabilità FHIR/HL7/`.ics`, requisiti hardware LLM e conformità normativa.

---

## Screenshot delle Sezioni Principali

| Cartella Sanitaria Familiare | Scheda Emergenza 112 | Assistente IA Locale (AI Act) | Config, Accessibilità & Modelli |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/cartella_sanitaria.jpg" width="210" alt="Cartella Sanitaria Familiare CryptoCare" /> | <img src="docs/screenshots/scheda_emergenza_112.jpg" width="210" alt="Scheda Emergenza 112 Anonimizzata" /> | <img src="docs/screenshots/assistente_ia_offline.jpg" width="210" alt="Assistente IA Locale Offline" /> | <img src="docs/screenshots/config_gdpr_accessibilita.jpg" width="210" alt="Configurazione GDPR, Accessibilità e Modelli LLM" /> |
| Multi-profilo SSN, Wizard guidato e quadro clinico cifrato | Accesso 1-tap, dati minimi Art. 5.1.c GDPR, Alert RMN e ICE | Elaborazione 100% offline con bozze confermabili (Art. 14 AI Act) | Scala font/contrasto WCAG, requisiti HW, export/import & `.enc` |

---

## Funzionalità Principali

### 1. Sicurezza Locale & Crittografia (Art. 32 GDPR)
- **Cifratura locale AES-256-GCM**: tutti i profili familiari, i referti, il diario e i registri sono cifrati sul dispositivo (`cryptocare_data.enc`).
- **Key Derivation PBKDF2-HMAC-SHA256** (120.000 iterazioni) dal PIN locale a 6 cifre per proteggere la Master Key.
- **Sblocco Biometrico Locale** (`BiometricPrompt`) e **Auto-Lock** configurabile (immediato in background o 1 / 2 / 5 minuti).
- **Recovery Key Offline**: chiave di recupero generata localmente per reimpostare un PIN dimenticato o decifrare i backup `.enc` su un nuovo dispositivo.
- **Svuotamento completo dei dati (Art. 17 GDPR)**: sovrascrittura e rimozione definitiva del vault, dei modelli AI locali, della scheda emergenza e delle preferenze.

### 2. Cartella Sanitaria Familiare & Validazione Clinica
- **Gestione multi-profilo** con basi giuridiche esplicite ex Artt. 8 e 9 GDPR (*Titolare*, *Figlio/a minore*, *Familiare consenziente*, *Tutore / Amministratore di sostegno*) e PIN opzionale per singolo profilo.
- **Dati amministrativi e clinici SSN**: Codice Fiscale, Tessera Sanitaria (TEAM), ASL, medico di base/pediatra (MMG/PLS), codici di esenzione, gruppo sanguigno e fattore Rh, allergie (con gravità e anafilassi), patologie croniche/pregresse, dispositivi impiantati con **Alert RMN**, terapie farmacologiche, vaccinazioni, parametri vitali (PA, FC, glicemia, SpO2, peso, temperatura), referti locali, DAT e donazione organi, contatti ICE.
- **Validatori di formato & input guidati**: controllo formale su Codice Fiscale (16 caratteri), numero TEAM (`80380...` 20 cifre), NRE (15 caratteri alfanumerici), CUP, date ISO tramite picker dedicato, intervalli fisiologici dei parametri vitali e menu con suggerimenti clinici predefiniti.
- **Wizard di Compilazione Guidata (skippabile)**: percorso in 6 passaggi con barra di completamento per guidare l'utente nella compilazione progressiva della cartella.
- **Glossario Clinico Integrato**: oltre 40 definizioni in linguaggio semplice per acronimi e termini sanitari (FSE, CUP, NRE, TEAM, MMG/PLS, SpO2, DAT, anafilassi, HL7/FHIR, ecc.) richiamabili inline tramite popup.

### 3. Modalità Emergenza Anonimizzata (112 / 118)
- Accessibile con **1 tocco dalla Lock Screen** senza inserire il PIN (se abilitata dall'utente).
- Conforme al principio di minimizzazione (**Art. 5.1.c GDPR**): nasconde rigorosamente nome, Codice Fiscale, numero Tessera Sanitaria, indirizzo e referti, mostrando ai soccorritori solo anno di nascita, gruppo sanguigno/Rh, allergie critiche, patologie salvavita, terapie critiche, alert dispositivi per Risonanza Magnetica e contatti ICE chiamabili.
- Switch istantaneo **IT / EN** e chiamata rapida al **112**.

### 4. Agenda Sanitaria & Calendario `.ics`
- Gestione prenotazioni **CUP / SSN** (con codice CUP, NRE e importo ticket/esenzione), visite specialistiche private ed esami/vaccini.
- Supporto per **ricorrenze**, checklist di preparazione esame, notifiche promemoria locali ed **export / import di eventi `.ics`**.

### 5. Assistente IA Locale 100% Offline (EU AI Act — Reg. UE 2024/1689)
- **Zero server o endpoint remoti**: nessuna configurazione di indirizzi IP/URL; elaborazione locale sui dati selezionati dall'utente per singolo contesto.
- **Motore Clinico Offline Integrato** (deterministico, 0 MB) pronto all'uso fin dall'installazione, affiancabile da modelli locali quantizzati scaricabili in **Config & GDPR** o importabili da file locali (`.gguf`, `.task`, `.bin`).
- **Verifica automatica dei requisiti di sistema** prima del download (RAM totale/disponibile, spazio libero su disco, architettura 64-bit, API Android, stato della rete).
- **Inserimento dati assistito (Art. 14 AI Act)**: l'assistente interpreta richieste in linguaggio naturale (es. aggiunta allergie, farmaci, parametri vitali, esenzioni, appuntamenti) e genera una bozza strutturata salvabile solo previa conferma esplicita dell'utente.
- **Trasparenza Art. 50 AI Act**: etichettatura costante dell'origine automatica/locale delle risposte.

### 6. Portabilità Bidirezionale & Backup Cifrati `.enc`
- **Export & Import Clinico (Artt. 15 e 20 GDPR)**:
  - **JSON strutturato CryptoCare**
  - **HL7 FHIR R4 Bundle** (`Patient`, `RelatedPerson`, `AllergyIntolerance`, `Condition`, `MedicationStatement`, `Immunization`, `Appointment`)
  - **HL7 v2.x** (`MSH`, `PID`, `AL1`, `DG1`, `RXO`, `RXA`, `SCH`)
  - **Calendario iCalendar (`.ics`)**
  - In importazione è possibile scegliere tra **unione intelligente con deduplicazione** nel profilo attivo o creazione di nuovi profili familiari.
- **Backup Cifrato Portatile (`.enc`)**:
  - Formato portatile AES-256-GCM + busta asimmetrica RSA-2048 OAEP protetta dalla Recovery Key.
  - Decifrabile sia in **Config & GDPR** sia in fase di **Onboarding iniziale** usando **la password del backup** oppure **la Recovery Key offline**.

### 7. Design Sanità Italiana & Accessibilità (WCAG AA/AAA)
- Palette istituzionale ispirata alla sanità italiana (Blu SSN `#005596`, Verde Croce Sanitaria `#006B4E`, superfici chiare cliniche, Rosso Emergenza 112 `#B91C1C`).
- Pannello **Accessibilità & Leggibilità** integrato in *Config & GDPR*:
  - Scala dimensione testo (`Standard 100%`, `Grande 115%`, `Molto grande 130%`, `Extra 145%`)
  - Modalità **Contrasto Elevato (WCAG AAA)** chiaro e scuro
  - **Pulsanti Amplificati** (`>= 58 dp` di area tattile)
  - **Riduci Animazioni**
  - Selezione Tema (`Sistema`, `Chiaro`, `Scuro`)
  - Intestazioni semantiche e descrizioni per screen reader (TalkBack).

---

## Stack Tecnologico

| Componente | Tecnologia / Libreria |
| :--- | :--- |
| Linguaggio | Kotlin (`2.4.21`) |
| UI Framework | Jetpack Compose (`Compose BOM 2024.09.00`) + Material 3 |
| Architettura | MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`) |
| Serializzazione | Moshi (`1.15.2`) con Codegen KSP (`2.3.14`) |
| Rete (solo download modelli opzionale) | OkHttp (`4.10.0`) + Coroutines (`1.10.2`) |
| Sicurezza / Crittografia | `javax.crypto` (AES-256-GCM, PBKDF2-HMAC-SHA256, RSA-2048 OAEP) + Android Biometric |
| Build System | Gradle Kotlin DSL (`AGP 9.1.1`) + Version Catalog (`gradle/libs.versions.toml`) |
| Test | JUnit 4 + Kotlin Coroutines Test |

---

## Permessi Dichiarati

Dichiarati in `app/src/main/AndroidManifest.xml` secondo il principio del minimo privilegio (`android:allowBackup="false"`):

- `INTERNET` / `ACCESS_NETWORK_STATE`: usati **esclusivamente** su iniziativa dell'utente per scaricare pacchetti di modelli LLM offline nelle impostazioni.
- `POST_NOTIFICATIONS`: promemoria locali per visite CUP, esami e vaccinazioni.
- `USE_BIOMETRIC`: sblocco biometrico locale del vault.

---

## Struttura del Progetto

```text
app/src/main/java/it/cryptocare/
├── MainActivity.kt                  # Entry point, tema accessibile e shell adattiva (NavigationBar / NavigationRail)
├── ai/
│   ├── LocalLlmAssistantService.kt  # Assistente clinico 100% offline, parser comandi e conformità EU AI Act
│   ├── LocalModelManager.kt         # Catalogo, download ed importazione file modelli (.gguf / .task / .bin)
│   └── SystemRequirementsChecker.kt # Verifica RAM, storage, ABI 64-bit e rete prima del download
├── crypto/
│   ├── BiometricHelper.kt           # BiometricPrompt.CryptoObject con hardware BIOMETRIC_STRONG
│   ├── CryptoService.kt             # AES-256-GCM, PBKDF2-HMAC-SHA256, RSA-OAEP e busta portatile .enc
│   └── KeystoreKeyManager.kt        # Protezione chiave biometria e snapshot emergenza in Android Keystore
├── data/
│   ├── SampleFamilySeeder.kt        # Dati dimostrativi fittizi del nucleo familiare
│   └── VaultRepository.kt           # Persistenza cifrata, scheda emergenza cifrata .enc, backup e cache accessibilità
├── export/
│   ├── DataImporter.kt              # Rilevamento automatico, parsing e merge (JSON, FHIR R4, HL7 v2, .ics)
│   ├── FileShareHelper.kt           # Condivisione sicura tramite FileProvider
│   ├── Hl7Exporter.kt               # Esportazione JSON, HL7 FHIR R4 Bundle e HL7 v2.x
│   └── IcsGenerator.kt              # Generazione file iCalendar (.ics) con promemoria
├── model/
│   ├── FieldValidators.kt           # Validazione CF, TEAM, NRE, CUP, esenzioni, date ISO e parametri vitali
│   └── CryptoCareModels.kt          # Modelli dati cifrati, consensi GDPR, impostazioni accessibilità e completezza
├── notifications/
│   └── ReminderNotificationHelper.kt# Notifiche locali promemoria agenda
├── ui/
│   ├── components/
│   │   ├── ClinicalInputFields.kt   # Date picker, dropdown e autocomplete clinici con validazione
│   │   ├── FamilySwitcher.kt        # Selettore nucleo familiare nell'intestazione
│   │   └── MedicalTermHelp.kt       # Glossario medico inline e finestra di consultazione termini
│   ├── screens/
│   │   ├── AppointmentsCalendar.kt  # Agenda visite CUP/private ed export/import .ics
│   │   ├── EmergencyView.kt         # Scheda emergenza 112/118 ad alto contrasto (IT/EN)
│   │   ├── HealthRecordCompilationWizard.kt # Wizard guidato in 6 step skippabile
│   │   ├── HealthRecordDashboard.kt # Dashboard cartella clinica filtrabile e ricercabile
│   │   ├── HealthRecordDialogs.kt   # Finestre inserimento e modifica dati clinici/amministrativi
│   │   ├── LocalLlmAssistant.kt     # Chat assistente offline con barra AI Act compatta
│   │   ├── LockScreen.kt            # Schermata PIN, biometria, emergenza e recupero con Recovery Key
│   │   ├── OnboardingWizard.kt      # Onboarding 4 step + ripristino diretto backup .enc
│   │   └── PrivacyGdprCenter.kt     # Centro configurazione: accessibilità, modelli LLM, GDPR, import/export e wipe
│   └── theme/
│       ├── Color.kt                 # Palette sanità italiana + token alto contrasto
│       ├── Theme.kt                 # Gestione tema, scala font e target tattili accessibili
│       └── Type.kt                  # Tipografia CryptoCare
└── viewmodel/
    └── CryptoCareViewModel.kt       # Gestione stato reattivo, auto-lock, vault cifrato e operazioni UI
```

---

## Compilazione ed Esecuzione Test

### Prerequisiti
- **JDK 17+** (target bytecode Java 11 configurato in Gradle)
- **Android SDK** (`compileSdk 36`, `minSdk 24`) — `ANDROID_SDK_ROOT` configurato

### Build APK Debug
```bash
./gradlew assembleDebug
```

### Esecuzione Test Unitari JVM
I test principali (crittografia AES-GCM, lifecycle del vault, recovery cross-device `.enc` con password e Recovery Key, export/import JSON, HL7 FHIR R4, HL7 v2, `.ics`, validatori SSN, parser assistente offline e persistenza accessibilità) sono in `app/src/test/java/it/cryptocare/CryptoCareCoreTest.kt`:

```bash
./gradlew :app:testDebugUnitTest --tests it.cryptocare.CryptoCareCoreTest
```

---

## Licenza Open Source & Esonero di Responsabilità

- **Licenza Open Source (MIT)**: questo progetto è distribuito come software open source sotto i termini della **[Licenza MIT](LICENSE)** (`"AS IS"`, senza garanzie di alcun tipo, esplicite o implicite).
- **Progetto Didattico ed Esonero da Uso Scorretto**: CryptoCare nasce esclusivamente come **progetto didattico e sperimentale** per lo studio di architetture Android offline-first, crittografia locale (`AES-256-GCM`, Android Keystore), interoperabilità sanitaria (`HL7 FHIR R4` / `v2.x`) e conformità GDPR/AI Act. L'autore **si esonera espressamente da qualsiasi responsabilità** per uso scorretto, improprio o negligente dell'applicazione, per eventuali decisioni mediche o cliniche assunte sulla base dei dati inseriti, nonché per perdite, corruzioni o esposizioni accidentali dei dati dovute a errori di configurazione, smarrimento di PIN/`Recovery Key` o utilizzo in contesti reali di emergenza.

