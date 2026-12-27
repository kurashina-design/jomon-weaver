<script setup lang="ts">
const { t } = useI18n()
const localePath = useLocalePath()
const plugin = usePluginInfo()

useSeoMeta({
  title: 'Jomon Weaver',
  description: () => t('hero.description'),
  ogTitle: () => `Jomon Weaver — ${t('hero.title')}`,
  ogDescription: () => t('hero.description'),
})

const points = ['same', 'layers', 'check'] as const
const pointIcons = { same: 'i-lucide-equal', layers: 'i-lucide-layers', check: 'i-lucide-shield-check' }

// Taken from the synthetic library fixture in fixtures/repository.
const entityCode = `@Entity
public class Book {
    @Id
    private Long id;
    private String title;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private Author author;
    @Column(name = "author_id",
            insertable = false, updatable = false)
    private Long authorId;
}`

const metadataCode = `{
  "ENTITY_GRAPH_FIELDS": ["author"],
  "SERVICE_FIND_BY": [{"by_fields": ["authorId"]}]
}`

const outputCode = `@Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
Book findByAuthorId(Long authorId);

@EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
@Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
Book findWithAuthorByAuthorId(Long authorId);`

const pomCode = computed(() => `<plugin>
  <groupId>${plugin.groupId}</groupId>
  <artifactId>${plugin.artifactId}</artifactId>
  <version>${plugin.version}</version>
  <configuration>
    <entityDirectory>\${project.basedir}/src/main/java/example/library/domain</entityDirectory>
  </configuration>
  <executions>
    <execution>
      <phase>generate-sources</phase>
      <goals>
        <goal>generate</goal>
      </goals>
    </execution>
  </executions>
</plugin>`)

const layers = ['repository', 'service', 'serviceImpl', 'response'] as const

const features = computed(() =>
  [
    ['metadata', 'i-lucide-file-json'],
    ['queries', 'i-lucide-search'],
    ['fields', 'i-lucide-list-filter'],
    ['strict', 'i-lucide-octagon-alert'],
    ['explain', 'i-lucide-scroll-text'],
    ['helpers', 'i-lucide-package'],
  ].map(([key, icon]) => ({
    title: t(`features.${key}.title`),
    description: t(`features.${key}.description`),
    icon,
  })),
)
</script>

