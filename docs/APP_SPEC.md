# LeaseHawk (`leasehawk`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #11 of 150 (Wave 1 · Position #11/30)
- **Package ID:** `com.northfield.leasehawk`
- **Google Play Title (`<= 30` chars):** `LeaseHawk: Lease Clause Audit`
- **Cluster & Pillar:** `B1` — Contracts, Bills, Estimates, Policies & Fine-Print Multimodal AI Decoders (Pillar B — Multimodal AI Scanner, Vision, Audio & Document Studios)
- **Research Rubric Score:** **93/100**
- **Firebase Blaze Project:** `fleet-02-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `leasehawk-ypwv7`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `leasehawk`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#leasehawk`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Spot hidden lease traps and true monthly rent before you sign.
- **Competitor Gap Verified:** Play Store document and contract scanner apps suffer from 1-star complaints about deceptive $5-$15/week auto-renewing trial traps, intrusive video ads interrupting fine-print reading, mandatory cloud sign-in before scanning sensitive home leases, and generic AI summaries that miss state-specific deposit caps, auto-renewal traps, and hidden junk fees.
- **Primary ASO Keyword:** `lease agreement scanner`
- **Secondary ASO Keywords:** `rental contract red flag checker`, `tenant lease fee analyzer`, `apartment lease ai review`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Split-Pane Clause Inspector & Red-Flag Rail**
- **Design Archetype:** Editorial Ink (Warm Legal Folio with High-Contrast Risk Margin)
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#FAF7F2` · Dark Surface: `#111315`
  - Primary Accent: `#B45309` · Secondary Accent: `#1E40AF`
- **Typography Pairing:** Newsreader (Display Serif) + Plus Jakarta Sans (Body) + JetBrains Mono (Tabular Currency/Dates) (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Interactive Compose Canvas Lease Risk Margin Gauge & True-Cost Stack Bar where scrubbing each mandatory fee or penalty clause updates effective monthly rent with spring haptics
- **Native Android Superpower:** Jetpack Glance Home Screen Widget showing Lease Renewal Notice Countdown (days left to opt out before auto-renewal) + Android Share Sheet PDF/image receiver
- **Permissions Policy:** `android.permission.CAMERA`

## 3. Core Pure-Kotlin Domain Engine
Local Kotlin lease clause analyzer & financial obligation engine: parses on-device ML Kit OCR / PDF text into structured lease sections (rent, security deposit ratio vs. monthly rent, notice period days, early-termination penalty math, pet/amenity/trash-valet add-ons, automatic renewal windows); computes Effective Monthly Cost (base rent + amortized move-in & recurring mandatory fees) and Lease Risk Index (0-100) using deterministic regex + state-rule lookup tables completely offline in Room.

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline on-device ML Kit OCR & PDF lease scanning with zero login wall and zero ads
- Deterministic Effective Monthly Rent calculator revealing true cost with mandatory fees and deposit cap ratios
- Interactive Lease Risk Index breakdown with single-lease red-flag clause bookmarking and plain-English glossary
- Basic plain-text & CSV checklist export of move-in obligations and notice deadlines

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`leasehawk_pro_monthly`): `$4.99/mo`
  - Annual Subscription (`leasehawk_pro_yearly`): `$29.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`leasehawk_pro_lifetime`): `$49.99`
- **Pro Features:**
- Multimodal Gemini 2.5 Flash full-lease AI clause audit with structured JSON red-flag citations and custom landlord negotiation emails
- Encrypted multi-device backup & roommate/co-signer sync via Firebase Auth (Google Sign-In + Identity Platform Tenant) and named Cloud Firestore DB
- Branded PDF Lease Audit & Move-In Evidence Dossier export with highlighted clause snapshots
- Multi-property lease comparison matrix & 50-state statutory deposit/notice-period preset library
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Multimodal Firebase AI Logic (gemini-2.5-flash) multi-page lease PDF/photo reader returning structured JSON of predatory clauses, hidden junk fees, landlord-vs-tenant repair shifts, and ready-to-send polite landlord counter-offer redline language.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`leases`, `lease_clauses`, `counter_offers`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

## 5. Required Skills for This App's Dedicated Builder Chat
- `android-design-craft`
- `ui-ux-craft`
- `firebase-ai-logic-basics`
- `firebase-auth-basics`
- `firestore-rules-author`
- `android-qa-testing`
- `android-release-aso`
- `release-readiness-gate`

## 6. Mandatory Maestro KVM E2E Flows
- `.maestro/01-offline-lease-scan-and-effective-rent.yaml`
- `.maestro/02-clause-red-flag-filter-and-note.yaml`
- `.maestro/03-pro-ai-audit-and-pdf-export.yaml`
