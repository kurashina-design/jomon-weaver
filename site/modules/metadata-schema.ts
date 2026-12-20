import { resolve } from 'node:path'
import { defineNuxtModule } from 'nuxt/kit'

export default defineNuxtModule({
  meta: { name: 'metadata-schema' },
  setup(_options, nuxt) {
    nuxt.hook('nitro:config', (config) => {
      config.publicAssets ??= []
      config.publicAssets.push({
        dir: resolve(nuxt.options.rootDir, '../schema'),
        baseURL: '/schema',
        maxAge: 0,
      })
    })
  },
})
