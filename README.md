# Jomon Weaver

**An opinionated source code builder for Spring Data JPA.**
**Same conventions, whoever writes the code — human or AI.**

Jomon Weaver is a Maven plugin. It reads your JPA entities and a short JSON metadata object beside each one, and writes Repository interfaces, Service interfaces, Service implementations, and Response classes. The queries are plain JPQL that you can read. The same input always produces the same Java sources, and a check mode fails the build when the generated code drifts from its input.

> **Status:** 0.x. The first release, 0.1.0, is available from Maven Central. Breaking changes can still happen in minor versions before 1.0.0.

## Why Jomon Weaver

Write code with less effort, and get code that runs fast.

An API server in Java should be fast, but writing fast data access by hand every time is tiring. Jomon Weaver fixes the way to write it as a set of conventions and leaves the writing to a generator.

- **Readable first.** People and AI agents read generated code. Jomon Weaver prefers code whose behavior you can see by reading it over code that is short.
- **Verbose is fine.** The generator does the typing. A form that would be too repetitive to write by hand is acceptable when it is easier to read and faster to run. Noise that carries no meaning is not.
- **Touch the database only as much as needed.** Do not read what the client did not ask for, and read what it did ask for in as few queries as possible.

### No Criteria API

The project started from giving up on the Criteria API. Criteria queries keep the number of methods small, but they are hard to read, you cannot see the actual query until it runs, and they are tiring to write and to change.

Jomon Weaver takes the opposite path. It generates one readable JPQL method for each combination of search conditions. The output is long, but the generator writes it, and a reader can see which method runs which query.

### Read only what the client asks for

Clients usually need part of the data: IDs and names for a list, related records for a detail view. With Jomon Weaver, the client chooses with a query parameter such as `fields=id,title,author[id,name]`.

- Associations that were not requested are not loaded. No query is issued for them.
- Requested associations are loaded together with `@EntityGraph`, so there is no N+1 query per row.
- The Response contains only the requested fields, so JSON conversion and transfer also shrink.

Choosing fields on the client, for example with a `pick` option of a fetch helper, happens after the server has already read, converted, and sent everything. Only the server can avoid the database work. GraphQL solves the same problem with a new schema and server runtime; `fields=` does it in a plain REST API with one query parameter.

This only works when associations are lazy, so **every association must be declared with `fetch = FetchType.LAZY`, and generation fails otherwise.** The generated code keeps that promise: it copies association fields into Responses only when they were requested, and it serializes Responses, not entities, so Jackson does not walk into unrequested associations.

### Two-step paging with associations

Fetch-joining a collection while paging makes Hibernate page in memory: it loads every matching row and cuts the page afterwards. Generated pagination reads in two steps instead:

1. Fetch one page of matching IDs, with a light query that the database pages.
2. Load the entities for those IDs, with the requested associations, in one query.

## What it is, and what it is not

- It **is** a tool for keeping the layers under a REST API in one consistent shape.
- It **is not** a general-purpose generator that adapts to any coding style. Use it if you agree with the conventions above.
- It **does not** generate controllers. You write them, and call the generated Services.

## Example

An entity in a package ending in `.domain`:

```java
package example.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
@lombok.Getter
public class Book {
    @Id
    private Long id;
    private String title;
    private String genre;
    @Column(name = "author_id", insertable = false, updatable = false)
    private Long authorId;
    private String publishedAt;
    @ManyToOne(fetch = FetchType.LAZY)
    private Author author;
    @ManyToOne(fetch = FetchType.LAZY)
    private Publisher publisher;
}
```

The `author` association writes the `author_id` column, and the read-only `authorId` field reads the same column, so queries can filter by the ID without a join.

Its metadata, in `Book.json` beside `Book.java`:

