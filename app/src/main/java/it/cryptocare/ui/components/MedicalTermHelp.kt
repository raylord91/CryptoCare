package it.cryptocare.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.cryptocare.R

enum class GlossaryCategory(
    val labelIt: String,
    @StringRes val labelRes: Int
) {
    ALL("Tutti", R.string.glossary_cat_all),
    SSN_DOCS("SSN & Documenti", R.string.glossary_cat_ssn_docs),
    LAB_EXAMS("Esami & Lab", R.string.glossary_cat_lab_exams),
    CLINICAL_SIGNS("Clinica & Segni", R.string.glossary_cat_clinical_signs),
    MEDICATIONS("Farmaci & Terapie", R.string.glossary_cat_medications),
    EMERGENCY("Emergenza", R.string.glossary_cat_emergency)
}

data class MedicalTermExplanation(
    val key: String,
    val title: String,
    val category: GlossaryCategory,
    val plainSummary: String,
    val whereToFindOrWhy: String,
    val example: String,
    @StringRes val titleRes: Int,
    @StringRes val plainSummaryRes: Int,
    @StringRes val whereToFindOrWhyRes: Int,
    @StringRes val exampleRes: Int
)

object MedicalGlossary {
    val terms: List<MedicalTermExplanation> = listOf(
        // --- SSN & DOCUMENTI ---
        MedicalTermExplanation(
            key = "MMG_PLS",
            title = "MMG / PLS (Medico o Pediatra di Base)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "MMG indica il Medico di Medicina Generale (il medico di famiglia per adulti). PLS indica il Pediatra di Libera Scelta (per bambini e ragazzi fino a 14-16 anni).",
            whereToFindOrWhy = "Averlo a portata di mano con orari e telefono semplifica la richiesta di ricette, visite e certificati.",
            example = "Dott.ssa Elena Conti (MMG) — Lun-Ven 09:00-12:30",
            titleRes = R.string.gloss_mmg_pls_title,
            plainSummaryRes = R.string.gloss_mmg_pls_summary,
            whereToFindOrWhyRes = R.string.gloss_mmg_pls_why,
            exampleRes = R.string.gloss_mmg_pls_example
        ),
        MedicalTermExplanation(
            key = "TEAM",
            title = "Tessera Sanitaria (TEAM)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "TEAM sta per Tessera Europea di Assicurazione Malattia: è la tessera azzurra con microchip rilasciata dall'Agenzia delle Entrate.",
            whereToFindOrWhy = "Il numero identificativo a 20 cifre (inizia con 80380) e la data di scadenza si trovano sul retro della tessera.",
            example = "80380000000000000000 (20 cifre, scad. YYYY-MM-DD)",
            titleRes = R.string.gloss_team_title,
            plainSummaryRes = R.string.gloss_team_summary,
            whereToFindOrWhyRes = R.string.gloss_team_why,
            exampleRes = R.string.gloss_team_example
        ),
        MedicalTermExplanation(
            key = "ESENZIONE",
            title = "Codice Esenzione Ticket",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "È un codice alfanumerico assegnato dall'ASL che dà diritto a non pagare (o pagare in misura ridotta) il ticket su visite, esami e farmaci.",
            whereToFindOrWhy = "Può dipendere da età/reddito (E01-E04), patologie croniche (013 diabete, 026 ipertensione, 048 oncologia) o invalidità (C01).",
            example = "Cod. 026 (Ipertensione) oppure E01 (>65 anni)",
            titleRes = R.string.gloss_esenzione_title,
            plainSummaryRes = R.string.gloss_esenzione_summary,
            whereToFindOrWhyRes = R.string.gloss_esenzione_why,
            exampleRes = R.string.gloss_esenzione_example
        ),
        MedicalTermExplanation(
            key = "CUP",
            title = "Codice Prenotazione CUP",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "Il CUP (Centro Unico di Prenotazione) è il sistema pubblico regionale per prenotare visite ed esami con il Servizio Sanitario Nazionale (SSN).",
            whereToFindOrWhy = "Il codice prenotazione identifica il tuo appuntamento sul promemoria rilasciato in farmacia, sportello ASL o portale regionale.",
            example = "DEMO-CUP-000001",
            titleRes = R.string.gloss_cup_title,
            plainSummaryRes = R.string.gloss_cup_summary,
            whereToFindOrWhyRes = R.string.gloss_cup_why,
            exampleRes = R.string.gloss_cup_example
        ),
        MedicalTermExplanation(
            key = "NRE",
            title = "NRE (Numero Ricetta Elettronica / Impegnativa)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "È il codice a 15 caratteri della ricetta dematerializzata emessa dal medico al posto della vecchia ricetta rossa cartacea.",
            whereToFindOrWhy = "Lo trovi in alto a destra sul promemoria cartaceo o nell'SMS/PDF del medico, sotto i codici a barre.",
            example = "0000A0000000000 (15 caratteri)",
            titleRes = R.string.gloss_nre_title,
            plainSummaryRes = R.string.gloss_nre_summary,
            whereToFindOrWhyRes = R.string.gloss_nre_why,
            exampleRes = R.string.gloss_nre_example
        ),
        MedicalTermExplanation(
            key = "IMPEGNATIVA_PRIORITA",
            title = "Classi di Priorità Ricetta (U, B, D, P)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "Indicano quanto rapidamente va eseguita la visita: U (Urgente, entro 72 ore), B (Breve, entro 10 giorni), D (Differibile, entro 30-60 giorni), P (Programmata, entro 120 giorni).",
            whereToFindOrWhy = "La lettera è barrata dal medico sulla ricetta elettronica e determina i tempi massimi di attesa al CUP.",
            example = "Classe B = visita garantita entro 10 giorni",
            titleRes = R.string.gloss_impegnativa_title,
            plainSummaryRes = R.string.gloss_impegnativa_summary,
            whereToFindOrWhyRes = R.string.gloss_impegnativa_why,
            exampleRes = R.string.gloss_impegnativa_example
        ),
        MedicalTermExplanation(
            key = "FSE",
            title = "FSE 2.0 (Fascicolo Sanitario Elettronico)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "È l'archivio digitale pubblico gestito dalla tua Regione che raccoglie referti, ricette, vaccinazioni e lettere di dimissione del SSN.",
            whereToFindOrWhy = "Vi si accede online con SPID o CIE; CryptoCare non lo sostituisce ma ti offre un archivio offline sempre disponibile.",
            example = "Accesso tramite portale Salute della propria Regione con SPID/CIE",
            titleRes = R.string.gloss_fse_title,
            plainSummaryRes = R.string.gloss_fse_summary,
            whereToFindOrWhyRes = R.string.gloss_fse_why,
            exampleRes = R.string.gloss_fse_example
        ),
        MedicalTermExplanation(
            key = "DIMISSIONE",
            title = "Lettera di Dimissione Ospedaliera",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "Documento rilasciato al termine di un ricovero o accesso in Pronto Soccorso con diagnosi, esami eseguiti, terapia domiciliare e controlli (follow-up).",
            whereToFindOrWhy = "Va sempre consegnata al proprio medico di base e portata alle visite specialistiche successive.",
            example = "Terapia alla dimissione + controllo cardiologico a 30 giorni",
            titleRes = R.string.gloss_dimissione_title,
            plainSummaryRes = R.string.gloss_dimissione_summary,
            whereToFindOrWhyRes = R.string.gloss_dimissione_why,
            exampleRes = R.string.gloss_dimissione_example
        ),
        MedicalTermExplanation(
            key = "DAT",
            title = "DAT (Disposizioni Anticipate di Trattamento)",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "Chiamate anche 'testamento biologico', sono le indicazioni che una persona maggiorenne esprime in anticipo sui trattamenti sanitari che accetta o rifiuta.",
            whereToFindOrWhy = "Possono essere depositate presso il proprio Comune di residenza o un notaio e annotate qui come promemoria.",
            example = "DAT depositate presso Comune di residenza",
            titleRes = R.string.gloss_dat_title,
            plainSummaryRes = R.string.gloss_dat_summary,
            whereToFindOrWhyRes = R.string.gloss_dat_why,
            exampleRes = R.string.gloss_dat_example
        ),
        MedicalTermExplanation(
            key = "HL7_FHIR",
            title = "Export HL7 FHIR R4 & HL7 v2",
            category = GlossaryCategory.SSN_DOCS,
            plainSummary = "Sono formati sanitari internazionali standard usati da ospedali, laboratori e Fascicoli Sanitari Elettronici per scambiare referti e dati clinici.",
            whereToFindOrWhy = "Ti garantiscono la portabilità dei dati (Art. 20 GDPR) in un formato leggibile da qualsiasi software medico compatibile.",
            example = "Bundle FHIR R4 (Patient, AllergyIntolerance, Appointment)",
            titleRes = R.string.gloss_hl7_title,
            plainSummaryRes = R.string.gloss_hl7_summary,
            whereToFindOrWhyRes = R.string.gloss_hl7_why,
            exampleRes = R.string.gloss_hl7_example
        ),

        // --- ESAMI & LABORATORIO / DIAGNOSTICA ---
        MedicalTermExplanation(
            key = "EMOCROMO",
            title = "Emocromo Completo (GR, GB, Hb, PLT)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Analisi base del sangue che misura globuli rossi (RBC/GR), emoglobina (Hb, trasporto ossigeno), globuli bianchi (WBC/GB, difese immunitarie) e piastrine (PLT, coagulazione).",
            whereToFindOrWhy = "È l'esame di controllo più frequente per individuare anemia, infezioni o alterazioni delle piastrine.",
            example = "Hb 14.2 g/dL • WBC 6.500/mm³ • PLT 240.000/mm³",
            titleRes = R.string.gloss_emocromo_title,
            plainSummaryRes = R.string.gloss_emocromo_summary,
            whereToFindOrWhyRes = R.string.gloss_emocromo_why,
            exampleRes = R.string.gloss_emocromo_example
        ),
        MedicalTermExplanation(
            key = "HBA1C",
            title = "Emoglobina Glicata (HbA1c)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Esprime la media della glicemia degli ultimi 2-3 mesi in percentuale (%) o mmol/mol, a differenza della glicemia istantanea del mattino.",
            whereToFindOrWhy = "È l'indice principale usato da medici e diabetologi per valutare l'andamento del diabete nel medio periodo.",
            example = "HbA1c 5.6% (38 mmol/mol)",
            titleRes = R.string.gloss_hba1c_title,
            plainSummaryRes = R.string.gloss_hba1c_summary,
            whereToFindOrWhyRes = R.string.gloss_hba1c_why,
            exampleRes = R.string.gloss_hba1c_example
        ),
        MedicalTermExplanation(
            key = "COLESTEROLO",
            title = "Profilo Lipidico (LDL, HDL, Trigliceridi)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "LDL è il colesterolo 'cattivo' che può accumularsi nelle arterie; HDL è quello 'buono' che aiuta a ripulirle; i trigliceridi sono grassi legati anche a zuccheri e dieta.",
            whereToFindOrWhy = "Serve al medico per calcolare e prevenire il rischio cardiovascolare.",
            example = "Colesterolo totale 185 • LDL 98 • HDL 58 mg/dL",
            titleRes = R.string.gloss_colesterolo_title,
            plainSummaryRes = R.string.gloss_colesterolo_summary,
            whereToFindOrWhyRes = R.string.gloss_colesterolo_why,
            exampleRes = R.string.gloss_colesterolo_example
        ),
        MedicalTermExplanation(
            key = "CREATININA_EGFR",
            title = "Creatinina & eGFR (Funzionalità Renale)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "La creatinina è una sostanza di scarto filtrata dai reni. L'eGFR (velocità di filtrazione glomerulare) stima quanto lavorano bene i reni.",
            whereToFindOrWhy = "Richiesto spesso prima di esami TAC/RMN con mezzo di contrasto e per adattare il dosaggio di molti farmaci.",
            example = "Creatinina 0.9 mg/dL • eGFR > 90 mL/min",
            titleRes = R.string.gloss_creatinina_title,
            plainSummaryRes = R.string.gloss_creatinina_summary,
            whereToFindOrWhyRes = R.string.gloss_creatinina_why,
            exampleRes = R.string.gloss_creatinina_example
        ),
        MedicalTermExplanation(
            key = "TRANSAMINASI",
            title = "Transaminasi (AST/GOT, ALT/GPT) & Gamma-GT",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Sono enzimi presenti soprattutto nel fegato. Un loro rialzo nel sangue può segnalare affaticamento epatico, steatosi, farmaci o infiammazione.",
            whereToFindOrWhy = "Utili nei controlli periodici di salute o durante terapie farmacologiche prolungate.",
            example = "AST 22 U/L • ALT 24 U/L",
            titleRes = R.string.gloss_transaminasi_title,
            plainSummaryRes = R.string.gloss_transaminasi_summary,
            whereToFindOrWhyRes = R.string.gloss_transaminasi_why,
            exampleRes = R.string.gloss_transaminasi_example
        ),
        MedicalTermExplanation(
            key = "TSH",
            title = "TSH, FT3 e FT4 (Esami Tiroide)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Il TSH è l'ormone dell'ipofisi che regola la tiroide; FT3 e FT4 sono gli ormoni tiroidei liberi nel sangue.",
            whereToFindOrWhy = "Un TSH troppo alto suggerisce ipotiroidismo (tiroide lenta), mentre troppo basso suggerisce ipertiroidismo.",
            example = "TSH 2.1 mUI/L (nella norma)",
            titleRes = R.string.gloss_tsh_title,
            plainSummaryRes = R.string.gloss_tsh_summary,
            whereToFindOrWhyRes = R.string.gloss_tsh_why,
            exampleRes = R.string.gloss_tsh_example
        ),
        MedicalTermExplanation(
            key = "PCR_VES",
            title = "PCR (Proteina C Reattiva) & VES",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Sono indicatori generali di infiammazione o infezione nell'organismo. La PCR sale e scende più rapidamente della VES.",
            whereToFindOrWhy = "Aiutano il medico a capire se è in corso un processo infiammatorio acuto o cronico, senza indicarne da soli la causa esatta.",
            example = "PCR < 0.5 mg/dL",
            titleRes = R.string.gloss_pcr_title,
            plainSummaryRes = R.string.gloss_pcr_summary,
            whereToFindOrWhyRes = R.string.gloss_pcr_why,
            exampleRes = R.string.gloss_pcr_example
        ),
        MedicalTermExplanation(
            key = "INR_PT",
            title = "PT / INR & aPTT (Coagulazione)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Misurano quanto tempo impiega il sangue a coagulare. L'INR è fondamentale per chi assume anticoagulanti come il Warfarin (Coumadin).",
            whereToFindOrWhy = "Serve prima di interventi chirurgici/dentistici o per calibrare la dose della terapia anticoagulante.",
            example = "INR 1.0 (normale senza terapia) oppure 2.0-3.0 (in TAO)",
            titleRes = R.string.gloss_inr_title,
            plainSummaryRes = R.string.gloss_inr_summary,
            whereToFindOrWhyRes = R.string.gloss_inr_why,
            exampleRes = R.string.gloss_inr_example
        ),
        MedicalTermExplanation(
            key = "FERRITINA_SIDEREMIA",
            title = "Sideremia & Ferritina (Scorte di Ferro)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "La sideremia misura il ferro circolante in quel momento; la ferritina misura le riserve di ferro immagazzinate nel corpo.",
            whereToFindOrWhy = "Una ferritina bassa è il primo segnale di carenza di ferro, anche prima che cali l'emoglobina.",
            example = "Ferritina 65 ng/mL",
            titleRes = R.string.gloss_ferritina_title,
            plainSummaryRes = R.string.gloss_ferritina_summary,
            whereToFindOrWhyRes = R.string.gloss_ferritina_why,
            exampleRes = R.string.gloss_ferritina_example
        ),
        MedicalTermExplanation(
            key = "ECG",
            title = "ECG (Elettrocardiogramma) & Holter",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "L'ECG registra l'attività elettrica del cuore in pochi secondi. L'Holter cardiaco o pressorio la registra continuamente per 24-48 ore.",
            whereToFindOrWhy = "Permette di rilevare aritmie, ischemie o sbalzi di pressione durante la vita quotidiana.",
            example = "Ritmo sinusale regolare a 68 bpm",
            titleRes = R.string.gloss_ecg_title,
            plainSummaryRes = R.string.gloss_ecg_summary,
            whereToFindOrWhyRes = R.string.gloss_ecg_why,
            exampleRes = R.string.gloss_ecg_example
        ),
        MedicalTermExplanation(
            key = "ECOCARDIO",
            title = "Ecocardiogramma & Ecocolordoppler",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Esame ad ultrasuoni (innocuo e senza radiazioni) che mostra in tempo reale le valvole cardiache, la forza di contrazione (FE%) o il flusso nei vasi.",
            whereToFindOrWhy = "Controlla la salute meccanica del cuore, delle carotidi o delle vene delle gambe.",
            example = "Frazione di eiezione (FE) 60% • Valvole continenti",
            titleRes = R.string.gloss_ecocardio_title,
            plainSummaryRes = R.string.gloss_ecocardio_summary,
            whereToFindOrWhyRes = R.string.gloss_ecocardio_why,
            exampleRes = R.string.gloss_ecocardio_example
        ),
        MedicalTermExplanation(
            key = "TAC_TC",
            title = "TC / TAC & Mezzo di Contrasto (MdC)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "La Tomografia Computerizzata (TAC) usa raggi X per immagini dettagliate a sezioni. A volte richiede un liquido per via endovenosa (Mezzo di Contrasto iodato).",
            whereToFindOrWhy = "Prima di una TAC con contrasto si controllano creatinina/eGFR ed eventuali allergie allo iodio o terapie come la Metformina.",
            example = "TC torace con MdC (richiede digiuno e creatinina recente)",
            titleRes = R.string.gloss_tac_title,
            plainSummaryRes = R.string.gloss_tac_summary,
            whereToFindOrWhyRes = R.string.gloss_tac_why,
            exampleRes = R.string.gloss_tac_example
        ),
        MedicalTermExplanation(
            key = "RMN",
            title = "RMN (Risonanza Magnetica Nucleare)",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Esame ad altissima definizione basato su potenti campi magnetici e onde radio (senza raggi X).",
            whereToFindOrWhy = "È vietata o richiede procedure speciali in presenza di pacemaker non compatibili, schegge metalliche o impianti elettronici.",
            example = "RMN ginocchio destro senza mezzo di contrasto",
            titleRes = R.string.gloss_rmn_title,
            plainSummaryRes = R.string.gloss_rmn_summary,
            whereToFindOrWhyRes = R.string.gloss_rmn_why,
            exampleRes = R.string.gloss_rmn_example
        ),
        MedicalTermExplanation(
            key = "SPIROMETRIA",
            title = "Spirometria & Test Broncodinamiche",
            category = GlossaryCategory.LAB_EXAMS,
            plainSummary = "Esame del respiro che misura quanta aria entra ed esce dai polmoni e con quale velocità (es. FEV1, FVC).",
            whereToFindOrWhy = "Serve per diagnosticare e monitorare asma bronchiale o BPCO.",
            example = "Spirometria semplice senza segni di ostruzione",
            titleRes = R.string.gloss_spirometria_title,
            plainSummaryRes = R.string.gloss_spirometria_summary,
            whereToFindOrWhyRes = R.string.gloss_spirometria_why,
            exampleRes = R.string.gloss_spirometria_example
        ),

        // --- CLINICA & SEGNI ---
        MedicalTermExplanation(
            key = "PA",
            title = "Pressione Arteriosa (Sistolica / Diastolica) & FC",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "La Sistolica ('massima') misura la pressione quando il cuore si contrae; la Diastolica ('minima') quando il cuore si rilassa. FC è la Frequenza Cardiaca (battiti/min).",
            whereToFindOrWhy = "Valori tipici a riposo nell'adulto sono intorno a 120/80 mmHg e 60-100 bpm.",
            example = "124/79 mmHg • FC 68 bpm",
            titleRes = R.string.gloss_pa_title,
            plainSummaryRes = R.string.gloss_pa_summary,
            whereToFindOrWhyRes = R.string.gloss_pa_why,
            exampleRes = R.string.gloss_pa_example
        ),
        MedicalTermExplanation(
            key = "GLICEMIA",
            title = "Glicemia (mg/dL)",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "Misura la quantità di zucchero (glucosio) presente nel sangue in milligrammi per decilitro.",
            whereToFindOrWhy = "A digiuno i valori normali sono in genere tra 70 e 99 mg/dL. Valori sotto 70 indicano ipoglicemia.",
            example = "91 mg/dL a digiuno",
            titleRes = R.string.gloss_glicemia_title,
            plainSummaryRes = R.string.gloss_glicemia_summary,
            whereToFindOrWhyRes = R.string.gloss_glicemia_why,
            exampleRes = R.string.gloss_glicemia_example
        ),
        MedicalTermExplanation(
            key = "SPO2",
            title = "Saturazione O2 (SpO2) & BMI",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "La SpO2 indica la percentuale di ossigeno nel sangue (normale: 95%-100%). Il BMI è l'Indice di Massa Corporea (peso in kg diviso altezza in metri al quadrato).",
            whereToFindOrWhy = "Un calo di SpO2 sotto il 94% a riposo richiede una valutazione medica.",
            example = "SpO2 98% • BMI 23.9",
            titleRes = R.string.gloss_spo2_title,
            plainSummaryRes = R.string.gloss_spo2_summary,
            whereToFindOrWhyRes = R.string.gloss_spo2_why,
            exampleRes = R.string.gloss_spo2_example
        ),
        MedicalTermExplanation(
            key = "GRUPPO_RH",
            title = "Gruppo Sanguigno e Fattore Rh",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "Indica la compatibilità del sangue (A, B, AB, 0) e la presenza del fattore Rh (positivo + o negativo -).",
            whereToFindOrWhy = "Dato essenziale prima di trasfusioni, interventi chirurgici o in gravidanza.",
            example = "A+, 0-, AB+",
            titleRes = R.string.gloss_gruppo_rh_title,
            plainSummaryRes = R.string.gloss_gruppo_rh_summary,
            whereToFindOrWhyRes = R.string.gloss_gruppo_rh_why,
            exampleRes = R.string.gloss_gruppo_rh_example
        ),
        MedicalTermExplanation(
            key = "IPERTENSIONE",
            title = "Ipertensione & Ipotensione",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "Ipertensione significa pressione arteriosa stabilmente alta (es. >= 140/90 mmHg a riposo). Ipotensione indica pressione bassa che può dare capogiri.",
            whereToFindOrWhy = "Tenere un diario dei valori aiuta il medico a verificare l'efficacia della terapia.",
            example = "Esenzione 026 per ipertensione arteriosa essenziale",
            titleRes = R.string.gloss_ipertensione_title,
            plainSummaryRes = R.string.gloss_ipertensione_summary,
            whereToFindOrWhyRes = R.string.gloss_ipertensione_why,
            exampleRes = R.string.gloss_ipertensione_example
        ),
        MedicalTermExplanation(
            key = "TACHICARDIA_BRADICARDIA",
            title = "Tachicardia, Bradicardia & Aritmia",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "Tachicardia = battito veloce (>100 bpm a riposo); Bradicardia = battito lento (<60 bpm); Aritmia = battito irregolare (es. Fibrillazione Atriale).",
            whereToFindOrWhy = "Annotare quando compaiono palpitazioni aiuta a correlarle con ECG o visite cardiologiche.",
            example = "Episodio di tachicardia a riposo (FC 118 bpm)",
            titleRes = R.string.gloss_tachicardia_title,
            plainSummaryRes = R.string.gloss_tachicardia_summary,
            whereToFindOrWhyRes = R.string.gloss_tachicardia_why,
            exampleRes = R.string.gloss_tachicardia_example
        ),
        MedicalTermExplanation(
            key = "EDEMA",
            title = "Edema & Dispnea",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "Edema è un gonfiore dovuto ad accumulo di liquidi (spesso a caviglie o palpebre). Dispnea indica sensazione di fiato corto o difficoltà a respirare.",
            whereToFindOrWhy = "Sono sintomi importanti da segnalare subito se compaiono all'improvviso o peggiorano rapidamente.",
            example = "Lieve edema serale alle caviglie",
            titleRes = R.string.gloss_edema_title,
            plainSummaryRes = R.string.gloss_edema_summary,
            whereToFindOrWhyRes = R.string.gloss_edema_why,
            exampleRes = R.string.gloss_edema_example
        ),
        MedicalTermExplanation(
            key = "ANAMNESI",
            title = "Anamnesi (Patologica, Remota e Familiare)",
            category = GlossaryCategory.CLINICAL_SIGNS,
            plainSummary = "È la storia clinica completa della persona: malattie attuali, interventi passati (remota) e patologie presenti nei genitori o fratelli (familiare).",
            whereToFindOrWhy = "È la prima serie di domande che ogni medico fa durante una nuova visita specialistica.",
            example = "Appendicectomia 2012 • Familiarità per diabete",
            titleRes = R.string.gloss_anamnesi_title,
            plainSummaryRes = R.string.gloss_anamnesi_summary,
            whereToFindOrWhyRes = R.string.gloss_anamnesi_why,
            exampleRes = R.string.gloss_anamnesi_example
        ),

        // --- FARMACI & TERAPIE ---
        MedicalTermExplanation(
            key = "PRINCIPIO_ATTIVO",
            title = "Principio Attivo & Farmaco Equivalente",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "Il principio attivo è la molecola chimica che produce l'effetto terapeutico (es. Ramipril), uguale sia nel farmaco di marca sia nel generico/equivalente.",
            whereToFindOrWhy = "Conoscerlo evita doppie assunzioni accidentali dello stesso farmaco con nomi commerciali diversi.",
            example = "Triatec e Ramipril generico hanno lo stesso principio attivo",
            titleRes = R.string.gloss_principio_title,
            plainSummaryRes = R.string.gloss_principio_summary,
            whereToFindOrWhyRes = R.string.gloss_principio_why,
            exampleRes = R.string.gloss_principio_example
        ),
        MedicalTermExplanation(
            key = "POSOLOGIA_PRN",
            title = "Posologia, Titolazione & PRN ('Al bisogno')",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "La posologia indica dose, frequenza e momento della giornata. PRN ('pro re nata') significa assumere il farmaco solo al bisogno entro la dose massima giornaliera.",
            whereToFindOrWhy = "Seguirla con precisione garantisce efficacia e riduce il rischio di sovradosaggio.",
            example = "1 cp da 5 mg alle 08:00 • Paracetamolo 1000 mg PRN max 3/die",
            titleRes = R.string.gloss_posologia_title,
            plainSummaryRes = R.string.gloss_posologia_summary,
            whereToFindOrWhyRes = R.string.gloss_posologia_why,
            exampleRes = R.string.gloss_posologia_example
        ),
        MedicalTermExplanation(
            key = "ANTICOAGULANTE",
            title = "Anticoagulanti (TAO / NAO) & Antiaggreganti",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "Fluidificano il sangue per prevenire trombi e ictus. TAO (es. Warfarin) richiede controlli INR; NAO/DOAC (es. Apixaban, Rivaroxaban) hanno dose fissa.",
            whereToFindOrWhy = "Sono farmaci critici salvavita: vanno sempre segnalati prima di estrazioni dentarie, esami invasivi o traumi.",
            example = "Eliquis 5 mg (Apixaban) [SALVAVITA / CRITICO]",
            titleRes = R.string.gloss_anticoagulante_title,
            plainSummaryRes = R.string.gloss_anticoagulante_summary,
            whereToFindOrWhyRes = R.string.gloss_anticoagulante_why,
            exampleRes = R.string.gloss_anticoagulante_example
        ),
        MedicalTermExplanation(
            key = "FANS",
            title = "FANS (Antinfiammatori Non Steroidei)",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "Farmaci antidolorifici e antinfiammatori comuni come Ibuprofene, Ketoprofene, Diclofenac o Naprossene.",
            whereToFindOrWhy = "Un uso frequente può irritare lo stomaco o interagire con antipertensivi, anticoagulanti e funzione renale.",
            example = "Ibuprofene 400 mg dopo i pasti",
            titleRes = R.string.gloss_fans_title,
            plainSummaryRes = R.string.gloss_fans_summary,
            whereToFindOrWhyRes = R.string.gloss_fans_why,
            exampleRes = R.string.gloss_fans_example
        ),
        MedicalTermExplanation(
            key = "CORTICOSTEROIDI",
            title = "Corticosteroidi (Cortisonici)",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "Potenti farmaci antinfiammatori e immunosoppressori (es. Prednisone, Betametasone) usati per allergie gravi, asma o malattie autoimmuni.",
            whereToFindOrWhy = "Le terapie prolungate non vanno mai interrotte bruscamente senza indicazione medica (serve riduzione graduale).",
            example = "Prednisone 25 mg a scalare secondo schema medico",
            titleRes = R.string.gloss_corticosteroidi_title,
            plainSummaryRes = R.string.gloss_corticosteroidi_summary,
            whereToFindOrWhyRes = R.string.gloss_corticosteroidi_why,
            exampleRes = R.string.gloss_corticosteroidi_example
        ),
        MedicalTermExplanation(
            key = "EFFETTI_COLLATERALI",
            title = "Reazione Avversa vs Allergia a Farmaco",
            category = GlossaryCategory.MEDICATIONS,
            plainSummary = "Un effetto collaterale (es. nausea, sonnolenza) è un disturbo noto del farmaco; un'allergia coinvolge il sistema immunitario (orticaria, edema, shock).",
            whereToFindOrWhy = "Distinguere i due casi permette al medico di scegliere terapie sicure senza escludere inutilmente farmaci utili.",
            example = "Ibuprofene -> gastrite (effetto avverso) vs Penicillina -> edema (allergia)",
            titleRes = R.string.gloss_effetti_title,
            plainSummaryRes = R.string.gloss_effetti_summary,
            whereToFindOrWhyRes = R.string.gloss_effetti_why,
            exampleRes = R.string.gloss_effetti_example
        ),

        // --- EMERGENZA & DISPOSITIVI ---
        MedicalTermExplanation(
            key = "ANAFILASSI",
            title = "Allergia Critica / Anafilassi",
            category = GlossaryCategory.EMERGENCY,
            plainSummary = "L'anafilassi è una reazione allergica grave e rapida che può causare gonfiore alle vie respiratorie o calo brusco della pressione.",
            whereToFindOrWhy = "Segnare le allergie critiche permette ai soccorritori di evitare farmaci pericolosi o usare subito l'autoiniettore di adrenalina.",
            example = "Penicillina -> Edema glottide; Arachidi -> Adrenalina",
            titleRes = R.string.gloss_anafilassi_title,
            plainSummaryRes = R.string.gloss_anafilassi_summary,
            whereToFindOrWhyRes = R.string.gloss_anafilassi_why,
            exampleRes = R.string.gloss_anafilassi_example
        ),
        MedicalTermExplanation(
            key = "ALERT_RMN",
            title = "Dispositivi Impiantati & Alert RMN",
            category = GlossaryCategory.EMERGENCY,
            plainSummary = "Indica protesi, pacemaker, defibrillatori (ICD), stent o impianti cocleari che possono interagire con i campi magnetici della Risonanza Magnetica (RMN).",
            whereToFindOrWhy = "In Modalità Emergenza avvisa immediatamente i soccorritori di verificare la compatibilità RMN.",
            example = "Pacemaker bicamerale [ALERT RMN]",
            titleRes = R.string.gloss_alert_rmn_title,
            plainSummaryRes = R.string.gloss_alert_rmn_summary,
            whereToFindOrWhyRes = R.string.gloss_alert_rmn_why,
            exampleRes = R.string.gloss_alert_rmn_example
        ),
        MedicalTermExplanation(
            key = "ICE",
            title = "Contatti ICE (In Case of Emergency)",
            category = GlossaryCategory.EMERGENCY,
            plainSummary = "ICE è lo standard internazionale per indicare i numeri di telefono delle persone da contattare subito in caso di emergenza medica.",
            whereToFindOrWhy = "Nella Modalità Emergenza di CryptoCare compaiono in forma anonimizzata ('Contatto ICE 1') per tutelare la privacy.",
            example = "Contatto ICE 1: 000-DEMO-0002",
            titleRes = R.string.gloss_ice_title,
            plainSummaryRes = R.string.gloss_ice_summary,
            whereToFindOrWhyRes = R.string.gloss_ice_why,
            exampleRes = R.string.gloss_ice_example
        ),
        MedicalTermExplanation(
            key = "NUE_112",
            title = "NUE 112 & 118 (Emergenza Sanitaria)",
            category = GlossaryCategory.EMERGENCY,
            plainSummary = "Il 112 è il Numero Unico di Emergenza europeo attivo in quasi tutta Italia (smista verso 118 emergenza sanitaria, Vigili del Fuoco, Forze dell'Ordine). Per consigli medici non urgenti esiste il 116117 (Continuità Assistenziale / Guardia Medica).",
            whereToFindOrWhy = "CryptoCare è solo un archivio: in caso di malore acuto chiama sempre subito il 112 o il 118.",
            example = "112 Emergenze • 116117 Guardia Medica",
            titleRes = R.string.gloss_nue112_title,
            plainSummaryRes = R.string.gloss_nue112_summary,
            whereToFindOrWhyRes = R.string.gloss_nue112_why,
            exampleRes = R.string.gloss_nue112_example
        )
    )

