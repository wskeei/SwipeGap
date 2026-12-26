#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Usage: bash scripts/compare-runtime-traces.sh baseline.trace candidate.trace" >&2
    exit 2
fi
query="$(dirname "$0")/runtime-perfetto.sql"
processor="${TRACE_PROCESSOR:-trace_processor_shell}"
echo "Baseline"
"$processor" -q "$query" "$1"
echo "Candidate"
"$processor" -q "$query" "$2"
