# GST Calc – GST calculator for India (Android)

A simple, offline GST calculator for Android with a desk-style calculator and a bill maker.

## ⬇️ Download

**[Download GSTCalculator.apk](apk/GSTCalculator.apk?raw=true)** (about 1.4 MB, Android 7.0 and newer)

How to install:

1. Open the link above on your phone and download the APK.
2. Open the downloaded file. If Android asks, allow your browser or file manager to **install unknown apps**.
3. Tap **Install**.

Updates are signed with the same key, so a newer APK installs on top of the old one. Your history and settings are kept.

## Screenshots

<p>
<img src="docs/screenshots/01-gst.png" width="200" alt="GST tab">
<img src="docs/screenshots/02-calculator.png" width="200" alt="Calculator tab">
<img src="docs/screenshots/03-bill.png" width="200" alt="Bill tab">
<img src="docs/screenshots/05-history.png" width="200" alt="History tab">
<img src="docs/screenshots/06-settings-brand.png" width="200" alt="Settings with logo and signature">
<img src="docs/screenshots/07-gst-dark.png" width="200" alt="GST tab in dark mode">
<img src="docs/screenshots/08-calculator-dark.png" width="200" alt="Calculator tab in dark mode">
</p>

Bill PDF with a logo and signature:

<img src="docs/screenshots/09-bill-pdf.png" width="600" alt="Bill PDF with logo and signature">

## Features

**Four tabs: GST · Calculator · Bill · History**

- **GST**: add GST to an amount or remove it from one.
  - Rates: 0%, 0.25%, 3%, 5%, 18% and 40% (the slabs since 22 September 2025), plus a custom rate.
  - Shows CGST + SGST for sales within a state, or IGST for inter-state sales.
  - Copy or share the result, or send it to a bill.
- **Calculator**: works like a desk GST calculator.
  - `TAX+` and `TAX−` keys, with a one-tap rate bar.
  - Memory (`MC MR M+ M−`), grand total (`GT`), `%`, `±`, `00` and backspace.
  - The display shows the net amount and the CGST/SGST or IGST split.
- **Bill**: make a bill with several items.
  - Each item can have its own quantity, price, discount, HSN/SAC code and GST rate. Its price can include or exclude GST.
  - The bill shows a tax summary for each slab, the CGST/SGST or IGST split, round-off and the amount in words.
  - Save the bill to history, share it as an A4 PDF tax invoice, or save the PDF to your phone.
  - The PDF carries your logo, business details and signature above "Authorised signatory".
- **History**: every calculation and saved bill is kept on the phone.
  - Search it and filter by type.
  - Tap an entry to open it again. Long-press to delete it.
- **Settings**:
  - Theme: system, light or dark.
  - Defaults: GST rate, supply type, decimal places and round-off.
  - Key sound and vibration.
  - Your business name, GSTIN and address for bill PDFs.
  - Brand logo: pick an image from your phone. It is printed at the top of every bill PDF.
  - Signature: draw it with your finger, or choose a photo of your signature (the white paper is made transparent). Turn **Sign bills** off to leave it out.

Amounts use Indian digit grouping (₹1,23,456.00), and every calculation uses exact decimal maths. The app needs no internet permission and has no ads or tracking.

## Building

You need JDK 17 or newer and the Android SDK (platform 35).

```bash
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest      # maths tests and screen renders (app/build/screens)
```

The release build is minified with R8 and signed with the key in [`keystore/`](keystore). Keep using that key for every update, so new versions install over old ones. If you change the key, everyone has to uninstall and reinstall.

After building, copy the APK to `apk/GSTCalculator.apk`. For each update, raise `versionCode` and `versionName` in `app/build.gradle.kts` first.

## Project layout

```
app/src/main/java/com/pavankalyan/gstcalc/
  logic/   Money (Indian formatting, amount in words), Gst maths, CalcEngine (desk calculator)
  data/    Models, Repository (settings and history storage), AppViewModel
  ui/      Theme, tabs, GST, Calculator, Bill, History and Settings screens, PDF and sharing
keystore/  signing key used for every build
apk/       the latest built APK
```

The Space Grotesk font is used under the SIL Open Font License 1.1.

---

© 2026 Pavan Kalyan Neerukonda. All rights reserved.
