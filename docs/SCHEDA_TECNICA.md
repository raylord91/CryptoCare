# Scheda Tecnica — CryptoCare

**Identificativo applicazione:** `it.cryptocare`  
**Versione corrente:** `1.0` (`versionCode = 1`)  
**Piattaforma target:** Android (`minSdk = 24` / Android 7.0 — `targetSdk = 36` — `compileSdk = 36.1`)  
**Architettura applicativa:** 100% Locale, Offline-First, Privacy by Design

---

## 1. Specifiche Piattaforma & Stack di Sviluppo

| Parametro | Specifica |
| :--- | :--- |
| **Application ID / Namespace** | `it.cryptocare` |
| **Linguaggio** | Kotlin `2.4.21` |
| **Target Bytecode JVM** | Java 11 (`JavaVersion.VERSION_11`) |
| **Build System** | Android Gradle Plugin `9.1.1` (Gradle Kotlin DSL + Version Catalog `libs.versions.toml`) |
| **UI Framework** | Jetpack Compose (`Compose BOM 2024.09.00`) + Material Design 3 |
| **Pattern Architetturale** | MVVM reattivo (`CryptoCareViewModel`, `StateFlow`, `collectAsStateWithLifecycle`) |
| **Serializzazione JSON** | Moshi `1.15.2` con generazione adapter compile-time KSP (`2.3.14`) |
| **Concorrenza** | Kotlin Coroutines `1.10.2` (`Dispatchers.IO`, `Dispatchers.Default`, `StateFlow`) |
| **Rete (opzionale su azione utente)** | OkHttp `4.10.0` (usato esclusivamente per il download volontario di modelli LLM locali) |
| **Test Framework** | JUnit `4.13.2` + `kotlinx-coroutines-test` (`CryptoCareCoreTest`) |

---

## 2. Architettura Logica e Moduli

```text
it.cryptocare
├── MainActivity.kt               # Lifecycle, Auto-Lock su background/inattività, Shell adattiva
├── viewmodel/CryptoCareViewModel # Orchestrazione stato cifrato, switch profili, AI, import/export
├── crypto/
│   ├── CryptoService.kt          # Primitive AES-256-GCM, PBKDF2-HMAC-SHA256, RSA-2048 OAEP, buste .enc
│   ├── BiometricHelper.kt        # BiometricPrompt.CryptoObject vincolato a BIOMETRIC_STRONG
│   └── KeystoreKeyManager.kt     # Chiavi hardware Android Keystore (biometria RSA + emergenza AES-GCM)
├── data/
│   ├── VaultRepository.kt        # Persistenza cifrata su filesDir, header metadati, proiezione emergenza cifrata
│   └── SampleFamilySeeder.kt     # Generatore nucleo familiare dimostrativo con codici/numeri fittizi
├── model/
│   ├── CryptoCareModels.kt       # Modelli dominio cifrati, consensi GDPR, accessibilità, completezza
│   └── FieldValidators.kt        # Validatori CF, TEAM, NRE, CUP, date ISO e range parametri vitali
├── export/
│   ├── Hl7Exporter.kt            # Serializzazione JSON, HL7 FHIR R4 Bundle e HL7 v2.x
│   ├── DataImporter.kt           # Auto-detection, parsing e merge deduplicato dei formati clinici
│   ├── IcsGenerator.kt           # Generazione e parsing eventi RFC 5545 (.ics)
│   └── FileShareHelper.kt        # Export/condivisione sicura tramite FileProvider scoped
├── ai/
│   ├── LocalLlmAssistantService.kt # Motore clinico offline, parser comandi, bozze confermabili
│   ├── LocalModelManager.kt      # Catalogo modelli GGUF, gestione download e importazione locale
│   └── SystemRequirementsChecker.kt # Telemetria hardware (RAM, Storage, ABI, SDK, Rete)
├── notifications/
│   └── ReminderNotificationHelper.kt # Notifiche locali promemoria visite ed esami
└── ui/                           # Schermate Jetpack Compose, componenti clinici, glossario e tema WCAG
```

### Comportamento Adattivo & Multi-Form-Factor
- **Compact (`< 600 dp`)**: `NavigationBar` inferiore a 4 destinazioni (`Cartella`, `Agenda`, `Assistente`, `Config`).
- **Medium / Expanded (`>= 600 dp`)**: passaggio automatico a `NavigationRail` laterale con vincoli di larghezza (`widthIn(max = 600..640 dp)`).

---

## 3. Specifiche Crittografiche & Sicurezza dei Dati

### 3.1 Persistenza Locale su Dispositivo (`context.filesDir`)
| File | Contenuto | Protezione |
| :--- | :--- | :--- |
| `cryptocare_data.enc` | Intero `VaultData` (profili, referti, diary, appuntamenti, audit) | Cifrato con **Master Key AES-256-GCM** |
| `cryptocare_header.json` | Salt, Master Key avvolta da PIN e Recovery Key, Master Key avvolta da Android Keystore RSA per biometria | Nessuna chiave grezza né dato clinico in chiaro |
| `cryptocare_emergency.enc` | Proiezione anonimizzata strettamente minimizzata per Lock Screen 112 (solo allergie `CRITICA`, patologie acute, terapie/alert RMN critici e max 2 contatti ICE anonimi) | Cifrato su disco con chiave **AES-256-GCM in Android Keystore**; eliminato se consenso Emergenza revocato |
| `cryptocare_a11y.json` | Preferenze UI accessibilità (`fontScale`, contrasto, tema) | Nessun dato sanitario o identificativo |
| `local_models/` | Pesi modelli LLM scaricati o importati dall'utente | Archiviati localmente nella sandbox privata dell'app |