```json
{
    "ENTITY_GRAPH_FIELDS": ["publisher", "author"],
    "SEARCHABLE_FIELDS": ["title", "genre"],
    "SERVICE_FIND_BY": [{"by_fields": ["authorId"]}],
    "SERVICE_FIND_ALL": [
        {"by_fields": ["authorId"], "searchable_fields": ["title", "genre"], "sort": true}
    ],
    "SERVICE_PAGINATION": [{"by_fields": ["genre"], "searchable_fields": true}]
}
```

Part of the generated `BookRepository`:

```java
@Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
Book findByAuthorId(Long authorId);

@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
@Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (:query IS NULL OR :query = '' OR a.title LIKE CONCAT('%', :query, '%') ESCAPE '!' OR a.genre LIKE CONCAT('%', :query, '%') ESCAPE '!')")
List<Book> findAllWithAuthorByAuthorId(Long authorId, String query, Sort sort);

@Query("SELECT a.id FROM Book a WHERE (a.genre = :genre) AND (:query IS NULL OR :query = '' OR a.title LIKE CONCAT('%', :query, '%') ESCAPE '!')")
Page<Long> fetchPageOfIdsByGenre(Pageable pageable, String genre, String query);
```

Part of the generated `BookService`:

```java
BookResponse findByAuthorId(Long authorId, List<String> fieldList);

Book findByAuthorId(Long authorId);

List<BookResponse> findAllByAuthorId(Long authorId, String query, List<String> fieldList, List<String> sortList);

Pagination<BookResponse> paginationByGenre(Pageable pageable, String genre, String query, List<String> fieldList);
```

A single-result lookup usually comes in two overloads with the same name. The one with `fieldList` returns the Response, for controllers. The one without it returns the entity, for other services that need it. The Service implementation picks the Repository method that loads exactly the associations in `fieldList`. A `sortList` entry is a field name, with a leading `-` for descending order.

`query` searches every field in `searchable_fields` for the text, and a row matches when any of them contains it. A null, empty, or blank `query` does not filter at all, so omitting the parameter returns every row, including rows whose searched fields are null. The Service trims the text and matches `%` and `_` literally. A Repository method takes the same single `query` parameter; when you call it directly, pass the text through `SearchTerms.contains` from `<root>.support` to get the same matching. Paging follows Spring Data: the Service takes a `Pageable`, and the `Pagination` it returns counts pages from zero, as the request does. A controller passes Spring's `Pageable` through unchanged:

```java
@GetMapping("/books")
Pagination<BookResponse> books(Pageable pageable, @RequestParam String genre,
        @RequestParam(required = false) String query, @QueryFields List<String> fields) {
    return books.paginationByGenre(pageable, genre, query, fields);
}
```

`GET /books?genre=history&page=1&size=10&sort=title` returns the second page:

```json
{
  "content": [{"id": 11, "title": "…"}],
  "number": 1,
  "size": 10,
  "totalElements": 45,
  "totalPages": 5,
  "hasNext": true,
  "hasPrevious": true,
  "sort": "title"
}
```

`number`, `size`, `totalElements`, and `totalPages` mean what they mean in Spring Data's `Page`. `number` is zero-based like the `page` parameter, so show `number + 1` to people, and the items on the page are numbers `number * size + 1` to `number * size + content.length`. `sort` is written like a `sortList` entry, with `-` for descending order, and is absent when the page is unsorted. `content` is always present, even when empty. Leave `spring.data.web.pageable.one-indexed-parameters` off: it makes the request count pages from one while `number` still counts from zero.

The complete input and output are in [`fixtures/repository`](fixtures/repository): the entities and metadata in `input/library`, and the expected Java sources for each layer in the `expected*` folders.

## Requirements

- JDK 21 and Maven 3.9
- Spring Data JPA with Hibernate. The runtime tests use Spring Boot 4.0.9.
- Hibernate's annotation processor (`hibernate-processor`) for the JPA static metamodel, which generated Responses and Service implementations use
- Lombok and Jackson, which the generated code uses
- Spring MVC, when you generate the Response layer

## Getting started

