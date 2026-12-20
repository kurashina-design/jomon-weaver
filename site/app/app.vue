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

const footerLinks = computed(() => (['github', 'mavenCentral', 'changelog', 'issues', 'security', 'contributing', 'license'] as const)
  .map(key => ({ label: t(`project.links.${key}`), to: projectInfo.links[key] })))

const { docsNavigation } = await useSiteNavigation()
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

    <UMain>
      <NuxtPage />
    </UMain>

    <USeparator />

    <UFooter>
      <template #left>
        <div class="text-sm text-muted space-y-1">
          <ULink
            to="https://github.com/kurashina-design"
            target="_blank"
            class="mb-3 flex items-center gap-2"
          >
            <span>{{ t('footer.by') }}</span>
            <BrandLogo class="h-4" />
          </ULink>
          <p>{{ t('footer.copyright') }}</p>
        </div>
      </template>
      <nav :aria-label="t('project.headline')">
        <ul class="flex flex-wrap justify-center gap-x-4 gap-y-1 text-sm">
          <li
            v-for="link in footerLinks"
            :key="link.label"
          >
            <ULink
              :to="link.to"
              target="_blank"
              class="text-muted hover:text-highlighted"
            >
              {{ link.label }}
            </ULink>
          </li>
        </ul>
      </nav>
      <template #right>
        <i18n-t
          keypath="footer.builtWith"
          tag="p"
          class="text-sm text-muted"
        >
          <template #nuxt>
            <ULink
              to="https://nuxt.com"
              target="_blank"
              class="text-highlighted"
            >Nuxt</ULink>
          </template>
          <template #ui>
            <ULink
              to="https://ui.nuxt.com"
              target="_blank"
              class="text-highlighted"
            >Nuxt UI</ULink>
          </template>
          <template #content>
            <ULink
              to="https://content.nuxt.com"
              target="_blank"
              class="text-highlighted"
            >Nuxt Content</ULink>
          </template>
        </i18n-t>
      </template>
    </UFooter>
  </UApp>
</template>
