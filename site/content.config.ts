import { defineCollection, defineContentConfig } from '@nuxt/content'

const docs = (locale: 'en' | 'ja') => defineCollection({
  type: 'page',
  source: { include: `${locale}/docs/**`, prefix: locale === 'en' ? '/docs' : '/ja/docs' },
})

export default defineContentConfig({
  collections: {
    docs_en: docs('en'),
    docs_ja: docs('ja'),
  },
})
