#!/usr/bin/env bash
set -euo pipefail

report_path="build/reports/security-dependencies.txt"
mkdir -p "$(dirname "$report_path")"
: > "$report_path"

if [[ ! -x ./gradlew ]]; then
  chmod +x ./gradlew
fi

# Resolve all module reports in one Gradle invocation. Only mark a complete
# report when both Gradle and the section check succeed (pipefail).
./gradlew --console=plain --no-parallel \
  :buildEnvironment :app:buildEnvironment :hidden_api:buildEnvironment :selector:buildEnvironment \
  :core:policy:buildEnvironment :core:analytics:buildEnvironment :core:designsystem:buildEnvironment \
  :app:dependencies :hidden_api:dependencies :selector:dependencies \
  :core:policy:dependencies :core:analytics:dependencies :core:designsystem:dependencies |
  awk '
    BEGIN {
      section[":buildEnvironment"] = "root-build-environment"
      section[":app:buildEnvironment"] = "app-build-environment"
      section[":hidden_api:buildEnvironment"] = "hidden-api-build-environment"
      section[":selector:buildEnvironment"] = "selector-build-environment"
      section[":core:policy:buildEnvironment"] = "core-policy-build-environment"
      section[":core:analytics:buildEnvironment"] = "core-analytics-build-environment"
      section[":core:designsystem:buildEnvironment"] = "core-designsystem-build-environment"
      section[":app:dependencies"] = "app-dependencies"
      section[":hidden_api:dependencies"] = "hidden-api-dependencies"
      section[":selector:dependencies"] = "selector-dependencies"
      section[":core:policy:dependencies"] = "core-policy-dependencies"
      section[":core:analytics:dependencies"] = "core-analytics-dependencies"
      section[":core:designsystem:dependencies"] = "core-designsystem-dependencies"
    }
    /^> Task / && ($3 in section) && NF == 3 {
      print "SECURITY_DEPENDENCY_SECTION=" section[$3]
      seen[$3]++
    }
    { print }
    END {
      for (task in section) {
        if (seen[task] != 1) {
          print "Missing or duplicate dependency report: " task > "/dev/stderr"
          exit 1
        }
      }
    }
  ' > "$report_path"

# Check release resolution using this report rather than starting another Gradle daemon.
python3 "$(dirname "${BASH_SOURCE[0]}")/audit-material-icons.py" --runtime-report "$report_path"

printf 'SECURITY_DEPENDENCY_REPORT_COMPLETE=1\n' >> "$report_path"
printf 'Wrote %s\n' "$report_path"
