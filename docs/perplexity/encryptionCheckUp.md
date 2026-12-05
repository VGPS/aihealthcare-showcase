# Encryption and Security Check-Up: AIHealthcare

Date: 2026-12-05
Prepared by: Perplexity (read-only review through GitHub, repo `VGPS/AIHealthcare`)
Intended reader: Claude Code, working in `C:\workspaces\SpringAIClaude\AIHealthcare`
Save location: `docs/perplexity/encryptionCheckUp.md`

## 1. How to use this document

- Treat every finding as a hypothesis to verify against the current code before changing anything. The review was done from GitHub reads, not a local build, and some files were only partly read.
- Work in the order of Section 3. Make one small branch and one pull request per item.
- After each fix, add a test that fails without the fix. Run `mvn -B -ntp -Pci verify` before committing.
- Do not paste secrets, keystores or real data into prompts, logs or commits.
- Items marked UNVERIFIED were not confirmed and need a look first.

## 2. Background

- The "encryption crisis" is a push to move to post-quantum cryptography (PQC) faster. Today's TLS is not broken.
- The main concern is "harvest now, decrypt later": traffic captured today may be decrypted in future.
- Practical path: hybrid key exchange (X25519 + ML-KEM-768, group name `X25519MLKEM768`) in TLS 1.3, strong symmetric encryption at rest (AES-256-GCM), and crypto-agility so algorithms can change without a rewrite.
- NIST says it remains confident in its PQC standards. NIST's draft plan deprecates quantum-vulnerable public-key algorithms after 2030 and disallows them after 2035. Verify current dates before citing them in docs.
- Scope question: the app looks like a news, research and market-intelligence platform with no PHI pipeline seen. Decide and document whether PHI is ever processed. If not, HIPAA-driven priorities change, but the fixes below still apply.

## 3. Findings and implementation order

### P0: Fix first

**P0-1. Committed weak database and SES credentials**
- Files: `application/src/main/resources/application.yml` (DB `admin` / `1454`, also in a docker comment), `application-prod.yml` (`${SES_PASSWORD:1454}`, `${SES_USERNAME:admin}`), `.github/workflows/ci.yml` (`POSTGRES_PASSWORD: "1454"`, `PGPASSWORD`).
- Fix:
  - Replace with `${DB_PASSWORD}` and `${DB_USERNAME}` with no default, as `application-aws.yml` already does.
  - Remove the defaults in `application-prod.yml` so the app fails fast.
  - Use a throwaway value or `${{ secrets.* }}` in CI.
  - Remove the password from the comment.
- Human tasks (Claude Code cannot do these): rotate the real DB and SES passwords anywhere they were used. Deleting the line does not remove git history, so assume the old value is exposed.
- Verify: `rg "1454"` returns nothing in tracked files.

**P0-2. Any authenticated user can make the server read any directory**
- File: `web/controller/DocumentIngestionController.java`, endpoint `POST /api/v1/documents/ingest`. It passes `request.directory()` into `DocumentIngestionService` (`Paths.get(directory)`) with no allow-list.
- Security config only requires authentication on `/api/**`, so a normal user or API key can reach it. Ingested text goes to the vector store and may then be searchable.
- Fix:
  - In `SecurityConfig`, add `.requestMatchers("/api/v1/documents/**").hasRole("ADMIN")` before the generic `/api/**` rule.
  - In `DocumentIngestionService`, resolve against a configured root, call `toRealPath()` or `normalize()`, and reject anything that does not `startsWith(allowedRoot)`. Reject symlinks that escape the root.
  - Put the root in config, for example `aihealthcare.documents.ingest-root`.
- Tests: non-admin gets 403. `../` traversal and absolute paths outside the root are rejected. A valid subfolder works.

### P1: Next