Put your entities in a package ending in `.domain`, such as `example.library.domain` in `src/main/java/example/library/domain`. Use this `pom.xml` to generate and compile all four layers with Spring Boot and H2. Put both Lombok and Hibernate on the annotation processor path so the build generates getters and the JPA static metamodel.

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.0.9</version>
    <relativePath/>
  </parent>
  <groupId>example.library</groupId>
  <artifactId>library-example</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <properties>
    <java.version>21</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
      <groupId>com.h2database</groupId>
      <artifactId>h2</artifactId>
      <scope>runtime</scope>
    </dependency>
    <dependency>
      <groupId>org.projectlombok</groupId>
      <artifactId>lombok</artifactId>
      <scope>provided</scope>
    </dependency>
  </dependencies>
  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <configuration>
          <annotationProcessorPaths>
            <path>
              <groupId>org.projectlombok</groupId>
              <artifactId>lombok</artifactId>
              <version>${lombok.version}</version>
            </path>
            <path>
              <groupId>org.hibernate.orm</groupId>
              <artifactId>hibernate-processor</artifactId>
              <version>${hibernate.version}</version>
            </path>
          </annotationProcessorPaths>
        </configuration>
      </plugin>
      <plugin>
        <groupId>jp.kurashina</groupId>
        <artifactId>jomon-weaver-maven-plugin</artifactId>
        <version>0.1.0</version>
        <configuration>
          <entityDirectory>${project.basedir}/src/main/java/example/library/domain</entityDirectory>
        </configuration>
        <executions>
          <execution>
            <phase>generate-sources</phase>
            <goals><goal>generate</goal></goals>
          </execution>
        </executions>
      </plugin>
    </plugins>
  </build>
</project>
```

Build the project:

```sh
mvn clean compile
```

The plugin writes the code to `target/generated-sources/jomon` and registers that folder as a compile source root. Run `clean compile` when you change the layer selection or remove an entity, so files generated by the previous configuration are cleared.

To fail CI when the generated code no longer matches its input:

```sh
mvn jomon:generate -Djomon.check=true
```

Check mode reports missing, changed, or unexpected files for the selected outputs and their helpers, and does not rewrite anything. Use the same settings for generation and checks.

## Entities

- Give each entity an `@Id` field, declared directly or in a superclass whose source is in the same directory and package.
- Use `fetch = FetchType.LAZY` on `@ManyToOne` and `@OneToOne` associations, whose JPA default is EAGER. Explicit EAGER is also rejected on `@OneToMany` and `@ManyToMany`. The error names the file, the line, and the field to fix.
- To look up by a related ID, declare the ID as its own field beside the association, and use the field name in the metadata. Give the ID field the association's column name and make it read-only. Without the matching name, Hibernate refuses two mappings of one column, or creates two columns. If you do not look up by the related ID, leave the ID field out.

```java
@ManyToOne(fetch = FetchType.LAZY)
private Author author;

@Column(name = "author_id", insertable = false, updatable = false)
private Long authorId;
```

## Metadata

Put the metadata in either a JSON file with the same base name beside the entity, such as `Book.json` beside `Book.java`, or a `/* [REPOSITORY] {…} [/REPOSITORY] */` comment in the entity. Both hold the same JSON object, and both use the same validation. Use only one per entity.

Validate the metadata with the [JSON Schema](schema/jomon-metadata.schema.json). Each key in the schema has a description of what it generates. In a JSON file, you can add this optional key so that editors find the schema once it is hosted:

```json
{
  "$schema": "https://jomon-weaver.kurashina.jp/schema/jomon-metadata.schema.json"
}
```

The generator ignores `$schema`, and checks the details that only the Java sources can tell, such as whether a field exists.

To check metadata files from the command line, download the schema and run a JSON Schema validator, such as [Ajv CLI](https://github.com/ajv-validator/ajv-cli) with Node.js:

```sh
curl -sO https://jomon-weaver.kurashina.jp/schema/jomon-metadata.schema.json
npx ajv-cli@5 validate --spec=draft2020 --strict=false \
  -s jomon-metadata.schema.json -d "src/main/java/com/example/library/domain/*.json"
