#!/bin/sh
set -eu

cd "$(dirname "$0")"
output=target/generated-sources/jomon/example/library
reports=target/jomon/explain
temporary=$(mktemp -d)
trap 'rm -rf "$temporary"' EXIT
log="$temporary/explain.log"

mvn -B -ntp clean jomon:explain >"$log"
test ! -e target/generated-sources/jomon
grep -F '## example.library.domain.Book' "$log"
jq -e '.schemaVersion == 1 and .settings.singleResult == "entity" and (.entities | length == 7)'     "$reports/explain.json" >/dev/null
grep -F '## example.library.domain.Book' "$reports/explain.md"

mvn -B -ntp compile -Poptional-single-result
grep -F 'Optional<Book> findByAuthorId(Long authorId)' "$output/repository/BookRepository.java"
for expected in expected-service/library/example/library/service/*.java; do
    cmp "$expected" "$output/service/${expected##*/}"
done
cp -R "$output" "$temporary/generated"

mvn -B -ntp jomon:explain -Poptional-single-result -Djomon.entity=Book -Djomon.layers=repository >"$log"
jq -e '
    .settings == {"layers":["repository"],"singleResult":"optional","extendedQueries":false}
    and (.entities | length == 1)
    and .entities[0].entity == "example.library.domain.Book"
    and .entities[0].metadataSource == "Book.json"
    and (.entities[0].outputs | length == 1)
    and any(.entities[0].outputs[0].methods[];
        .metadataKey == "SERVICE_FIND_BY"
        and .signature == "Optional<Book> findByAuthorId(Long authorId)"
        and .options.by_fields == ["authorId"])
' "$reports/explain.json" >/dev/null
grep -F 'Optional<Book> findByAuthorId(Long authorId)' "$reports/explain.md"
diff -r "$temporary/generated" "$output"
mvn -B -ntp jomon:generate -Poptional-single-result -Djomon.check=true

mvn -B -ntp jomon:explain -Poptional-single-result -Djomon.entity=Loan \
    -Djomon.layers=repository -Djomon.singleResult=entity -Djomon.extendedQueries=true >"$log"
jq -e '
    .settings.singleResult == "entity" and .settings.extendedQueries
    and any(.entities[0].outputs[0].methods[]; .metadataKey == "FIND_FIRST_BY")
' "$reports/explain.json" >/dev/null

if mvn -B -ntp jomon:generate -Djomon.singleResult=unknown >"$log" 2>&1; then
    echo "Generation accepted an unknown single-result setting" >&2
    exit 1
fi
grep -F "Invalid <singleResult> value 'unknown'. Accepted values: entity, optional." "$log"
