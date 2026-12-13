# Manuale Utente — CryptoCare

**Versione applicazione:** 1.0 (`it.cryptocare`)  
**Ambito:** Guida completa all'utilizzo quotidiano dell'archivio sanitario personale e familiare cifrato localmente su Android.

---

## Indice
1. [Avvertenze Importanti & Finalità](#1-avvertenze-importanti--finalità)
2. [Primo Avvio e Onboarding](#2-primo-avvio-e-onboarding)
3. [Sblocco Quotidiano e Sicurezza del Vault](#3-sblocco-quotidiano-e-sicurezza-del-vault)
4. [Gestione del Nucleo Familiare](#4-gestione-del-nucleo-familiare)
5. [Cartella Sanitaria & Wizard di Compilazione](#5-cartella-sanitaria--wizard-di-compilazione)
6. [Glossario Clinico Integrato](#6-glossario-clinico-integrato)
7. [Modalità Emergenza Anonimizzata (112 / 118)](#7-modalità-emergenza-anonimizzata-112--118)
8. [Agenda Sanitaria & Calendario `.ics`](#8-agenda-sanitaria--calendario-ics)
9. [Assistente IA Locale 100% Offline](#9-assistente-ia-locale-100-offline)
10. [Configurazione, Accessibilità, Backup & Import/Export](#10-configurazione-accessibilità-backup--importexport)
11. [Svuotamento Completo dei Dati (Art. 17 GDPR)](#11-svuotamento-completo-dei-dati-art-17-gdpr)

---

## 1. Avvertenze Importanti & Finalità

CryptoCare è un **archivio sanitario personale passivo cifrato sul tuo dispositivo**.
- **Non è un dispositivo medico** ai sensi del Regolamento (UE) 2017/745 (MDR): non formula diagnosi, non esegue triage clinico e non fornisce prescrizioni.
- **Non sostituisce il Fascicolo Sanitario Elettronico (FSE 2.0)** né i numeri di emergenza sanitaria (**112 / 118**).
- **Progetto didattico Open Source (Licenza MIT)**: CryptoCare è distribuito sotto licenza open source **[MIT](../LICENSE)** (*"AS IS"*, senza garanzie) esclusivamente a **scopo didattico e dimostrativo**. L'autore **si esonera da ogni responsabilità** derivante da un uso scorretto o improprio dell'applicazione, da decisioni sanitarie basate sui dati archiviati o dalla perdita di accesso al vault.
- Tutti i dati restano **esclusivamente nella memoria cifrata del telefono**: non esistono account cloud né server proprietari. Conservare con cura la propria **Recovery Key** e/o esportare periodicamente un backup cifrato `.enc` è responsabilità esclusiva dell'utente.

---

## 2. Primo Avvio e Onboarding

Al primo avvio puoi scegliere se **creare un nuovo vault locale** oppure **ripristinare subito un backup cifrato `.enc`** esistente.

### Creazione di un nuovo Vault (4 passaggi)
1. **Benvenuto**: panoramica rapida su cifratura locale, modalità emergenza e assenza di cloud.
2. **Consensi & Avvertenze (GDPR / MDR)**:
   - Accettazione obbligatoria dell'informativa sul carattere non medico dell'app e consenso al trattamento locale dei dati sanitari.
   - Attivazione/disattivazione facoltativa della **Modalità Emergenza su Lock Screen** e dell'**Assistente IA Locale Offline**.
3. **Sicurezza (PIN, Biometria & Recovery Key)**:
   - Imposta un **PIN locale a 6 cifre** (con conferma).
   - Scegli se abilitare lo **sblocco biometrico** (impronta / riconoscimento locale) e il timer di **Auto-Lock** (immediato in background oppure `1`, `2` o `5` minuti).
   - Annota o copia in un luogo sicuro offline la **Recovery Key** generata (formato `XXXX-XXXX-XXXX-XXXX-XXXX-XXXX`): è l'unica chiave per recuperare l'accesso se dimentichi il PIN o per decifrare un backup su un nuovo telefono senza password.
4. **Profilo Titolare & Nucleo Familiare**:
   - Inserisci nome e anno di nascita del titolare, aggiungi eventuali altri familiari (con relativa base giuridica GDPR) e scegli se precaricare o meno un nucleo familiare dimostrativo.

### Ripristino diretto da Backup `.enc` durante l'Onboarding
Se stai cambiando smartphone o hai reinstallato l'app:
1. Nella schermata iniziale dell'Onboarding tocca **Ripristina da Backup Cifrato (.enc)**.
2. Seleziona il file `.enc` dal dispositivo.
3. Scegli il metodo di sblocco del backup:
   - **Password del backup** (impostata al momento dell'esportazione), oppure
   - **Recovery Key** del vault di origine.
4. Imposta un **nuovo PIN a 6 cifre** per questo dispositivo e annota la nuova Recovery Key. I profili importati verranno caricati immediatamente nel nuovo vault cifrato.

---

## 3. Sblocco Quotidiano e Sicurezza del Vault

Nella schermata di blocco (**Lock Screen**):
- **Sblocco con PIN**: digita le 6 cifre sul tastierino.
- **Sblocco Biometrico**: tocca il pulsante biometrico (se abilitato nei consensi e supportato dal dispositivo).
- **PIN dimenticato?**: tocca **Recupera con Recovery Key**, inserisci la chiave di recupero offline salvata e imposta un nuovo PIN a 6 cifre.
- **Blocco rapido manuale**: dall'intestazione principale dell'app tocca l'icona **Lucchetto** in alto a destra per cifrare e bloccare subito la sessione.
- **Auto-Lock**: il vault si blocca automaticamente allo scadere del timer di inattività configurato oppure immediatamente quando l'app passa in background (se impostato su `0 min`).

---

## 4. Gestione del Nucleo Familiare

Nella barra superiore (**Family Switcher**) puoi passare rapidamente da un familiare all'altro tramite i chip orizzontali:
- **Aggiungere un familiare**: scorri i chip verso destra e tocca **+ Aggiungi**, indicando nome, grado di parentela, anno di nascita e base giuridica GDPR (*Titolare*, *Figlio/a minore (Art. 8)*, *Familiare consenziente (Art. 9)*, *Tutore / Amministratore di sostegno*).
- **PIN opzionale per singolo profilo**: è possibile proteggere un singolo profilo familiare (es. genitore o coniuge) con un PIN dedicato richiesto al momento del cambio scheda.

---

## 5. Cartella Sanitaria & Wizard di Compilazione

La scheda **Cartella** organizza tutte le informazioni cliniche e amministrative del profilo selezionato.

### Ricerca, Filtri e Wizard Guidato
- **Barra di ricerca**: filtra in tempo reale farmaci, allergie, referti, codici di esenzione o medico curante.
- **Chip di sezione**: filtra per *Tutte*, *Amministrativi*, *Quadro Clinico*, *Terapie*, *Vaccini*, *Referti*, *Parametri Vitali*, *Donazione & ICE*.
- **Wizard di Compilazione Guidata (6 step)**:
  - Visibile nel banner in alto (con indicatore di completamento `x/6`) e richiamabile in qualsiasi momento dal chip **Wizard** o da **Config & GDPR**.
  - Copre in sequenza: `1. Dati SSN & Medico`, `2. Gruppo & Patologie`, `3. Allergie & Dispositivi`, `4. Terapie Attive`, `5. Parametri & Vaccini`, `6. Emergenza ICE & Esenzioni`.
  - Ogni passaggio è **facoltativo e skippabile** (*Salta step* / *Salta / Nascondi banner*).

### Validatori e Campi Clinici Assistiti
Durante inserimento e modifica, CryptoCare aiuta a prevenire errori formali:
- **Selettori Data (Date Picker)**: per scadenza Tessera Sanitaria, vaccinazioni, inizio/fine terapie e referti (formato ISO `YYYY-MM-DD`).
- **Validazione formale codici SSN**: controllo automatico su **Codice Fiscale** (16 caratteri alfanumerici), numero **TEAM** (`80380...` a 20 cifre), **NRE** (15 caratteri), **Codice CUP** ed intervalli fisiologici per i parametri vitali (PA, FC, glicemia, SpO2, peso, temperatura).
- **Menu e Completamento Automatico**: suggerimenti predefiniti per gruppo sanguigno, ASL, esenzioni frequenti (`013`, `026`, `048`, `E01`…), allergeni, farmaci comuni, vaccini obbligatori/consigliati e specialità cliniche.

---

## 6. Glossario Clinico Integrato

Se incontri una sigla medica o burocratica del Servizio Sanitario Nazionale (es. `TEAM`, `NRE`, `CUP`, `MMG/PLS`, `FSE`, `SpO2`, `DAT`, `HL7/FHIR`, classi di priorità `U/B/D/P`):
- Tocca l'icona **`(?)`** accanto alle voci nella Cartella o nel Wizard per leggere subito una spiegazione chiara con un esempio pratico, oppure
- Tocca l'icona **Libro (Glossario)** nella barra superiore per cercare tra oltre 40 termini suddivisi per categoria (*SSN & Documenti*, *Esami & Lab*, *Clinica & Segni*, *Farmaci & Terapie*, *Emergenza*).

---

## 7. Modalità Emergenza Anonimizzata (112 / 118)

Progettata per i soccorritori in situazioni di urgenza, ad alto contrasto e accessibile con **1 tocco dalla Lock Screen** (senza sbloccare il PIN, se consentita nelle impostazioni) o dall'icona croce rossa nell'intestazione:
- **Dati visibili ai soccorritori**: Etichetta profilo e **Anno di nascita**, **Gruppo Sanguigno / Rh**, **Allergie critiche** (es. rischio anafilassi), **Patologie salvavita**, **Terapie critiche**, **Dispositivi impiantati con Alert Risonanza Magnetica (RMN)** e **Contatti ICE chiamabili** con etichetta anonima (es. *Coniuge (ICE 1)*).
- **Dati rigorosamente nascosti (Art. 5.1.c GDPR)**: Nome completo, Codice Fiscale, numero Tessera Sanitaria, indirizzo e referti clinici.
- **Azioni rapide**: switch istantaneo **IT → EN** (utile all'estero) e pulsante grande in fondo **CHIAMA 112**.

---

## 8. Agenda Sanitaria & Calendario `.ics`

Nella scheda **Agenda** puoi gestire tutti gli appuntamenti sanitari del nucleo familiare:
- **Tipologie supportate**:
  - **Prenotazione CUP / SSN**: con codice CUP, numero ricetta elettronica **NRE**, struttura, reparto e importo ticket / esenzione.
  - **Visita Specialistica Privata**: specialista, indirizzo studio, segreteria e costo stimato.
  - **Esame / Vaccino / Prelievo**.
- **Ricorrenze & Preparazione**: imposta ripetizioni periodiche (es. ogni 3, 6 o 12 mesi), aggiungi una checklist di preparazione (es. *digiuno*, *portare impegnativa NRE*) e configura notifiche promemoria locali.
- **Esportazione & Importazione `.ics`**: esporta singoli eventi o l'intero calendario verso app calendario esterne, oppure importa file `.ics` esistenti direttamente in Agenda.

---

## 9. Assistente IA Locale 100% Offline

La scheda **Assistente** opera esclusivamente sui dati salvati sul dispositivo per il profilo attivo, senza alcuna connessione di rete né server esterni:
1. **Filtro Sezioni (icona Imbuto)**: scegli quali aree della cartella rendere visibili al motore locale per la sessione corrente.
2. **Consultazione & Riepiloghi**: utilizza i prompt rapidi o scrivi domande naturali (es. *"Prepara il riepilogo clinico per la prossima visita"*, *"Verifica allergie e terapie attive"*).
3. **Inserimento Dati Assistito (Art. 14 AI Act)**: puoi chiedere di aggiungere dati con linguaggio naturale, ad esempio:
   - `"Aggiungi allergia Penicillina grave"`
   - `"Aggiungi pressione 125/80"`
   - `"Aggiungi farmaco Eutirox"`
   L'assistente prepara una **bozza strutturata**: nulla viene scritto nella cartella finché non tocchi **Conferma e Salva** (oppure **Modifica** per rifinire i campi nel modulo guidato).
4. **Informativa AI Act (icona `(i)`)**: la barra superiore compatta mostra il modello locale attivo e consente di aprire in ogni momento i dettagli di conformità al Reg. (UE) 2024/1689.

---

## 10. Configurazione, Accessibilità, Backup & Import/Export

La scheda **Config** raccoglie tutti gli strumenti di personalizzazione, gestione modelli IA e portabilità GDPR:

### A. Accessibilità & Leggibilità (WCAG)
- **Dimensione testo**: scelta immediata tra `Standard (100%)`, `Grande (115%)`, `Molto grande (130%)` ed `Extra (145%)`.
- **Contrasto Elevato (WCAG AAA)**: massimizza il contrasto tra testi, sfondi e bordi delle schede cliniche sia in modalità chiara che scura.
- **Pulsanti Amplificati (`≥ 58 dp`)**: ingrandisce l'area tattile dei controlli principali.
- **Riduci Animazioni**: disabilita le transizioni animate tra schede e passaggi.
- **Tema Aspetto**: `Sistema`, `Chiaro`, `Scuro`.

### B. Modelli LLM Offline & Verifica Requisiti
- Il **Motore Clinico Offline Integrato (0 MB)** è sempre pronto all'uso senza download.
- Prima di scaricare un modello LLM quantizzato dal catalogo (`Llama 3.2 1B`, `Qwen 2.5 1.5B`, `Gemma 2 2B`), CryptoCare verifica automaticamente **RAM totale/libera, spazio disponibile, CPU 64-bit, versione Android e tipo di rete** (bloccando il download se i requisiti minimi non sono soddisfatti o avvisando su rete a consumo).
- Puoi anche importare manualmente un file modello già presente sul telefono (`.gguf`, `.task`, `.bin`).

### C. Esportazione & Importazione Dati Clinici e Backup `.enc`
- **Formati clinici supportati (Export & Import)**:
  - **JSON Strutturato CryptoCare**
  - **HL7 FHIR R4 Bundle**
  - **HL7 v2.x**
  - **Calendario iCalendar (`.ics`)**
- Durante l'importazione di un file clinico puoi scegliere se **unire i dati con deduplicazione** nel profilo attivo oppure **aggiungere nuovi profili** familiari.
- **Backup Cifrato Portatile (`.enc`)**:
  - In esportazione scegli una password di backup; l'app applica anche la protezione asimmetrica legata alla tua **Recovery Key**.
  - In importazione puoi decifrare il file `.enc` inserendo **la password del backup** oppure **la Recovery Key** del vault di origine.

---

## 11. Svuotamento Completo dei Dati (Art. 17 GDPR)

In fondo alla sezione **Config**:
- **Elimina profilo selezionato**: rimuove soltanto il familiare attualmente attivo (non disponibile se è l'unico profilo rimasto).
- **Svuota i dati dell'applicazione**: previa doppia conferma, cancella definitivamente dal dispositivo il vault cifrato, i modelli LLM scaricati, la scheda emergenza, i log dei consensi e le preferenze locali, riportando CryptoCare allo stato iniziale.
