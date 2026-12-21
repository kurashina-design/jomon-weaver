# Changelog

All notable changes to Jomon Weaver are recorded here.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/). While the version is 0.x, a minor version may contain breaking changes, including changes to the generated code and the metadata format; they are listed under **Changed** or **Removed**.

## [Unreleased]

### Changed

- `Pagination` now follows Spring Data's `Page`. Its fields are `content`, `number` (zero-based, as in the request), `size`, `totalElements`, `totalPages`, `hasNext`, `hasPrevious`, and `sort`. `content` is always present, and `sort` is absent when the page is unsorted.
- Generated Service implementations build the response with `Pagination.of(page, content)`.
- Search takes one `query` parameter in Repository methods instead of one parameter per searched field, and a null, empty, or blank term no longer filters. Before, a null term matched no rows, and an empty term dropped rows whose searched fields were all null.
- Search matches the term literally: the Service trims it and escapes `%`, `_`, and `!` with the generated `SearchTerms.contains`, and the query uses `ESCAPE '!'`.
- A filter field named `query` together with `searchable_fields` is rejected with the file name, because the search term uses that name.
- `@QueryFields(excluding = …)` now also applies to the default fields: when the request has no `fields`, when it selects `ALL`, and when it selects a parent path such as `author`. Before, `fields=author` still returned an excluded `author.internalNote`. The resolved list carries the exclusions as entries starting with `-`, and is no longer null when the request has no `fields` but the endpoint declares exclusions. A selected path starting with `-` returns HTTP 400.
- Generated Response classes take the excluded fields in `rawConstructor` and `rootFieldsConstructor`, using the new `ResponseField.getExcludedFields()` and `ResponseFieldUtils.ignoring`.

- `entity_graphs` on `SERVICE_FIND_BY`, `SERVICE_FIND_ALL`, and `SERVICE_FIND_ALL_IN` is rejected with the file, line, and a suggested fix, and the schema no longer allows it. Before, most settings removed Repository methods that the generated Service implementation calls, so the project did not compile, and a path list on `SERVICE_FIND_ALL_IN` was ignored. Use `entity_graphs` on `FIND_BY`, `FIND_ALL`, or `FIND_ALL_IN` to choose Repository variants.

### Removed

- The `Pagination` fields `currentPageNumber`, `perPage`, `nextPageNumber`, `prevPageNumber`, `offset`, `empty`, `sortAbs`, `sortMap`, `currentNumberOfElements`, `currentNumberOfElementsMap`, `q`, and `fields`. Use `number`, `size`, `hasNext`, and `hasPrevious` instead, and compute positions from `number` and `size`.
- The generated `PaginationHelper` and `CurrentNumberOfElementsMap` helpers.
- When pagination instructions search different fields, the unfiltered search variants of `fetchPageOfIds` and of the ID reload methods are no longer generated: with a single search parameter, their signatures would be identical.

### Fixed

- A duplicate key in the metadata now reads `<file>:<line>: duplicate key "FIND_BY"; keep one key and merge or remove the duplicate values.` once. Before, Maven printed the JSON parser's message, with its internal option names, a second time. Other JSON syntax errors start with `invalid JSON:` and are also printed once.

## [0.1.0]

The first release.

### Added

- The `jomon:generate` goal, which reads JPA entities and a JSON metadata object beside each one, and writes Repository interfaces, Service interfaces, Service implementations, and Response classes. Queries are plain JPQL; the Criteria API is not used.
- Layer selection with `<layers>`, and helpers generated into `<root>.support`, so generated code depends on no Jomon Weaver library at run time.
- Response field selection with `@QueryFields`, which loads only the associations the client asks for, and `RESPONSE.exclusions` for fields that must never be returned.
- Two-step paging with associations: a page of IDs, then the entities with the selected entity graph.
- Check mode (`-Djomon.check=true`), which fails the build when the generated code no longer matches its input.
- The `jomon:explain` goal, which writes the effective settings and each generated method's origin as Markdown and JSON.
- A JSON Schema for the metadata, published at `https://jomon-weaver.kurashina.jp/schema/jomon-metadata.schema.json`.
- Diagnostics that name the file, the line, and a fix for invalid entities and metadata.

[Unreleased]: https://github.com/kurashina-design/jomon-weaver/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/kurashina-design/jomon-weaver/releases/tag/v0.1.0
