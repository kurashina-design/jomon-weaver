import { queryCollectionSearchSections } from '@nuxt/content/server'

/** The search index of one language, /search/en.json or /search/ja.json, written to a file by `nuxt generate`. */
export default defineEventHandler(async (event) => {
  const file = getRouterParam(event, 'file')
  if (file !== 'en.json' && file !== 'ja.json')
    throw createError({ statusCode: 404 })

  const docs = file === 'ja.json' ? 'docs_ja' as const : 'docs_en' as const
  return queryCollectionSearchSections(event, docs, { ignoredTags: ['style', 'pre'] })
})
