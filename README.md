# ClinicPDF — Serum Digital Health Care

Automatic PDF **Center Name** & **Address** updater for prescription PDFs — available as **both an Android App (Kotlin + Jetpack Compose)** and a **ready-to-host standalone Web Page (`/web/index.html`)**.

Jaise hi koi prescription PDF upload hota hai, ye dono fields apne aap update ho jate hain:
- **Center Name:** `Serum Digital Health Care`
- **Address:** `Masumganj`

## Features
- **Lossless Vector Editing:** Original prescription tables, medicines, logos, doctor signature, and extra pages stay crisp and unchanged.
- **Instant Auto-Apply on Upload:** No manual box drawing required — pre-calibrated to exact EONbt prescription coordinates (`x=20pt`, `y=89pt` & `y=98pt`, `7pt Bold`).
- **Live Before / After Preview:** Inspect the zoomed header crop or full multi-page view before downloading/sharing.
- **Fine-Tune Position:** Optional Y-offset and font-size sliders for any custom clinic template.
- **100% Private & Local:** Both the Android app and Web Page process PDFs completely on-device / in-browser.

## GitHub Pages Web App
The standalone web page is located at:
- `web/index.html` (zero build step, works anywhere)
- `.github/workflows/deploy-pages.yml` (auto-deploys `web/` to GitHub Pages on every push)

To publish on GitHub Pages:
1. Push this repository to GitHub (using the GitHub button in AI Studio or `git push`).
2. Open your repo **Settings → Pages**.
3. Under **Build and deployment → Source**, choose **GitHub Actions**.
4. Your live web app URL will appear automatically after the action completes!

## Android App Structure
- `app/src/main/java/com/example/pdf/PdfCenterEditor.kt` — Lossless pure-Kotlin PDF incremental updater + high-DPI fallback renderer.
- `app/src/main/java/com/example/pdf/PdfStorageRepository.kt` — Zero-permission SAF upload/save + FileProvider sharing.
- `app/src/main/java/com/example/ui/` — Material 3 Compose UI (`EditorScreen`, `WebGitHubScreen`, `ClinicPdfViewModel`).
- `app/src/main/assets/web/index.html` — Bundled copy of the web page for in-app preview & sharing.
