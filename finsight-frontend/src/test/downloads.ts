import { vi } from 'vitest'

/** Records the files that the page saves, because jsdom has neither object URLs nor downloads. */
export function mockDownloads() {
  const saved = vi.fn<(name: string, content: Blob) => void>()
  let content: Blob
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
    this: HTMLAnchorElement,
  ) {
    saved(this.download, content)
  })
  URL.createObjectURL = vi.fn((blob: Blob) => {
    content = blob
    return 'blob:file'
  })
  URL.revokeObjectURL = vi.fn()
  return saved
}
