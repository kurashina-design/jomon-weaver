# Changelog

All notable changes to Jomon Weaver are recorded here.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/). While the version is 0.x, a minor version may contain breaking changes, including changes to the generated code and the metadata format; they are listed under **Changed** or **Removed**.

## [Unreleased]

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
