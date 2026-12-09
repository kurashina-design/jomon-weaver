const repository = 'https://github.com/kurashina-design/jomon-weaver'

export const projectInfo = {
  repository,
  links: {
    github: repository,
    issues: `${repository}/issues`,
  },
} as const

/** The plugin's Maven coordinates and Java release, read from pom.xml at build time. */
export function usePluginInfo() {
  return useRuntimeConfig().public.plugin as {
    groupId: string
    artifactId: string
    version: string
    java: string
  }
}
