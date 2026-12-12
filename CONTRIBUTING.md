# Contributing to Jomon Weaver

Thank you for considering a contribution. Issues and pull requests are welcome in English or Japanese.

Before starting a large change, such as a change to the generated code or the metadata format, open an issue to agree on the scope. Keep each pull request to one purpose.

## Licensing of contributions

Jomon Weaver is licensed under the [Apache License, Version 2.0](LICENSE), with an additional permission for generated code in [GENERATED-CODE-EXCEPTION.md](GENERATED-CODE-EXCEPTION.md).

By intentionally submitting a contribution for inclusion in Jomon Weaver, you agree to license your contribution under the Apache License, Version 2.0, together with the additional permissions described in GENERATED-CODE-EXCEPTION.md. You confirm that you have the necessary rights and authority to submit your contribution under these terms.

The project does not require a Contributor License Agreement (CLA) or a Developer Certificate of Origin (DCO) sign-off. You keep the copyright in your contribution. Contributions are recorded in the repository history, and the copyright notice in `NOTICE` names only the project's copyright holder. See the [Kurashina Design open source policy](https://github.com/kurashina-design/.github/blob/main/OPEN_SOURCE_POLICY.md) for the shared principles.

If you copy or adapt code from another open source project, keep its original copyright notice and license text at the top of each affected file, and mention it in the pull request.

## Making changes

- Use only fictional data in fixtures and tests.
- When a change alters generated code, update the expected output under `fixtures/` in the same pull request and explain why the output changed.
- Run the checks in the README's "Try the synthetic fixture" section before opening a pull request.
- Update the website documentation in `site/content/en` and `site/content/ja` together.

## Pull requests

- Describe what changed and why, and link the related issue.
- Do not change the version number. The maintainer sets it when releasing.
- Do not add AI tool attribution lines (such as `Co-Authored-By: Claude` or "Generated with …") to commits, tags, or pull requests, and do not commit under an AI tool's identity.

## Reporting security issues

Do not report security vulnerabilities in public issues. Use GitHub's private vulnerability reporting from the repository's **Security** tab.