**P1-1. Stored XSS through unescaped HTML (`th:utext`)**
- Templates under `application/src/main/resources/templates/`: `ai-search.html` (summary and findings), `vendor-compare.html`, `framework-detail.html`, `company-directory-detail.html` (description and JSON-LD), `intel-report-detail.html`. LLM output and harvested text can carry script.
- `wiki-detail.html` is already safe: `WikiController` uses `Jsoup.clean(rawHtml, Safelist.relaxed())`. Reuse that pattern.
- Fix: add one shared `HtmlSanitizer` component and call it in each controller or view model, or switch to `th:text` where HTML is not needed. For the JSON-LD script block, serialize with a JSON library and escape `</`.
- Tests: input with `<script>` and `onerror=` is neutralized for each view.

**P1-2. Outbound fetches lack SSRF checks (server-side request forgery)**
- Files: `ArticleContentEnricher`, `WebPageHarvester`, `MetaDescriptionFetcher` (all `Jsoup.connect(url)`), `RomeFeedHarvester` (`new URL(...)`), and the regulatory harvesters using `RestClient`.
- There is already a guard: `infrastructure/enterprise/source/RemoteEndpointGuard.java` (blocks loopback, link-local including 169.254.x.x, site-local). It is used only by `HttpJsonRemoteDataSourceAdapter`.
- Fix: extract it into a shared component and call it before every outbound fetch. Resolve the host once and connect to the checked address, or re-check after redirects, to limit DNS rebinding. Cap redirects and response size.
- The systemd unit already denies metadata and private ranges (`IPAddressDeny`), so this is defense in depth.
- Tests: `http://169.254.169.254/`, `http://localhost`, and a private-IP URL are all rejected.

**P1-3. Admin and logout CSRF settings in `SecurityConfig`**
- `GET /logout` is allowed. Change logout to POST with CSRF (Spring default).
- `/admin/pipelines/**` is CSRF-exempt although state-changing. Remove the exemption and send the token from the page.
- `/api/**` is CSRF-exempt but also accepts session auth. Either require `X-API-Key` for state-changing calls on exempt paths or keep CSRF on for session-authenticated calls.

**P1-4. Swagger UI and `/v3/api-docs/**` are public**
- Restrict to `ADMIN`, or disable in the `aws` profile with `springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false`.

**P1-5. Rate limiting is missing**
- Needed on `/login`, `/forgot-password`, `/register`, `/mcp/**`, `/api/v1/feedback/**`, `/d/**`, and failed API-key attempts.
- Two layers: Nginx `limit_req_zone` and an application filter (for example Bucket4j). Cap `maxResults` and `limit` parameters on MCP tools server-side.

### P2: Hardening

**P2-1. Security headers.** Add HSTS, a Content-Security-Policy (the app serves TinyMCE and user content), `Referrer-Policy`, and `X-Content-Type-Options` in both Spring Security and Nginx.

**P2-2. Sessions.** Set explicit idle timeout and session-fixation settings. Consider `BCryptPasswordEncoder(12)` or `DelegatingPasswordEncoder` so hashes can be upgraded (also fits crypto-agility).

**P2-3. API keys (`ApiKeyAuthenticationFilter`).** Current design is sound: SHA-256 hash lookup, 401 on bad key, `ROLE_USER` only. Add expiry, last-used timestamp, scopes, and per-IP failure counting. UNVERIFIED: confirm key generation uses `SecureRandom` with at least 32 bytes.

**P2-4. MCP server (`McpServerConfig`).** `/mcp/sse` and `/mcp/messages` are open by design and the six tools look read-only on public data. UNVERIFIED: read `AiHealthcareMcpToolHandlers` to confirm nothing private (paid newsletter content, subscriber data) is returned. Check MCP SDK 2.1.0 advisories. Abuse risk is embedding cost, so rate limit.

**P2-5. Config hygiene.**
- `spring.jpa.hibernate.ddl-auto: update` in `aws` profile: use Flyway or Liquibase and `validate`.
- `spring.sql.init.mode: always`: confirm `data.sql` is idempotent and holds no test data in production.
- `spring.profiles.active: demo` is the base default: make production fail if no profile is set.
- DEBUG logging in `aws` profile and `owner=` email logging in the API-key filter: keep off in production.
- Prefer an IAM instance role over `spring.ai.bedrock.aws.access-key` and `secret-key`.