<template>
  <div>
    <div class="relative overflow-hidden">
      <div
        class="hero-ajiro pointer-events-none absolute inset-0 -z-10"
        aria-hidden="true"
      />
      <UPageHero
        :title="t('hero.title')"
        orientation="horizontal"
        :ui="{ title: 'hero-title text-3xl sm:text-4xl lg:text-5xl leading-tight', description: 'text-base sm:text-lg' }"
      >
        <template #headline>
          <UBadge
            :label="t('hero.badge', { version: plugin.version })"
            variant="subtle"
          />
        </template>

        <template #description>
          <p class="hero-subtitle font-semibold text-highlighted">
            {{ t('hero.subtitle') }}
          </p>
          <p class="mt-2">
            {{ t('hero.description') }}
          </p>
        </template>

        <template #links>
          <div class="space-y-6">
            <ul class="space-y-2">
              <li
                v-for="point in points"
                :key="point"
                class="flex items-center gap-2 text-highlighted"
              >
                <UIcon
                  :name="pointIcons[point]"
                  class="size-5 shrink-0 text-primary"
                  aria-hidden="true"
                />
                {{ t(`hero.points.${point}`) }}
              </li>
            </ul>
            <div class="flex flex-wrap gap-3">
              <UButton
                :label="t('hero.start')"
                :to="localePath('/docs/getting-started')"
                trailing-icon="i-lucide-arrow-right"
                size="xl"
              />
              <UButton
                :label="t('hero.github')"
                :to="projectInfo.repository"
                target="_blank"
                icon="i-simple-icons-github"
                color="neutral"
                variant="subtle"
                size="xl"
              />
            </div>
            <p class="text-sm text-muted">
              {{ t('hero.status', { java: plugin.java }) }}
            </p>
          </div>
        </template>

        <div class="min-w-0 space-y-3">
          <CodeBlock
            filename="domain/Book.java"
            :code="entityCode"
          />
          <CodeBlock
            filename="domain/Book.json"
            :code="metadataCode"
          />
          <div class="flex items-center gap-2 text-sm text-muted">
            <UIcon
              name="i-lucide-arrow-down"
              class="size-4"
              aria-hidden="true"
            />
            <span class="font-mono">mvn generate-sources</span>
          </div>
          <CodeBlock
            filename="repository/BookRepository.java"
            :code="outputCode"
          />
        </div>
      </UPageHero>
    </div>

    <UPageSection
      id="why"
      :headline="t('why.headline')"
      :title="t('why.title')"
      :description="t('why.description')"
    >
      <UPageGrid>
        <UPageCard
          v-for="key in ['people', 'ai', 'review'] as const"
          :key="key"
          :title="t(`why.items.${key}.title`)"
          :description="t(`why.items.${key}.description`)"
          variant="subtle"
        />
      </UPageGrid>
    </UPageSection>

    <UPageSection
      id="layers"
      :headline="t('layers.headline')"
      :title="t('layers.title')"
      :description="t('layers.description')"
    >
      <ol class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <li
          v-for="(layer, i) in layers"
          :key="layer"
          class="rounded-lg border border-default p-4"
        >
          <p class="mb-1 flex items-center gap-2 font-semibold text-highlighted">
            <span class="flex size-6 shrink-0 items-center justify-center rounded-full bg-primary/10 text-sm text-primary">{{ i + 1 }}</span>
            <code>{{ layer }}</code>
          </p>
          <p class="mb-2 font-mono text-xs text-muted">
            {{ t(`layers.items.${layer}.output`) }}
          </p>
          <p class="text-sm text-toned">
            {{ t(`layers.items.${layer}.description`) }}
          </p>
        </li>
      </ol>
      <p class="text-sm text-muted">
        {{ t('layers.note') }}
        <ULink
          :to="localePath('/docs/layers')"
          class="text-primary"
        >
          {{ t('layers.link') }}
        </ULink>
      </p>
    </UPageSection>

    <UPageSection
      id="features"
      :headline="t('features.headline')"
      :title="t('features.title')"
      :features="features"
    />

    <UPageSection
      id="quick-start"
      :headline="t('quickStart.headline')"
      :title="t('quickStart.title')"
      :description="t('quickStart.description')"
      :links="[{ label: t('quickStart.link'), to: localePath('/docs/getting-started'), trailingIcon: 'i-lucide-arrow-right', color: 'neutral', variant: 'outline' }]"
    >
      <div class="grid gap-6 lg:grid-cols-2">
        <CodeBlock
          filename="pom.xml · plugin"
          :code="pomCode"
          copyable
        />
        <div class="space-y-3">
          <CodeBlock
            :code="'mvn clean compile'"
            copyable
          />
          <p class="text-sm text-toned">
            {{ t('quickStart.compile') }}
          </p>
          <CodeBlock
            :code="'mvn jomon:generate -Djomon.check=true'"
            copyable
          />
          <p class="text-sm text-toned">
            {{ t('quickStart.check') }}
          </p>
        </div>
      </div>
    </UPageSection>

    <UPageSection
      id="project"
      :headline="t('project.headline')"
      :title="t('project.title')"
      :description="t('project.description')"
    >
      <dl class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div class="rounded-lg border border-default p-4">
          <dt class="text-sm text-muted">
            {{ t('project.version') }}
          </dt>
          <dd class="font-mono text-highlighted">
            {{ plugin.version }}
          </dd>
        </div>
        <div class="rounded-lg border border-default p-4">
          <dt class="text-sm text-muted">
            {{ t('project.coordinates') }}
          </dt>
          <dd class="font-mono text-sm break-all text-highlighted">
            {{ plugin.groupId }}:{{ plugin.artifactId }}
          </dd>
        </div>
        <div class="rounded-lg border border-default p-4">
          <dt class="text-sm text-muted">
            {{ t('project.requirements') }}
          </dt>
          <dd class="text-highlighted">
            {{ t('project.requirementsValue', { java: plugin.java }) }}
          </dd>
        </div>
        <div class="rounded-lg border border-default p-4">
          <dt class="text-sm text-muted">
            {{ t('project.license') }}
          </dt>
          <dd>
            <ULink
              :to="projectInfo.links.license"
              target="_blank"
              class="text-highlighted hover:text-primary"
            >
              Apache-2.0
            </ULink>
          </dd>
        </div>
      </dl>
      <UAlert
        :description="t('project.generatedCode')"
        :actions="[{ label: t('project.exceptionLink'), to: projectInfo.links.exception, target: '_blank', color: 'neutral', variant: 'outline', trailingIcon: 'i-lucide-arrow-up-right' }]"
        icon="i-lucide-file-check"
        color="primary"
        variant="subtle"
        orientation="horizontal"
      />
    </UPageSection>

    <UPageSection
      :title="t('brand.title')"
      :description="t('brand.description')"
    >
      <template #headline>
        <div class="flex justify-center mb-2">
          <BrandLogo class="h-8 sm:h-10" />
        </div>
      </template>
      <template #links>
        <UButton
          :label="t('brand.link')"
          to="https://github.com/kurashina-design"
          target="_blank"
          icon="i-simple-icons-github"
          color="neutral"
          variant="outline"
        />
      </template>
    </UPageSection>
  </div>
</template>
