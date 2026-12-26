#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
VERIFY_SCRIPT="${SCRIPT_DIR}/verify-release-metadata.sh"
TEST_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/swipegap-release-metadata.XXXXXX")"

fail() {
    printf 'FAIL: %s\n' "$1" >&2
    exit 1
}

assert_success() {
    local name="$1"
    shift
    if ! (cd "$TEST_ROOT" && RELEASE_ROOT="$TEST_ROOT" "$VERIFY_SCRIPT" "$@" >/dev/null); then
        fail "$name should succeed"
    fi
}

assert_failure() {
    local name="$1"
    shift
    if (cd "$TEST_ROOT" && RELEASE_ROOT="$TEST_ROOT" "$VERIFY_SCRIPT" "$@" >/dev/null 2>&1); then
        fail "$name should fail"
    fi
}

reset_repo() {
    rm -rf "$TEST_ROOT"
    mkdir -p "$TEST_ROOT"
    mkdir -p "$TEST_ROOT/gradle"
    git -C "$TEST_ROOT" init -q
    git -C "$TEST_ROOT" config user.email test@example.invalid
    git -C "$TEST_ROOT" config user.name "Release Metadata Test"
}

write_version() {
    local version_name="$1"
    local version_code="$2"
    cat > "$TEST_ROOT/gradle/version.properties" <<EOF
versionName=${version_name}
versionCode=${version_code}
upstreamBase=1.12.1
upstreamVersionCode=92
EOF
}

write_changelog() {
    local version_name="$1"
    cat > "$TEST_ROOT/CHANGELOG.md" <<EOF
# Changelog

## [Unreleased]

### Added

- Ongoing work.

## [${version_name}] - 2026-08-02

### Added

- Release metadata validation.
EOF
}

commit_fixture() {
    git -C "$TEST_ROOT" add gradle/version.properties CHANGELOG.md
    git -C "$TEST_ROOT" commit -q -m fixture
}

reset_repo
write_version "2.1.0" 99

write_version "2.1.0" 1
assert_failure "versionCode below the upstream baseline" --no-tag
write_version "2.1.0" 99
write_changelog "2.1.0"
commit_fixture
git -C "$TEST_ROOT" tag v2.1.0

assert_success "valid metadata without a tag" --no-tag
assert_success "matching tag" --tag v2.1.0
assert_failure "mismatched tag" --tag v2.1.1

write_version "2.1.0-beta.1" 100
write_changelog "2.1.0-beta.1"
assert_failure "current prerelease version is forbidden" --no-tag

write_version "2.1.0" 0
assert_failure "non-positive versionCode" --no-tag
write_version "2.1.0" 99

printf '\nversionCode=100\n' >> "$TEST_ROOT/gradle/version.properties"
assert_failure "duplicate versionCode" --no-tag
write_version "2.1.0" 99

printf ' versionCode=100\n' >> "$TEST_ROOT/gradle/version.properties"
assert_failure "non-canonical version property" --no-tag
write_version "2.1.0" 99

write_version "02.1.0" 99
assert_failure "non-SemVer leading zero" --no-tag
write_version "2.1.0" 99

cat > "$TEST_ROOT/CHANGELOG.md" <<'EOF'
# Changelog

## [Unreleased]

### Added

- Missing version heading.
EOF
assert_failure "missing changelog heading" --no-tag
write_changelog "2.1.0"

reset_repo
write_version "2.1.0" 99
write_changelog "2.1.0"
commit_fixture
git -C "$TEST_ROOT" tag v2.1.0
assert_success "no-tag metadata may match the latest published version" --no-tag
write_version "2.1.0" 100
write_changelog "2.1.0"
commit_fixture
assert_failure "published versionName cannot be reused with a new versionCode" --no-tag

reset_repo
write_version "2.0.0-beta.6" 98
write_changelog "2.0.0-beta.6"
commit_fixture
git -C "$TEST_ROOT" tag v2.0.0-beta.6
write_version "26.0802.1" 99
write_calver_changelog() {
    cat > "$TEST_ROOT/CHANGELOG.md" <<EOF
## [$1] - $2

### 中文

- 更新。

### English

- Update.
EOF
}
write_calver_changelog "26.0802.1" "2026-08-02"
commit_fixture
assert_success "CalVer metadata follows historical prerelease tags" --no-tag
assert_success "CalVer tag follows historical prerelease tags" --tag v26.0802.1

write_version "26.0802.1" 98
write_calver_changelog "26.0802.1" "2026-08-02"
commit_fixture
assert_failure "release PR rejects a reused versionCode" --no-tag

reset_repo
write_version "2.1.0" 99
write_changelog "2.1.0"
commit_fixture
git -C "$TEST_ROOT" tag v2.1.0
write_version "2.0.1" 100
write_changelog "2.0.1"
commit_fixture
assert_failure "release PR rejects an older SemVer core" --no-tag

reset_repo
write_version "2.1.0" 99
write_changelog "2.1.0"
commit_fixture
git -C "$TEST_ROOT" tag v1.12.1
git -C "$TEST_ROOT" tag v2.1.0
assert_success "upstream v1 tags are ignored" --no-tag

reset_repo
write_version "4.2.3" 119
write_calver_changelog "4.2.3" "2026-12-26"
commit_fixture
git -C "$TEST_ROOT" tag v4.2.3
write_version "28.0229.1" 120
write_calver_changelog "28.0229.1" "2028-02-29"
assert_success "valid leap day and leading zero" --no-tag
write_calver_changelog "28.0229.1" "2028-02-28"
assert_failure "changelog date mismatch" --no-tag
write_calver_changelog "28.0229.1" "2028-02-29"
write_version "28.0229.1" 121
assert_failure "skipping versionCode" --no-tag
write_version "25.0229.1" 120
write_calver_changelog "25.0229.1" "2025-02-29"
assert_failure "invalid leap day" --no-tag
write_version "28.0229.1" 120
write_calver_changelog "28.0229.1" "2028-02-29"
commit_fixture
git -C "$TEST_ROOT" tag v28.0229.1
write_version "28.0229.2" 121
write_calver_changelog "28.0229.2" "2028-02-29"
assert_success "second same-day version" --no-tag
write_version "28.0229.3" 121
write_calver_changelog "28.0229.3" "2028-02-29"
assert_failure "skipping daily sequence" --no-tag
write_version "28.0301.1" 121
write_calver_changelog "28.0301.1" "2028-03-01"
assert_success "new day resets release sequence" --no-tag
write_version "28.0301.0" 121
write_calver_changelog "28.0301.0" "2028-03-01"
assert_failure "zero release sequence" --no-tag
printf 'PASS: release metadata verifier tests\n'
