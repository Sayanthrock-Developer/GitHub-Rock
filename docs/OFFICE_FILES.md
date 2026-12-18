# Office files support

GitHub announced creating and editing Word, Excel and PowerPoint files in the
GitHub Copilot app (2026-12-09). That canvas needs a Microsoft 365 Copilot
licence and has no third-party API, so GitHub Rock provides the honest
equivalent instead of fake in-app AI editing:

- Repository browsing recognises `.docx/.doc`, `.xlsx/.xls`, `.pptx/.ppt`,
  `.odt/.ods/.odp` and `.csv` with Word/Excel/PowerPoint (or OpenDocument)
  labels and correct MIME types.
- Office files download in-app to the Downloads folder like other files, and
  the file view offers Copy raw URL and Share, with an honest note that
  preview is not available in-app and the downloaded file should be opened
  with an installed office app. Macros are never run.
- A guarded plain-text extractor for zip-based formats exists in
  `OfficeFiles.extractPreviewText` (archive/entry size caps, XML stripped,
  no embedded objects) for future preview use; it is unit-tested.
- Copilot screen prompt shortcuts: Draft product plan (Word), Build release
  presentation (PowerPoint), Analyse project data (Excel). They fill the
  request box for official Copilot and are labelled as needing a Microsoft
  365 Copilot licence.
