#!/bin/sh
set -eu

cd "$(dirname "$0")"
input=$(mktemp -d)
trap 'rm -rf "$input"' EXIT
cp ../repository/input/library/* "$input/"
jq '.RESPONSE.exclusions = ["internalNote"]' ../repository/input/library/Author.json > "$input/Author.json"
mvn -B -ntp clean test -Dfixture.entityDirectory="$input" -Dfixture.responseExclusions=true
