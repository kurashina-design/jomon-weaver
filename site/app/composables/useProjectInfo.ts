const repository = 'https://github.com/kurashina-design/jomon-weaver'

export const projectInfo = {
  repository,
  links: {
    github: repository,
    mavenCentral: 'https://central.sonatype.com/artifact/jp.kurashina/jomon-weaver-maven-plugin',
    changelog: `${repository}/blob/main/CHANGELOG.md`,
    issues: `${repository}/issues`,
    security: `${repository}/security/policy`,
    contributing: `${repository}/blob/main/CONTRIBUTING.md`,
    license: `${repository}/blob/main/LICENSE`,
    exception: `${repository}/blob/main/GENERATED-CODE-EXCEPTION.md`,
  },
} as const

/** The plugin's Maven coordinates and Java release from pom.xml, and the latest released version from CHANGELOG.md, read at build time. */
export function usePluginInfo() {
  return useRuntimeConfig().public.plugin as {
    groupId: string
    artifactId: string
    version: string
    java: string
  }
}
