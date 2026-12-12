# Jomon Weaver

An opinionated source code builder for Spring Data JPA. The same entity sources and metadata produce the same Java sources whoever runs the generator.

The plugin generates Repository interfaces, Service interfaces, Service implementations, and Response classes from Java entities in a package ending in `.domain`. Give each entity an `@Id` field, directly or through superclass sources in the same directory and package. Place optional `<Entity>Repository.txt` declarations beside the entity source. The current metadata support covers `SERVICE_FIND_BY`, `SERVICE_FIND_ONE_BY` with equality, negation and null predicates, EntityGraph combinations with to-one and collection associations and nested paths, and `SERVICE_PAGINATION` with equality and null filters. Enable pagination search with a boolean or field list in `searchable_fields`. Use `SEARCHABLE_FIELDS` to configure the default string fields.

Repository metadata also supports direct `FIND_BY` and `PAGINATION` instructions, and `SERVICE_PAGINATION_COMBINATIONS` for expanding filters. List queries support `FIND_ALL`, `SERVICE_FIND_ALL`, `FIND_ALL_IN`, and `SERVICE_FIND_ALL_IN`, including EntityGraph and sort options.

Use `SEARCHABLE_FIELDS_OPTIONS.exclusion` to omit fields from default searches. An explicit field list on a query selects its own search fields.

The plugin warns about v2 compatibility instructions that have no effect on Repository generation, including `FETCH_PAGE` and `SERVICE_FIND_BY.is_nulls`.

Pass `-Djomon.extendedQueries=true` to generate `EXISTS_BY`, `COUNT_BY`, `DELETE_BY`, `FIND_ONE_BY`, `FIND_FIRST_BY`, and `MAX`. Use the same setting for generation and drift checks.

Metadata rejects duplicate JSON keys, undeclared list-query filter fields, and the legacy `ordered` key. Fix the metadata before generating code.

## Entity input rules

Use `fetch = FetchType.LAZY` on `@ManyToOne` and `@OneToOne` associations. Their JPA default is EAGER. Explicit EAGER is also rejected on `@OneToMany` and `@ManyToMany`, which default to LAZY. Lazy associations are required so that response field selection can avoid fetching unrelated values.

Put metadata in either the Entity's `/* [REPOSITORY] {…} [/REPOSITORY] */` comment or a JSON file with the same base name beside it, such as `Book.json` beside `Book.java`. Write the same JSON object without the comment markers and use only one source per Entity. Both sources use the same validation and supply the metadata for the Repository and any enabled Service, Response, and ServiceImpl outputs. Check mode reads the same metadata and compares those outputs, so changes to the JSON file can cause a drift failure.

### Validate metadata with JSON Schema

Use the [metadata schema](schema/jomon-metadata.schema.json) for the JSON object in either form. In a sidecar file, add this optional key to associate your editor with the canonical schema when it is hosted.

```json
{
  "$schema": "https://jomon-weaver.kurashina.jp/schema/jomon-metadata.schema.json"
}
```

You can also associate the local schema file in your editor. The generator ignores `$schema` in both forms and checks Java-specific details such as whether fields exist.

### Edit the inputs for generated files

Every generated Java file starts with a do-not-edit notice. For a layer file, the notice lists the Entity, metadata, and any superclass or insertion files it used. Edit the listed inputs and run `mvn generate-sources`. For a support helper, rerun generation. The notice also states that the generated code is covered by the [Generated Code Exception](GENERATED-CODE-EXCEPTION.md), and you may remove the notice.

## Select response fields with `@QueryFields`

