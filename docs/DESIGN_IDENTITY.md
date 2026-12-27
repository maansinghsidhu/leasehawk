# LeaseHawk (`com.northfield.leasehawk`) — Design Identity

## 1. Visual Archetype: **Editorial Ink**
**Warm Legal Folio with High-Contrast Risk Margin.**
LeaseHawk rejects generic purple Material dashboards and intrusive scanner chrome. It evokes a crisp, trustworthy legal desk folio: warm archival paper in light mode, deep obsidian ink in dark mode, hairline dividers, bold editorial serif headings for lease titles and verdicts, and tabular monospace figures (`tnum`) for every dollar, percentage, and day count.

## 2. Verified WCAG AA+ Color System (`>= 4.5:1` Contrast)

### Light Theme (Warm Archival Folio)
| Token | Hex | Role | Contrast Check |
| --- | --- | --- | --- |
| `background` / `surface` | `#FAF7F2` | Warm Folio Paper | Base |
| `surfaceContainerLow` | `#F4EFE6` | Clause Card Folio | — |
| `surfaceContainer` | `#ECE5D8` | Inspector Rail & Canvas Track | — |
| `surfaceContainerHigh` | `#E3DAC9` | Active Pill / Folio Tab | — |
| `onSurface` | `#17191C` | Deep Editorial Ink | `> 15.0:1` on `#FAF7F2` |
| `onSurfaceVariant` | `#4B4E54` | Slate Annotation Ink | `7.8:1` on `#FAF7F2` |
| `primary` | `#B45309` | Burnished Amber Legal Seal | `4.64:1` on `#FAF7F2` |
| `onPrimary` | `#FFFFFF` | Crisp Seal Label | `4.95:1` on `#B45309` |
| `primaryContainer` | `#FDE6C4` | Highlighted Fee / Pro Seal | — |
| `onPrimaryContainer` | `#451A03` | Deep Umber Text | `> 11.0:1` on `#FDE6C4` |
| `secondary` | `#1E40AF` | Statutory Cobalt Reference | `8.1:1` on `#FAF7F2` |
| `onSecondary` | `#FFFFFF` | Cobalt Action Label | `8.7:1` on `#1E40AF` |
| `secondaryContainer` | `#DBEAFE` | State Rule Pill Surface | — |
| `onSecondaryContainer` | `#1E3A8A` | Deep Navy Text | `> 8.0:1` on `#DBEAFE` |
| `tertiary` | `#0F766E` | Fair-Clause Verified Teal | `5.1:1` on `#FAF7F2` |
| `error` | `#B91C1C` | Critical Red-Flag Crimson | `5.9:1` on `#FAF7F2` |

### Dark Theme (Obsidian Legal Folio)
| Token | Hex | Role | Contrast Check |
| --- | --- | --- | --- |
| `background` / `surface` | `#111315` | Obsidian Folio | Base |
| `surfaceContainerLow` | `#181B1F` | Clause Card Dark | — |
| `surfaceContainer` | `#1F2328` | Inspector Rail Dark | — |
| `surfaceContainerHigh` | `#282D34` | Active Pill Dark | — |
| `onSurface` | `#F4F1EA` | Warm Chalk Ink | `> 15.0:1` on `#111315` |
| `onSurfaceVariant` | `#B9B4AA` | Muted Parchment | `> 8.5:1` on `#111315` |
| `primary` | `#F59E0B` | Luminous Amber Seal | `8.9:1` on `#111315` |
| `onPrimary` | `#1C1304` | Dark Umber Seal Label | `9.2:1` on `#F59E0B` |
| `secondary` | `#60A5FA` | Luminous Statutory Blue | `7.3:1` on `#111315` |
| `onSecondary` | `#0A1D42` | Deep Midnight Label | `7.5:1` on `#60A5FA` |
| `tertiary` | `#2DD4BF` | Verified Fair-Clause Mint | `10.1:1` on `#111315` |
| `error` | `#F87171` | Luminous Risk Crimson | `6.8:1` on `#111315` |

- **Material You Dynamic Color:** Optional toggle in Pro & Sync / Settings, defaulting to `false` so LeaseHawk's Editorial Ink identity is unmistakable on launch.

## 3. Typography Pairing (`tnum` Mandatory)
- **Display & Folio Headings:** Editorial Serif (`FontFamily.Serif`, high-contrast headlines, lease titles, risk verdicts).
- **Body & Clause Text:** Clean Humanist Sans (`FontFamily.SansSerif`, 1.45 line-height for effortless fine-print reading up to `150%` `fontScale`).
- **Tabular Currency, Ratios & Dates:** Monospace (`FontFamily.Monospace`) with `fontFeatureSettings = "tnum"` on every rent figure, fee delta, deposit ratio, risk score, and countdown day.

## 4. Bespoke UX Navigation: **Split-Pane Clause Inspector & Red-Flag Rail**
- **Adaptive Layout:**
  - **Expanded (`widthDp >= 700`):** True two-pane desk workspace — Left Red-Flag Rail (`42%`) with Interactive Risk Canvas + Severity Filter Chips + Clause Index; Right Clause Inspector (`58%`) with verbatim excerpt, plain-English translation, state statutory check, margin notes, and Pro AI redline counter-offer.
  - **Compact (`widthDp < 700`):** Streamlined 3-destination bottom navigation (`Folio`, `Inspector`, `Pro & Sync`) with a persistent left color-coded **Risk Margin Gutter** on every clause row so users scan critical traps vertically in milliseconds.

## 5. Signature Compose `Canvas` & Tactile Haptics
- **`LeaseTrueCostCanvas`:** Custom Compose `Canvas` pairing a radial **Risk Margin Gauge (0–100)** with an interactive **True-Cost Stack Bar** (Base Rent + Recurring Mandatory Fees + Amortized Move-In Fees).
- Scrubbing or tapping fee segments triggers `HapticFeedbackType.TextHandleMove` spring feedback and updates **Effective Monthly Rent** (`tnum`) live.

## 6. Native Android Superpowers
1. **Jetpack Glance Home Screen Widget (`LeaseRenewalWidget`):** Displays the active property, **Lease Renewal Notice Countdown** (days remaining before auto-renewal opt-out deadline), Effective Monthly Rent, and Risk Index.
2. **Android Share Sheet Receiver (`ACTION_SEND` / `ACTION_VIEW`):** Accepts shared PDFs, lease photos, and text snippets directly from email/files into the offline analyzer.
3. **App Shortcuts (`shortcuts.xml`):** Quick jump to Scan Lease Photo, Paste Lease Text, and True-Cost Calculator.

## 7. Accessibility & Polish Commitments
- `enableEdgeToEdge()` with safe `WindowInsets` on all screens and modal sheets.
- Minimum `48.dp` touch targets on all interactive controls, filters, scrubbers, and icon buttons.
- Complete 4-state coverage (`Loading`, `Empty`, `Error`, `Populated/Edge`) with zero dead controls.
- `150%` `fontScale` tested with wrapping layouts (`FlowRow`, `weight(1f)` text columns, scrollable containers).
