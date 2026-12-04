# Putaway GSheets Automation (Android)

A separate Android project for the user's Unicommerce Putaway workflow.

## Configured Google Sheet

- Spreadsheet ID: `1Bi2nnw9UNqLg2fEgIQZF__p5dxW1oa88HaRmerxMotQ`
- Worksheet: `Row by Row`
- GID: `1621067350`
- Source range: Column A from A1; there is no header row.
- CSV export endpoint is generated from the spreadsheet ID and GID at runtime.

The sheet must be shared as **Anyone with the link – Viewer**.

## Expected Column A format

Each PT block has this structure:

```text
PT13469
Damaged Inventory
a4s.in/21F.DpvkYoH?x=8905701359780
a4s.in/21F.FDUT9oh?x=8905701420688
Damaged Inventory
PT13468
Good Inventory
a4s.in/example?x=123
Good Inventory
```

The opening and closing bin labels must match. The parser validates the complete sheet before enabling the run. Blank cells are ignored. PT numbers are recognized by `PT` followed by letters/digits/underscore/hyphen; barcode rows must be short-link URLs (the sample contains both `a4s.in/` and `o4s.in/`) or full HTTP(S) URLs.

## Automation sequence

For every PT block:

1. Enter PT number and press Enter.
2. Enter the opening bin name and press Enter.
3. Enter every barcode URL separately, pressing Enter after each.
4. Enter the same bin name again and press Enter.
5. Find and click the visible `CLOSE PUTAWAY` control.
6. Continue to the next PT.

Default wait after each Enter: 2,000 ms. The delay is adjustable in the app (1,000–10,000 ms).

## Build APK without Android Studio

1. Create a new GitHub repository (for example `Putaway-GSheets-Automation`).
2. Upload the contents of this project folder to the repository root (not the enclosing folder).
3. Open **Actions** and run **Build Putaway GSheets Automation APK** (or push to `main`).
4. Download the `Putaway-GSheets-Automation-debug` artifact and extract `app-debug.apk`.
5. Install the APK on the Android phone.

The current workflow builds a debug APK. Do not publish this debug build as a signed public release. A signed release should be configured with the user's existing private keystore and GitHub Actions secrets before public distribution.

## Phone setup

1. Install the APK.
2. Open it and tap **SYNC GOOGLE SHEET**.
3. Enable its Accessibility Service in Android Settings > Accessibility > Installed/Downloaded apps.
4. Open Unicommerce, sign in, and leave the Putaway list screen ready with the search field visible.
5. Test with a single PT first. Keep the phone unlocked and Unicommerce in the foreground.
6. Start the automation from this app, then switch to Unicommerce promptly.

## Important limitations / safety

- Accessibility automation is UI-dependent. Unicommerce layout changes, dialogs, network latency, or focus changes can interrupt the run.
- The current service stops if it cannot find an editable field or the `CLOSE PUTAWAY` control. It does not deliberately retry a barcode because blind retries can create duplicate scans.
- `ACTION_SET_TEXT` plus IME Enter confirms only that Android accepted the text-entry action, not that Unicommerce accepted the scan on its server. Verify Scanned Qty and task status after the first PT before running a full batch.
- The app does not authenticate to Unicommerce, bypass access controls, or close tasks through an API. It operates the already logged-in UI on the phone.
- Use only with authorization. Accessibility access is powerful; the app's stated purpose is limited to the described Putaway workflow.