```

It prints `valid` or `invalid` with the failing path for each file. A schema validator cannot see duplicate keys, because the JSON parser keeps only the last one; the generator reports them.

The main instructions:

- `SERVICE_FIND_BY`, `SERVICE_FIND_ONE_BY`: single-result lookups, with equality, negation, and null conditions
- `SERVICE_FIND_ALL`, `SERVICE_FIND_ALL_IN`: list queries, with optional sorting
- `SERVICE_PAGINATION`, `SERVICE_PAGINATION_COMBINATIONS`: pagination with equality and null filters, and expansion of filter combinations
- `FIND_BY`, `FIND_ALL`, `FIND_ALL_IN`, `PAGINATION`: the same queries in the Repository only
- `ENTITY_GRAPH_FIELDS`: associations, including nested paths, that queries can load with `@EntityGraph`
- `SEARCHABLE_FIELDS`, `SEARCHABLE_FIELDS_OPTIONS.exclusion`: the string fields searched with `LIKE` by default. Set `searchable_fields` on a query to `true` for the defaults, or to a list of its own fields.
- `RESPONSE`: Response options, such as `exclusions` for fields that must never be returned

Pass `-Djomon.extendedQueries=true` to also generate `EXISTS_BY`, `COUNT_BY`, `DELETE_BY`, `FIND_ONE_BY`, `FIND_FIRST_BY`, and `MAX`.

The generator rejects duplicate JSON keys, list-query filter fields that the entity does not declare, `entity_graphs` on `SERVICE_FIND_BY`, `SERVICE_FIND_ALL`, and `SERVICE_FIND_ALL_IN` (the Service needs every graph variant to serve any field list; use the Repository instruction to choose variants), and the legacy `ordered` key, with the file, line, and a suggested fix. It warns about legacy instructions that have no effect, such as `FETCH_PAGE` and `SERVICE_FIND_BY.is_nulls`.

## Generated files

Every generated Java file starts with a do-not-edit notice. For a layer file, the notice lists the entity, metadata, superclass, and insertion files it was generated from. Edit those inputs and run `mvn generate-sources`. Helpers say to rerun generation. The notice also says that the generated code is covered by the [Generated Code Exception](GENERATED-CODE-EXCEPTION.md); you may remove it.

For code the metadata cannot express, put hand-written members in `<Entity>Repository.txt`, `<Entity>Service.txt`, `<Entity>ServiceImpl.txt`, or `<Entity>Response.txt` beside the entity. They are inserted into the generated class on every run.

Generated code does not depend on any library from this project. The helpers it uses, such as `Pagination` and `@QueryFields`, are generated into `<root>.support`, where `<root>` is the entity package without its final `.domain` segment. Entities under the same root share one set of helpers.

For entities in `com.example.library.domain`, the output looks like this. Each layer goes to a sibling package of `domain`, and the Service interface and its implementation share one package:

```text
target/generated-sources/jomon/com/example/library/
├── repository/
│   ├── AuthorRepository.java
│   └── BookRepository.java
├── service/
│   ├── AuthorService.java
│   ├── AuthorServiceImpl.java
│   ├── BookService.java
│   └── BookServiceImpl.java
├── resource/
│   ├── AuthorResponse.java
│   └── BookResponse.java
└── support/
    ├── Pagination.java
    ├── QueryFields.java
    ├── SearchTerms.java
    └── … other helpers that the generated code uses