**P2-6. Dependencies (`pom.xml`).** Java 21, Spring Boot 3.4.5, Spring AI 1.1.6, PDFBox 3.0.3, POI 5.3.0, jsoup 1.18.3, SpringDoc 2.8.6.
- Upgrade Spring Boot to the latest patch, or the newest supported line, and re-run tests.
- Add OWASP Dependency-Check or Dependabot. These versions were not checked against CVE databases.
- Move H2 to test scope. Remove SAML (and the Shibboleth repository) if unused. Remove milestone and snapshot repositories if unneeded.
- `AntPathRequestMatcher` use for `/*.txt` is deprecated in newer Spring Security.

### P3: Encryption and PQC work

**P3-1. Crypto inventory.** Create `docs/crypto-inventory.md` listing every use: TLS endpoints, SAML X.509 signing, HMAC signed links (`HmacSignedLinkAdapter`, HmacSHA256), Stripe signature verification, BCrypt, API-key SHA-256, DB connection, RDS and EBS encryption, LLM API calls, SES. Flag RSA, ECDSA and ECDH uses as quantum-vulnerable.

**P3-2. Hybrid TLS at Nginx (browser-facing).** TLS ends at Nginx on EC2 and proxies to `localhost:8080` over HTTP. The browser-facing handshake is decided by Nginx's OpenSSL, not the app JDK.
- On the server: `nginx -V`, `openssl version`. UNVERIFIED: whether it supports `X25519MLKEM768`.
- If supported, in the `app.bigskylabs.ai` server block add: `ssl_protocols TLSv1.3;` and `ssl_ecdh_curve X25519MLKEM768:X25519:secp256r1;` (add TLSv1.2 if older clients matter).
- If not supported, put CloudFront or an AWS load balancer with a post-quantum TLS policy in front.
- The Certbot-generated file may be rewritten on renewal or re-run, so keep custom settings in a separate include.

**P3-3. App JDK.** The pom targets Java 21 but `deploy/setup-ec2.sh` installs Java 17 (Corretto). Fix the script to match the real runtime. Java 21 has ML-KEM primitives only in 21.0.13 and later, with no integrated hybrid TLS handshake. Hybrid TLS in the JVM needs a build with it (Oracle JDK 25.0.5 or later, per vendor notes), so verify your distribution before relying on it. This matters for outbound calls (LLM APIs, RDS, S3) and only for those.

**P3-4. Database and storage encryption.**
- Add `?sslmode=verify-full` and the RDS CA bundle to JDBC URLs.
- Confirm RDS storage encryption and encrypted EBS volumes (KMS). Covers `/opt/aihealthcare/documents`, `data-exports`, and `/tmp` fallbacks.
- For especially sensitive fields, add envelope encryption (per-record AES-256-GCM data key wrapped by an AWS KMS key). Needs `software.amazon.awssdk:kms` (not in the pom today). Keep algorithm names in configuration for crypto-agility.
- On JDK 24 and later, ML-KEM is in the JDK. On older JDKs it needs Bouncy Castle (`bcprov-jdk18on`). Registering Bouncy Castle JSSE globally affects every TLS connection, so avoid unless tested.

**P3-5. Verify the hybrid handshake (regression test).**
- External: `openssl s_client -connect app.bigskylabs.ai:443 -servername app.bigskylabs.ai -tls1_3 -groups X25519MLKEM768 -brief`. Look for `Verification: OK` and the negotiated group. Compare with `-groups X25519`. Needs an OpenSSL build with hybrid support.
- JVM client side: run with `-Djavax.net.debug=ssl:handshake` and read the ServerHello `key_share` `server_share` named group. Output is verbose and may contain sensitive data, so keep it private. No published log sample with `X25519MLKEM768` was found, so compare against your own log.
- Test each hop separately: browser to Nginx, Nginx to app, app to LLM APIs, RDS, S3.
- Add a CI or smoke test that fails if the negotiated group is not the hybrid one.

### P4: Deployment and operations

