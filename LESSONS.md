# Lessons

- **winget MSI installs wait on UAC.** A silent machine-scope MSI still raises a consent prompt; an agent
  cannot answer it. Check `~/.jdks` for an existing LTS first and record the pinned target as a needs-Miguel item.
- **Spotless on Windows needs `lineEndings=UNIX`** plus `.gitattributes eol=lf`, or every file is reported.
- **maven-wrapper-distribution has no `.sha512` on Central.** Verify the `.sha1`; pin the Maven zip with
  `distributionSha256Sum` so the wrapper checks every download.
- **Error Prone on JDK 25 needs `.mvn/jvm.config`** with the `jdk.compiler` `--add-exports/--add-opens` lines.
- **networknt json-schema-validator 3.x needs a base IRI for a relative `$id`.** The L42 schemas use
  `"$id": "qa-results.v1"`; `getSchema(JsonNode)` throws `InvalidSchemaException`. Load with
  `getSchema(SchemaLocation.of(file.toUri().toString()), node)`.
- **Error Prone `SelfAssertion` is an error.** A fixture that must just pass cannot use
  `assertThat(1).isEqualTo(1)`; assert something real or leave the body empty.
- **`URI.getPath()` is null for `data:`/`blob:` URLs.** Any BiDi network predicate that parses request URLs must
  treat opaque URLs as an empty path, or the first inline image breaks every match.
- **Selenium BiDi classes live in selenium-remote-driver.** No extra dependency is needed for
  `org.openqa.selenium.bidi.*` in Selenium 4.54.
- **Write Java regex literals with an editor, not a shell heredoc.** Escaping through sed/python heredocs
  dropped a backslash: `"\\."` became `"\."`, an illegal-escape compile error.
- **Aforo lists bookings per event.** `GET /orgs/{org}/events/{event}/bookings?limit=100`; the org-level path
  is a 404.
- **WebDriver BiDi exposes no request body.** Check what the page sent through the API state, not the request.
- **No clock control in Selenium 4.54.** Wait for real polls with a bounded wait; use CDP
  `Emulation.setEmulatedMedia` and `setDeviceMetricsOverride` for color scheme and viewport (ADR-0008).
- **Don't overload a wait on `BooleanSupplier` and `Supplier<T>` → use distinct names** (`until`, `await`);
  lambdas become ambiguous.
- **After logout, wait for `/login` and the form before logging in again.** Otherwise the old navigation
  races the new login.
- **Remove a BiDi intercept as soon as its rules are spent.** ChromeDriver serialises a session's commands: a
  classic navigation that waits on a held document request blocks the `continueRequest` that would free it, and
  the session deadlocks until timeout.
- **A green benchmark does not prove a failure path.** No bench run hit an unexpected console error, so R10 was
  never exercised; prove it with a focused probe that triggers the failure on purpose.
- **Ban a call by its method shape, not by one way of writing it.** The first `TimeUnit.sleep` rule matched only
  three units behind a dot, so `TimeUnit.HOURS.sleep` and a static `SECONDS.sleep` passed Checkstyle. The rule now
  lists every unit with a word boundary; prove a ban with a probe file that holds each form.
