#!/usr/bin/env bash
#
# Checks the ESQL files in the repository with the ESQL plugin's rules and writes the findings
# as a Sonar Generic Issue report. No SonarQube server is involved and nothing is uploaded:
# the SonarCloud pipeline tasks send the report to SonarCloud. See INSTRUCTIONS-FOR-TEAM.md.
#
# Runs as one step of an Azure DevOps pipeline, on an agent with Java 11 or later.
# The report file name below must match sonar.externalIssuesReportPaths in azure-pipelines.yml.
#
# Add --strict to fail the build when an .esql file cannot be parsed.
# Add --profile all to run all 81 rules instead of the 60 "Sonar way" rules.

set -euo pipefail

: "${BUILD_SOURCESDIRECTORY:?is not set: run this script from an Azure DevOps pipeline}"
: "${BUILD_ARTIFACTSTAGINGDIRECTORY:?is not set: run this script from an Azure DevOps pipeline}"

echo "ESQL scan of $BUILD_SOURCESDIRECTORY"
java -jar "$(dirname -- "$0")/esql-scan.jar" \
  --src "$BUILD_SOURCESDIRECTORY" \
  --base-dir "$BUILD_SOURCESDIRECTORY" \
  --out "$BUILD_ARTIFACTSTAGINGDIRECTORY/esql-generic-issues.json"
