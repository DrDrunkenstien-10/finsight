import { useEffect } from 'react'
import { toast } from 'sonner'
import { useRegisterSW } from 'virtual:pwa-register/react'

function checkForUpdates(registration: ServiceWorkerRegistration) {
  // An installed app can stay open for days without a page load, which is when
  // browsers look for a new version. Also look whenever it returns to the foreground.
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible' && navigator.onLine) {
      registration.update().catch(() => {}) // Unreachable server: try again next time.
    }
  })
}

export function UpdatePrompt() {
  const {
    needRefresh: [needRefresh],
    updateServiceWorker,
  } = useRegisterSW({
    onRegisteredSW: (_url, registration) => registration && checkForUpdates(registration),
  })

  useEffect(() => {
    if (!needRefresh) return
    toast('A new version is available', {
      id: 'app-update',
      duration: Infinity,
      action: { label: 'Reload', onClick: () => void updateServiceWorker(true) },
    })
  }, [needRefresh, updateServiceWorker])

  return null
}
