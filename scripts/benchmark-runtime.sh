#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
suite=io.github.wskeei.swipegap.a11y.RuntimePerformanceTest
bash scripts/verify-local.sh --gradlew :app:testDebugUnitTest --rerun --tests "$suite"
grep -o 'runtime [^<]*p99=[0-9]*' "app/build/test-results/testDebugUnitTest/TEST-$suite.xml"
