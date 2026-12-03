# Lessons

- **winget MSI installs wait on UAC.** A silent machine-scope MSI still raises a consent prompt; an agent
  cannot answer it. Check `~/.jdks` for an existing LTS first and record the pinned target as a needs-Miguel item.
- **Spotless on Windows needs `lineEndings=UNIX`** plus `.gitattributes eol=lf`, or every file is reported.
- **maven-wrapper-distribution has no `.sha512` on Central.** Verify the `.sha1`; pin the Maven zip with
  `distributionSha256Sum` so the wrapper checks every download.
- **Error Prone on JDK 25 needs `.mvn/jvm.config`** with the `jdk.compiler` `--add-exports/--add-opens` lines.
