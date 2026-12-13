# Security Policy

## Supported versions

Jomon Weaver is in its 0.x series. Security fixes are released for the latest minor version only.

| Version | Supported |
| --- | --- |
| 0.x (latest minor) | Yes |
| Older versions | No. Upgrade to the latest version. |

## Reporting a vulnerability

Do not report security vulnerabilities in public issues, pull requests, or discussions.

Report them with GitHub's private vulnerability reporting: open the **Security** tab of this repository and choose **Report a vulnerability**. If you cannot use it, email <security@kurashina.jp>.

Include as much of the following as you can:

- the versions of Jomon Weaver, the JDK, Maven, Spring Boot, and Hibernate;
- the entity and metadata that produce the problem, and the plugin configuration;
- the generated code involved, and the request or call that shows the problem;
- steps to reproduce it, with fictional data only;
- a suggested fix, if you have one.

## What to expect

Jomon Weaver is maintained by one person, so response times are best effort.

- We aim to acknowledge a report within 7 days.
- We will tell you whether we accept it as a vulnerability and keep you informed while we work on a fix.
- When a fix is ready, we release it to Maven Central and publish a GitHub security advisory. We credit you in the advisory unless you prefer not to be named.

Please give us reasonable time to release a fix before disclosing the issue publicly.

## Scope

In scope:

- generated code that lets request input change the structure of a query, for example through string concatenation into JPQL;
- a generated Response that returns a field listed in `RESPONSE.exclusions`, or an association the client did not select, when `@QueryFields` is used as documented;
- the plugin reading files outside the project, or writing files outside its output folders (`target/generated-sources/jomon` and `target/jomon/`);
- the GitHub Actions workflows in this repository and the website at <https://jomon-weaver.kurashina.jp>.

Out of scope:

- access control, authentication, and input validation in your own controllers, which Jomon Weaver does not generate;
- fields that your metadata does not exclude, and data that your entities map;
- vulnerabilities in Spring, Hibernate, Jackson, Lombok, or other dependencies; report those to their projects;
- changes you make to generated files, which the generated code notice asks you not to edit.
