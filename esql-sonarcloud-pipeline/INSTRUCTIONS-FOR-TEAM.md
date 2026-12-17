# Adding the ESQL scan to your Azure DevOps pipeline

**What it does.** On every pipeline run, the ESQL files in your repository are checked with the rules from the
ESQL plugin (`esql-plugin-3.5.0.jar`, 60 "Sonar way" rules). The findings are written to a Sonar *Generic Issue*
report, which the SonarCloud pipeline tasks upload to SonarCloud along with the normal analysis. The report is
also kept as a build artifact. No SonarQube server is involved.

**What you receive.**

| File | Purpose |
|---|---|
| `azure-pipelines.yml` | The pipeline: checkout, SonarCloud Prepare, ESQL scan, Analyze, Publish, publish the report |
| `run-scan.sh` | Runs the ESQL scan and writes the report. It does not talk to SonarCloud |
| `esql-scan.jar` | Runs the plugin's rules and writes the report |
| `esql-plugin-3.5.0.jar` | The ESQL rules. Must stay in the same folder as `esql-scan.jar` |

## Before you start

- A build agent with **Java 11 or later** (`java -version`). The SonarCloud extension brings its own scanner,
  so `sonar-scanner` does not need to be installed.
- The **SonarCloud extension** installed in your Azure DevOps organization, and an existing **SonarCloud service
  connection**. You will need its exact name.
- A SonarCloud project for this repository, plus your SonarCloud organization key and project key.
- The agent can reach `sonarcloud.io`, `api.sonarcloud.io` and `scanner.sonarcloud.io` over HTTPS.

No pipeline secret is needed. The service connection holds the SonarCloud token.

## Steps

1. **Add the files to the repository.** Create `tools/esql-scan/` in the repository root and commit
   `run-scan.sh`, `esql-scan.jar` and `esql-plugin-3.5.0.jar` into it (about 4 MB). Put `azure-pipelines.yml`
   in the repository root. If you already have a pipeline, copy its steps into yours instead, keeping the
   ESQL scan step between Prepare and Analyze.

   `run-scan.sh` must keep Unix (LF) line endings, or the agent cannot run it. If you edit it on Windows, set
   your editor to LF, or add `*.sh text eol=lf` to `.gitattributes`.
2. **Fill in the placeholders in `azure-pipelines.yml`:**
   - `pool: name:` — the pool of the build agent that has Java
   - `SonarCloud:` — the name of your SonarCloud service connection
   - `organization:` — your SonarCloud organization key
   - `cliProjectKey:` — your SonarCloud project key
3. **Check the task versions.** The file uses `@4`, the current major version. If your organization has an
   older extension, change all three tasks to the version you already use elsewhere. Note that `@3` is
   deprecated, and in `@3` and earlier the `scannerMode` value is written `CLI` rather than `cli`.
4. **Optional check on the agent before the first run.** From the repository root, this runs the ESQL scan on
   its own — no SonarCloud and no network needed:

   ```
   java -jar tools/esql-scan/esql-scan.jar --src . --base-dir . --out /tmp/esql-issues.json
   ```

   It prints the number of issues per rule and writes the report to `/tmp/esql-issues.json`.
5. **Run the pipeline on `main` first.** SonarCloud treats the first analyzed branch as the project's main
   branch, so analyze `main` before any other branch.
6. **Decide when the pipeline should run.** As delivered it runs on pushes to `main` only. Add more branches
   under `trigger:` if you want them analyzed too. For pull requests:
   - **Azure Repos:** add this pipeline as a *Build validation* policy on the target branch. A YAML `pr:`
     trigger does not work for Azure Repos.
   - **GitHub or Bitbucket Cloud:** uncomment the `pr:` block in `azure-pipelines.yml`.

   Once a run starts, the SonarCloud tasks work out the branch or pull request by themselves, so nothing extra
   has to be passed to them.
7. **Check the result.**
   - Build log: the `ESQL scan` step prints a count per rule, and the Publish step reports the quality gate.
   - The `esql-generic-issues` artifact on the run holds the report.
   - SonarCloud > your project > Issues: look for issues whose rule starts with `external_esql:`.

> **Known limitation.** SonarCloud may not display findings on `.esql` files, because it does not recognise ESQL
> as a language. If step 7 shows no `external_esql` issues while the build artifact does contain findings, that
> is the cause. The artifact is still the complete result of the scan and can be reviewed, or used as a separate
> gate, on its own.

## How the steps fit together

`SonarCloudPrepare` sets up the analysis and is told where the report will be, through
`sonar.externalIssuesReportPaths`. `run-scan.sh` then writes the report to that path.
`SonarCloudAnalyze` scans the sources and uploads everything, the report included.
So the ESQL scan step must stay **between Prepare and Analyze**.

The report path appears in both files: as `esqlReport` in `azure-pipelines.yml` and as the `--out` value in
`run-scan.sh`. If you change the file name, change it in both.

## Changing the behaviour

| Change | How |
|---|---|
| Fail the build when an `.esql` file cannot be parsed | Add `--strict` to the `java -jar` command in `run-scan.sh` |
| Run all 81 rules instead of the 60 "Sonar way" rules | Add `--profile all` to the same command |
| Fail the build when the quality gate fails | Add `sonar.qualitygate.wait=true` under `extraProperties` in the Prepare task |
| Exclude folders from the SonarCloud analysis | Add `sonar.exclusions=...` under `extraProperties` |

Rules run with their default parameters. Severity and issue type come from the plugin's own rule data.
Run `java -jar esql-scan.jar --help` for the full list of options.

## Troubleshooting

| Message | Cause and fix |
|---|---|
| `BUILD_SOURCESDIRECTORY: is not set` | The script is being run outside a pipeline. Use the `java -jar` command in step 4 instead |
| `bad interpreter: No such file or directory`, or `\r` in the error | `run-scan.sh` has Windows (CRLF) line endings. See the note in step 1 |
| `java: command not found` | Install Java 11 or later on the agent |
| The ESQL findings are missing but the artifact has them | Check that the ESQL scan step ran *before* `SonarCloudAnalyze`, and that the path in `extraProperties` matches the `--out` path |
| `WARN ... parse error` in the log | That ESQL file contains syntax the parser does not accept. It is reported as a `ParsingError` issue |
| No blame or new-code information in SonarCloud | Keep `fetchDepth: 0` on the checkout step |
| The pipeline does not run on a pull request | See step 6 |
| Task version errors | See step 3 |