### 3.2 Primitive Crittografiche (`CryptoService`)
- **Cifratura autenticata simmetrica**: `AES/GCM/NoPadding` con chiave a **256 bit**, vettore di inizializzazione (**IV**) casuale a **12 byte** generato per ogni operazione tramite `SecureRandom` e tag di autenticazione **GCM a 128 bit**.
- **Key Derivation Function (KDF)**: `PBKDF2WithHmacSHA256` con salt casuale a **16 byte** e **120.000 iterazioni** per derivare le chiavi di cifratura da PIN a 6 cifre, password backup o Recovery Key (60.000 iterazioni per verifica hash dei PIN opzionali di singolo profilo).
- **Recovery Key Offline**: stringa ad alta entropia formata da 6 blocchi di 4 caratteri alfanumerici non ambigui (`ABCDEFGHJKLMNPQRSTUVWXYZ23456789`), capace di:
  1. Sbloccare la Master Key locale in caso di PIN dimenticato (`LockScreen`).
  2. Decifrare qualsiasi backup portatile `.enc` anche su un nuovo dispositivo.
- **Formato Backup Portatile `CRYPTOCARE_BACKUP_V2` (`.enc`)**:
  - Una **Data Encryption Key (DEK)** casuale a 256 bit cifra il payload completo in **AES-256-GCM**.
  - La DEK viene imbustata in parallelo tramite:
    1. **Busta Simmetrica Password**: cifratura AES-256-GCM con chiave derivata via PBKDF2 dalla password scelta dall'utente.
    2. **Busta Asimmetrica Recovery**: cifratura **RSA-2048 OAEP** (`SHA-256`, `MGF1ParameterSpec.SHA256`) con la chiave pubblica RSA associata alla Recovery Key del vault.
- **Protezioni Android OS**: `android:allowBackup="false"` in `AndroidManifest.xml`, esclusione dai backup cloud di sistema (`backup_rules.xml`, `data_extraction_rules.xml`) e condivisione file temporanei limitata al `FileProvider` (`${applicationId}.fileprovider`).

---

## 4. Interoperabilità & Standard Supportati

| Formato | Direzione | Scope & Mappatura |
| :--- | :--- | :--- |
| **JSON Strutturato CryptoCare** | Export & Import | Esportazione fedele singolo profilo o intero nucleo familiare; re-importazione con scelta tra *merge con deduplicazione* nel profilo attivo o *aggiunta nuovi profili*. |
| **HL7 FHIR R4 Bundle** | Export & Import | Risorse `Bundle` (`collection`) con `Patient`, `RelatedPerson`, `AllergyIntolerance`, `Condition`, `MedicationStatement`, `Immunization`, `Appointment`. |
| **HL7 v2.x** | Export & Import | Messaggio testuale con segmenti `MSH`, `PID`, `AL1`, `DG1`, `RXO`, `RXA`, `SCH`. |
| **iCalendar (`.ics` RFC 5545)** | Export & Import | Eventi `VEVENT` con data/ora, luogo, descrizione CUP/NRE/ticket, checklist e promemoria `VALARM`. |
| **Backup Cifrato `.enc`** | Export & Import | Contenitore portatile `CRYPTOCARE_BACKUP_V2` ripristinabile sia in *Config & GDPR* sia durante l'*Onboarding*. |

### Validatori di Dominio (`FieldValidators`)
- **Codice Fiscale**: validazione formale a 16 caratteri alfanumerici (`[A-Z]{6}[0-9]{2}[A-EHLMPR-T][0-9]{2}[A-Z0-9]{5}`).
- **Tessera Sanitaria (TEAM)**: formato numerico a 20 cifre con prefisso standard `80380`.
- **NRE (Ricetta Elettronica)**: 15 caratteri alfanumerici.
- **Date ISO & Parametri Vitali**: parsing rigoroso `YYYY-MM-DD` (tramite `DatePickerField`) e verifica di intervalli fisiologici plausibili per pressione arteriosa, frequenza cardiaca, glicemia, SpO2, peso e temperatura.

---

## 5. Motore IA Locale Offline & Verifica Requisiti Hardware

### 5.1 Conformità EU AI Act (Regolamento UE 2024/1689)
- **Classificazione**: strumento informativo personale non clinico e non diagnostico; nessun utilizzo come sistema ad alto rischio per decisioni mediche autonome.
- **Elaborazione 100% Air-Gapped**: nessun endpoint o indirizzo IP/URL configurabile dall'utente; il contesto passato all'assistente è limitato alle sole sezioni della cartella selezionate per il profilo attivo.
- **Trasparenza (Art. 50)**: intestazione compatta persistente e marcatura esplicita della sorgente locale su ogni risposta generata.
- **Sorveglianza Umana (Art. 14)**: i comandi di inserimento in linguaggio naturale producono esclusivamente un oggetto `AssistantActionDraft` salvabile nel vault solo previa conferma esplicita dell'utente (*Conferma e Salva* o *Modifica*).