When generating the Response layer, include Spring MVC (`spring-webmvc` and its `spring-web` dependency, or Spring Boot's MVC starter). Keep `<root>.support` in your application's component scan. The generated configurer adds a resolver alongside existing MVC configuration.

In your own controller, import `QueryFields` from `<root>.support` and pass the resolved list to the generated Service:

```java
@GetMapping("/book")
BookResponse book(@QueryFields List<String> fields) {
    return books.findByAuthorId(20L, fields);
}
```

`GET /book?fields=id,title,author[id,name]` selects `id`, `title`, `author.id`, and `author.name`. Nested brackets are supported. For example, `@QueryFields(excluding = "author.books")` prevents clients from selecting that path and its descendants, which can avoid expanding a large collection. Adding `.*` has the same effect. Invalid bracket syntax and explicit selections with no fields remaining after exclusions return HTTP 400.

`excluding` limits the paths clients can select. It is not access control. Selecting a parent path can still return its default properties. Put any field that must never be returned in `RESPONSE.exclusions` in the metadata of the Entity that declares it, so the generated Response has no such property.

## Choose which layers to generate

The default generates all four layers. To generate a subset, set `<layers>` inside the plugin's `<configuration>`. Use the case-sensitive names `repository`, `service`, `serviceImpl`, and `response`.

```xml
<layers>repository,service,response</layers>
```

You can also list the same names as elements.

```xml
<layers>
  <layer>repository</layer>
  <layer>service</layer>
  <layer>response</layer>
</layers>
```

Use `-Djomon.layers=repository,service,response` to override the POM for a run. Unknown names fail generation with the list of accepted names.

- `service` requires each Entity's Response class.
- `serviceImpl` requires each Entity's Repository, Service, and Response types.
- `repository` and `response` have no dependencies on the other layers.

You can omit a required layer if its types are declared in your project's Java compile sources. For example, when generating `service` for `Book`, you can supply `example.library.resource.BookResponse` yourself. The error for a missing type names the Entity, the layer to add, and the fully qualified type you can supply instead.

The plugin generates only the helpers used by the selected layers in `<root>.support`, where `<root>` is the Entity package without its final `.domain` segment. Entities under the same root share one set of helpers. Use the same layer selection and `jomon.extendedQueries` setting for generation and drift checks.

## Choose the Repository return type for single results

Omit `<singleResult>` or set `<singleResult>entity</singleResult>` to return the Entity from generated single-result Repository queries by default. Set `<singleResult>optional</singleResult>` for an `Optional<Entity>` default. Maven's `-Djomon.singleResult=optional` overrides the POM for a run.

A single-Entity lookup instruction can override the default with the JSON boolean `"optional": true` or `"optional": false`. The method-level setting takes precedence, so `"optional": false` still returns the Entity when the project uses `<singleResult>optional</singleResult>`. Omit the key to use the global setting. The key is supported by `FIND_BY`, `SERVICE_FIND_BY`, `SERVICE_FIND_ONE_BY`, `FIND_ONE_BY`, and `FIND_FIRST_BY`.

Service signatures are the same in all configurations. Service methods returning an Entity or Response return `null` when no row matches. Methods supplied by Spring Data or inserted from your own source keep their declared types.

## Explain generation

Run `mvn jomon:explain` to list the generated method signatures and the metadata instructions that produced them. Add `-Djomon.entity=Book` to show only one Entity. The report uses the same `layers`, `singleResult`, and `jomon.extendedQueries` settings as generation.

The goal prints Markdown and writes `target/jomon/explain/explain.md` and `target/jomon/explain/explain.json` (under the Maven build directory if customized). JSON schema version 1 includes the effective settings and each Entity's layer outputs, method signatures, metadata keys, and options. For each single-Entity Repository lookup, `singleResultSource` says whether `global` or `local` determined its return type. The goal does not modify generated Java, and check mode ignores the reports.

## Try the synthetic fixture

Generated Responses and Service implementations use the JPA static metamodel produced by Hibernate's annotation processor. Use JDK 21 and Maven 3.9.9. From the repository root:

```sh
mvn install
mvn -f fixtures/repository/pom.xml clean compile
mvn -f fixtures/repository/pom.xml jomon:generate -Djomon.check=true
mvn -f fixtures/repository/pom.xml clean compile -Djomon.layers=repository
```

The fixture POM binds `generate` to `generate-sources`. The plugin registers `target/generated-sources/jomon` as a compile source root. Check mode reports missing, changed, or unexpected files for the selected outputs and their helpers. Run `clean compile` when changing the layer selection or removing an Entity to clear files generated by the previous configuration.

## License

Jomon Weaver is licensed under the [Apache License, Version 2.0](LICENSE).

Code generated by Jomon Weaver, including generated support classes, may be freely used, modified, and distributed under licensing terms of your choice, including commercial and proprietary terms. You are not required to include Jomon Weaver's LICENSE, NOTICE, or copyright notices in your application solely because it contains generated code. See the [Jomon Weaver Generated Code Exception](GENERATED-CODE-EXCEPTION.md) for the full terms.

Third-party materials and user-provided input remain subject to their respective rights and licenses.
