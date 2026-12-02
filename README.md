# Jomon Weaver

An opinionated source code builder for Spring Data JPA. The same entity sources and metadata produce the same Repository interfaces whoever runs the generator.

This development snapshot generates Repositories from Java entities in a package ending in `.domain`. Give each entity an `@Id` field, directly or through superclass sources in the same directory and package. Place optional `<Entity>Repository.txt` declarations beside the entity source. The current metadata support covers `SERVICE_FIND_BY`, `SERVICE_FIND_ONE_BY` with equality, negation and null predicates, EntityGraph combinations with to-one and collection associations and nested paths, and `SERVICE_PAGINATION` with equality and null filters. Enable pagination search with a boolean or field list in `searchable_fields`. Use `SEARCHABLE_FIELDS` to configure the default string fields.

Repository metadata also supports direct `FIND_BY` and `PAGINATION` instructions, and `SERVICE_PAGINATION_COMBINATIONS` for expanding filters. List queries support `FIND_ALL`, `SERVICE_FIND_ALL`, `FIND_ALL_IN`, and `SERVICE_FIND_ALL_IN`, including EntityGraph and sort options.

Use `SEARCHABLE_FIELDS_OPTIONS.exclusion` to omit fields from default searches. An explicit field list on a query selects its own search fields.

The plugin warns about v2 compatibility instructions that have no effect on Repository generation, including `FETCH_PAGE` and `SERVICE_FIND_BY.is_nulls`.

Pass `-Djomon.extendedQueries=true` to generate `EXISTS_BY`, `COUNT_BY`, `DELETE_BY`, `FIND_ONE_BY`, `FIND_FIRST_BY`, and `MAX`. Use the same setting for generation and drift checks.

For migration from Python v2, pass `-Djomon.v2Compatibility=true`. The plugin warns when it uses the last value of duplicate JSON keys, drops a missing list-query filter field, or ignores the legacy `ordered` option. Dropping a filter may broaden results. Review the warnings and use the same setting for generation and drift checks during migration.

## Try the synthetic fixture

Pass `-Djomon.services=true` to generate Service interfaces alongside Repositories. Supply the Response types referenced by the generated interfaces and, for pagination, `jp.kurashina.commons.resource.Pagination`. The synthetic fixture provides compile-only stand-ins in `fixtures/repository/compile-stubs`.

Use JDK 21 and Maven 3.9.9. From the repository root:

```sh
mvn install
mvn -f fixtures/repository/pom.xml clean compile
diff -r fixtures/repository/expected/library fixtures/repository/target/generated-sources/jomon
mvn -f fixtures/repository/pom.xml jomon:generate -Djomon.check=true
```

The [fixture POM](fixtures/repository/pom.xml) binds `generate` to `generate-sources` and points it at a directory of entity source files. The plugin registers `target/generated-sources/jomon` as a compile source root. Check mode compares existing output and reports missing, changed, or unexpected Repository files. To rebuild after removing an entity, run `clean compile`.
