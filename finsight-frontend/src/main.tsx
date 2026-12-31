import '@/lib/zodConfig'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { queryClient } from '@/api/queryClient'
import { routes } from '@/app/routes'
import { Toaster } from '@/components/ui/sonner'
import { UpdatePrompt } from '@/pwa/UpdatePrompt'
import './index.css'

const router = createBrowserRouter(routes)

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
    <UpdatePrompt />
    <Toaster />
  </StrictMode>,
)
