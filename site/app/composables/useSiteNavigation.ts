import type { ContentNavigationItem } from '@nuxt/content'

/** The docs collection for the current locale. */
export function useDocsCollection() {
  const { locale } = useI18n()
  return computed(() => (locale.value === 'ja' ? 'docs_ja' : 'docs_en') as 'docs_en' | 'docs_ja')
}

export async function useSiteNavigation() {
  const { locale } = useI18n()
  const docs = useDocsCollection()

  const { data: docsTree } = await useAsyncData(
    () => `docs-navigation-${locale.value}`,
    () => queryCollectionNavigation(docs.value),
  )

  // The docs live in one "docs" folder; show its pages without the folder level.
  function findDocs(items: ContentNavigationItem[] = []): ContentNavigationItem[] {
    for (const item of items) {
      if (item.path.endsWith('/docs'))
        return item.children ?? []
      const found = findDocs(item.children)
      if (found.length)
        return found
    }
    return []
  }

  const docsNavigation = computed(() => findDocs(docsTree.value ?? []))
  return { docsNavigation }
}

/** Let long titles wrap in the side navigation instead of being cut off. */
export const navigationUi = { linkTitle: 'whitespace-normal overflow-visible text-clip' }
