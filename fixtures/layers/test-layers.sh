#!/bin/sh
set -eu

cd "$(dirname "$0")"
output=target/generated-sources/jomon/example/layers

mvn -B -ntp clean compile
test -f "$output/repository/BookRepository.java"
test -f "$output/service/BookService.java"
test ! -e "$output/resource"
mvn -B -ntp jomon:generate -Djomon.check=true

mvn -B -ntp clean compile -Pcomma-separated-layers
test -f "$output/repository/BookRepository.java"
test -f "$output/service/BookService.java"
test ! -e "$output/resource"

mvn -B -ntp clean compile -Djomon.layers=repository
test -f "$output/repository/BookRepository.java"
test ! -e "$output/service"
test ! -e "$output/resource"
test ! -e "$output/support"

log=$(mktemp)
trap 'rm -f "$log"' EXIT
if mvn -B -ntp jomon:generate -Djomon.layers=serviceImpl >"$log" 2>&1; then
    echo "Generation accepted a missing Repository dependency" >&2
    exit 1
fi
grep -F "Book.java:6: Entity 'Book' layer 'serviceImpl' requires 'example.layers.repository.BookRepository'." "$log"
grep -F "Add 'repository' to <layers> or provide a hand-written 'example.layers.repository.BookRepository'" "$log"
test ! -e "$output/service"

if mvn -B -ntp jomon:generate -Djomon.layers=repository,unknown >"$log" 2>&1; then
    echo "Generation accepted an unknown layer" >&2
    exit 1
fi
grep -F "Invalid <layers> value 'unknown'. Accepted layers: repository, service, serviceImpl, response." "$log"
