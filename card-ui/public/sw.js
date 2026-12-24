/* card-ui/public/sw.js —— 轻量原生 PWA Service Worker（v3.3）
 * 安全红线：仅缓存同源静态资源（JS/CSS/字体/图标/manifest），
 * 严禁缓存带 Authorization 的请求、/api/* 私有接口或任何写请求的响应。
 */
const CACHE_PREFIX = 'card-learn-static-'
const CACHE_NAME = CACHE_PREFIX + 'v3.3.0'
const STATIC_EXT = /\.(?:js|mjs|css|woff2?|ttf|eot|png|jpg|jpeg|webp|gif|svg|ico|json|map)$/i

self.addEventListener('install', (event) => {
  event.waitUntil(self.skipWaiting())
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key.startsWith(CACHE_PREFIX) && key !== CACHE_NAME)
          .map((key) => caches.delete(key))
      )
    ).then(() => self.clients.claim())
  )
})

function offlinePage() {
  return new Response(
    '<!doctype html><html lang="zh-CN"><head><meta charset="utf-8">' +
    '<meta name="viewport" content="width=device-width,initial-scale=1">' +
    '<title>离线状态</title></head><body style="font-family:sans-serif;padding:48px;text-align:center;color:#333">' +
    '<h2>当前处于离线状态</h2><p>页面内容暂不可用，请检查网络后重试；已缓存的静态资源仍可加载。</p>' +
    '</body></html>',
    { status: 503, headers: { 'Content-Type': 'text/html; charset=utf-8' } }
  )
}

self.addEventListener('fetch', (event) => {
  const request = event.request
  const method = (request.method || 'GET').toUpperCase()
  if (method !== 'GET') return
  // 带鉴权头的请求一律不缓存、不拦截
  if (request.headers.has('Authorization')) return

  const url = new URL(request.url)
  if (url.origin !== self.location.origin) return

  // 所有后端 API 采用 Network-Only，绝不缓存敏感接口响应
  if (url.pathname.indexOf('/api/') === 0 || url.pathname === '/api') return

  // HTML 导航：Network-First，断网时返回离线提示状态
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request).catch(() => offlinePage())
    )
    return
  }

  // 静态资源：Cache-First，命中即返回；未命中则拉取并缓存（仅同源 200 响应）
  const isStatic = url.pathname.indexOf('/assets/') === 0 || STATIC_EXT.test(url.pathname)
  if (!isStatic) return

  event.respondWith(
    caches.match(request).then((cached) => {
      if (cached) return cached
      return fetch(request).then((response) => {
        if (response && response.ok && response.type === 'basic') {
          const copy = response.clone()
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy))
        }
        return response
      })
    }).catch(() => caches.match(request))
  )
})