```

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

`excluding` also applies when fields are filled in by default: when the request has no `fields`, and when a client selects a parent path such as `author`, which returns the default properties of `author`. With `excluding = "author.internalNote"`, `GET /book?fields=author` returns the author without `internalNote`. The resolver passes the exclusions on to the Service as entries starting with `-` (for example `-author.internalNote`), so pass the list on unchanged. Clients cannot send such entries: a selected path that starts with `-` returns HTTP 400.

`excluding` covers only the endpoint that declares it. Put any field that must never be returned in `RESPONSE.exclusions` in the metadata of the entity that declares it, so the generated Response has no such property and no endpoint can return it.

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

- `service` requires each entity's Response class.
- `serviceImpl` requires each entity's Repository, Service, and Response types.
- `repository` and `response` have no dependencies on the other layers.

You can omit a required layer if its types are declared in your project's Java compile sources. For example, when generating `service` for `Book`, you can supply `example.library.resource.BookResponse` yourself. The error for a missing type names the entity, the layer to add, and the fully qualified type you can supply instead.

Only the helpers used by the selected layers are generated. Use the same layer selection and `jomon.extendedQueries` setting for generation and drift checks.

## Choose the Repository return type for single results

Omit `<singleResult>` or set `<singleResult>entity</singleResult>` to return the entity from generated single-result Repository queries by default. Set `<singleResult>optional</singleResult>` for an `Optional<Entity>` default. Maven's `-Djomon.singleResult=optional` overrides the POM for a run.

A single-entity lookup instruction can override the default with the JSON boolean `"optional": true` or `"optional": false`. The method-level setting takes precedence, so `"optional": false` still returns the entity when the project uses `<singleResult>optional</singleResult>`. Omit the key to use the global setting. The key is supported by `FIND_BY`, `SERVICE_FIND_BY`, `SERVICE_FIND_ONE_BY`, `FIND_ONE_BY`, and `FIND_FIRST_BY`.

Service signatures are the same in all configurations. Service methods returning an entity or Response return `null` when no row matches. Methods supplied by Spring Data or inserted from your own source keep their declared types.

## Explain generation

Run `mvn jomon:explain` to list the generated method signatures and the metadata instructions that produced them. Add `-Djomon.entity=Book` to show only one entity. The report uses the same `layers`, `singleResult`, and `jomon.extendedQueries` settings as generation.

The goal prints Markdown and writes `target/jomon/explain/explain.md` and `target/jomon/explain/explain.json` (under the Maven build directory if customized). JSON schema version 1 includes the effective settings and each entity's layer outputs, method signatures, metadata keys, and options. For each single-entity Repository lookup, `singleResultSource` says whether `global` or `local` determined its return type. The goal does not modify generated Java, and check mode ignores the reports.

## Try the synthetic fixture

The repository contains a fictional library (`example.library`) that CI generates, compiles, compares with the expected output, and runs against H2 with Spring Boot. Use JDK 21 and Maven 3.9.9. From the repository root:

```sh
mvn install
mvn -f fixtures/repository/pom.xml clean compile
mvn -f fixtures/repository/pom.xml jomon:generate -Djomon.check=true
mvn -f fixtures/repository/pom.xml clean compile -Djomon.layers=repository
mvn -f fixtures/runtime/pom.xml clean test
```

## Versioning

Jomon Weaver follows [Semantic Versioning](https://semver.org/). A new version can change the generated code for the same input, so run generation once after upgrading and review the difference. Before 1.0.0, breaking changes are released as minor versions, as Semantic Versioning allows for 0.x. During 0.x, the maintainer and AI agents use the plugin on new projects, and fix what gets in the way, before 1.0.0.

## Contributing and support

Issues and pull requests are welcome in English or Japanese. See [CONTRIBUTING.md](CONTRIBUTING.md). The project is maintained on a best-effort basis; there is no guarantee of whether or when an issue will be addressed.

## License

Jomon Weaver is licensed under the [Apache License, Version 2.0](LICENSE). For the use of the name and logo, see [NOTICE](NOTICE).

Code generated by Jomon Weaver, including generated support classes, may be freely used, modified, and distributed under licensing terms of your choice, including commercial and proprietary terms. You are not required to include Jomon Weaver's LICENSE, NOTICE, or copyright notices in your application solely because it contains generated code. See the [Jomon Weaver Generated Code Exception](GENERATED-CODE-EXCEPTION.md) for the full terms.

Third-party materials and user-provided input remain subject to their respective rights and licenses.
