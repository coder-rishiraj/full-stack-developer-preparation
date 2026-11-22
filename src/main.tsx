import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { AppRouter } from '@/app/router'
import '@/styles/theme.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AppRouter />
  </StrictMode>,
)

// Start the Java runtime in the background once the page is up, so the first Run is instant.
const warmJava = () => import('@/runner/java/cheerpj').then((m) => m.warmJvm())
if ('requestIdleCallback' in window) window.requestIdleCallback(warmJava, { timeout: 2000 })
else setTimeout(warmJava, 1000)
