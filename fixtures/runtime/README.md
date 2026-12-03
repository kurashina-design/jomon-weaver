# Library runtime tests

Run this fixture locally with JDK 21 and `jp.kurashina:common-utils:4.0.9` from the commons `boot4` branch installed in Maven's local repository. From the Jomon Weaver repository root:

```sh
mvn install
mvn -f fixtures/runtime/pom.xml clean test
```

The runtime fixture regenerates all four layers from the synthetic library entities. Spring Boot uses H2 in memory, creates the schema from the entities, and validates the generated repositories at startup. The fixture uses the installed commons artifact, with its real `PaginationHelper`, and creates its data inside the tests. Hibernate quotes fixture identifiers for H2.

The tests exercise one-result lookup, lists, ascending and descending sorting, keyword search, Response field selection, and two-stage pagination. The pagination test also checks SQL order, total elements, and the rows on both pages.
