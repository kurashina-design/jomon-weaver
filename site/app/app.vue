<script setup lang="ts">
import { en, ja } from '@nuxt/ui/locale'

const { locale, t } = useI18n()
const localePath = useLocalePath()
const switchLocalePath = useSwitchLocalePath()
const route = useRoute()
const head = useLocaleHead()

const otherLocale = computed(() => (locale.value === 'ja' ? 'en' : 'ja'))

// GitHub Pages serves every page as a folder and redirects /docs/layers to /docs/layers/,
// so canonical, hreflang and og:url name the address with the trailing slash.
const withSlash = <T,>(url: T) => (typeof url === 'string' && !url.endsWith('/') ? `${url}/` : url)

useHead(() => ({
  htmlAttrs: { lang: head.value.htmlAttrs?.lang },
  link: head.value.link?.map(l => ({ ...l, href: withSlash(l.href) })),
  meta: head.value.meta?.map(m => (m.property === 'og:url' ? { ...m, content: withSlash(m.content) } : m)),
  titleTemplate: (title?: string) => (title && title !== 'Jomon Weaver' ? `${title} · Jomon Weaver` : 'Jomon Weaver'),
}))

useSeoMeta({
  ogType: 'website',
  ogSiteName: 'Jomon Weaver',
})

const items = computed(() => [
  { label: t('nav.gettingStarted'), to: localePath('/docs/getting-started'), active: route.path.endsWith('/docs/getting-started') },
  { label: t('nav.docs'), to: localePath('/docs/metadata'), active: route.path.includes('/docs/') && !route.path.endsWith('/docs/getting-started') },
])

const { docsNavigation } = await useSiteNavigation()

const searchNavigation = computed(() => [
  { title: t('nav.docs'), path: '/docs', children: docsNavigation.value },
])
</script>

<template>
  <UApp :locale="locale === 'ja' ? ja : en">
    <UHeader :to="localePath('/')">
      <template #title>
        <span class="flex items-center gap-2">
          <AppLogo class="size-6" />
          <span>Jomon Weaver</span>
        </span>
      </template>

      <UNavigationMenu :items="items" />

      <template #right>
        <UContentSearchButton
          :collapsed="false"
          class="hidden w-44 lg:flex"
        />
        <UContentSearchButton class="lg:hidden" />
        <UButton
          :to="switchLocalePath(otherLocale)"
          :locale="false"
          :aria-label="t('nav.languageLabel')"
          :lang="otherLocale"
          icon="i-lucide-languages"
          color="neutral"
          variant="ghost"
        >
          <span class="hidden sm:inline">{{ t('nav.language') }}</span>
        </UButton>
        <UColorModeButton />
        <UButton
          :to="projectInfo.repository"
          target="_blank"
          icon="i-simple-icons-github"
          :aria-label="t('nav.github')"
          color="neutral"
          variant="ghost"
          class="hidden sm:inline-flex"
        />
      </template>

      <template #body>
        <UNavigationMenu
          :items="items"
          orientation="vertical"
          class="-mx-2.5"
        />
        <USeparator class="my-4" />
        <UContentNavigation
          :navigation="docsNavigation"
          highlight
          :ui="navigationUi"
        />
      </template>
    </UHeader>

    <ClientOnly>
      <SiteSearch :navigation="searchNavigation" />
    </ClientOnly>

    <UMain>
      <NuxtPage />
    </UMain>

    <SiteFooter />
  </UApp>
</template>