### 5.2 Catalogo Modelli & Requisiti Minimi (`LocalModelCatalog` / `SystemRequirementsChecker`)
Prima di autorizzare il download di un pacchetto `.gguf`, `SystemRequirementsChecker` ispeziona `ActivityManager.MemoryInfo`, `StatFs`, `Build.SUPPORTED_64_BIT_ABIS`, `Build.VERSION.SDK_INT` e `ConnectivityManager`:

| Modello | Formato | Dimensione | RAM Minima | RAM Consigliata | Spazio Richiesto | ABI / SDK Min |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Motore Clinico Offline Integrato** | Deterministico integrato | `0 MB` | Qualsiasi | Qualsiasi | `0 MB` | Qualsiasi / API 24+ |
| **Llama 3.2 1B Instruct** | `GGUF Q4_K_M` | `~808 MB` | `3072 MB` | `4096 MB` | `1050 MB` | `64-bit` / API 26+ |
| **Qwen 2.5 1.5B Instruct** | `GGUF Q4_K_M` | `~1120 MB` | `3800 MB` | `6144 MB` | `1400 MB` | `64-bit` / API 26+ |
| **Gemma 2 2B Instruct** | `GGUF Q4_K_M` | `~1650 MB` | `5200 MB` | `8192 MB` | `2000 MB` | `64-bit` / API 26+ |

È inoltre supportata l'importazione diretta da storage locale di file `.gguf`, `.task` o `.bin` senza accesso alla rete.

---

## 6. Design System, Sanità Italiana & Accessibilità (WCAG AA/AAA)

| Token / Impostazione | Specifica |
| :--- | :--- |
| **Palette Istituzionale** | Blu SSN `#005596`, Verde Croce Sanitaria `#006B4E`, Sfondo Ice `#F4F8FC`, Superfici `#FFFFFF`, Emergenza 112 `#B91C1C` / `#EF4444` su `#0B0E11` |
| **Tipografia Locale** | `Plus Jakarta Sans` (display/titoli), `IBM Plex Sans` (corpo clinico), `JetBrains Mono` (CF, TEAM, NRE, codici) in `res/font/` |
| **Scala Font Configurabile** | `1.00f` (Standard), `1.15f` (Grande), `1.30f` (Molto grande), `1.45f` (Extra) |
| **Contrasto Elevato (WCAG AAA)** | Token dedicati (`HighContrastBlue #00396B`, `HighContrastGreen #004D36`, `HighContrastPrimaryDark #A8D8FF`) con contrasto ≥ 7:1 |
| **Touch Target Accessibili** | `>= 48 dp` standard; `>= 58 dp` con opzione **Pulsanti Amplificati** |
| **Motion & TalkBack** | Switch **Riduci Animazioni**, `semantics { heading() }`, `contentDescription` su controlli e azioni |

---

## 7. Permessi Android Dichiarati (`AndroidManifest.xml`)

| Permesso | Categoria | Finalità Esclusiva |
| :--- | :--- | :--- |
| `INTERNET` | Normale | Download opzionale dei pesi LLM offline in *Config & GDPR* su comando esplicito dell'utente |
| `ACCESS_NETWORK_STATE` | Normale | Verifica rete Wi-Fi / a consumo prima del download di pacchetti modello |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Promemoria locali schedulati per appuntamenti Agenda |
| `USE_BIOMETRIC` | Normale | Sblocco locale del vault tramite sensore biometrico di sistema |

Nessun permesso di geolocalizzazione, fotocamera, rubrica, microfono o lettura estesa dello storage (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`) viene dichiarato; l'importazione di documenti e modelli utilizza il Document Picker nativo del sistema (`ActivityResultContracts.OpenDocument`).

---

## 8. Verifica & Test Automatici

La suite JVM `app/src/test/java/it/cryptocare/CryptoCareCoreTest.kt` verifica:
- Cifratura/decifratura AES-256-GCM e fallimento su PIN errato.
- Inizializzazione, sblocco, rotazione PIN con Recovery Key e Wipe completo Art. 17 GDPR.
- Creazione e ripristino backup portatili `.enc` (`CRYPTOCARE_BACKUP_V2`) sia con password sia con Recovery Key offline.
- Export e re-import con deduplicazione per JSON, HL7 FHIR R4, HL7 v2.x e iCalendar `.ics`.
- Validazione formale di Codice Fiscale, TEAM, NRE, parametri vitali e proiezione anonimizzata Emergenza 112.
- Parsing offline dei comandi naturali dell'Assistente IA e persistenza delle impostazioni di accessibilità.

Comando di esecuzione:
```bash
./gradlew :app:testDebugUnitTest --tests it.cryptocare.CryptoCareCoreTest
```
