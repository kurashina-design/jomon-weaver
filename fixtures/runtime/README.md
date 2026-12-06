# Library runtime tests

Run this fixture with JDK 21. From the Jomon Weaver repository root:

```sh
mvn install
mvn -f fixtures/runtime/pom.xml clean test
```

The runtime fixture regenerates all four layers and their helpers from the synthetic library entities. Spring Boot uses H2 in memory, creates the schema from the entities, and validates the generated repositories at startup. Test data is created inside the tests. Hibernate quotes fixture identifiers for H2.

The tests exercise one-result lookup, lists, ascending and descending sorting, keyword search, Response field selection, and two-stage pagination. The pagination test also checks SQL order, total elements, and the rows on both pages.
