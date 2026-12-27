import { readFileSync } from 'node:fs'

const baseURL = process.env.NUXT_APP_BASE_URL || '/'
const siteOrigin = process.env.SITE_ORIGIN || 'https://jomon-weaver.kurashina.jp'
const langs: ('java' | 'xml' | 'json' | 'bash' | 'http')[] = ['java', 'xml', 'json', 'bash', 'http']

// Facts about the plugin, read from its POM at build time so the site never
// shows coordinates or a Java release that the build does not declare.
const pom = readFileSync(new URL('../pom.xml', import.meta.url), 'utf8')
const pomValue = (tag: string) => {
  const value = pom.match(new RegExp(`<${tag}>([^<]+)</${tag}>`))?.[1]
  if (!value)
    throw new Error(`pom.xml has no <${tag}>`)
  return value
}

// The site documents the latest published release, not the development
// version in pom.xml: the newest version heading in CHANGELOG.md.
const changelog = readFileSync(new URL('../CHANGELOG.md', import.meta.url), 'utf8')
const releasedVersion = changelog.match(/^## \[(\d+\.\d+\.\d+)\]/m)?.[1]
if (!releasedVersion)
  throw new Error('CHANGELOG.md has no released version heading')

export default defineNuxtConfig({
  compatibilityDate: '2026-11-01',
  modules: ['@nuxt/ui', '@nuxt/content', '@nuxtjs/i18n'],
  css: ['~/assets/css/main.css'],
  devtools: { enabled: false },

  // A fixed port in this project's band avoids clashes with other local projects.
  devServer: { port: 5400 },

  app: {
    head: {
      link: [{ rel: 'icon', type: 'image/svg+xml', href: `${baseURL}favicon.svg` }],
    },
  },

  runtimeConfig: {
    public: {
      plugin: {
        groupId: pomValue('groupId'),
        artifactId: pomValue('artifactId'),
        version: releasedVersion,
        java: pomValue('maven.compiler.release'),
      },
    },
  },

  ui: {
    fonts: false,
  },

  icon: {
    serverBundle: { collections: ['lucide', 'simple-icons'] },
    clientBundle: { scan: true },
  },

  content: {
    experimental: { sqliteConnector: 'native' },
    build: {
      markdown: {
        highlight: {
          theme: { default: 'github-light', dark: 'github-dark' },
          langs,
        },
      },
    },
  },

  i18n: {
    baseUrl: siteOrigin,
    defaultLocale: 'en',
    strategy: 'prefix_except_default',
    detectBrowserLanguage: false,
    locales: [
      { code: 'en', language: 'en', name: 'English', file: 'en.json' },
      { code: 'ja', language: 'ja', name: '日本語', file: 'ja.json' },
    ],
  },

  // robots.txt and sitemap.xml, written by modules/seo-files.ts after prerendering.
  seoFiles: { origin: siteOrigin, exclude: [] },

  nitro: {
    prerender: {
      crawlLinks: true,
      routes: ['/', '/ja', '/search/en.json', '/search/ja.json'],
      failOnError: true,
    },
  },
})