- `deploy/deploy.sh` uses `mvn clean package -DskipTests`. Make deploys depend on a green CI run.
- CI (`.github/workflows/ci.yml`): add `permissions: contents: read`, pin actions to commit SHAs, add gitleaks, CodeQL, and dependency scanning.
- Nginx (`deploy/setup-nginx-subdomain.sh` is the live config; `setup-nginx-ssl.sh` is stale): add HSTS, security headers, `limit_req`, `client_max_body_size` set deliberately (app multipart limit is 50 MB, Nginx default is 1 MB), and `ssl_protocols`.
- Scripts hardcode the server IP, SSH key path (`C:/workspaces/SpringAIClaude/N_VaKeyPair.pem`), SSH user and a personal email. Move these to arguments or environment variables.
- Confirm the security group limits SSH to your IP, or move to SSM Session Manager. Require IMDSv2.
- The systemd unit denies `10.0.0.0/8` and `172.16.0.0/12` and the RDS allow line is commented out. Confirm how the app reaches RDS in production.
- Repo contents: `William_Blackmon_Resume.docx` is in the root. Check repo visibility.
- `.gitignore` correctly lists `.env`, `.env.*`, `*.pem`, `*.key`.

## 4. What looked good (do not break)

- systemd hardening: `NoNewPrivileges`, `ProtectSystem=strict`, `PrivateTmp`, empty `CapabilityBoundingSet`, `IPAddressDeny`.
- `server.error.include-message: never`, `open-in-view: false`, secure and HttpOnly cookies.
- SES on 587 with `starttls.required: true`.
- `HmacSignedLinkAdapter`: HMAC-SHA256, constant-time compare (`MessageDigest.isEqual`), expiry.
- `StripeWebhookController`: signature verified with `Webhook.constructEvent`.
- User webhook URLs: HTTPS only and private-address rejection (can still be bypassed by DNS rebinding, minor).
- `LogSanitizer.maskEmail` used in logging.
- `WikiController` sanitizes rendered Markdown with `Jsoup.clean`.

## 5. Coverage and limits of this review

- Read in full or mostly: `application.yml` (output truncated partway through the feed list), `application-prod.yml`, `application-aws.yml`, `pom.xml`, `SecurityConfig`, `McpServerConfig`, `ApiKeyAuthenticationFilter`, `.gitignore`, `deploy/deploy.sh`, `setup-ec2.sh`, `setup-nginx-ssl.sh`, `setup-nginx-subdomain.sh`, `ci.yml`.
- Pattern-checked only (targeted searches, not full reads): the Java source (about 1,100 files, about 60 controllers), templates, signed-link, Stripe and webhook code.
- Not read: `AiHealthcareMcpToolHandlers`, the API-key generation code, `setup-ses-domain.sh`, `scripts/`, `.claude/`, most controllers and services, `data.sql`.
- The automated secret scan was inconclusive because GitHub code search returned nothing, even for a known password. Run a full-history scan locally: `gitleaks detect --source . --log-opts="--all" -v` or `trufflehog git file://. --only-verified`. Enable GitHub secret scanning and push protection.
- No dependency CVE check was done.
- Nothing here has been run or tested against your servers.

## 6. Suggested Claude Code workflow

1. Create a branch per item (`fix/ingest-admin-only`, `fix/sanitize-utext`, `fix/ssrf-guard`, and so on).
2. Ask Claude Code to re-verify each finding by reading the named files before editing.
3. Implement, add tests, run `mvn -B -ntp -Pci verify`, then open a pull request.
4. Keep infrastructure changes (Nginx, systemd, RDS, KMS) as documented runbooks in `deploy/` and apply them manually.
5. Update `docs/crypto-inventory.md` as items are done, and rerun the P3-5 handshake checks after any JDK, Nginx or load-balancer change.

## 7. Suggested prompt starters

- "Read docs/perplexity/encryptionCheckUp.md. Verify finding P0-2 against the current code, then implement the fix on a new branch with tests."
- "Create docs/crypto-inventory.md following P3-1. Search the codebase for every use of Cipher, Mac, MessageDigest, KeyStore, SSLContext, and JWT or SAML signing."
- "Implement a shared HtmlSanitizer and apply it to every th:utext usage listed in P1-1, with tests."
- "Draft a hardened Nginx server block for app.bigskylabs.ai per P3-2 and P4, as a runbook only. Do not apply it."
