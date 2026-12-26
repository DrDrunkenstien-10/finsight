import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { Toaster } from '@/components/ui/sonner'
import { UpdatePrompt } from './UpdatePrompt'

const sw = vi.hoisted(() => ({ needRefresh: false, update: vi.fn() }))

vi.mock('virtual:pwa-register/react', () => ({
  useRegisterSW: () => ({ needRefresh: [sw.needRefresh], updateServiceWorker: sw.update }),
}))

test('offers a reload only when a new version is waiting', async () => {
  const ui = () => (
    <>
      <UpdatePrompt />
      <Toaster />
    </>
  )
  const { rerender } = render(ui())
  expect(screen.queryByText('A new version is available')).not.toBeInTheDocument()

  sw.needRefresh = true
  rerender(ui())
  expect(await screen.findByText('A new version is available')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Reload' }))
  expect(sw.update).toHaveBeenCalledWith(true)
})
