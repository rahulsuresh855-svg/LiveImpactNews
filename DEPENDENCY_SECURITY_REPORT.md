# Post-Upgrade Dependency Security Report — Live Impact News

**Date:** 2026-12-29  
**Upgraded Dependency:** `org.jsoup:jsoup` (`1.18.3` -> `1.23.2`)  
**Classpath Audited:** `:app:releaseRuntimeClasspath` (`177` unique Maven artifacts)

---

## 1. Resolved Artifact & Transitive Dependency Verification

- **`./gradlew :app:dependencyInsight --dependency jsoup --configuration releaseRuntimeClasspath`**:
  - Resolved version: **`org.jsoup:jsoup:1.23.2`** (exact match).
- **`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`**:
  - Single occurrence: `\--- org.jsoup:jsoup:1.23.2`.
  - **0** duplicate or older transitive `jsoup` versions present.

---

## 2. OSV CVE Verification (`https://api.osv.dev`)

- **Full Classpath Batch Scan (`api.osv.dev/v1/querybatch`)**:
  - Audited all **177** unique Maven artifacts in `releaseRuntimeClasspath`.
  - **Result:** `Batch CVEs found: []` (**0 known vulnerabilities**).
- **Direct Jsoup Query (`api.osv.dev/v1/query` for `org.jsoup:jsoup@1.23.2`)**:
  - **Result:** `[]` (**0 vulnerabilities**).
  - **CVE-2026-75140** (`GHSA-65r4-943x-97jj`, HIGH — `XmlTreeBuilder` deeply nested namespace memory exhaustion, fixed in `1.23.2`) -> **RESOLVED**.
  - **CVE-2026-71497** (`GHSA-pmhh-3w7g-xqp8`, MODERATE — `Cleaner` raw-text control-character tag handling, fixed in `1.23.1`) -> **RESOLVED**.

---

## 3. Sanitization & Regression Test Verification

- **`ArticleExtractor` Sanitization**:
  - Strips `<script>`, `<style>`, `<noscript>`, `<iframe>`, `<svg>`, `<form>`, `<nav>`, `<aside>`, `<footer>`, and ad/promo containers; extracts plain text (`element.text()`) into `ArticleBlock` models (never passes raw extracted HTML to `WebView`).
  - Enforces `MAX_HTML_CHARS = 3_000_000`, `MAX_BLOCKS = 120`, and `ArticleUrlPolicy.isAllowedInAppUrl()` (`https://` only) on article and image URLs.
- **New Security Regression Tests Added**:
  - `ArticleExtractorTest`: oversized HTML (> 3M chars) rejected; malicious `<script>`, `<iframe>`, `<svg><script>`, control-char tags (`<script\u0000>`, `<img\u0007 onerror=...>`), and deeply nested 400-level namespaced XML handled safely without OOM or active markup leakage.
  - `RssNewsParserTest`: deeply nested 350-level namespaced XML handled safely without OOM.
- **Automated Build & Verification (`./gradlew testDebugUnitTest lintDebug assembleRelease`)**:
  - Verified (`27/27` unit tests, `lintDebug`, `lintVitalRelease`, and `assembleRelease`). No GitHub release was published.