    fun find(key: String): MedicalTermExplanation? = terms.firstOrNull { it.key == key }
}

@Composable
fun MedicalTermInfoButton(
    termKey: String,
    modifier: Modifier = Modifier
) {
    val term = remember(termKey) { MedicalGlossary.find(termKey) } ?: return
    var showPopup by remember { mutableStateOf(false) }
    val termTitle = stringResource(term.titleRes)

    IconButton(
        onClick = { showPopup = true },
        modifier = modifier
            .size(36.dp)
            .minimumInteractiveComponentSize()
            .testTag("help_term_$termKey")
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = stringResource(R.string.glossary_explain_term_cd, termTitle),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
    }

    if (showPopup) {
        MedicalTermPopupDialog(
            term = term,
            onDismiss = { showPopup = false }
        )
    }
}

@Composable
fun MedicalTermPopupDialog(
    term: MedicalTermExplanation,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(stringResource(term.titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(term.category.labelRes), style = MaterialTheme.typography.labelSmall) }
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.glossary_plain_words_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(stringResource(term.plainSummaryRes), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.glossary_where_why_label), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(term.whereToFindOrWhyRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.glossary_example_fmt, stringResource(term.exampleRes)),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("close_term_popup_button")) {
                Text(stringResource(R.string.common_understood))
            }
        }
    )
}

@Composable
fun MedicalGlossaryDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(GlossaryCategory.ALL) }
    var selectedTerm by remember { mutableStateOf<MedicalTermExplanation?>(null) }

    val filtered = remember(query, selectedCategory, context) {
        val q = query.trim().lowercase()
        MedicalGlossary.terms.filter { term ->
            val matchesCat = selectedCategory == GlossaryCategory.ALL || term.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                context.getString(term.titleRes).lowercase().contains(q) ||
                context.getString(term.plainSummaryRes).lowercase().contains(q) ||
                context.getString(term.whereToFindOrWhyRes).lowercase().contains(q) ||
                context.getString(term.exampleRes).lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.glossary_dialog_title, MedicalGlossary.terms.size), style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.glossary_close_cd))
                }
            }
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp)) {
                Text(
                    stringResource(R.string.glossary_dialog_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.glossary_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("glossary_search_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GlossaryCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(stringResource(cat.labelRes), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.key }) { item ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTerm = item }
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text(stringResource(item.plainSummaryRes), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )

    selectedTerm?.let { term ->
        MedicalTermPopupDialog(term = term, onDismiss = { selectedTerm = null })
    }
}
