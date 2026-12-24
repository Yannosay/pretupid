import path from 'node:path'
import { fileURLToPath, URL } from 'node:url'

const projectRoot = fileURLToPath(new URL('.', import.meta.url))
const packagesRoot = path.resolve(projectRoot, '..', 'packages')
const sharedAssetsRoot = path.resolve(projectRoot, '..', 'assets')
const isProduction = process.env.NODE_ENV === 'production'

const securityHeaders = {
  'Content-Security-Policy':
    "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; font-src 'self' data:; img-src 'self' data: https:; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'; object-src 'none'",
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=(), payment=(), usb=()',
  'Strict-Transport-Security': 'max-age=31536000; includeSubDomains',
  'Cross-Origin-Opener-Policy': 'same-origin'
}

export default defineNuxtConfig({
  compatibilityDate: '2026-09-12',
  devtools: { enabled: false },
  ssr: true,
  nitro: {
    preset: 'cloudflare_module',
    cloudflare: {
      nodeCompat: true,
      deployConfig: false
    },
    output: {
      dir: '.output'
    }
  },
  alias: {
    '@shared': sharedAssetsRoot,
    '@ui': path.resolve(packagesRoot, 'ui'),
    '@client-menu': path.resolve(projectRoot, '..', 'pretupid-client', 'src', 'main', 'resources', 'assets', 'pretupid', 'menu')
  },
  css: ['~/assets/styles/main.scss'],
  typescript: {
    tsConfig: {
      exclude: ['../realtime'],
      compilerOptions: {
        paths: {
          vue: ['../node_modules/vue']
        }
      }
    }
  },
  routeRules: {
    ...(isProduction ? { '/**': { headers: securityHeaders } } : {}),
    '/admin': { ssr: false, headers: { ...(isProduction ? securityHeaders : {}), 'X-Robots-Tag': 'noindex, nofollow', 'Cache-Control': 'no-store' } },
    '/api/**': { headers: { 'X-Content-Type-Options': 'nosniff' } }
  },
  runtimeConfig: {
    presenceSecret: '',
    adminKey: '',
    adminSessionSecret: '',
    githubToken: '',
    public: {
      repository: 'Yannosay/pretupid',
      siteUrl: 'https://pretupid.yannosay.com'
    }
  },
  hooks: {
    'build:manifest'(manifest) {
      for (const [source, entry] of Object.entries(manifest)) {
        if (/node_modules\/three\/|minecraft\/panorama\//.test(source)) entry.prefetch = false
      }
    }
  },
  vite: {
    resolve: {
      dedupe: ['vue']
    },
    css: {
      preprocessorOptions: {
        scss: {
          loadPaths: [packagesRoot]
        }
      }
    }
  },
  app: {
    head: {
      title: 'Pretupid Launcher',
      meta: [
        { charset: 'utf-8' },
        { name: 'viewport', content: 'width=device-width, initial-scale=1' },
        {
          name: 'description',
          content: 'Pretupid Launcher: a fast, safe Minecraft launcher with Fabric, Quilt, Forge and NeoForge, Modrinth mods and verified downloads.'
        },
        { property: 'og:site_name', content: 'Pretupid' },
        { property: 'og:type', content: 'website' },
        { property: 'og:image', content: 'https://pretupid.yannosay.com/social.png' },
        { property: 'og:image:width', content: '1200' },
        { property: 'og:image:height', content: '630' },
        { property: 'og:image:alt', content: 'Pretupid, a Minecraft launcher with its own client' },
        { name: 'twitter:card', content: 'summary_large_image' }
      ],
      link: [
        { rel: 'icon', type: 'image/png', href: '/favicon.png' },
        { rel: 'apple-touch-icon', href: '/apple-touch-icon.png' }
      ]
    }
  }
})